# Release R8 / ProGuard Hardening Rules for Vela Browser

# Repackage & obfuscate classes aggressively and strip source file metadata
-repackageclasses 'o'
-allowaccessmodification
-renamesourcefileattribute SourceFile

# Remove verbose/debug logging calls from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Preserve Room entities, DAOs, and generated database classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public <methods>;
}

# Preserve AndroidX WebKit / WebView classes
-keep class androidx.webkit.** { *; }
-dontwarn androidx.webkit.**

# Preserve org.json parsing used by NetworkDiagnostics
-keep class org.json.** { *; }

# Keep Compose/Coil runtime essentials
-dontwarn coil.**
-keepclassmembers class * extends android.webkit.WebViewClient {
    public *;
}
-keepclassmembers class * extends android.webkit.WebChromeClient {
    public *;
}
