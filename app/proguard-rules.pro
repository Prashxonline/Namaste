# ProGuard / R8 rules prepared for Namaste release builds.
# Test with minifyEnabled true + shrinkResources true in AndroidIDE before publishing an R8 APK.

# Preserve stack traces and line numbers for CrashReporter.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# NewPipeExtractor + Rhino JS engine + nanojson reflection.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class com.grack.nanojson.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.schabi.newpipe.extractor.**
-dontwarn javax.lang.model.**
-dontwarn javax.script.**

# Media3 / ExoPlayer & MediaLibraryService.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# App components referenced via Manifest / reflection.
-keep class com.noob.music.MainActivity { *; }
-keep class com.noob.music.CrashActivity { *; }
-keep class com.noob.music.YouTubeSignInActivity { *; }
-keep class com.noob.music.playback.PlaybackService { *; }
-keep class com.noob.music.playback.DownloadService { *; }
-keep class com.noob.music.playback.NowPlayingWidget { *; }

# Suppress harmless optional annotation warnings.
-dontwarn kotlin.annotations.jvm.**
-dontwarn org.jetbrains.annotations.**
