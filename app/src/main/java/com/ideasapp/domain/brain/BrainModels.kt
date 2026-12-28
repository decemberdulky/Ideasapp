package com.ideasapp.domain.brain

import kotlinx.serialization.Serializable

@Serializable
data class BrainQuestion(
    val id: String = "",
    val question: String = "",
    val context: String = "",
    val answered: Boolean = false,
    val userAnswer: String = ""
)

@Serializable
data class BrainSuggestion(
    val title: String = "",
    val description: String = "",
    val actionType: String = "INFO", // CREATE_PROJECT | REVIEW_DEPT | FOCUS | INFO
    val departmentName: String? = null,
    val projectName: String? = null,
    val applied: Boolean = false
)

@Serializable
data class BrainProjectUpdate(
    val scopeType: String = "PROJECT", // PROJECT | DEPT
    val scopeId: String = "",
    val summary: String = "",
    val vocabulary: String = "",
    val toneNotes: String = "",
    val progressNotes: String = ""
)

@Serializable
data class BrainStudyResponse(
    val globalSummary: String = "",
    val globalTone: String = "",
    val globalFocus: String = "",
    val headline: String = "",
    val progressSummary: String = "",
    val patternsDetected: String = "",
    val projectUpdates: List<BrainProjectUpdate> = emptyList(),
    val newFacts: List<String> = emptyList(),
    val questions: List<BrainQuestion> = emptyList(),
    val suggestions: List<BrainSuggestion> = emptyList()
)

data class DepartmentMomentum(
    val departmentId: String,
    val departmentName: String,
    val colorHex: String,
    val openCount: Int,
    val doneCount: Int,
    val overdueCount: Int
) {
    val totalCount: Int get() = openCount + doneCount
    val completionFraction: Float get() = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount.toFloat()
}

data class BrainLevelInfo(
    val level: Int,
    val title: String,
    val progressToNext: Float
) {
    companion object {
        fun compute(totalEntries: Int, totalFacts: Int, totalReports: Int): BrainLevelInfo {
            val score = (totalEntries * 2) + (totalFacts * 5) + (totalReports * 12)
            return when {
                score < 15 -> BrainLevelInfo(1, "Seed", (score / 15f).coerceIn(0f, 1f))
                score < 45 -> BrainLevelInfo(2, "Learning", ((score - 15) / 30f).coerceIn(0f, 1f))
                score < 100 -> BrainLevelInfo(3, "Growing", ((score - 45) / 55f).coerceIn(0f, 1f))
                score < 200 -> BrainLevelInfo(4, "Attuned", ((score - 100) / 100f).coerceIn(0f, 1f))
                else -> BrainLevelInfo(5, "Deeply Trained", 1f)
            }
        }
    }
}
