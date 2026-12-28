package com.ideasapp.domain.brain

import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.InsightReportEntity
import com.ideasapp.data.local.MemoryFactEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.data.local.ProjectMemoryEntity
import com.ideasapp.domain.classifier.GeminiResponseParser
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.GeminiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

object BrainResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun parseStudyJson(rawText: String): BrainStudyResponse {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val slice = run {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        }
        val parsed = json.decodeFromString<BrainStudyResponse>(slice)
        val normalizedQuestions = parsed.questions.mapIndexed { idx, q ->
            if (q.id.isBlank()) q.copy(id = "q_${idx}_${q.question.hashCode()}") else q
        }
        return parsed.copy(questions = normalizedQuestions)
    }

    fun encodeQuestions(questions: List<BrainQuestion>): String = json.encodeToString(questions)
    fun decodeQuestions(raw: String): List<BrainQuestion> =
        runCatching { json.decodeFromString<List<BrainQuestion>>(raw) }.getOrDefault(emptyList())

    fun encodeSuggestions(suggestions: List<BrainSuggestion>): String = json.encodeToString(suggestions)
    fun decodeSuggestions(raw: String): List<BrainSuggestion> =
        runCatching { json.decodeFromString<List<BrainSuggestion>>(raw) }.getOrDefault(emptyList())
}

data class BrainStudyInput(
    val departments: List<DepartmentEntity>,
    val projects: List<ProjectEntity>,
    val folders: List<FolderEntity>,
    val entries: List<EntryEntity>,
    val existingMemories: List<ProjectMemoryEntity>,
    val existingFacts: List<MemoryFactEntity>,
    val latestReport: InsightReportEntity?
)

data class BrainStudyResult(
    val memoryUpdates: List<ProjectMemoryEntity>,
    val newFacts: List<MemoryFactEntity>,
    val report: InsightReportEntity
)

/**
 * Investigates the user's accumulated notes, projects, completion progress, and tone using Gemini API
 * to evolve Ideasapp's understanding day by day.
 */
