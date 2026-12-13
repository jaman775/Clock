#!/usr/bin/env python3
"""Adopt the Gradle setup of the installed Flutter SDK, then re-apply Clock's customisations.

Flutter regularly changes its minimum Gradle / Android Gradle Plugin / Kotlin versions and
even the Gradle DSL. Instead of chasing those changes by hand, this script:

  1. creates a throwaway Flutter project with `flutter create` (the SDK's own template),
  2. copies its Gradle files into ./android (settings, root build, gradle.properties,
     wrapper properties, app/build.gradle[.kts]),
  3. patches the app build file: namespace + applicationId = com.clock.android, minSdk = 31,
  4. appends `apply from: clock-overlay.gradle` (signing, shrinking, dependencies).

Run it after `flutter pub get` (the CI workflows do). It never touches Kotlin/Dart sources,
the manifest, resources or the proguard rules.
"""
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
ANDROID = ROOT / "android"
APP_ID = "com.clock.android"
MIN_SDK = 31


def patch_app_build(text: str, is_kts: bool) -> str:
    """Apply Clock's identity + overlay hook to a template app build file."""
    rules = [
        ("namespace", r"namespace\s*=?\s*[\"'][^\"']*[\"']", f'namespace = "{APP_ID}"'),
        ("applicationId", r"applicationId\s*=?\s*[\"'][^\"']*[\"']", f'applicationId = "{APP_ID}"'),
        ("minSdk", r"minSdk(?:Version)?\s*=?\s*flutter\.minSdkVersion", f"minSdk = {MIN_SDK}"),
    ]
    for name, pattern, replacement in rules:
        text, n = re.subn(pattern, replacement, text)
        if n == 0:
            raise SystemExit(f"ERROR: could not find '{name}' in Flutter's app build template; "
                             "the template changed - update tool/sync_android_versions.py")
    hook = 'apply(from = "clock-overlay.gradle")' if is_kts else 'apply from: "clock-overlay.gradle"'
    return text.rstrip() + f"\n\n// Clock customisations (signing, shrinking, dependencies)\n{hook}\n"


def first_existing(base: pathlib.Path, *names: str):
    for n in names:
        if (base / n).exists():
            return base / n
    return None


def main() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        probe = pathlib.Path(tmp) / "probe"
        subprocess.run(
            ["flutter", "create", "--platforms=android", "--project-name", "sync_probe", str(probe)],
            check=True, stdout=subprocess.DEVNULL,
        )
        t = probe / "android"

        # settings + root build + app build: keep the template's DSL (kts or groovy)
        for rel in ("", "app"):
            src = first_existing(t / rel, "settings.gradle.kts", "settings.gradle") if rel == "" else None
            pairs = []
            if rel == "":
                pairs.append(("settings.gradle.kts", "settings.gradle"))
                pairs.append(("build.gradle.kts", "build.gradle"))
            else:
                pairs.append(("build.gradle.kts", "build.gradle"))
            for names in pairs:
                tsrc = first_existing(t / rel, *names)
                if tsrc is None:
                    raise SystemExit(f"ERROR: template has none of {names} in android/{rel}")
                dst_dir = ANDROID / rel
                for n in names:  # drop our file in the other DSL
                    if (dst_dir / n).exists():
                        (dst_dir / n).unlink()
                if rel == "app":
                    text = patch_app_build(tsrc.read_text(), tsrc.suffix == ".kts")
                    (dst_dir / tsrc.name).write_text(text)
                    print(f"--- patched android/app/{tsrc.name} ---\n{text}")
                else:
                    shutil.copy(tsrc, dst_dir / tsrc.name)
                    print(f"copied android/{tsrc.name}")

        shutil.copy(t / "gradle.properties", ANDROID / "gradle.properties")
        # Size: use the ML Kit barcode model from Google Play Services instead of bundling it
        # (saves several MB per ABI). Set CLOCK_BUNDLED_SCANNER=1 to bundle it (works offline,
        # without Play Services, but the APK is much larger).
        if os.environ.get("CLOCK_BUNDLED_SCANNER") != "1":
            with open(ANDROID / "gradle.properties", "a") as f:
                f.write("\n# Clock: smaller APK, ML Kit model comes from Google Play Services\n"
                        "dev.steenbakker.mobile_scanner.useUnbundled=true\n")
        (ANDROID / "gradle/wrapper").mkdir(parents=True, exist_ok=True)
        shutil.copy(t / "gradle/wrapper/gradle-wrapper.properties",
                    ANDROID / "gradle/wrapper/gradle-wrapper.properties")
        print("--- gradle-wrapper.properties ---")
        print((ANDROID / "gradle/wrapper/gradle-wrapper.properties").read_text())
        print("--- gradle.properties ---")
        print((ANDROID / "gradle.properties").read_text())
    return 0


if __name__ == "__main__":
    sys.exit(main())
