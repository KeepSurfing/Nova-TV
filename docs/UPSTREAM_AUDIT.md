# Plume baseline

Inspected commit `b911f064f2514efccf3035198c87679a9c43413e` from Plume 1.8. The clean local fork was already on `develop/nova-tv`. Both configured remotes pointed to KeepSurfing/Nova-TV. A read-only `git ls-remote https://github.com/aradhyas8/Plume_Launcher HEAD` independently returned the same SHA. No remote was changed or pushed.

Read README, GPLv3 LICENSE, CONTRIBUTING, CHANGELOG, manifest, app and wrapper configuration, settings and both CI workflows. Baseline compiled on Windows with Android Studio JBR, the Gradle 9.4.1 wrapper, AGP 9.2.1, compile/target 36, minimum 26 and Build Tools 36.0.0. The unchanged debug APK was 1,861,075 bytes. The unchanged JVM suite ran 311 tests, with 310 passes and one Windows socket reset on the rejected POST in UploadServerTest. The fork drains bounded, small rejected bodies after sending the response. No runtime baseline on a booted TV image was obtained.

| Inspected subsystem | Upstream behavior and NOVA decision |
| --- | --- |
| MainActivity, layout, SnapScrollView, Glass | Native Views, programmatic cards, mostly activity-owned settings and focus. The new foreground composition has an explicit graph and keeps the lightweight stack. |
| Watch Next and ShowRows | System row plus named app preview channels, permissive categories and app launch time as a channel fallback. NOVA shares query machinery and requires playback evidence. |
| Wallpapers, ShowsWall, Bing, Gallery, VideoWallpaper | Remote daily image on first run, optional folder/uploads, scenes, cached display art and screensaver. NOVA starts on a bundled landscape. Legacy video and gallery are inactive. |
| MediaListener, Cue, HomeOverride, RecentApps, Remap, HomeAlarm | Optional media, notifications, scores, key interception, previews, secure-settings and Fire TV workarounds. Outside the initial home lifecycle. No servicing or screenshot permissions declared. |
| InputActivity, HDMI discovery | Upstream enumerates system TV inputs and some OEM-specific control paths. NOVA leaves input switching, CEC and settings with the television. |
| Updater, ApkProvider, receiver | Plume checks GitHub and installs Plume.apk. The fork removes the active updater and manifest installer components and builds release unsigned without external signing configuration. |
| SettingsTransfer, uploads | Original transfers use app-specific external media and validate schema and size. The old path, server and format are inactive. NOVA does not import Plume backups. |
| Install and recovery | Plume script grants secure settings, changes accessibility and can disable a Fire TV launcher. Its invocation is retired. The new installer verifies package, serial, Leanback and SDK, then installs only NOVA. |
| Automated tests | Upstream JVM rules plus a framework instrumentation runner, including checks that expect HDMI, tuner and the Plume activity. Preserved source. NOVA registers its own TV test runner. |

## External traffic inventoried

Bing image archive, public-IP lookup at ipwho.is, Open-Meteo weather and geocoding, optional TMDB lookup/images, ESPN sports, GitHub release/check/remote wallpaper and gallery packs, external scene media, publisher artwork and local HTTP upload endpoints were present upstream. In the initial NOVA milestone only user-enabled publisher HTTPS artwork was reachable. The current NBA screen also offers foreground ESPN schedules/logos and the TV Sports iCalendar under separate settings. Production does not start a LAN listener, copy sensitive metadata to logs, collect credentials or inspect streaming windows.

Original source and copyright notices remain in the repository. Archived Plume web pages and their media are historical upstream assets. They are not NOVA screenshots. [Upstream source](https://github.com/aradhyas8/Plume_Launcher/tree/b911f064f2514efccf3035198c87679a9c43413e)

The corresponding source archive includes GPLv3 LICENSE, the wrapper, build files, both application variants and the upstream attribution comments. The AerialViews source credits the original GPLv3 Aerial Views scene list. Plume's HDMI icon references identify Simple Icons (CC0) and Material Symbols (Apache 2.0). The test tools and SDK are identified in the build guide. [Build environment](DEVELOPMENT.md)
