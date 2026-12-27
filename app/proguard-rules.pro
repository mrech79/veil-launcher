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

# Moshi generated adapters (*JsonAdapter) and @JsonClass models
-keep class com.example.model.**JsonAdapter {
    <init>(...);
}
-keep class com.example.data.**JsonAdapter {
    <init>(...);
}
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(...);
}
-keep @com.squareup.moshi.JsonClass class com.example.model.** {
    <init>(...);
    <fields>;
}
-keep @com.squareup.moshi.JsonClass class com.example.data.** {
    <init>(...);
    <fields>;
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
