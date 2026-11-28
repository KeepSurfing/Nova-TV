# Development

## Build

Use JDK 17 or 21, the checked-in Gradle 9.4.1 wrapper, AGP 9.2.1, Android Platform 36 and Build Tools 36.0.0. Set `JAVA_HOME` and `ANDROID_HOME` for your own installation. The upstream minimum device API is 26. Android Studio's bundled JBR worked on the development host. Commands below use a POSIX shell; use `.\gradlew.bat` in PowerShell.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleDebugAndroidTest
./gradlew :app:assembleRelease
python -B tools/test_nova_install.py
```

The debug build produces `app/build/outputs/apk/debug/app-debug.apk`. The release build produces `app/build/outputs/apk/release/app-release-unsigned.apk` without signing configuration. A local gitignored `keystore.properties` can point to an external production key using storeFile, storePassword, keyAlias and keyPassword. StoreFile is resolved relative to the app module. Debug and production use the same application ID. Android requires the same certificate for in-place updates; switching certificates requires a deliberate uninstall, which removes local preferences.

## Android TV 14 emulator

Install Android SDK Command-line Tools, emulator, platform tools and an available host hypervisor. On a Windows x86-64 host, Google's API 34 Android TV image has ABI **x86**. Do not substitute a phone image for TV integration tests.

```sh
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools" "emulator" "system-images;android-34;android-tv;x86"
avdmanager create avd -n NOVA_API34 -k "system-images;android-34;android-tv;x86" -d tv_1080p
emulator @NOVA_API34 -port 5554 -no-snapshot
adb -s emulator-5554 shell getprop sys.boot_completed
python tools/nova-install.py --serial emulator-5554 --dry-run app/build/outputs/apk/debug/app-debug.apk
python tools/nova-install.py --serial emulator-5554 app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n dev.novatv.launcher/dev.plume.NovaHomeActivity
```

Wait for the boot property to return 1 before installation. On an ARM host use the published `arm64-v8a` variant instead. Pick the matching TV profile from `avdmanager list device` if your tools use another profile name. For clean multi-resolution checks, create separate Android TV AVDs using the 720p, 1080p and 4K profiles. The View layout uses the measured UI window.

Arrow keys navigate, Enter activates, Escape returns and holding Enter opens a card's actions. For example:

```sh
adb -s emulator-5554 shell input keyevent KEYCODE_DPAD_DOWN
adb -s emulator-5554 shell input keyevent KEYCODE_DPAD_RIGHT
adb -s emulator-5554 shell input keyevent --longpress KEYCODE_DPAD_CENTER
adb -s emulator-5554 shell input keyevent KEYCODE_BACK
```

## Data modes

A fresh debug installation starts in labeled demo mode. Choose Réglages → Démonstration → Utiliser les données du téléviseur for the live provider. Release includes only the live provider path. Launching the debug activity with one of these extras selects a repeatable case.

```sh
adb -s emulator-5554 shell am start -n dev.novatv.launcher/dev.plume.NovaHomeActivity --es nova_scenario cinema
adb -s emulator-5554 shell am start -n dev.novatv.launcher/dev.plume.NovaHomeActivity --es nova_scenario real
```

Other scenario values are `empty`, `denied`, `missing`, `offline`, `slow`, `long` and `invalid`. The normal fixture set also includes a duplicate and a completed record that ranking must exclude. Demo and live hidden IDs use separate preference keys. Change language in Réglages → Langue.

## Diagnostics and manual updates

```sh
adb -s emulator-5554 shell pidof dev.novatv.launcher
adb -s emulator-5554 logcat --pid=PID_FROM_PREVIOUS_COMMAND -d
adb -s emulator-5554 shell dumpsys meminfo dev.novatv.launcher
adb -s emulator-5554 shell dumpsys gfxinfo dev.novatv.launcher framestats
```

Review diagnostics locally before sharing them. Build from the desired NOVA source revision and install the local APK with the same signing key. The package installer verifies signature continuity. Firmware and streaming-app updates remain under their normal system controls. Use [Recovery](RECOVERY.md) for removal.

Debug View rendering uses Robolectric as a test-only dependency and may download an Android framework JAR on first run. A writable user profile is required for its dependency lock. The application has no Robolectric runtime dependency.

The additional debug scenario values are `episodes`, `season`, `nba_stale`, `nba_error`, `nba_empty` and `nba_extra`. Select the NBA page after activating a sports scenario. Switch to TV data to exercise the real network opt-in. Settings → Local diagnostics reports aggregate provider counts and the actual window metrics.
