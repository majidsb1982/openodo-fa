-keep class kotlinx.coroutines.internal.ServiceLoaderRegistrar {
    <init>();
}

# Keep annotations and generic signatures for Room and Kotlin serialization.
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, RuntimeVisibleAnnotations, AnnotationDefault

# Room: entities, DAOs, database classes and generated implementations.
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class **_Impl { *; }
-dontwarn androidx.room.paging.**

# Kotlin serialization: backup JSON DTOs and generated serializers.
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers class **$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class * {
    public static *** serializer(...);
}

# Backup/restore and CSV importers keep their DTOs and helpers.
-keep class ca.cyberengma.openodo.core.portability.** { *; }

# WorkManager creates the reminder worker by reflection.
-keep class ca.cyberengma.openodo.work.ReminderCheckWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
