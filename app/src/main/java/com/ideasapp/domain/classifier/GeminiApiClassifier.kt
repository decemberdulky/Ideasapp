package com.ideasapp.domain.classifier

import android.util.Base64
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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

@Serializable
data class GeminiClassificationPayload(
    val fullTranscript: String = "",
    val items: List<GeminiClassifiedItem> = emptyList()
)

@Serializable
data class GeminiClassifiedItem(
    val title: String = "",
    val cleanedText: String = "",
    val transcript: String = "",
    val folderKind: String = "IDEAS",
    val departmentId: String? = null,
    val suggestedDepartment: String? = null,
    val projectId: String? = null,
    val suggestedProject: String? = null,
    val folderId: String? = null,
    val suggestedFolder: String? = null,
    val dateBucket: String = "NONE",
    val dueDateIso: String? = null,
    val confidence: Float = 0.85f,
    val reason: String = ""
)

object GeminiResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Extracts the final non-thought text part from a Gemini generateContent response.
     * Gemini 3.x models may include thought parts before the final JSON text part.
     */
    fun extractModelText(responseBody: String): String? {
        val root = runCatching { json.parseToJsonElement(responseBody) as? JsonObject }.getOrNull() ?: return null
        val candidates = root["candidates"] as? JsonArray ?: return null
        val first = candidates.firstOrNull() as? JsonObject ?: return null
        val content = first["content"] as? JsonObject ?: return null
        val parts = content["parts"] as? JsonArray ?: return null
        val objParts = parts.filterIsInstance<JsonObject>()
        val finalTextPart = objParts.lastOrNull { part ->
            val isThought = (part["thought"] as? JsonPrimitive)?.booleanOrNull == true
            !isThought && part["text"] is JsonPrimitive
        } ?: objParts.lastOrNull { it["text"] is JsonPrimitive }
        return (finalTextPart?.get("text") as? JsonPrimitive)?.content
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

        // Extract JSON object bounds in case any surrounding prose appears
        val jsonSlice = run {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        }

        val payload = json.decodeFromString<GeminiClassificationPayload>(jsonSlice)
        if (payload.items.isEmpty()) return emptyList()

        return payload.items.map { item ->
            val validDept = taxonomy.departments.firstOrNull { it.id == item.departmentId }
                ?: item.suggestedDepartment?.let { sug ->
                    taxonomy.departments.firstOrNull { it.name.equals(sug.trim(), ignoreCase = true) }
                }
            val validProj = taxonomy.projects.firstOrNull { it.id == item.projectId && !it.archived }
                ?: item.suggestedProject?.let { sug ->
                    taxonomy.projects.firstOrNull {
                        !it.archived && it.name.equals(sug.trim(), ignoreCase = true) &&
                            (validDept == null || it.departmentId == validDept.id)
                    }
                }
            val resolvedDept = validDept
                ?: validProj?.let { p -> taxonomy.departments.firstOrNull { it.id == p.departmentId } }

            val kind = FolderKind.fromString(item.folderKind)
                .takeIf { it != FolderKind.CUSTOM } ?: FolderKind.IDEAS

            val validFolder = taxonomy.folders.firstOrNull { it.id == item.folderId }
                ?: validProj?.let { p ->
                    taxonomy.folders.firstOrNull {
                        it.projectId == p.id && FolderKind.fromString(it.kind) == kind
                    } ?: taxonomy.folders.firstOrNull { it.projectId == p.id }
                }

            val bucket = parseDateBucket(item.dateBucket)
            val parsedExact = item.dueDateIso?.takeIf { it.isNotBlank() && !it.equals("null", true) }?.let {
                runCatching { LocalDateTime.parse(it.trim()) }.getOrNull()
                    ?: runCatching { java.time.LocalDate.parse(it.trim()).atTime(defaultReminderHour, 0) }.getOrNull()
            }

            val finalBucket = if (parsedExact != null && bucket == DateBucket.NONE) DateBucket.EXACT else bucket
            val resolvedDueMillis = DateHorizonResolver.resolveDueAtMillis(
                bucket = finalBucket,
                exactDateTime = parsedExact,
                now = now,
                defaultReminderHour = defaultReminderHour,
                weekEndDay = weekEndDay
            )

            val itemTranscript = item.transcript.ifBlank {
                payload.fullTranscript.ifBlank { fallbackRawInput }
            }

            ParsedDraftItem(
                title = item.title.ifBlank { itemTranscript.take(60) },
                body = item.cleanedText.ifBlank { itemTranscript },
                transcript = itemTranscript,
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
 * Direct Google Gemini API client supporting:
 *  - Multimodal audio notes (up to 60s AAC/M4A uploaded directly as inlineData base64)
 *  - Typed English text notes
 *  - Multi-item splitting into Department -> Project -> Folder + Due Date Horizon
 */
class GeminiApiClassifier(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {

    suspend fun classifyAudio(
        audioFile: File,
        mimeType: String = "audio/mp4",
        taxonomy: TaxonomySnapshot,
        apiKey: String,
        model: GeminiModel,
        now: LocalDateTime = LocalDateTime.now(),
        defaultReminderHour: Int = 9,
        weekEndDay: WeekEndDay = WeekEndDay.SUNDAY
    ): Result<List<ParsedDraftItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val sizeBytes = audioFile.length()
            if (sizeBytes <= 0L) error("Audio recording is empty.")
            if (sizeBytes > 2_000_000L) error("Audio recording is too large (${sizeBytes / 1024} KB). Keep notes under 1 minute.")
            val bytes = audioFile.readBytes()
            val base64Audio = Base64.encodeToString(bytes, Base64.NO_WRAP)

            val systemPrompt = buildSystemPrompt(taxonomy, now, weekEndDay, isAudio = true)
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
                            add(buildJsonObject {
                                putJsonObject("inlineData") {
                                    put("mimeType", mimeType)
                                    put("data", base64Audio)
                                }
                            })
                            add(buildJsonObject {
                                put("text", "Listen carefully to this entire English voice note (it may contain pauses or multiple ideas/actions/to-dos). Transcribe it accurately, split distinct items, assign each to Department -> Project -> Folder and due date/horizon, and return ONLY valid JSON.")
                            })
                        }
                    })
                }
                putJsonObject("generationConfig") {
                    put("responseMimeType", "application/json")
                }
            }.toString()

            executeGenerateContent(
                requestJson = requestJson,
                apiKey = apiKey,
                model = model,
                fallbackRawInput = "Voice note",
                taxonomy = taxonomy,
                now = now,
                defaultReminderHour = defaultReminderHour,
                weekEndDay = weekEndDay
            )
        }
    }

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
            val systemPrompt = buildSystemPrompt(taxonomy, now, weekEndDay, isAudio = false)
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
                    put("responseMimeType", "application/json")
                }
            }.toString()

            executeGenerateContent(
                requestJson = requestJson,
                apiKey = apiKey,
                model = model,
                fallbackRawInput = rawInput,
                taxonomy = taxonomy,
                now = now,
                defaultReminderHour = defaultReminderHour,
                weekEndDay = weekEndDay
            )
        }
    }

    private fun executeGenerateContent(
        requestJson: String,
        apiKey: String,
        model: GeminiModel,
        fallbackRawInput: String,
        taxonomy: TaxonomySnapshot,
        now: LocalDateTime,
        defaultReminderHour: Int,
        weekEndDay: WeekEndDay
    ): List<ParsedDraftItem> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error(friendlyHttpError(response.code, body, model))
            }
            val text = GeminiResponseParser.extractModelText(body)
                ?: error("Gemini returned an empty response. Try speaking a bit clearer.")
            val parsed = GeminiResponseParser.parseItemsJson(
                rawJsonText = text,
                fallbackRawInput = fallbackRawInput,
                taxonomy = taxonomy,
                now = now,
                defaultReminderHour = defaultReminderHour,
                weekEndDay = weekEndDay
            )
            if (parsed.isEmpty()) error("No clear ideas or tasks detected in that note.")
            return parsed
        }
    }

    private fun buildSystemPrompt(
        taxonomy: TaxonomySnapshot,
        now: LocalDateTime,
        weekEndDay: WeekEndDay,
        isAudio: Boolean
    ): String {
        val memByProj = taxonomy.memories.filter { it.scopeType == "PROJECT" }.associateBy { it.scopeId }
        val globalMem = taxonomy.memories.firstOrNull { it.scopeType == "GLOBAL" }

        val taxonomySummary = buildString {
            for (dept in taxonomy.departments) {
                appendLine("Department id=\"${dept.id}\" name=\"${dept.name}\" keywords=\"${dept.keywordsCsv}\"")
                val projs = taxonomy.projects.filter { it.departmentId == dept.id && !it.archived }
                for (proj in projs) {
                    val folders = taxonomy.folders.filter { it.projectId == proj.id }
                        .joinToString(", ") { "${it.name}(id=${it.id},kind=${it.kind})" }
                    val mem = memByProj[proj.id]
                    val memExtra = if (mem != null && (mem.summary.isNotBlank() || mem.vocabularyCsv.isNotBlank())) {
                        " | AI_KNOWS: \"${mem.summary.take(120)}\" vocab=[${mem.vocabularyCsv}]"
                    } else ""
                    appendLine("  Project id=\"${proj.id}\" name=\"${proj.name}\" keywords=\"${proj.keywordsCsv}\" folders=[$folders]$memExtra")
                }
            }
        }

        val userProfileBlock = if (globalMem != null && (globalMem.summary.isNotBlank() || globalMem.toneNotes.isNotBlank())) {
            """
Learned User Profile & Tone:
- Summary: ${globalMem.summary}
- Tone & habits: ${globalMem.toneNotes}
- Active focus: ${globalMem.progressNotes}
            """.trimIndent()
        } else ""

        val factsBlock = if (taxonomy.learnedFacts.isNotEmpty()) {
            "Learned Routing Rules (ALWAYS respect these!):\n" +
                taxonomy.learnedFacts.take(20).joinToString("\n") { "- ${it.factText}" }
        } else ""

        val audioLine = if (isAudio) {
            "First transcribe the ENTIRE English audio accurately into \"fullTranscript\" (understand Indian English accents naturally). "
        } else {
            "Copy the input into \"fullTranscript\". "
        }

        return """
You organize spoken or typed English notes into a personal Android app with strict hierarchy:
Department -> Project -> Folder (default labels: IDEAS, ACTIONS, TODOS, LATER).

Current local date-time: ${now.toLocalDate()} ${now.toLocalTime().withSecond(0).withNano(0)}.
Week ends on: ${weekEndDay.displayName}.

Existing taxonomy (enriched with learned AI memory):
$taxonomySummary

$userProfileBlock

$factsBlock

Instructions:
1. $audioLine
2. Process in English only.
3. If the user mentions multiple distinct ideas, actions, to-dos, or thoughts (for example "add two actions: open PDF and read PDF"), ALWAYS SPLIT them into separate objects inside "items". Never lump multiple actions into one item!
4. Prefer matching EXISTING departmentId, projectId, and folderId from the taxonomy above (case-insensitive).
   - If the user says "create a new department X" or names a Department that doesn't exist yet, leave departmentId null and set suggestedDepartment to "X" (clean Title Case).
   - If the user names a Project that doesn't exist yet, leave projectId null and set suggestedProject to the clean project name.
   - If the user names a Department (existing or new) WITHOUT naming a Project, set suggestedProject to "General" (unless an existing "General" project is already in that department, in which case use its projectId).
5. Classify folderKind as one of: IDEAS, ACTIONS, TODOS, LATER.
   - IDEAS: ideas, new ideas, features, concepts, creative thoughts
   - ACTIONS: actions, calls, emails, messages, meetings, follow-ups, "open PDF", "read PDF"
   - TODOS: tasks, "add to tasks", to-dos, buy, pay, fix, update, finish, prepare, submit
   - LATER: later, someday, parked items, backlog
6. Classify dateBucket as one of: NONE, EXACT, TODAY, TOMORROW, THIS_WEEK, NEXT_WEEK, THIS_MONTH, NEXT_MONTH, THIS_QUARTER, NEXT_QUARTER, AFTER_NEXT_QUARTER.
7. If a specific calendar date or time is mentioned (e.g. "tomorrow at 5 pm", "Jan 15"), set dueDateIso in format YYYY-MM-DDTHH:mm (local time). Otherwise null.
8. Make "title" clean and action-focused (strip command phrasing like "create a new department...", "add two actions:"). Set "reason" to one short sentence explaining WHY it belongs in that Department, Project, and Folder.
9. Return ONLY valid JSON matching:
{"fullTranscript":"","items":[{"title":"","cleanedText":"","transcript":"","folderKind":"IDEAS","departmentId":null,"suggestedDepartment":null,"projectId":null,"suggestedProject":null,"folderId":null,"suggestedFolder":null,"dateBucket":"NONE","dueDateIso":null,"confidence":0.95,"reason":""}]}

Examples of PERFECT output:
- Input: "Create a new department production, project product update, and add two actions: open PDF and read PDF"
  Output:
  {"fullTranscript":"Create a new department production, project product update, and add two actions: open PDF and read PDF","items":[{"title":"Open PDF","cleanedText":"Open PDF","transcript":"open PDF","folderKind":"ACTIONS","departmentId":null,"suggestedDepartment":"Production","projectId":null,"suggestedProject":"Product Update","folderId":null,"suggestedFolder":null,"dateBucket":"NONE","dueDateIso":null,"confidence":0.98,"reason":"Action inside new Production > Product Update"},{"title":"Read PDF","cleanedText":"Read PDF","transcript":"read PDF","folderKind":"ACTIONS","departmentId":null,"suggestedDepartment":"Production","projectId":null,"suggestedProject":"Product Update","folderId":null,"suggestedFolder":null,"dateBucket":"NONE","dueDateIso":null,"confidence":0.98,"reason":"Action inside new Production > Product Update"}]}

- Input: "Create a department called production and add to tasks update the new exam 100 questions"
  Output:
  {"fullTranscript":"Create a department called production and add to tasks update the new exam 100 questions","items":[{"title":"Update new exam 100 questions","cleanedText":"Update the new exam 100 questions","transcript":"update the new exam 100 questions","folderKind":"TODOS","departmentId":null,"suggestedDepartment":"Production","projectId":null,"suggestedProject":"General","folderId":null,"suggestedFolder":null,"dateBucket":"NONE","dueDateIso":null,"confidence":0.97,"reason":"Task added under Production > General > To-Dos"}]}
        """.trimIndent()
    }

    suspend fun testConnection(apiKey: String, model: GeminiModel): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val requestJson = buildJsonObject {
                putJsonArray("contents") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", "Reply with exactly: OK") })
                        }
                    })
                }
                putJsonObject("generationConfig") {
                    put("maxOutputTokens", 12)
                }
            }.toString()

            val url = "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey.trim())
                .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error(friendlyHttpError(response.code, body, model))
                }
                "Connected to ${model.displayName}"
            }
        }
    }

    private fun friendlyHttpError(code: Int, body: String, model: GeminiModel): String {
        val lower = body.lowercase()
        return when {
            code == 400 && (lower.contains("api key") || lower.contains("api_key_invalid")) ->
                "Invalid Gemini API key. Check your key from Google AI Studio."
            code == 401 || code == 403 ->
                "API key denied ($code). Verify the key has Gemini API enabled."
            code == 404 ->
                "Model ${model.modelId} not found (404). Try switching model in Settings."
            code == 429 ->
                "Gemini API rate limit / quota reached (429). Wait a moment and retry."
            else -> "Gemini API error ($code): ${body.take(140)}"
        }
    }
}
