package com.ideasapp.domain.classifier

import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.DateHorizonResolver
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.GeminiModel
import com.ideasapp.domain.model.ParsedDraftItem
import com.ideasapp.domain.model.TaxonomySnapshot
import com.ideasapp.domain.model.WeekEndDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

@Serializable
data class GeminiClassificationPayload(
    val items: List<GeminiClassifiedItem> = emptyList()
)

@Serializable
data class GeminiClassifiedItem(
    val title: String = "",
    val cleanedText: String = "",
    val folderKind: String = "IDEAS",
    val departmentId: String? = null,
    val suggestedDepartment: String? = null,
    val projectId: String? = null,
    val suggestedProject: String? = null,
    val folderId: String? = null,
    val suggestedFolder: String? = null,
    val dateBucket: String = "NONE",
    val dueDateIso: String? = null,
    val confidence: Float = 0.7f,
    val reason: String = ""
)

object GeminiResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun extractModelText(responseBody: String): String? {
        val root = runCatching { json.parseToJsonElement(responseBody) as? JsonObject }.getOrNull() ?: return null
        val candidates = root["candidates"] as? JsonArray ?: return null
        val first = candidates.firstOrNull() as? JsonObject ?: return null
        val content = first["content"] as? JsonObject ?: return null
        val parts = content["parts"] as? JsonArray ?: return null
        val textPart = parts.firstOrNull() as? JsonObject ?: return null
        return (textPart["text"] as? JsonPrimitive)?.content
    }

    fun parseItemsJson(
        rawJsonText: String,
        fallbackRawInput: String,
        taxonomy: TaxonomySnapshot,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY
    ): List<ParsedDraftItem> {
        val cleaned = rawJsonText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val payload = json.decodeFromString<GeminiClassificationPayload>(cleaned)
        if (payload.items.isEmpty()) return emptyList()

        return payload.items.map { item ->
            val validDept = taxonomy.departments.firstOrNull { it.id == item.departmentId }
            val validProj = taxonomy.projects.firstOrNull { it.id == item.projectId && !it.archived }
            val resolvedDept = validDept
                ?: validProj?.let { p -> taxonomy.departments.firstOrNull { it.id == p.departmentId } }

            val kind = FolderKind.fromString(item.folderKind)
                .takeIf { it != FolderKind.CUSTOM } ?: FolderKind.IDEAS

            val validFolder = taxonomy.folders.firstOrNull { it.id == item.folderId }
                ?: validProj?.let { p ->
                    taxonomy.folders.firstOrNull {
                        it.projectId == p.id && FolderKind.fromString(it.kind) == kind
                    }
                }

            val bucket = parseDateBucket(item.dateBucket)
            val parsedExact = item.dueDateIso?.let {
                runCatching { LocalDateTime.parse(it.trim()) }.getOrNull()
                    ?: runCatching { java.time.LocalDate.parse(it.trim()).atTime(defaultReminderHour, 0) }.getOrNull()
            }

            val resolvedDueMillis = DateHorizonResolver.resolveDueAtMillis(
                bucket = if (parsedExact != null && bucket == DateBucket.NONE) DateBucket.EXACT else bucket,
                exactDateTime = parsedExact,
                now = now,
                defaultReminderHour = defaultReminderHour,
                weekEndDay = weekEndDay
            )
            val finalBucket = if (parsedExact != null && bucket == DateBucket.NONE) DateBucket.EXACT else bucket

            ParsedDraftItem(
                title = item.title.ifBlank { fallbackRawInput.take(60) },
                body = item.cleanedText.ifBlank { fallbackRawInput },
                departmentId = resolvedDept?.id,
                projectId = validProj?.id,
                folderId = validFolder?.id,
                preferredFolderKind = kind,
                suggestedDepartmentName = item.suggestedDepartment?.takeIf { it.isNotBlank() && resolvedDept == null },
                suggestedProjectName = item.suggestedProject?.takeIf { it.isNotBlank() && validProj == null },
                suggestedFolderName = item.suggestedFolder?.takeIf { it.isNotBlank() && validFolder == null },
                dateBucket = finalBucket,
                dueAtMillis = resolvedDueMillis,
                confidence = item.confidence.coerceIn(0f, 1f),
                classifierTier = ClassifierTier.GEMINI,
                reason = item.reason.ifBlank { "Sorted by Gemini AI" }
            )
        }
    }

    private fun parseDateBucket(raw: String?): DateBucket {
        val norm = raw?.trim()?.uppercase()?.replace(" ", "_")?.replace("-", "_") ?: return DateBucket.NONE
        return DateBucket.entries.firstOrNull { it.name == norm } ?: DateBucket.NONE
    }
}

