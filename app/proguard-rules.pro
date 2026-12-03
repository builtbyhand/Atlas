# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mizan.atlas.**$$serializer { *; }
-keepclassmembers class com.mizan.atlas.** {
    *** Companion;
}

# Preserve Android Log calls in release builds for device diagnostics
-keep class android.util.Log {
    *;
}
