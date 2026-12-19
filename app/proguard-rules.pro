# Kotlin Serialization keeps generated serializers via its own consumer rules.
# Add app-specific keep rules here.

# WorkManager, which draws the widget, creates its Room database by reflection. Without its constructor the app stops at
# start-up. The rule that its old Room version brings along (`void <init>()`) no longer keeps it.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
