# Manifest components (activities, services, receivers) are kept automatically by AGP.
# Flutter, CameraX and ZXing ship their own consumer rules, so nothing else needs keeping.
-dontwarn com.google.zxing.**

# Smaller, faster release build: drop verbose/debug logging calls and flatten packages.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
-repackageclasses ''
-allowaccessmodification
