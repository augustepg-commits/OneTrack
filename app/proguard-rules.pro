# Keep generic/annotation metadata required by Firebase, Coroutines, and Compose.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Explicit @Keep models and classes (Firestore, DTOs, etc.).
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve OneStock data models & Firestore field names.
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.local.** { *; }

# Firebase Firestore / Auth / App Check / reCAPTCHA Enterprise.
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.recaptcha.**
-keepclassmembers class com.google.firebase.firestore.** { *; }

# Credential Manager & Google Identity Services.
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# OkHttp / Okio optional platform classes.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil image loader.
-dontwarn coil.**
-keep class coil.util.** { *; }

# Kotlin coroutines & metadata.
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# WebView / JS extraction safety.
-keepclassmembers class android.webkit.** { *; }

# Room generated implementations & optional annotations referenced by Firebase/gRPC/OkHttp.
-keep class com.example.data.local.** { *; }
-dontwarn com.google.errorprone.**
-dontwarn com.google.j2objc.**
-dontwarn org.jspecify.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn io.grpc.**
-dontwarn javax.inject.**
-dontwarn javax.servlet.**
-dontwarn java.lang.invoke.**

