# French NBA broadcasts

NOVA matches a French listing to an NBA game using both identified teams, their home/away roles, an explicit UTC tipoff and the event ID when supplied. A fifteen-minute start-time tolerance accommodates small schedule corrections. Postponements outside that window require a fresh listing. Stable team IDs avoid ambiguity across French and English names. Multiple qualifying services appear in the chooser, with configured services first.

## Evidence on 28 November 2026

- Orlando at Washington, 22:00 UTC, ESPN 401910046. The French programme guide lists the game live on beIN SPORTS 1 at 23:00 Paris time. Another published French guide lists the same channel. CANAL+ documents access to beIN through compatible subscriptions. The bundled CANAL+ destination is its public Sport section. There was no independently tested exact beIN channel URI. [Dated French programme listing](https://tv-programme.com/basket-ball-nba-sport/washington-wizards-orlando-magic-e1178474) · [French NBA TV schedule](https://tv-sports.fr/basket/nba) · [CANAL+ beIN access](https://boutique.canalplus.com/bein-sports) · [CANAL+ Sport](https://www.canalplus.com/sport/)
- The same game appeared in the French storefront’s League Pass selection and has an exact official Prime Video event page. This offers the League Pass option through Prime Video. Entitlement and playback depend on the installed app and account. [French League Pass listings](https://www.primevideo.com/-/fr/detail/0GG0LD2NZ2UGRTQNG4L1H2TJTA?tr=fr) · [Magic–Wizards event](https://www.primevideo.com/-/fr/detail/0NDXETFQPGO0JCTQGZBZ9DOJ2S) · [NBA’s France availability](https://support.watch.nba.com/hc/fr/articles/34813181782679-League-Pass-avec-Amazon-Prime)
- Amazon France explicitly lists Milwaukee at New York and Dallas at Los Angeles for the local night of 29 November 2025. These two historical matches are included as dated Prime Video confirmations. Their records contain no replay URI. [Amazon France game calendar](https://www.aboutamazon.fr/actualites/divertissement/comment-regarder-la-nba-en-france-sur-prime-video-calendrier-2025-26)
- The NBA lists a French Prime package. CANAL+ describes beIN’s French offering. General rights announcements cannot assign an individual game. No authorized, free, season-wide machine-readable French EPG was established in this investigation. The production app uses the dated confirmations above and optional local imports. All other matches show their coverage as unconfirmed. [NBA rights announcement](https://www.nba.com/news/nba-media-agreements-2024) · [CANAL+ NBA](https://boutique.canalplus.com/sport/basketball-nba) · [beIN French guide](https://www.beinsports.com/fr-fr/tv-guide)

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
