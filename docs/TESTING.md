# Validation and screenshots

## 0.2.0 verification · 29 November 2026

The clean source archive of `dba2fe6` built debug, debug instrumentation and unsigned release variants. Gradle executed all 123 tasks. Across 39 suites, **328 Android/JVM tests passed** with zero failures, errors or skips. The four Python installer tests passed. Debug lint reported 0 new errors and 148 warnings. Its existing baseline also filtered 7 errors and 18 warnings. Release vital lint reported zero findings.

The phase 2 suite covers artwork resolution order, unavailable resources, channel and Watch Next ranking, the completion/next-episode handoff, a season change, stale/empty data, DST, actual score changes and focus across live-to-final reordering. A fake transport exercises cancellation with a cached scoreboard still visible. Native View tests exercise the app menu, hiding a tile and finding it in the hidden-app filter, the date/filters, details/chooser and score masking. The API probe and the cached real-logo render are separate from the synthetic live-status tests. [Provider observations](NBA_DATA_PROVIDERS.md)

The signed debug certificate matches the 0.1.0 artifact. Build Tools verified the v2 signature, package `dev.novatv.launcher`, version code 2, min API 26 and target API 36. Both manifests have four permissions and the single launcher activity. The unsigned release APK contains the team directory; inspection of DEX and packaged resources found no tested fixture markers or debug WebP artwork. See [artifact hashes](PERFORMANCE.md).

ADB listed zero devices at delivery. The emulator acceleration check returned code 6 (hypervisor driver unavailable). The instrumentation APK was compiled. Hardware startup, sustained frame rate, actual streaming destinations and the TCL UI surface remain pending. [RED checklist](RED_CONNECT_TV_COMPATIBILITY.md) · [TCL checklist](TCL_COMPATIBILITY.md)

## Phase 2 visual evidence

The [side-by-side comparison](visual-qa/comparison.webp) includes the 0.1 and 0.2 home, library and NBA dashboard. The gallery contains **33 individual phase 2 renders**. All frames below were drawn by the actual Android API 34 Views in the host test. Full-size PNGs are available in the Gradle build report. The compressed gallery keeps the source dimensions. Demo frames show fictional content. The published-game frame exercises the real parser, local cache, image decoder and match view using recorded public responses.

| Compare | Earlier build | Phase 2 |
| --- | --- | --- |
| Cinema and dock | [Home 0.1](visual-qa/before-0.1/home.webp) | [Home 0.2](visual-qa/home.webp), [Netflix focused](visual-qa/dock-0.webp), [Prime Video](visual-qa/dock-1.webp), [CANAL+](visual-qa/dock-2.webp) |
| Application library | [Apps 0.1](visual-qa/before-0.1/apps.webp) | [Apps 0.2](visual-qa/apps.webp), [missing native artwork](visual-qa/apps-fallback.webp) |
| NBA | [NBA 0.1](visual-qa/before-0.1/nba.webp) | [Calendar](visual-qa/nba.webp), [recorded Magic–Wizards with provider logos](visual-qa/nba-published.webp) |

| Inspect | Actual View renders |
| --- | --- |
| Continue watching | [Interrupted movie](visual-qa/focus-1.webp), [interrupted episode](visual-qa/focus-2.webp), [publisher next episode](visual-qa/next-episode.webp), [mixed NEXT/NEW](visual-qa/mixed.webp) |
| Sports and actions | [Live](visual-qa/nba-live.webp), [upcoming](visual-qa/nba-upcoming.webp), [details](visual-qa/nba-details.webp), [broadcaster chooser](visual-qa/nba-broadcasters.webp), [full spoiler protection](visual-qa/nba-protected.webp), [stale](visual-qa/nba-stale.webp), [empty](visual-qa/nba-empty.webp) |
| Layout matrix | [1280 × 720 at 320 dpi](visual-qa/home-1280x720.webp), [1920 × 1080 at 320 dpi](visual-qa/home.webp), [2560 × 1440 at 160 dpi](visual-qa/home-2560x1440.webp), [3840 × 2160 at 320 dpi](visual-qa/home-3840x2160.webp) |
| Settings and recovery states | [Settings](visual-qa/settings.webp), [context menu](visual-qa/context-menu.webp), [empty listing](visual-qa/empty.webp), [restricted provider](visual-qa/denied.webp), [offline](visual-qa/offline.webp), [missing artwork](visual-qa/missing.webp) |

The gallery uses name-based fallbacks for the three streaming apps in the host environment. The fictional Atelier tile exercises a supplied landscape banner. The recorded NBA panel shows real provider marks. The image comparison caught an asynchronous capture with the previous hero behind the new title. Captures now wait for the selected program artwork. Review also led to rounded image clipping, a legible long-name fallback and bounded enlargement of tiny icons.

## First milestone host checks

On the Windows validation host, commit `a4122a5` passed all **321 Android/JVM tests** and **4 installer tests**. Debug, debug instrumentation and unsigned release APKs compiled. Debug lint completed with 0 errors and 144 warnings outside the inherited baseline; the baseline also filters 7 errors and 18 warnings. French and English key sets and format placeholders matched for all 62 main and 10 debug strings. Android's APK signature verifier accepted the debug signing block. An emulator installation remains outstanding.

The debug suite combines the original Plume JUnit tests, NOVA ranking tests, a real ContentResolver read against an in-process fixture TV provider, and Robolectric API 34 Activity tests with native graphics. The original unmodified baseline had 310 passes in 311 tests. The Windows HTTP rejection regression has a fix in the fork.

The native View suite covers the three selected cards, repeated left/right focus movement, the long-click menu, refresh, English and French resources, 720p/1080p/4K layout, state restoration and clearing demo data when switching to live sources. The provider test exercises Continue versus Next, matching channel ownership, rejection of a promotional channel, nullable progress and a thrown permission denial. Additional JVM tests cover ranking, invalid engagement times, duplicate content/series, duration edge cases and package-specific URI schemes. The intent test verifies that a fresh launch does not carry the supplied extras or flags.

Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`. Run `python -B tools/test_nova_install.py` for four installer checks with simulated ADB and APK metadata. The installer tests verify the serial and command, dry-run, rejection of another package and rejection of a non-TV device.

## First milestone visual inspection

The original sixteen frames are archived in Git at `9c53cec`. The [three comparison source frames](visual-qa/before-0.1/) preserve the older home, library and NBA screenshots in this checkout. Phase 2 images and the current matrix are linked above.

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
