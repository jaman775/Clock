# Manifest components are kept automatically. Flutter, CameraX and ZXing ship consumer rules.
# Keep our own entry points readable in crash logs and safe from renaming.
-keep class com.clock.android.** { *; }
-dontwarn com.google.zxing.**
