# Manifest components are kept automatically by AGP. zxing and CameraX ship consumer rules.
# Keep our own entry points readable in crash logs.
-keep class com.clock.android.** { *; }
-dontwarn com.google.zxing.**