/**
 * Tier 2 optional cloud classifier calling Gemini REST API with user's BYO API key.
 * Uses strict JSON output so responses map reliably to Department -> Project -> Folder + Date Bucket.
 */
class GeminiApiClassifier(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()
) {

    suspend fun classify(
        rawInput: String,
        taxonomy: TaxonomySnapshot,
        apiKey: String,
        model: GeminiModel,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY
    ): Result<List<ParsedDraftItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val taxonomySummary = buildString {
                for (dept in taxonomy.departments) {
                    appendLine("Department id=\"${dept.id}\" name=\"${dept.name}\" keywords=\"${dept.keywordsCsv}\"")
                    val projs = taxonomy.projects.filter { it.departmentId == dept.id && !it.archived }
                    for (proj in projs) {
                        val folders = taxonomy.folders.filter { it.projectId == proj.id }
                            .joinToString(", ") { "${it.name}(id=${it.id},kind=${it.kind})" }
                        appendLine("  Project id=\"${proj.id}\" name=\"${proj.name}\" keywords=\"${proj.keywordsCsv}\" folders=[$folders]")
                    }
                }
            }

            val systemPrompt = """
You organize spoken English thoughts into a personal app with hierarchy:
Department -> Project -> Folder (default labels: IDEAS, ACTIONS, TODOS, LATER).

Current local date-time: ${now.toLocalDate()} ${now.toLocalTime().withSecond(0).withNano(0)}.
Week ends on: ${weekEndDay.displayName}.

Existing taxonomy:
$taxonomySummary

Instructions:
1. Process in English only.
2. If the user's statement clearly contains multiple distinct ideas/tasks, split them into separate objects inside "items". Otherwise return 1 item.
3. Prefer matching EXISTING departmentId, projectId, and folderId from the taxonomy above. Only leave null and provide suggestedDepartment/suggestedProject/suggestedFolder when nothing matches.
4. Set folderKind to one of: IDEAS, ACTIONS, TODOS, LATER.
5. Set dateBucket to one of: NONE, EXACT, TODAY, TOMORROW, THIS_WEEK, NEXT_WEEK, THIS_MONTH, NEXT_MONTH, THIS_QUARTER, NEXT_QUARTER, AFTER_NEXT_QUARTER.
6. If dateBucket is EXACT (or a specific time was given for TODAY/TOMORROW), set dueDateIso in format YYYY-MM-DDTHH:mm (local time). Otherwise set dueDateIso to null.
7. Keep title short (4-8 words). Keep cleanedText faithful to the user's intent.
8. Return ONLY valid JSON matching:
{"items":[{"title":"","cleanedText":"","folderKind":"IDEAS","departmentId":null,"suggestedDepartment":null,"projectId":null,"suggestedProject":null,"folderId":null,"suggestedFolder":null,"dateBucket":"NONE","dueDateIso":null,"confidence":0.9,"reason":""}]}
            """.trimIndent()

            val requestJson = buildJsonObject {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", systemPrompt) })
                    }
                }
                putJsonArray("contents") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", rawInput) })
                        }
                    })
                }
                putJsonObject("generationConfig") {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                }
            }.toString()

            val url = "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Gemini API error ${response.code}: ${body.take(180)}")
                }
                val text = GeminiResponseParser.extractModelText(body)
                    ?: error("Gemini returned an empty response")
                val parsed = GeminiResponseParser.parseItemsJson(
                    rawJsonText = text,
                    fallbackRawInput = rawInput,
                    taxonomy = taxonomy,
                    now = now,
                    defaultReminderHour = defaultReminderHour,
                    weekEndDay = weekEndDay
                )
                if (parsed.isEmpty()) error("Gemini returned zero items")
                parsed
            }
        }
    }

    suspend fun testConnection(apiKey: String, model: GeminiModel): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val requestJson = buildJsonObject {
                putJsonArray("contents") {
                    add(buildJsonObject {
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", "Reply with exactly: OK") })
                        }
                    })
                }
                putJsonObject("generationConfig") {
                    put("maxOutputTokens", 8)
                }
            }.toString()

            val url = "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: ${body.take(160)}")
                }
                "Connected to ${model.displayName}"
            }
        }
    }
}
