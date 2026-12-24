# Release (R8) keep rules for TheVault.
# Libraries used here (Ktor, kotlinx.serialization, Koin, SQLDelight, Coil, Compose)
# ship their own consumer rules; add app-specific rules below when needed.

# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WorkManager opens its Room database by reflection (WorkDatabase_Impl.<init>): without this the
# release build crashes at startup in androidx.startup.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
