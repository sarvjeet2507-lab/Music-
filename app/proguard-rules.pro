# Keep AuraPlay MediaSessionService, WidgetReceiver, and Room generated implementations
-keep class com.example.player.AuraPlaybackService { *; }
-keep class com.example.widget.AuraMusicWidgetProvider { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.media3.**

# Strip verbose/debug/info logging in release builds for smaller APK & less CPU overhead
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
