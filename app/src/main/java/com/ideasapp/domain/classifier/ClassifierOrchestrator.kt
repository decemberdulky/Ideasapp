package com.ideasapp.domain.classifier

import com.ideasapp.data.preferences.ApiKeyCipher
import com.ideasapp.data.preferences.SettingsStore
import com.ideasapp.domain.model.ClassificationResult
import com.ideasapp.domain.model.TaxonomySnapshot
import java.io.File
import java.time.LocalDateTime

/**
 * Direct-Gemini-first orchestrator:
 *  - When user has a Gemini API key and offlineOnly == false, sends audio & text DIRECTLY to Gemini API
 *    for best accuracy, accent handling, and automatic multi-item splitting.
 *  - Falls back cleanly to Tier 1 LocalRuleClassifier only when offlineOnly == true, no API key is set,
 *    or network/API fails.
 */
class ClassifierOrchestrator(
    private val localClassifier: LocalRuleClassifier,
    private val geminiClassifier: GeminiApiClassifier,
    private val settingsStore: SettingsStore,
    private val apiKeyCipher: ApiKeyCipher
) {

    suspend fun classifyAudio(
        audioFile: File,
        taxonomy: TaxonomySnapshot,
        now: LocalDateTime = LocalDateTime.now()
    ): ClassificationResult {
        val settings = settingsStore.getCurrent()
        val apiKey = apiKeyCipher.getApiKey()
        if (apiKey.isNullOrBlank()) {
            return ClassificationResult(
                items = emptyList(),
                usedGemini = false,
                errorNote = "Please paste your Google Gemini API key first to transcribe and auto-sort voice notes."
            )
        }
        if (settings.offlineOnly) {
            return ClassificationResult(
                items = emptyList(),
                usedGemini = false,
                errorNote = "Offline-Only mode is ON. Turn it off in Settings to send voice notes to Gemini AI."
            )
        }

        val res = geminiClassifier.classifyAudio(
            audioFile = audioFile,
            mimeType = "audio/mp4",
            taxonomy = taxonomy,
            apiKey = apiKey,
            model = settings.geminiModel,
            now = now,
            defaultReminderHour = settings.defaultReminderHour,
            weekEndDay = settings.weekEndDay
        )

        return res.fold(
            onSuccess = { items ->
                settingsStore.incrementApiCalls()
                ClassificationResult(items = items, usedGemini = true)
            },
            onFailure = { err ->
                ClassificationResult(
                    items = emptyList(),
                    usedGemini = false,
                    errorNote = err.message ?: "Could not process voice note with Gemini API."
                )
            }
        )
    }

    suspend fun classify(
        rawInput: String,
        taxonomy: TaxonomySnapshot,
        forceGemini: Boolean = false,
        now: LocalDateTime = LocalDateTime.now()
    ): ClassificationResult {
        val settings = settingsStore.getCurrent()
        val apiKey = apiKeyCipher.getApiKey()
        val useGeminiDirectly = !settings.offlineOnly && !apiKey.isNullOrBlank()

        if (useGeminiDirectly) {
            val geminiResult = geminiClassifier.classify(
                rawInput = rawInput,
                taxonomy = taxonomy,
                apiKey = apiKey!!,
                model = settings.geminiModel,
                now = now,
                defaultReminderHour = settings.defaultReminderHour,
                weekEndDay = settings.weekEndDay
            )
            geminiResult.onSuccess { items ->
                settingsStore.incrementApiCalls()
                return ClassificationResult(items = items, usedGemini = true)
            }.onFailure { err ->
                val localItems = localClassifier.classifyCommand(
                    rawInput = rawInput,
                    taxonomy = taxonomy,
                    now = now,
                    defaultReminderHour = settings.defaultReminderHour,
                    weekEndDay = settings.weekEndDay,
                    laterDefaultBucket = settings.laterDefaultBucket
                )
                return ClassificationResult(
                    items = localItems,
                    usedGemini = false,
                    errorNote = "${err.message ?: "Gemini unavailable"} — used local sort."
                )
            }
        }

        val localItems = localClassifier.classifyCommand(
            rawInput = rawInput,
            taxonomy = taxonomy,
            now = now,
            defaultReminderHour = settings.defaultReminderHour,
            weekEndDay = settings.weekEndDay,
            laterDefaultBucket = settings.laterDefaultBucket
        )
        val note = when {
            forceGemini && settings.offlineOnly -> "Offline-only mode is ON. Turn it off in Settings to use Gemini AI."
            forceGemini && apiKey.isNullOrBlank() -> "Paste your Google Gemini API key to use direct AI sorting."
            else -> null
        }
        return ClassificationResult(items = localItems, usedGemini = false, errorNote = note)
    }
}
