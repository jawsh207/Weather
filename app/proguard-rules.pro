# R8 rules for release builds.

# Glance creates each widget action callback from its class name when it's tapped, so R8 must
# keep the class and its constructor.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Glance runs widget updates through WorkManager, which loads its database and its workers by
# class name at startup. The release build crashed on launch without these.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.InputMerger { <init>(); }
