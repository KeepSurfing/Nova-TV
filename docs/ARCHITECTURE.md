# Architecture

The exported entry point is `dev.plume.NovaHomeActivity` inside `dev.novatv.launcher`. Android dispatches HOME, Leanback, launcher and ALL_APPS to this component. The fork retains the Kotlin namespace so upstream code and tests stay recognizable. It uses framework Views and the existing Android Gradle module.

| Boundary | Runtime responsibility |
| --- | --- |
| NovaHomeActivity | Foreground lifecycle, package broadcasts, TV content observers, permissions, language, selection, dialogs and package-bound playback actions |
| NovaDesign, NovaHomePage, NovaPanels | Window-relative layouts, focus graph, hero and cards, app grid and settings |
| NovaProvider, NovaContent | Narrow TV Provider projections, eligible channels, nullable metadata, source-aware filtering, deterministic ranking and series deduplication |
| NovaApps | Shared Plume activity discovery, installed labels, activity/application banners, logos, icons, safe reconstruction of ACTION_VIEW |
| NovaArtwork | Two-worker decoder, heap-budgeted 6–48 MiB bitmap LRU with destination-specific keys, in-flight request coalescing, bounded encoded images and selection checks |
| NovaNbaHub, NovaNbaController | Foreground calendar, date and focus retention, score presentation, local service/team choices and lifecycle cancellation |
| NovaNbaData, NovaNbaCache | ESPN parsing, French event matching, package-bound viewing destinations and atomic, validated scoreboard/logo cache |
| NovaDemo | Variant-specific implementation. Only debug compiles fixture records and images. |
| SharedPreferences nova.v1 | Local appearance, language, dock order, consent and bounded hashed hidden IDs |

The upstream home activity couples its panels to update downloads, Cue, startup setup and wallpaper refresh. A separate registered home lets the fork reuse the provider projection, channel enumeration, display-number parsing and app discovery while keeping legacy side effects out of the new lifecycle. The original sources and regression tests are retained for incremental migration. The release shrinker strips unreachable classes. The old activity, accessibility service, listener, provider and receivers have no manifest registrations.

The TV Provider is queried off the UI thread. A new refresh cancels the previous signal and future. A generation check prevents obsolete results from updating a new screen. Changes debounce for 180 ms. Stable content keys restore focus and selection. Missing history is never replaced by demo records in live mode.

For published Watch Next categories see [Android's publisher guide](https://developer.android.com/training/tv/discovery/watch-next-add-programs). The publishing API does not guarantee another launcher permission to read the same data.
