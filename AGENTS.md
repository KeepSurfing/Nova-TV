# NOVA TV

NOVA is a local-first Android TV launcher derived from GPLv3 Plume. Read the milestone record in docs/ROADMAP.md and the active entry points in docs/ARCHITECTURE.md before changing behavior.

- Build with the checked-in wrapper. Keep framework Views, the upstream minimum API 26 and a small runtime dependency footprint.
- Design for a D-pad at living-room distance. Keep focus visible, preserve the selected content ID through refresh and keep the focused media card synchronized with the hero across the scrollable row.
- French is the initial language. Supply English strings with every user-facing change. Keep fictional titles, sample history and artwork in the debug source set.
- Rank explicit CONTINUE, NEXT and NEW with episode evidence, or published unfinished playback. Exclude WATCHLIST. Leave missing values absent. Keep notifications, advertisements, scores and recommendations out of the home feed.
- Use foreground asynchronous queries and bounded artwork. Reconstruct launch intents, pin their package and fall back visibly to the publisher app.
- TMDB textless backdrops need their own consent and a credential the owner enters on the TV. Keep it in its own preference file, never in the repository, the APK, a backup, the settings transfer or a diagnostic. Send titles only, in the foreground, and keep the publisher picture when the match is not equal and unambiguous.
- Require separate consent for publisher artwork and foreground ESPN schedules/logos and the French TV guide. Attribute French game coverage only to event-specific listings. Never add credentials, analytics, IP geolocation, automatic upstream updates or background polling.
- Keep the stock launcher, OTA, DRM, HDMI, standby and system services accessible. Do not grant secure settings, disable packages, install services, publish remotely or sign with a private key on the user's behalf.
- For every visual change run the debug View suite, inspect its renders, and run device instrumentation when an AVD is available. Record exact build, test and device status separately.
- Keep third-party notices and the full corresponding source when distributing a build. The manifest's application ID and the Kotlin namespace differ intentionally.

- Preserve a single local configuration. Keep provider and artwork diagnostics free of titles, complete URLs and private history exports.

- Keep backdrop placement independent of gradients. Verify the complete source and zero translation for matching 16:9 artwork. Keep League Pass regional availability distinct from event-specific broadcaster confirmation.

- Keep TV channel identities independent of user numbers and provider packages. Validate channel imports through the versioned settings transfer and never export recent viewing or consent.
- Keep numeric dispatch inside the foreground NOVA window. Keep requested channel, opened Android destination and manual playback confirmation separate.
- Require independent opt-in for manual HTTPS XMLTV. Bound compressed and expanded input, reject document types and use explicit guide IDs. Treat device tuner data as read-only.

- Bind manually confirmed live destinations to the channel and installed publisher version. Keep sanitized artwork timing, separate guide-cache budgets and per-logo notices with the build.

- Keep fresh TV catalogue entry separate from last requested/opened channel and guide position. Preserve catalogue focus through ordinary refresh.
- Keep optional observed history off by default, bounded, local and erasable. Give current publications priority, never archive playback URLs, and distinguish unknown disappearance from provider-confirmed completion. Never infer a streaming profile from provider IDs.

- Capture eligible provider observations before the home limit. Retain publisher evidence separately from presentation order, respect local deletion and exclude private history from transfer.
- Prefer the Android Home role and default-app settings. Learn programmable shortcuts only in the foreground. Keep cinematic effect and dimming independent of backdrop geometry. Report the measured window separately from the display mode.

- Compare drawing, window and compositor measurements on the device. Keep RC933B Linux scan codes distinct from app-delivered Android key codes. Require confirmation for virtual channel entry. Isolate synthetic programme shortcuts from retained provider history.

- Keep Home redirection optional and user-authorized in Android Accessibility. Its service accepts only the stock Home window, with no key events or window content. Verify repeat Home separately from native resolution, standby and boot. Keep the UHD surface probe in instrumentation. The Quality Lab opens its 3840 × 2160 patterns only on the household's request, in the foreground, and never changes the display mode.

- Keep the 123 key service separate, optional and user-authorized in Android Accessibility. Ask for key filtering only while NOVA is in front, keep the RC933B scan code 240 alone, and request no window event or content.
- Preserve the versioned settings reader and the behavior of imported Plume documents when changing NOVA’s channel backup. The pre-cleanup implementation is archived at `archive/plume-1.8`.
- Keep NOVA Discover local and optional: two household members as local labels, no provider credential, no unofficial API, no accessibility automation of provider profiles, no viewing history sent to a metadata provider, and no attribution to a member without provider confirmation or an explicit household choice. Read `docs/architecture/NOVA_DISCOVER.md`.
- Start, retarget and reverse view transitions through `NovaMotion` and keep each duration inside its `MotionRole`. Gate depth and parallax with `FxLevel`. NOVA glass never blurs and never captures the screen. Top Shelf stays optional, off by default and shows only what a provider published. Every Quality Lab figure names its provenance, and its export holds no title, address, identifier or key.
