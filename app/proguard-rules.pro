# ------------------------------------------------------------------
# JARVIS AI - ProGuard / R8 Rules
# ------------------------------------------------------------------

# Keep line numbers for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jarvisai.assistant.data.remote.dto.**$$serializer { *; }
-keepclassmembers class com.jarvisai.assistant.data.remote.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.jarvisai.assistant.data.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jarvisai.assistant.domain.model.**$$serializer { *; }
-keepclassmembers class com.jarvisai.assistant.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.jarvisai.assistant.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp 4 & SSE
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Room Database
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * {
    @androidx.room.TypeConverter *;
}

# Koin DI
-keep class org.koin.** { *; }
-dontwarn org.koin.**

# PDFBox-Android
-keep class com.tom_roush.pdfbox.** { *; }
-keep class org.apache.fontbox.** { *; }
-keep class com.gemalto.jp2.** { *; }
-keepclassmembers public class * implements java.io.Serializable {
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.apache.fontbox.**
-dontwarn java.awt.**

# Strip verbose debug logs in release builds (never log secrets anyway)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
