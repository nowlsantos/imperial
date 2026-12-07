# Preserve source file & line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata & annotations used by kotlinx.serialization / Koin / Compose
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeVisibleTypeAnnotations
-keep class kotlin.Metadata { *; }

# Keep @Serializable models & generated serializers in common/shared packages
-keep @kotlinx.serialization.Serializable class com.nowlsantos.** { *; }
-keepclassmembers class com.nowlsantos.** {
    @kotlinx.serialization.Serializable <fields>;
    *** Companion;
}
-keepclassmembers class com.nowlsantos.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.nowlsantos.**$$serializer {
    *;
}

# Ktor / SLF4J / OkHttp optional reflection warnings
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