class BrainAnalyzer(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {

    suspend fun study(
        input: BrainStudyInput,
        apiKey: String,
        model: GeminiModel,
        today: LocalDate = LocalDate.now()
    ): Result<BrainStudyResult> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = buildStudyPrompt(input, today)
            val requestJson = buildJsonObject {
                putJsonArray("contents") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", prompt) })
                        }
                    })
                }
                putJsonObject("generationConfig") {
                    put("responseMimeType", "application/json")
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
                    error("AI Brain study failed (${response.code}): ${body.take(160)}")
                }
                val text = GeminiResponseParser.extractModelText(body)
                    ?: error("Gemini returned an empty study response.")
                val parsed = BrainResponseParser.parseStudyJson(text)
                toStudyResult(parsed, input, today)
            }
        }
    }

    private fun buildStudyPrompt(input: BrainStudyInput, today: LocalDate): String {
        val deptMap = input.departments.associateBy { it.id }
        val projMap = input.projects.associateBy { it.id }
        val folderMap = input.folders.associateBy { it.id }

        val statsSummary = buildString {
            for (dept in input.departments) {
                val deptEntries = input.entries.filter { it.departmentId == dept.id }
                val done = deptEntries.count { EntryStatus.fromString(it.status) == EntryStatus.DONE }
                val open = deptEntries.count { EntryStatus.fromString(it.status) == EntryStatus.OPEN }
                appendLine("Dept id=\"${dept.id}\" name=\"${dept.name}\" (open=$open, done=$done)")
                val projs = input.projects.filter { it.departmentId == dept.id && !it.archived }
                for (proj in projs) {
                    val pEntries = input.entries.filter { it.projectId == proj.id }
                    val pDone = pEntries.count { EntryStatus.fromString(it.status) == EntryStatus.DONE }
                    val pOpen = pEntries.count { EntryStatus.fromString(it.status) == EntryStatus.OPEN }
                    appendLine("  Project id=\"${proj.id}\" name=\"${proj.name}\" (open=$pOpen, done=$pDone)")
                }
            }
        }

        val recentNotes = input.entries.take(60).joinToString("\n") { e ->
            val d = deptMap[e.departmentId]?.name ?: "?"
            val p = projMap[e.projectId]?.name ?: "?"
            val f = folderMap[e.folderId]?.name ?: e.preferredFolderKind
            val b = DateBucket.fromString(e.dateBucket).shortLabel
            "- [${e.status}] ($d > $p > $f | Due: $b) Title: ${e.title} | Raw: ${e.rawText.take(120)}"
        }

        val priorMemories = input.existingMemories.joinToString("\n") { m ->
            "- [${m.scopeType}:${m.scopeId}] summary=\"${m.summary}\" vocab=\"${m.vocabularyCsv}\" tone=\"${m.toneNotes}\""
        }.ifBlank { "(None yet — this is an early study session!)" }

        val priorFacts = input.existingFacts.take(30).joinToString("\n") { f ->
            "- (${f.source}) ${f.factText}"
        }.ifBlank { "(None yet)" }

        return """
You are the adaptive personal AI brain inside "Ideasapp". Today is $today.
Your job is to deeply STUDY the user's Departments, Projects, recent notes/ideas, tone, and progress over time — comparing previous understanding with new entries so that future short voice notes can be routed intuitively without asking!

TAXONOMY & COUNTS:
$statsSummary

EXISTING MEMORY PROFILES:
$priorMemories

LEARNED FACTS / USER ANSWERS:
$priorFacts

RECENT NOTES (newest first, up to 60):
${recentNotes.ifBlank { "(No notes yet)" }}

Analyze and return ONLY valid JSON matching:
{
  "globalSummary": "2 sentences describing what the user is mainly working on right now",
  "globalTone": "1-2 sentences describing the user's speaking tone, vocabulary, urgency habits",
  "globalFocus": "Top 1-2 active focus areas",
  "headline": "Short motivating headline summarizing current momentum",
  "progressSummary": "2-3 sentences comparing progress, open vs done across Departments & Projects",
  "patternsDetected": "2 sentences on recurring themes, habits, or bottlenecks/overdue piles",
  "projectUpdates": [
    {
      "scopeType": "PROJECT",
      "scopeId": "existing-project-id",
      "summary": "Concise understanding of what this project is really about",
      "vocabulary": "comma,separated,key,terms,acronyms,product,names",
      "toneNotes": "How the user talks about this project",
      "progressNotes": "Current progress & momentum"
    }
  ],
  "newFacts": [
    "Short reusable routing rule learned from patterns (max 4 rules, no duplicates with LEARNED FACTS)"
  ],
  "questions": [
    {
      "id": "q1",
      "question": "Crisp helpful clarifying question to better understand the user's projects or priorities",
      "context": "Why asking this helps future auto-sorting"
    }
  ],
  "suggestions": [
    {
      "title": "Short actionable suggestion",
      "description": "Why this helps right now",
      "actionType": "CREATE_PROJECT | FOCUS | REVIEW_DEPT | INFO",
      "departmentName": null,
      "projectName": null
    }
  ]
}
Keep projectUpdates focused on active projects that actually have notes. Provide 1-3 sharp clarifying questions and 2-3 useful suggestions.
        """.trimIndent()
    }

    private fun toStudyResult(
        parsed: BrainStudyResponse,
        input: BrainStudyInput,
        today: LocalDate
    ): BrainStudyResult {
        val nowMillis = System.currentTimeMillis()
        val existingByKey = input.existingMemories.associateBy { "${it.scopeType}:${it.scopeId}" }
        val memoryUpdates = mutableListOf<ProjectMemoryEntity>()

        // GLOBAL memory
        val prevGlobal = existingByKey["GLOBAL:"]
        if (parsed.globalSummary.isNotBlank() || parsed.globalTone.isNotBlank()) {
            memoryUpdates.add(
                ProjectMemoryEntity(
                    id = prevGlobal?.id ?: "mem-global",
                    scopeType = "GLOBAL",
                    scopeId = "",
                    summary = parsed.globalSummary.ifBlank { prevGlobal?.summary.orEmpty() },
                    vocabularyCsv = prevGlobal?.vocabularyCsv.orEmpty(),
                    toneNotes = parsed.globalTone.ifBlank { prevGlobal?.toneNotes.orEmpty() },
                    progressNotes = parsed.globalFocus.ifBlank { prevGlobal?.progressNotes.orEmpty() },
                    entryCountAtUpdate = input.entries.size,
                    updatedAt = nowMillis
                )
            )
        }

        // PROJECT / DEPT memories (only accept valid IDs)
        val validDeptIds = input.departments.map { it.id }.toSet()
        val validProjIds = input.projects.map { it.id }.toSet()
        for (upd in parsed.projectUpdates) {
            val isProj = upd.scopeType.equals("PROJECT", true) && upd.scopeId in validProjIds
            val isDept = upd.scopeType.equals("DEPT", true) && upd.scopeId in validDeptIds
            if (!isProj && !isDept) continue

            val scopeType = if (isProj) "PROJECT" else "DEPT"
            val prev = existingByKey["$scopeType:${upd.scopeId}"]
            val mergedVocab = ((prev?.vocabularyCsv.orEmpty()) + "," + upd.vocabulary)
                .split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(24)
                .joinToString(",")
            val count = if (isProj) {
                input.entries.count { it.projectId == upd.scopeId }
            } else {
                input.entries.count { it.departmentId == upd.scopeId }
            }

            memoryUpdates.add(
                ProjectMemoryEntity(
                    id = prev?.id ?: UUID.randomUUID().toString(),
                    scopeType = scopeType,
                    scopeId = upd.scopeId,
                    summary = upd.summary.ifBlank { prev?.summary.orEmpty() },
                    vocabularyCsv = mergedVocab,
                    toneNotes = upd.toneNotes.ifBlank { prev?.toneNotes.orEmpty() },
                    progressNotes = upd.progressNotes.ifBlank { prev?.progressNotes.orEmpty() },
                    entryCountAtUpdate = count,
                    updatedAt = nowMillis
                )
            )
        }

        // Deduplicated new facts
        val existingFactTexts = input.existingFacts.map { it.factText.trim().lowercase() }.toSet()
        val newFacts = parsed.newFacts
            .map { it.trim() }
            .filter { it.length >= 8 && it.lowercase() !in existingFactTexts }
            .distinctBy { it.lowercase() }
            .take(5)
            .map { fact ->
                MemoryFactEntity(
                    id = UUID.randomUUID().toString(),
                    factText = fact,
                    source = "AI_STUDY",
                    confidence = 0.88f,
                    createdAt = nowMillis
                )
            }

        val labelDate = today.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
        val report = InsightReportEntity(
            id = UUID.randomUUID().toString(),
            periodLabel = "$labelDate · AI Study",
            headline = parsed.headline.ifBlank { "Knowledge Updated" },
            progressSummary = parsed.progressSummary.ifBlank { "Studied ${input.entries.size} entries across ${input.departments.size} departments." },
            patternsDetected = parsed.patternsDetected,
            suggestionsJson = BrainResponseParser.encodeSuggestions(parsed.suggestions.take(4)),
            questionsJson = BrainResponseParser.encodeQuestions(parsed.questions.take(3)),
            createdAt = nowMillis
        )

        return BrainStudyResult(memoryUpdates, newFacts, report)
    }
}
