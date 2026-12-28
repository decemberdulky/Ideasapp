package com.ideasapp.data.repository

import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.EntryEntity
import com.ideasapp.data.local.FeedbackTermEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.IdeasDatabase
import com.ideasapp.data.local.InsightReportEntity
import com.ideasapp.data.local.MemoryFactEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.data.local.ProjectMemoryEntity
import com.ideasapp.domain.model.ClassifierTier
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.EntryStatus
import com.ideasapp.domain.model.FolderKind
import com.ideasapp.domain.model.TaxonomySnapshot
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.abs

class IdeasRepository(private val db: IdeasDatabase) {

    fun observeDepartments(): Flow<List<DepartmentEntity>> = db.departmentDao().observeAll()
    fun observeProjects(): Flow<List<ProjectEntity>> = db.projectDao().observeAll()
    fun observeFolders(): Flow<List<FolderEntity>> = db.folderDao().observeAll()
    fun observeEntries(): Flow<List<EntryEntity>> = db.entryDao().observeAll()
    fun observeInbox(): Flow<List<EntryEntity>> = db.entryDao().observeInbox()
    fun observeMemories(): Flow<List<ProjectMemoryEntity>> = db.projectMemoryDao().observeAll()
    fun observeFacts(): Flow<List<MemoryFactEntity>> = db.memoryFactDao().observeAll()
    fun observeInsightReports(): Flow<List<InsightReportEntity>> = db.insightReportDao().observeAll()

    suspend fun getAllEntries(): List<EntryEntity> = db.entryDao().getAll()
    suspend fun getAllMemories(): List<ProjectMemoryEntity> = db.projectMemoryDao().getAll()
    suspend fun getAllFacts(): List<MemoryFactEntity> = db.memoryFactDao().getAll()
    suspend fun getLatestReport(): InsightReportEntity? = db.insightReportDao().getLatest()

    suspend fun getTaxonomySnapshot(): TaxonomySnapshot = TaxonomySnapshot(
        departments = db.departmentDao().getAll(),
        projects = db.projectDao().getAll(),
        folders = db.folderDao().getAll(),
        feedbackTerms = db.feedbackTermDao().getAll(),
        memories = db.projectMemoryDao().getAll(),
        learnedFacts = db.memoryFactDao().getAll()
    )

    suspend fun saveBrainStudyResult(
        memories: List<ProjectMemoryEntity>,
        facts: List<MemoryFactEntity>,
        report: InsightReportEntity
    ) {
        if (memories.isNotEmpty()) db.projectMemoryDao().upsertAll(memories)
        if (facts.isNotEmpty()) db.memoryFactDao().upsertAll(facts)
        db.insightReportDao().upsert(report)
    }

    suspend fun updateInsightReport(report: InsightReportEntity) {
        db.insightReportDao().upsert(report)
    }

    suspend fun addMemoryFact(
        factText: String,
        source: String = "USER_ANSWER",
        linkedDepartmentId: String? = null,
        linkedProjectId: String? = null,
        linkedFolderId: String? = null
    ) {
        val trimmed = factText.trim()
        if (trimmed.isEmpty()) return
        db.memoryFactDao().upsert(
            MemoryFactEntity(
                id = UUID.randomUUID().toString(),
                factText = trimmed,
                linkedDepartmentId = linkedDepartmentId,
                linkedProjectId = linkedProjectId,
                linkedFolderId = linkedFolderId,
                source = source,
                confidence = if (source == "USER_ANSWER") 1.0f else 0.9f
            )
        )
    }

    suspend fun deleteMemoryFact(factId: String) {
        db.memoryFactDao().deleteById(factId)
    }

