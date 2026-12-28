package com.ideasapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ideasapp.domain.model.DateBucket
import com.ideasapp.domain.model.EnglishLocale
import com.ideasapp.domain.model.GeminiModel
import com.ideasapp.domain.model.WeekEndDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.YearMonth

private val Context.dataStore by preferencesDataStore(name = "ideasapp_settings")

data class AppSettings(
    val englishLocale: EnglishLocale = EnglishLocale.EN_IN,
    val offlineOnly: Boolean = false,
    val geminiModel: GeminiModel = GeminiModel.FLASH_LITE,
    val confidenceThreshold: Float = 0.72f,
    val defaultReminderHour: Int = 9,
    val weekEndDay: WeekEndDay = WeekEndDay.SUNDAY,
    val laterDefaultBucket: DateBucket = DateBucket.NONE,
    val dailyDigestEnabled: Boolean = true,
    val dailyDigestHour: Int = 9,
    val autoBrainStudyEnabled: Boolean = true,
    val apiCallsThisMonth: Int = 0,
    val apiUsageMonthKey: String = ""
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val ENGLISH_LOCALE = stringPreferencesKey("english_locale")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val CONFIDENCE_THRESHOLD = floatPreferencesKey("confidence_threshold")
        val DEFAULT_REMINDER_HOUR = intPreferencesKey("default_reminder_hour")
        val WEEK_END_DAY = stringPreferencesKey("week_end_day")
        val LATER_DEFAULT_BUCKET = stringPreferencesKey("later_default_bucket")
        val DAILY_DIGEST_ENABLED = booleanPreferencesKey("daily_digest_enabled")
        val DAILY_DIGEST_HOUR = intPreferencesKey("daily_digest_hour")
        val AUTO_BRAIN_STUDY_ENABLED = booleanPreferencesKey("auto_brain_study_enabled")
        val API_CALLS_MONTH = intPreferencesKey("api_calls_month")
        val API_MONTH_KEY = stringPreferencesKey("api_month_key")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val currentMonth = YearMonth.now().toString()
        val savedMonth = prefs[Keys.API_MONTH_KEY] ?: currentMonth
        val calls = if (savedMonth == currentMonth) (prefs[Keys.API_CALLS_MONTH] ?: 0) else 0

        AppSettings(
            englishLocale = EnglishLocale.fromString(prefs[Keys.ENGLISH_LOCALE]),
            offlineOnly = prefs[Keys.OFFLINE_ONLY] ?: false,
            geminiModel = GeminiModel.fromId(prefs[Keys.GEMINI_MODEL]),
            confidenceThreshold = prefs[Keys.CONFIDENCE_THRESHOLD] ?: 0.72f,
            defaultReminderHour = (prefs[Keys.DEFAULT_REMINDER_HOUR] ?: 9).coerceIn(0, 23),
            weekEndDay = WeekEndDay.fromString(prefs[Keys.WEEK_END_DAY]),
            laterDefaultBucket = DateBucket.fromString(prefs[Keys.LATER_DEFAULT_BUCKET]),
            dailyDigestEnabled = prefs[Keys.DAILY_DIGEST_ENABLED] ?: true,
            dailyDigestHour = (prefs[Keys.DAILY_DIGEST_HOUR] ?: 9).coerceIn(5, 22),
            autoBrainStudyEnabled = prefs[Keys.AUTO_BRAIN_STUDY_ENABLED] ?: true,
            apiCallsThisMonth = calls,
            apiUsageMonthKey = currentMonth
        )
    }

    suspend fun getCurrent(): AppSettings = settingsFlow.first()

    suspend fun setEnglishLocale(locale: EnglishLocale) {
        context.dataStore.edit { it[Keys.ENGLISH_LOCALE] = locale.bcp47 }
    }

    suspend fun setOfflineOnly(offlineOnly: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_ONLY] = offlineOnly }
    }

    suspend fun setGeminiModel(model: GeminiModel) {
        context.dataStore.edit { it[Keys.GEMINI_MODEL] = model.modelId }
    }

    suspend fun setConfidenceThreshold(value: Float) {
        context.dataStore.edit { it[Keys.CONFIDENCE_THRESHOLD] = value.coerceIn(0.4f, 0.95f) }
    }

    suspend fun setDefaultReminderHour(hour: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_REMINDER_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setWeekEndDay(day: WeekEndDay) {
        context.dataStore.edit { it[Keys.WEEK_END_DAY] = day.name }
    }

    suspend fun setLaterDefaultBucket(bucket: DateBucket) {
        context.dataStore.edit { it[Keys.LATER_DEFAULT_BUCKET] = bucket.name }
    }

    suspend fun setDailyDigestEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_DIGEST_ENABLED] = enabled }
    }

    suspend fun setDailyDigestHour(hour: Int) {
        context.dataStore.edit { it[Keys.DAILY_DIGEST_HOUR] = hour.coerceIn(5, 22) }
    }

    suspend fun setAutoBrainStudyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BRAIN_STUDY_ENABLED] = enabled }
    }

    suspend fun incrementApiCalls() {
        val currentMonth = YearMonth.now().toString()
        context.dataStore.edit { prefs ->
            val savedMonth = prefs[Keys.API_MONTH_KEY]
            val next = if (savedMonth == currentMonth) (prefs[Keys.API_CALLS_MONTH] ?: 0) + 1 else 1
            prefs[Keys.API_MONTH_KEY] = currentMonth
            prefs[Keys.API_CALLS_MONTH] = next
        }
    }
}
