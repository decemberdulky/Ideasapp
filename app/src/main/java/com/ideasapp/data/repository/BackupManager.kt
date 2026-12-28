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
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class IdeasBackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val departments: List<DepartmentEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val entries: List<EntryEntity> = emptyList(),
    val feedbackTerms: List<FeedbackTermEntity> = emptyList(),
    val projectMemories: List<ProjectMemoryEntity> = emptyList(),
    val memoryFacts: List<MemoryFactEntity> = emptyList(),
    val insightReports: List<InsightReportEntity> = emptyList()
)

class BackupManager(private val db: IdeasDatabase) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(): String {
        val payload = IdeasBackupPayload(
            departments = db.departmentDao().getAll(),
            projects = db.projectDao().getAll(),
            folders = db.folderDao().getAll(),
            entries = db.entryDao().getAll(),
            feedbackTerms = db.feedbackTermDao().getAll(),
            projectMemories = db.projectMemoryDao().getAll(),
            memoryFacts = db.memoryFactDao().getAll(),
            insightReports = db.insightReportDao().getAll()
        )
        return json.encodeToString(payload)
    }

    suspend fun importJson(rawJson: String, replaceExisting: Boolean = false): Result<Int> {
        return runCatching {
            val payload = json.decodeFromString<IdeasBackupPayload>(rawJson)
            if (replaceExisting) {
                db.entryDao().clearAll()
                db.folderDao().clearAll()
                db.projectDao().clearAll()
                db.departmentDao().clearAll()
                db.feedbackTermDao().clearAll()
                db.projectMemoryDao().clearAll()
                db.memoryFactDao().clearAll()
                db.insightReportDao().clearAll()
            }
            if (payload.departments.isNotEmpty()) db.departmentDao().upsertAll(payload.departments)
            if (payload.projects.isNotEmpty()) db.projectDao().upsertAll(payload.projects)
            if (payload.folders.isNotEmpty()) db.folderDao().upsertAll(payload.folders)
            if (payload.entries.isNotEmpty()) db.entryDao().upsertAll(payload.entries)
            if (payload.feedbackTerms.isNotEmpty()) db.feedbackTermDao().upsertAll(payload.feedbackTerms)
            if (payload.projectMemories.isNotEmpty()) db.projectMemoryDao().upsertAll(payload.projectMemories)
            if (payload.memoryFacts.isNotEmpty()) db.memoryFactDao().upsertAll(payload.memoryFacts)
            if (payload.insightReports.isNotEmpty()) db.insightReportDao().upsertAll(payload.insightReports)
            payload.entries.size
        }
    }
}
