package com.ideasapp.domain.model

import com.ideasapp.data.local.DepartmentEntity
import com.ideasapp.data.local.FeedbackTermEntity
import com.ideasapp.data.local.FolderEntity
import com.ideasapp.data.local.MemoryFactEntity
import com.ideasapp.data.local.ProjectEntity
import com.ideasapp.data.local.ProjectMemoryEntity

data class TaxonomySnapshot(
    val departments: List<DepartmentEntity>,
    val projects: List<ProjectEntity>,
    val folders: List<FolderEntity>,
    val feedbackTerms: List<FeedbackTermEntity> = emptyList(),
    val memories: List<ProjectMemoryEntity> = emptyList(),
    val learnedFacts: List<MemoryFactEntity> = emptyList()
)

data class SuggestedDestination(
    val departmentId: String?,
    val projectId: String?,
    val folderId: String?,
    val label: String,
    val score: Float
)

data class ParsedDraftItem(
    val title: String,
    val body: String,
    val transcript: String = "",
    val departmentId: String? = null,
    val projectId: String? = null,
    val folderId: String? = null,
    val preferredFolderKind: FolderKind = FolderKind.IDEAS,
    val suggestedDepartmentName: String? = null,
    val suggestedProjectName: String? = null,
    val suggestedFolderName: String? = null,
    val dateBucket: DateBucket = DateBucket.NONE,
    val dueAtMillis: Long? = null,
    val confidence: Float = 0.0f,
    val classifierTier: ClassifierTier = ClassifierTier.LOCAL,
    val reason: String = "",
    val suggestions: List<SuggestedDestination> = emptyList()
)

data class ClassificationResult(
    val items: List<ParsedDraftItem>,
    val usedGemini: Boolean = false,
    val errorNote: String? = null
)