    /**
     * Instant zero-cost micro-learning: adds tokens from every saved/confirmed/moved note
     * directly into that Project's living vocabulary memory so both AI & local routing sharpen immediately.
     */
    suspend fun absorbVocabularyIntoProject(projectId: String?, text: String) {
        if (projectId == null || text.isBlank()) return
        val tokens = extractFeedbackTokens(text)
        if (tokens.isEmpty()) return
        val existing = db.projectMemoryDao().find("PROJECT", projectId)
        val merged = ((existing?.vocabularyCsv.orEmpty()) + "," + tokens.joinToString(","))
            .split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(28)
            .joinToString(",")
        db.projectMemoryDao().upsert(
            ProjectMemoryEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                scopeType = "PROJECT",
                scopeId = projectId,
                summary = existing?.summary.orEmpty(),
                vocabularyCsv = merged,
                toneNotes = existing?.toneNotes.orEmpty(),
                progressNotes = existing?.progressNotes.orEmpty(),
                entryCountAtUpdate = (existing?.entryCountAtUpdate ?: 0) + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getEntryById(id: String): EntryEntity? = db.entryDao().getById(id)

    suspend fun getEntriesWithActiveReminders(): List<EntryEntity> =
        db.entryDao().getEntriesWithActiveReminders()

    suspend fun getOpenEntriesWithDueDate(): List<EntryEntity> =
        db.entryDao().getOpenEntriesWithDueDate()

    suspend fun addDepartment(name: String, keywordsCsv: String, colorHex: String = "#4F46E5"): DepartmentEntity {
        val count = db.departmentDao().getAll().size
        val dept = DepartmentEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            keywordsCsv = normalizeKeywords(keywordsCsv),
            colorHex = colorHex,
            sortOrder = count
        )
        db.departmentDao().upsert(dept)
        return dept
    }

    suspend fun updateDepartment(department: DepartmentEntity) {
        db.departmentDao().update(
            department.copy(
                name = department.name.trim(),
                keywordsCsv = normalizeKeywords(department.keywordsCsv)
            )
        )
    }

    suspend fun deleteDepartment(department: DepartmentEntity) {
        db.departmentDao().delete(department)
    }

    /**
     * Always auto-creates the 4 default label-folders inside every new Project:
     * Ideas, Actions, To-Dos, and Later.
     */
    suspend fun addProjectWithDefaultFolders(
        departmentId: String,
        name: String,
        keywordsCsv: String
    ): ProjectEntity {
        val project = ProjectEntity(
            id = UUID.randomUUID().toString(),
            departmentId = departmentId,
            name = name.trim(),
            keywordsCsv = normalizeKeywords(keywordsCsv)
        )
        db.projectDao().upsert(project)
        val defaultFolders = IdeasDatabase.defaultFoldersForProject(project.id)
        db.folderDao().upsertAll(defaultFolders)
        return project
    }

    suspend fun updateProject(project: ProjectEntity) {
        db.projectDao().update(
            project.copy(
                name = project.name.trim(),
                keywordsCsv = normalizeKeywords(project.keywordsCsv)
            )
        )
    }

    suspend fun deleteProject(project: ProjectEntity) {
        db.projectDao().delete(project)
    }

    suspend fun addFolder(
        projectId: String,
        name: String,
        kind: FolderKind = FolderKind.CUSTOM,
        keywordsCsv: String = ""
    ): FolderEntity {
        val existingCount = db.folderDao().getByProject(projectId).size
        val folder = FolderEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            name = name.trim(),
            kind = kind.name,
            keywordsCsv = normalizeKeywords(keywordsCsv),
            sortOrder = existingCount
        )
        db.folderDao().upsert(folder)
        return folder
    }

    suspend fun updateFolder(folder: FolderEntity) {
        db.folderDao().update(
            folder.copy(
                name = folder.name.trim(),
                keywordsCsv = normalizeKeywords(folder.keywordsCsv)
            )
        )
    }

    suspend fun deleteFolder(folder: FolderEntity) {
        db.folderDao().delete(folder)
    }

    suspend fun ensureFolderForProject(projectId: String, kind: FolderKind): FolderEntity {
        val existing = db.folderDao().getByProject(projectId)
        val match = existing.firstOrNull { FolderKind.fromString(it.kind) == kind }
            ?: existing.firstOrNull { it.name.equals(kind.displayName, ignoreCase = true) }
        if (match != null) return match
        return addFolder(
            projectId = projectId,
            name = kind.displayName,
            kind = kind,
            keywordsCsv = kind.defaultKeywords
        )
    }

