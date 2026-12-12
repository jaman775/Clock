# Used only when R8 is enabled (-Pclock.minify=true). Default release builds are not minified.

# Keep our own native entry points.
-keep class com.clock.android.** { *; }

# QR scanner: mobile_scanner + ML Kit barcode scanning + CameraX. ML Kit discovers its
# components by class name at runtime, so renaming/removing them breaks the camera.
-keep class dev.steenbakker.mobile_scanner.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class com.google.android.odml.** { *; }
-keep class androidx.camera.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.mlkit.common.sdkinternal.* { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.camera.**
