# French NBA broadcasts

NOVA matches a French listing to an NBA game using both identified teams, their home/away roles, an explicit UTC tipoff and the event ID when supplied. A fifteen-minute start-time tolerance accommodates small schedule corrections. Postponements outside that window require a fresh listing. Stable team IDs avoid ambiguity across French and English names. Multiple qualifying services appear in the chooser, with configured services first.

## Automatic French guide, checked 29 November 2026

TV Sports publishes a competition-specific iCalendar subscription. Its direct-only NBA calendar returned HTTP 200, eight events and a declared refresh interval of six hours. NOVA downloads that calendar after consent inside the foreground NBA hub. It unfolds iCalendar lines, requires live NBA listings, identifies both teams, normalizes common French names and abbreviations, and accepts either team order within 15 minutes of ESPN tipoff. Generic listings, postponed matches, expired calendars and conflicting times cannot generate a channel. A missed request uses the last fresh valid calendar and bounds retries. [Calendar subscription](https://tv-sports.fr/calendrier) · [Publisher terms](https://tv-sports.fr/cgu) · [French NBA guide](https://tv-sports.fr/basket/nba/match-direct)

The production parsers processed nine daily ESPN responses and this French calendar in a host test. A second retrieval at 12:07 Paris time on 29 November returned HTTP 200 for all ten requests. The eight calendar events remained unchanged apart from publication timestamps. Dates below are in Europe/Paris. Edge dates cover only the available US-date responses. Five of eight listings named both teams and a supported channel. All five matched. The three generic listings supplied insufficient evidence. **Five of 59 unique ESPN games received a channel, 54 remained unresolved.**

| Paris date | ESPN games | Matched | Identified listing, local time |
| --- | ---: | ---: | --- |
| 28 Nov | 12 | 0 | No identified listing |
| 29 Nov | 8 | 0 | No identified listing |
| 30 Nov | 6 | 1 | Clippers at Golden State, 02:30, beIN SPORTS 1 |
| 1 Dec | 7 | 1 | Lakers at Houston, 01:30, beIN SPORTS 1 |
| 2 Dec | 8 | 1 | Minnesota at Portland, 05:00, beIN SPORTS 1 |
| 3 Dec | 11 | 1 | Charlotte at Boston, 01:30, beIN SPORTS 1 |
| 4 Dec | 3 | 1 | Washington at Miami, 01:30, beIN SPORTS 1 |
| 5–6 Dec | 4 | 0 | No identified listing |

BleuBlancDunk independently listed Clippers–Warriors and Lakers–Rockets on beIN at the same local times. BasketFR named beIN SPORTS 1 for Clippers–Warriors. For Minnesota–Portland, BleuBlancDunk showed 04:00, while both the captured ESPN event and the subscribed calendar indicated 05:00. Times can move. BleuBlancDunk also listed Prime Video games absent from the rolling TV Sports calendar. Treat the automatically identified channel as a dated publication, with incomplete coverage across platforms. No live stream, subscription entitlement or replay was tested. [BleuBlancDunk listings](https://www.bleublancdunk.com/diffusions) · [BasketFR game listing](https://www.basketfr.com/match/golden-state-warriors-los-angeles-clippers-2026-11-30-dzcbimz8)

The integration uses the publisher’s subscription format. beIN, CANAL+, Prime Video, NBA, BasketFR and BleuBlancDunk provide additional rights or schedule evidence for human review. A supported, free, France-specific automated event feed for all Prime games was not established. The parser can identify an explicitly named Prime channel, tested with a fixture. League Pass regional rights alone never assign a game. CANAL+ is an access app for beIN. The sports-section and general-app destinations are labeled separately. There are no bundled production event confirmations.

## Historical evidence from the 0.2 investigation on 28 November 2026

- Orlando at Washington, 22:00 UTC, ESPN 401910046. The French programme guide lists the game live on beIN SPORTS 1 at 23:00 Paris time. Another published French guide lists the same channel. CANAL+ documents access to beIN through compatible subscriptions. The bundled CANAL+ destination is its public Sport section. There was no independently tested exact beIN channel URI. [Dated French programme listing](https://tv-programme.com/basket-ball-nba-sport/washington-wizards-orlando-magic-e1178474) · [French NBA TV schedule](https://tv-sports.fr/basket/nba) · [CANAL+ beIN access](https://boutique.canalplus.com/bein-sports) · [CANAL+ Sport](https://www.canalplus.com/sport/)
- The same game appeared in the French storefront’s League Pass selection and has an exact official Prime Video event page. This offers the League Pass option through Prime Video. Entitlement and playback depend on the installed app and account. [French League Pass listings](https://www.primevideo.com/-/fr/detail/0GG0LD2NZ2UGRTQNG4L1H2TJTA?tr=fr) · [Magic–Wizards event](https://www.primevideo.com/-/fr/detail/0NDXETFQPGO0JCTQGZBZ9DOJ2S) · [NBA’s France availability](https://support.watch.nba.com/hc/fr/articles/34813181782679-League-Pass-avec-Amazon-Prime)
- Amazon France explicitly lists Milwaukee at New York and Dallas at Los Angeles for the local night of 29 November 2025. These two historical matches were previously bundled as dated Prime Video confirmations. Their records contain no replay URI. [Amazon France game calendar](https://www.aboutamazon.fr/actualites/divertissement/comment-regarder-la-nba-en-france-sur-prime-video-calendrier-2025-26)
- The NBA lists a French Prime package. CANAL+ describes beIN’s French offering. General rights announcements cannot assign an individual game. No authorized, free, season-wide machine-readable French EPG was established in this investigation. The 0.2 production app used the dated confirmations above and optional local imports. Version 0.3 removed these dated confirmations from production. All other matches show their coverage as unconfirmed. [NBA rights announcement](https://www.nba.com/news/nba-media-agreements-2024) · [CANAL+ NBA](https://boutique.canalplus.com/sport/basketball-nba) · [beIN French guide](https://www.beinsports.com/fr-fr/tv-guide)

## Local listings

In **NBA → Options NBA → Importer une grille France**, select a UTF-8 JSON array, up to 128 Ki characters and 300 records. The file is parsed atomically and replaces the previously imported set only after validation. The user selecting the file is responsible for the supplied listing evidence. The importer checks structure and official hosts locally. It does not attest to the contents of a publisher page. Source URLs and playback URLs are separate.

```json
[
  {
    "region": "FR",
    "competition": "NBA",
    "id": "401809816",
    "away": "15",
    "home": "18",
    "start": "2025-11-29T00:30:00Z",
    "service": "PRIME",
    "source": "https://www.aboutamazon.fr/actualites/divertissement/comment-regarder-la-nba-en-france-sur-prime-video-calendrier-2025-26"
  }
]
```

Use ESPN team IDs. Service values are `CANAL`, `BEIN`, `PRIME`, `PASS` (League Pass via Prime) and `NBA`. Optional fields are `channel`, `event`, `liveChannel`, `section` and `replay`. Include destinations only for the corresponding use, with official HTTPS hosts. An empty array clears the import.

The launcher constructs a new package-bound VIEW intent. For a fresh live game it tries event, live channel, sports section and then the installed official application. Before tipoff it shows details and can open the provider. For finals it tries a supplied replay or section. Stale data leads to the app itself. Unknown coverage can offer explicitly labeled application shortcuts. NOVA checks PackageManager for launchability and catches a missing or inaccessible activity. The published CANAL+ package is `com.canal.android.canal`. Neither successful authentication nor direct playback has been validated on the RED or TCL. [Publisher’s Play listing](https://play.google.com/store/apps/details?id=com.canal.android.canal)
