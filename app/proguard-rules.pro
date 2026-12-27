# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Preserve crash stack traces and generic/reflection metadata for R8 full mode
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Spotify App Remote, Auth SDK, and Gson protocol models
-keep class com.spotify.protocol.types.** { *; }
-keep class com.spotify.android.appremote.** { *; }
-keep class com.spotify.sdk.android.auth.** { *; }
-keepattributes *Annotation*
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# AndroidX Room, WorkManager, Startup, and ViewModel reflection constructors (R8 full mode)
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.startup.Initializer {
    public <init>();
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>();
}

# Moshi @JsonClass models, generated adapters (*JsonAdapter), Kotlin defaults, and enums
-keep class kotlin.jvm.internal.DefaultConstructorMarker
-keepclassmembers class * {
    public <init>(..., kotlin.jvm.internal.DefaultConstructorMarker);
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class **JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(...);
}
-keep class com.example.ui.theme.** { *; }
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Retrofit service interfaces (invoked via reflection/Proxy under R8 full mode)
-keep interface com.example.data.** {
    <methods>;
}

# Strip verbose and debug logs in release builds (preserve Log.w and Log.e)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# OkHttp 4.10.0 optional JVM TLS providers and compile-time annotations
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn javax.annotation.**
-dontwarn kotlin.annotations.jvm.**

# Spotify App Remote optional/internal references
-dontwarn com.fasterxml.jackson.**
-dontwarn com.spotify.base.annotations.**
