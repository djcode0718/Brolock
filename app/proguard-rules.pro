# TableGuard ProGuard / R8 Rules

# Keep Room database, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.tableguard.app.data.db.** { *; }

# Keep Android system-instantiated components
-keep public class com.tableguard.app.TableGuardApp
-keep public class com.tableguard.app.service.GuardAccessibilityService
-keep public class com.tableguard.app.service.GuardDeviceAdminReceiver
-keep public class com.tableguard.app.service.GuardForegroundService
-keep public class com.tableguard.app.service.BootReceiver
-keep public class com.tableguard.app.ui.main.MainActivity
-keep public class com.tableguard.app.ui.overlay.LockOverlayActivity

# Keep DataStore preferences serialization
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Remove verbose debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
