# Cinemora Production ProGuard / R8 Rules

# Keep Data Models for Firestore reflection and serialization
-keep class com.example.cineai.data.model.** { *; }
-keepclassmembers class com.example.cineai.data.model.** { *; }

# Kotlinx Serialization
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil
-keep class coil.** { *; }
-dontwarn coil.**

# Firebase & Play Services
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Android Architecture & Jetpack Compose
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
