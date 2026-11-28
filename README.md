# NOVA TV

NOVA TV is a French-first, open-source Android TV home screen derived from Plume Launcher. Focus a movie or episode to see its artwork, remaining time and available actions. Open official streaming apps from the favorites dock.

![NOVA TV home rendered from Android 14 Views with local demo content](docs/visual-qa/home.webp)

The first development build includes a clearly marked offline cinema demo with three original fictional titles. Use **Réglages → Démonstration → Utiliser les données du téléviseur** to switch the debug build to published TV data. Release always uses real sources. An empty or restricted TV Provider displays an explanation.

## Build and run

Use the Gradle wrapper with JDK 17 or 21, Android Platform 36 and Build Tools 36.0.0. On Windows substitute `gradlew.bat` for `./gradlew`.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
python tools/nova-install.py --serial emulator-5554 --dry-run app/build/outputs/apk/debug/app-debug.apk
python tools/nova-install.py --serial emulator-5554 app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n dev.novatv.launcher/dev.plume.NovaHomeActivity
```

The installer checks the APK identity and target device. It leaves the stock TV launcher installed. Home selection remains a system setting. Updates are manual and require the same signing key. No release is published by CI.

## Project guide

- [Development, emulator and commands](docs/DEVELOPMENT.md)
- [Tests and screenshots](docs/TESTING.md)
- [Installation and recovery](docs/RECOVERY.md)
- [Product](docs/PRODUCT_SPEC.md), [design](docs/DESIGN_SYSTEM.md) and [architecture](docs/ARCHITECTURE.md)
- [Privacy](docs/PRIVACY.md), [upstream audit](docs/UPSTREAM_AUDIT.md) and [performance](docs/PERFORMANCE.md)
- [Milestones](docs/ROADMAP.md) and [physical TCL checklist](docs/TCL_COMPATIBILITY.md)

NOVA uses native Android framework Views and has no third-party runtime library, telemetry, advertisements or mandatory account. The TV and third-party apps decide what playback metadata they expose. Physical TCL and official streaming-app behavior are pending validation.

Licensed under [GPLv3](LICENSE). Original Plume authorship, Git history and notices are retained. [Upstream Plume Launcher](https://github.com/aradhyas8/Plume_Launcher)
