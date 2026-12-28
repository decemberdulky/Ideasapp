# Keep serialization models for Gemini API and backup JSON
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.ideasapp.**$$serializer { *; }
-keepclassmembers class com.ideasapp.** { *** Companion; }
-keepclasseswithmembers class com.ideasapp.** { kotlinx.serialization.KSerializer serializer(...); }
