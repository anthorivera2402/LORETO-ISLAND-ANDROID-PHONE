# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.anthony.auraisland.data.remote.**$$serializer { *; }
-keepclassmembers class com.anthony.auraisland.data.remote.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.anthony.auraisland.data.update.**$$serializer { *; }
-keepclassmembers class com.anthony.auraisland.data.update.** {
    *** Companion;
}

# Room & Enums
-keep class com.anthony.auraisland.data.model.TaskPriority { *; }

# Tink / security-crypto compile-only annotations
-dontwarn com.google.errorprone.annotations.**

# Remove debug logs in release
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
