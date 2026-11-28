# Validation and screenshots

## Host checks

On the Windows validation host, commit `a4122a5` passed all **321 Android/JVM tests** and **4 installer tests**. Debug, debug instrumentation and unsigned release APKs compiled. Debug lint completed with 0 errors and 144 warnings outside the inherited baseline; the baseline also filters 7 errors and 18 warnings. French and English key sets and format placeholders matched for all 62 main and 10 debug strings. Android's APK signature verifier accepted the debug signing block. An emulator installation remains outstanding.

The debug suite combines the original Plume JUnit tests, NOVA ranking tests, a real ContentResolver read against an in-process fixture TV provider, and Robolectric API 34 Activity tests with native graphics. The original unmodified baseline had 310 passes in 311 tests. The Windows HTTP rejection regression has a fix in the fork.

The native View suite covers the three selected cards, repeated left/right focus movement, the long-click menu, refresh, English and French resources, 720p/1080p/4K layout, state restoration and clearing demo data when switching to live sources. The provider test exercises Continue versus Next, matching channel ownership, rejection of a promotional channel, nullable progress and a thrown permission denial. Additional JVM tests cover ranking, invalid engagement times, duplicate content/series, duration edge cases and package-specific URI schemes. The intent test verifies that a fresh launch does not carry the supplied extras or flags.

Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`. Run `python -B tools/test_nova_install.py` for four installer checks with simulated ADB and APK metadata. The installer tests verify the serial and command, dry-run, rejection of another package and rejection of a non-TV device.

## Visual inspection

The [gallery](visual-qa/) contains WebP copies of frames drawn by the actual Activity Views in the native Android 14 host test. Full-size PNGs regenerate in `app/build/reports/nova-views/`. The context-menu image contains the dialog surface. The files are host renders, and device framebuffer capture remains pending.

| Inspect | Frames |
| --- | --- |
| Home and selection | [Home](visual-qa/home.webp), [first card](visual-qa/focus-1.webp), [second card](visual-qa/focus-2.webp), [third card](visual-qa/focus-3.webp) |
| Incomplete data | [Empty](visual-qa/empty.webp), [permission denied](visual-qa/denied.webp), [missing art and duration](visual-qa/missing.webp), [long title](visual-qa/long.webp) |
| Library and settings | [Apps](visual-qa/apps.webp), [settings](visual-qa/settings.webp), [hold menu](visual-qa/context-menu.webp) |
| Other modes | [NBA](visual-qa/nba.webp), [offline](visual-qa/offline.webp), [glass](visual-qa/glass.webp) |

Visual iteration fixed the hero crop escaping its bounds beneath the cards, a truncated French dock action, focus clipping in panel rows and capturing fixtures before card art settled. Long titles use ellipsis on Home; the context sheet can show the expanded title. The dark scrims preserve text contrast on all three original images.

## Emulator checks

This Windows host reported firmware virtualization disabled, HypervisorPresent false and no Android hypervisor driver. The official API 34 x86 Android TV image revision 3 was downloaded and checksum-verified. Emulator 36.1.9 exited with an access violation under software CPU emulation. Emulator 37.3.10 with software emulation explicitly enabled failed to produce a booted ADB device. The instrumentation APK was compiled. No emulator installation, framebuffer, device-navigation result or hardware timing is counted as passed.

For a booted accelerated AVD, run the following against its serial. Use a dedicated test AVD because the suite changes demo settings. The captures are written by the test runner.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w dev.novatv.launcher.test/dev.plume.NovaHomeTest
adb -s emulator-5554 pull /sdcard/Android/data/dev.novatv.launcher/files/visual-qa docs/device-qa/api34
```

The runner sends D-pad key events, checks focus and synchronized selection, and captures Home, each card, the context menu, applications, settings, NBA, empty, missing, offline, denied and glass views. A single-device Gradle invocation is `./gradlew :app:connectedDebugAndroidTest`. Treat the runner's reported failure or timeout as a failed suite. Compare captured images at normal viewing distance.

## Manual and physical checks

Still pending on a working TV device: physical long-press timing, rapid remote repeats, app removal during launch, actual streaming deep links, profile switching, standby, HDMI, sustained memory use and recovery after changing the default Home app. Use [the TCL checklist](TCL_COMPATIBILITY.md). Performance limits are targets until measured on the same physical setup.