    suspend fun saveEntry(
        rawText: String,
        title: String,
        body: String,
        departmentId: String?,
        projectId: String?,
        folderId: String?,
        preferredFolderKind: FolderKind,
        dateBucket: DateBucket,
        dueAtMillis: Long?,
        reminderEnabled: Boolean,
        classifierTier: ClassifierTier,
        confidence: Float,
        reason: String,
        needsReview: Boolean
    ): EntryEntity {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val entry = EntryEntity(
            id = id,
            rawText = rawText,
            title = title.ifBlank { rawText.take(60) },
            body = body.ifBlank { rawText },
            status = EntryStatus.OPEN.name,
            departmentId = departmentId,
            projectId = projectId,
            folderId = folderId,
            preferredFolderKind = preferredFolderKind.name,
            dateBucket = dateBucket.name,
            dueAtMillis = dueAtMillis,
            reminderEnabled = reminderEnabled && dueAtMillis != null,
            notificationId = abs(id.hashCode()).coerceAtLeast(1000),
            classifierTier = classifierTier.name,
            confidence = confidence,
            reason = reason,
            needsReview = needsReview,
            createdAt = now,
            updatedAt = now
        )
        db.entryDao().upsert(entry)
        return entry
    }

    suspend fun updateEntry(entry: EntryEntity) {
        db.entryDao().update(entry.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateStatus(entryId: String, status: EntryStatus) {
        db.entryDao().updateStatus(entryId, status.name)
    }

    suspend fun updateDueDate(
        entryId: String,
        bucket: DateBucket,
        dueAtMillis: Long?,
        reminderEnabled: Boolean
    ) {
        db.entryDao().updateDueDate(
            id = entryId,
            dueAtMillis = dueAtMillis,
            bucket = bucket.name,
            reminderEnabled = reminderEnabled && dueAtMillis != null
        )
    }

    suspend fun deleteEntry(entryId: String) {
        db.entryDao().deleteById(entryId)
    }

    /**
     * Records useful content tokens whenever the user confirms or moves an entry,
     * so Tier 1 local classification gets smarter over time without calling Gemini API.
     */
    suspend fun recordFeedback(
        text: String,
        departmentId: String?,
        projectId: String?,
        folderId: String?
    ) {
        val tokens = extractFeedbackTokens(text)
        if (tokens.isEmpty()) return

        suspend fun boost(targetType: String, targetId: String) {
            for (token in tokens) {
                val existing = db.feedbackTermDao().find(token, targetType, targetId)
                if (existing != null) {
                    db.feedbackTermDao().upsert(existing.copy(weight = (existing.weight + 1).coerceAtMost(10)))
                } else {
                    db.feedbackTermDao().upsert(
                        FeedbackTermEntity(
                            id = UUID.randomUUID().toString(),
                            token = token,
                            targetType = targetType,
                            targetId = targetId,
                            weight = 1
                        )
                    )
                }
            }
        }

        departmentId?.let { boost("DEPT", it) }
        projectId?.let { boost("PROJECT", it) }
        folderId?.let { boost("FOLDER", it) }
    }

    private fun normalizeKeywords(raw: String): String =
        raw.split(",", ";", "\n")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")

    private fun extractFeedbackTokens(text: String): List<String> {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim('-') }
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()
            .take(8)
    }

    companion object {
        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "this", "that", "from", "have", "need", "want",
            "about", "into", "some", "more", "very", "just", "will", "should", "could",
            "would", "make", "like", "also", "then", "than", "when", "what", "which",
            "there", "here", "today", "tomorrow", "week", "month", "quarter", "next",
            "after", "department", "project", "folder", "idea", "ideas", "action", "actions",
            "todo", "todos", "later", "new", "thought", "thoughts", "note", "notes", "please"
        )
    }
}
