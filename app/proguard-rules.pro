# Keep serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.wecontrol.router.data.model.**$$serializer { *; }
-keepclassmembers class com.wecontrol.router.data.model.** { *** Companion; }
-keepclasseswithmembers class com.wecontrol.router.data.model.** { kotlinx.serialization.KSerializer serializer(...); }
