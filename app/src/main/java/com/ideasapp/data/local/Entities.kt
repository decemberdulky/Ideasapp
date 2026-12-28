package com.ideasapp.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "departments")
data class DepartmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val keywordsCsv: String = "",
    val colorHex: String = "#4F46E5",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "projects",
    foreignKeys = [
        ForeignKey(
            entity = DepartmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["departmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("departmentId")]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val departmentId: String,
    val name: String,
    val keywordsCsv: String = "",
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val kind: String = "CUSTOM", // IDEAS | ACTIONS | TODOS | LATER | CUSTOM
    val keywordsCsv: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "entries",
    indices = [
        Index("departmentId"),
        Index("projectId"),
        Index("folderId"),
        Index("status"),
        Index("dueAtMillis"),
        Index("dateBucket")
    ]
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val rawText: String,
    val title: String,
    val body: String,
    val status: String = "OPEN", // OPEN | DONE | ARCHIVED
    val departmentId: String? = null,
    val projectId: String? = null,
    val folderId: String? = null,
    val preferredFolderKind: String = "IDEAS",
    val dateBucket: String = "NONE",
    val dueAtMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val notificationId: Int,
    val classifierTier: String = "LOCAL", // LOCAL | GEMINI | MANUAL
    val confidence: Float = 0f,
    val reason: String = "",
    val needsReview: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "feedback_terms",
    indices = [Index(value = ["token", "targetType", "targetId"], unique = true)]
)
data class FeedbackTermEntity(
    @PrimaryKey val id: String,
    val token: String,
    val targetType: String, // DEPT | PROJECT | FOLDER
    val targetId: String,
    val weight: Int = 1
)

@Serializable
@Entity(
    tableName = "project_memory",
    indices = [Index(value = ["scopeType", "scopeId"], unique = true)]
)
data class ProjectMemoryEntity(
    @PrimaryKey val id: String,
    val scopeType: String, // GLOBAL | DEPT | PROJECT
    val scopeId: String = "", // "" for GLOBAL, else dept/project id
    val summary: String = "",
    val vocabularyCsv: String = "",
    val toneNotes: String = "",
    val progressNotes: String = "",
    val entryCountAtUpdate: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "memory_facts",
    indices = [Index("createdAt")]
)
data class MemoryFactEntity(
    @PrimaryKey val id: String,
    val factText: String,
    val linkedDepartmentId: String? = null,
    val linkedProjectId: String? = null,
    val linkedFolderId: String? = null,
    val source: String = "AUTO_LEARN", // AUTO_LEARN | USER_ANSWER | AI_STUDY
    val confidence: Float = 0.9f,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "insight_reports",
    indices = [Index("createdAt")]
)
data class InsightReportEntity(
    @PrimaryKey val id: String,
    val periodLabel: String,
    val headline: String,
    val progressSummary: String,
    val patternsDetected: String,
    val suggestionsJson: String = "[]",
    val questionsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)
