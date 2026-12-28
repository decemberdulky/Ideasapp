package com.ideasapp.domain.classifier

import com.ideasapp.data.preferences.ApiKeyCipher
import com.ideasapp.data.preferences.SettingsStore
import com.ideasapp.domain.model.ClassificationResult
import com.ideasapp.domain.model.TaxonomySnapshot
import java.time.LocalDateTime

/**
 * Coordinates the offline-first pipeline:
 *  1. ALWAYS runs Tier 1 LocalRuleClassifier first (instant, free, offline).
 *  2. Only calls Tier 2 GeminiApiClassifier when:
 *     - offlineOnly == false
 *     - user saved a valid BYO Gemini API key
 *     - AND (forceGemini == true OR local confidence < confidenceThreshold)
 *  3. Gracefully falls back to Tier 1 on any network/API error.
 */
class ClassifierOrchestrator(
    private val localClassifier: LocalRuleClassifier,
    private val geminiClassifier: GeminiApiClassifier,
    private val settingsStore: SettingsStore,
    private val apiKeyCipher: ApiKeyCipher
) {

    suspend fun classify(
        rawInput: String,
        taxonomy: TaxonomySnapshot,
        forceGemini: Boolean = false,
        now: LocalDateTime = LocalDateTime.now()
    ): ClassificationResult {
        val settings = settingsStore.getCurrent()
        val localResult = localClassifier.classify(
            rawInput = rawInput,
            taxonomy = taxonomy,
            now = now,
            defaultReminderHour = settings.defaultReminderHour,
            weekEndDay = settings.weekEndDay,
            laterDefaultBucket = settings.laterDefaultBucket
        )

        val apiKey = apiKeyCipher.getApiKey()
        val shouldTryGemini = !settings.offlineOnly &&
            !apiKey.isNullOrBlank() &&
            (forceGemini || localResult.confidence < settings.confidenceThreshold)

        if (!shouldTryGemini) {
            val note = if (forceGemini && settings.offlineOnly) {
                "Offline-only mode is ON. Disable it in Settings to use Gemini AI."
            } else if (forceGemini && apiKey.isNullOrBlank()) {
                "Add your optional Gemini API key in Settings to use Smart Sort."
            } else {
                null
            }
            return ClassificationResult(items = listOf(localResult), usedGemini = false, errorNote = note)
        }

        val geminiResult = geminiClassifier.classify(
            rawInput = rawInput,
            taxonomy = taxonomy,
            apiKey = apiKey!!,
            model = settings.geminiModel,
            now = now,
            defaultReminderHour = settings.defaultReminderHour,
            weekEndDay = settings.weekEndDay
        )

        return geminiResult.fold(
            onSuccess = { items ->
                settingsStore.incrementApiCalls()
                ClassificationResult(items = items, usedGemini = true)
            },
            onFailure = { err ->
                ClassificationResult(
                    items = listOf(localResult),
                    usedGemini = false,
                    errorNote = "Gemini unavailable, used local sort (${err.message?.take(80)})"
                )
            }
        )
    }
}
