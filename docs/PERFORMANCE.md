# Performance

The upstream 1.8 debug APK measured **1,861,075 bytes** at b911f064. The NOVA debug package includes three local WebP stills, testable fictional metadata and unminified upstream classes. Production uses R8 and resource shrinking. APK byte counts below are compressed files on disk, not installed sizes or memory measurements. See the milestone figures in the build record at the end of this document.

Home draws at the Android UI surface resolution using native Views. The three cards share decoded artwork with the hero. A 20 MiB LRU, two decode workers, a bounded work queue, coalesced requests, a brief failure retry interval, a 6 MiB encoded limit and sampled decoding cap artwork cost. Obsolete provider queries are canceled. The screens do not request live blur or video decoding.

## Device procedure

Use matching AVD/device, firmware, display resolution, wallpaper, application list, power state and data mode for every comparison. Install the unchanged upstream source build and NOVA side-by-side. Use a fresh, dedicated test device when changing defaults or app data. Record the exact commit, debug/release signing and build variant.

```sh
adb -s SERIAL shell am start -W -S -n dev.novatv.launcher/dev.plume.NovaHomeActivity
adb -s SERIAL shell dumpsys meminfo dev.novatv.launcher
adb -s SERIAL shell dumpsys gfxinfo dev.novatv.launcher reset
adb -s SERIAL shell input keyevent KEYCODE_DPAD_DOWN
adb -s SERIAL shell input keyevent KEYCODE_DPAD_RIGHT
adb -s SERIAL shell input keyevent KEYCODE_DPAD_LEFT
adb -s SERIAL shell dumpsys gfxinfo dev.novatv.launcher framestats
```

The first command force-stops only NOVA to measure cold start. For warm return, open an official app manually, then return Home without the force-stop option. Record multiple samples, a median and slow frames. For Plume, use its own package/component from the baseline checkout. Measure idle CPU and PSS after the home settles. Confirm resource cleanup after launching another app and after standby.

Physical engineering targets are 60 Hz navigation, visual response below 100 ms, warm return below 300 ms, cold start below 1.5 seconds, ordinary static PSS below 150 MB and APK below 10 MB. Frame timing, startup, PSS and physical energy use have no measurements yet. Host-render test duration is unsuitable for these comparisons.

## Build record

Both NOVA variants were rebuilt from a clean Git archive of application commit `a4122a5`. Gradle executed all 76 tasks. The installed Build Tools verified the debug APK's v2 signature and application ID. Inspection of release DEX and resources found neither fixture identifier nor any bundled WebP files.

| Artifact | Bytes | SHA-256 of delivered file |
| --- | ---: | --- |
| Upstream Plume debug | 1,861,075 | Baseline size only |
| NOVA 0.1.0 debug | 2,488,064 | `473d4a894f1d906f27bcec7c4b434719a3d7da862b4cdb96fda169f1cd8dac06` |
| NOVA 0.1.0 release, unsigned | 63,535 | `179949dd921ac76a3eb710665117f97a06e2bbaa332acb317e176a0e5025f15d` |

The development APK grew by 626,989 bytes against the unchanged debug baseline. The three compressed original artworks account for 563,932 bytes of source assets. A fresh build on another machine can use a different debug signing key.
