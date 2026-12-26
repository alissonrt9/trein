# Preserve line numbers for stack traces while shrinking/obfuscating with R8
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*

# Keep timer service and alarm receiver referenced from AndroidManifest / PendingIntent
-keep class com.example.timer.RestTimerService { *; }
-keep class com.example.timer.RestTimerAlarmReceiver { *; }
-keep class com.example.MeuTreinoApp { *; }
