# Keep kotlinx.serialization models for Gemini API and backup JSON
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.ideasapp.**$$serializer { *; }
-keepclassmembers class com.ideasapp.** { *** Companion; }
-keepclasseswithmembers class com.ideasapp.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.ideasapp.data.local.** { *; }
-keep class com.ideasapp.data.repository.IdeasBackupPayload { *; }
-keep class com.ideasapp.domain.classifier.GeminiClassificationPayload { *; }
-keep class com.ideasapp.domain.classifier.GeminiClassifiedItem { *; }
-keep class com.ideasapp.domain.brain.** { *; }

# Room database & WorkManager workers
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.work.CoroutineWorker { *; }

# Suppress harmless optional platform warnings from OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
