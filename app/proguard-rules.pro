# Keep Firestore cloud model classes and their annotated fields/getters intact under R8
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}
-keepclassmembers class com.example.data.cloud.** {
    <init>(...);
    <fields>;
}

# Keep Room database schema entities and generated DAO/Database classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Keep Firebase App Check & Credential Manager service classes safely
-keepclassmembers class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}
-dontwarn com.google.firebase.appcheck.debug.**
-dontwarn org.slf4j.**
-dontwarn java.lang.instrument.**
-dontwarn javax.annotation.**
-dontwarn io.grpc.**
-dontwarn com.google.errorprone.annotations.**

# Remove verbose/debug logging calls from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
