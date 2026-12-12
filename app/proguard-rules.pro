# Keep AuraPlay MediaSessionService and Room generated implementations
-keep class com.example.player.AuraPlaybackService { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.media3.**
