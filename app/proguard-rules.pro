# ===== Firebase =====
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.gms.internal.**

# ===== Firestore Models =====
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.Exclude <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
}
-keepclassmembers class * extends com.google.firebase.firestore.EventListener { *; }

# ===== Keep Annotations =====
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# ===== App Models (data classes & Firestore DTOs) =====
# Keep exact com.example.data package (models stored in data/models/ that declare package com.example.data)
-keep class com.example.data.** { *; }
-keep class com.example.data.*$* { *; }
-keep class com.example.data.models.** { *; }
-keep class com.example.domain.entities.** { *; }

# ===== Moshi =====
-keep class com.squareup.moshi.** { *; }
-keep interface com.squareup.moshi.** { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.Json *;
}
-dontwarn com.squareup.moshi.**
-dontwarn okio.**

# ===== Retrofit / OkHttp =====
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-keepattributes Signature
-keepattributes Exceptions

# ===== Room =====
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# ===== Hilt =====
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper

# ===== Kotlin Coroutines =====
-dontwarn kotlinx.coroutines.**

# ===== Compose =====
-dontwarn androidx.compose.**

# ===== Enum =====
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ===== Parcelable =====
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ===== General =====
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception

# ===== App Specific =====
-keep class com.example.utils.PasswordHasher { *; }
-keep class com.example.utils.SecureHasher { *; }
-keep class com.example.utils.PinHasher { *; }
-keep class com.example.security.SecurityManager { *; }
-keep class com.example.security.BookingSecurityHelper { *; }
-keep class com.example.utils.SecurityCryptoUtils { *; }
-keep class com.example.utils.ChatCryptoManager { *; }
-keep class com.example.ui.MainViewModel { *; }
-keep class com.example.utils.FirestoreLocalBackupWorker { *; }
-keep class com.example.utils.Validators { *; }




# ===== Offline Map & Models Safe-Keep =====
-keep class com.example.ui.screens.map.MapZone { *; }
-keep class com.example.ui.screens.map.components.RouteStreetItem { *; }
-keep class com.example.ui.screens.map.utils.OfflineMapManager$CityCoordinates { *; }

# ===== MapLibre GL JavaScript Bridge & JNI =====
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
    @android.webkit.JavascriptInterface *;
}
-keepclasseswithmembernames class * { native <methods>; }

# ===== Valhalla Mobile =====
-keep class io.github.rallista.** { *; }
-dontwarn io.github.rallista.**
-keep class com.valhalla.** { *; }
-dontwarn com.valhalla.**

# ===== Navigation Models =====
-keep class com.example.utils.Nav** { *; }
-keep class com.example.utils.RouteTracker** { *; }
-keep class com.example.utils.TrackerResult { *; }
-keep class com.example.utils.ManeuverType { *; }

# ===== Queue & Sync Worker EntryPoints =====
-keep class com.example.utils.OfflineRequest { *; }
-keep class com.example.utils.QueueSyncWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class com.example.utils.QueueWorkerEntryPoint { *; }
-keep class com.example.ui.MainViewModel$QueueEntryPoint { *; }

# ===== Wallet, Payment Gateway, Boot Receiver & AI Logic =====
-keep class com.example.utils.BookingBootReceiver { <init>(); }
-keep class com.example.utils.Wallet** { *; }
-keep class com.example.utils.Payment** { *; }
-keep class com.example.utils.AgoraVoiceManager { *; }
-keep class com.example.utils.CommunityPlace** { *; }
-keep class com.google.firebase.ai.** { *; }
-dontwarn com.google.firebase.ai.**
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.firebase.appcheck.**

# ===== Annotation & Toolchain Warnings =====
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# ===== Strip verbose and debug logs in release =====
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}


