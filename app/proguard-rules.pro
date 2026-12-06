# Keep Media3 / ExoPlayer related classes referenced reflectively.
-keep class androidx.media3.session.** { *; }
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.common.** { *; }

# Room generated implementations are referenced by generated code already; keep entity fields.
-keep class com.baschar.videoplayer.data.** { *; }

# WorkManager instantiates workers by class name via reflection. Keep the name stable.
-keepnames class com.baschar.videoplayer.update.UpdateWorker
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Kotlin coroutines service loader metadata
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# Keep line numbers for useful crash reports without hiding the original source layout.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
