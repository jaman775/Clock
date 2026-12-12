# Flutter and the plugins used by this app ship their own consumer rules.
# Keep the native entry points that are only referenced from AndroidManifest.xml
# (R8 already keeps manifest components; these are belt and braces).
-keep class com.clock.android.** { *; }
