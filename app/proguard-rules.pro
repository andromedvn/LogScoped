# WorkManager constructs workers through reflection from persisted work specs.
-keep class andromedvn.logscope.recordings.ExportWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Shizuku uses binder interfaces and compatibility reflection across its API boundary.
-keep class rikka.shizuku.** { *; }
-keepclassmembers class * implements android.os.IInterface { *; }

# Room discovers the generated database implementation and annotation accessors.
-keep class * extends androidx.room.RoomDatabase { *; }
-keepclassmembers class * { @androidx.room.* <methods>; }
