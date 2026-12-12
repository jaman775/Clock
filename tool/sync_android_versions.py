#!/usr/bin/env python3
"""Align android/ build tool versions with the installed Flutter SDK's own template.

Flutter regularly raises its minimum Gradle / Android Gradle Plugin / Kotlin versions.
This script creates a throwaway Flutter project, reads the versions that Flutter's
template uses, and writes them into this project's
  - android/gradle/wrapper/gradle-wrapper.properties  (Gradle)
  - android/settings.gradle.kts                       (AGP and Kotlin plugin versions)
Run it after `flutter pub get` (the CI workflows do). It only edits version numbers.
"""
import pathlib
import re
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
ANDROID = ROOT / "android"


def read_first(*paths):
    for p in paths:
        if p.exists():
            return p.read_text()
    return ""


def main() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        probe = pathlib.Path(tmp) / "probe"
        subprocess.run(
            ["flutter", "create", "--platforms=android", "--project-name", "sync_probe", str(probe)],
            check=True, stdout=subprocess.DEVNULL,
        )
        t_android = probe / "android"
        wrapper = (t_android / "gradle/wrapper/gradle-wrapper.properties").read_text()
        settings = read_first(t_android / "settings.gradle.kts", t_android / "settings.gradle")

    print("--- Flutter template gradle-wrapper.properties ---")
    print(wrapper)
    print("--- Flutter template settings.gradle(.kts) plugins block ---")
    m = re.search(r"plugins\s*\{.*?\n\}", settings, re.S)
    print(m.group(0) if m else settings)

    # Gradle
    url = re.search(r"^distributionUrl=.*$", wrapper, re.M)
    ours = ANDROID / "gradle/wrapper/gradle-wrapper.properties"
    if url:
        text = ours.read_text()
        text = re.sub(r"^distributionUrl=.*$", lambda _: url.group(0), text, flags=re.M)
        ours.write_text(text)
        print("Gradle ->", url.group(0))

    # AGP + Kotlin plugin versions
    s_path = ANDROID / "settings.gradle.kts"
    s = s_path.read_text()
    patterns = {
        "AGP": r'(com\.android\.application["\']\)?\s*version\s*["\'])([^"\']+)(["\'])',
        "Kotlin": r'(org\.jetbrains\.kotlin\.android["\']\)?\s*version\s*["\'])([^"\']+)(["\'])',
    }
    for name, pat in patterns.items():
        found = re.search(pat, settings)
        if not found:
            print(f"WARNING: {name} version not found in Flutter template; leaving ours unchanged.")
            continue
        s, n = re.subn(pat, lambda mm: mm.group(1) + found.group(2) + mm.group(3), s)
        print(f"{name} -> {found.group(2)} ({n} replacement)")
    s_path.write_text(s)
    return 0


if __name__ == "__main__":
    sys.exit(main())
