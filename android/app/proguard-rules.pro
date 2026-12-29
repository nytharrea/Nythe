# Keep UniFFI Kotlin-JNI bridge classes and native methods intact under R8 full mode
-keep class uniffi.** { *; }
-keep class dev.nythe.ffi.** { *; }
-keep interface dev.nythe.ffi.StateObserver { *; }
-keep class * implements dev.nythe.ffi.StateObserver { *; }
-keep interface kotlin.coroutines.Continuation { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# Strip verbose/debug/info logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
