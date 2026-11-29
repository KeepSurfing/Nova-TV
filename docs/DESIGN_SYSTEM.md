# Cinematic Obsidian

The composition fits a measured 1920 × 1080 reference window. Its 76-unit side margins, 28-unit card gaps and three 16:9 frames leave clearance for the 1.035 focus scale. It uses the system sans-serif family with a light 82-unit hero, 34-unit section headings, 25–27-unit labels and 20–23-unit metadata. The conversion uses the smaller of the two window scale factors and respects font scaling within the TV composition.

The base is obsidian with pearl text, cool secondary text and an amber editorial accent. The neutral wallpaper is a bundled original vector landscape. The alternate glass treatment adds translucent slate surfaces and a thin highlight. The hero uses a cropped backdrop with independent left and bottom scrims. Cards position platform, title and reliable progress directly on the image. An empty feed brings the dock up into the first half of the screen.

Focus uses a bright outline, scale and interruptible 160 ms easing. Hero transitions run for 260 ms, guarded by a selection generation. Both obey the reduced-motion toggle and Android's animation setting. Explicit directional links connect navigation, actions, cards and favorites. Native Views supply accessibility labels and remote clicks.

## Original artwork

Built-in ImageGen generated the following three stills for this project. All live under `app/src/debug/res/drawable-nodpi`. They ship as compressed local WebP images. The release uses the original vector neutral wallpaper.

| File | Generation brief |
| --- | --- |
| nova_meridian.webp | Photoreal cinematic landscape still from an original fictional science-fiction film Meridian. 16:9 wide. A monumental ribbed copper parabolic radio telescope in profile, open concave bowl facing left, in a windswept burnt sienna desert at sunset with layers of distant hazy mountains. Dish occupies right third, glows with burnt orange highlights and dramatic black silhouette, tiny listening station beneath it. Sky soft peach, ochre and dusty lilac, analog 35mm grain, evocative yet architecturally plausible. Left half open atmospheric negative space for a TV interface. No typography, frame, people close-up, logos or watermark. |
| nova_sounding.webp | Photorealistic 16:9 widescreen still from a fictional Nordic noir drama The Sounding. Vast arctic fjord and a solitary small red research trawler on the right, midnight cobalt and pewter fog, bright ridges of glacial mountains, dark blue water and black crystalline shore. Luxurious film lighting with visible tonal detail. Naturally composed open left side. No words, watermark or logo. |
| nova_glasshouse.webp | Cinematic landscape film still for fictional period drama Les Heures de verre. 16:9 landscape composition inside an art nouveau greenhouse in 1920s France, a woman in dark coat seen from behind toward right looking out through luminous green-gold panes, patinated metal arches, glass and natural dappled highlights, olive and amber 35mm photographic palette. Rich shadows and distinct glowing details, open left half behind text. No text or logos. |

## Phase 2 surfaces

The compact dock uses centered 16:9 application artwork. The library shares its banner, padded logo, icon and typographic fallback treatments. Long OK opens application actions. Focus scales the artwork by 1.045 over 160 ms. Library captions can follow focus or remain visible underneath. Cinema, Balanced and Compact show four, five or six library columns. For the home row, automatic density shows 3, 4 or 5 cards respectively.

The NBA page uses an original half-court line drawing, a date strip and two-column match sections. Team names flank a stable score or tipoff. The bottom line holds French viewing options. Abbreviations occupy the team artwork position until a supplied image is available. Amber marks selection, while a static red direct indicator marks current live data. The debug gallery uses synthetic scoreboards and neutral name tiles for absent streaming packages.

## Adaptive home

An explicit setting overrides density with 3–6 equal 16:9 cards. During horizontal browsing the selected title, actions and hero follow the same content ID. Portrait hero art fits against the neutral wall at the right edge. A failed card image keeps the title, source and available progress over the neutral landscape. At reference size the clock uses 38, 53 or 65 units and the date uses 25. Native TextClock follows the device language, timezone and hour cycle even when the interface language differs. Its own date View can be disabled.
