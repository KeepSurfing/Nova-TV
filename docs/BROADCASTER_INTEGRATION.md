# French NBA broadcasts

## NBA Extra · émission et replay

Le créneau attendu est 12 h 45 inclus à 13 h 30 exclu, Europe/Paris. Seul un programme nommé NBA Extra réellement en cours sur le canal XMLTV beIN.SPORTS.1.fr allume LIVE. Les heures de l’édition priment en cas de décalage. Les transitions du guide et les bornes horaires sont recalculées au premier plan. La carte ne reprend ni scores, ni vainqueurs, ni images de matchs.

**Images (0.10.2).** Deux adresses fixes, demandées seulement avec l’accord des illustrations : le logo de la page [podcast NBA Extra de beIN SPORTS](https://podcasts.beinsports.com/en/nba-extra/) (carré, original de 2000 × 2000, demandé en 800 × 800) et le plateau publié par le guide TV pour l’émission (1920 × 1080). Aucune version en 3840 × 2160 n’a été trouvée ; sur le TCL, NOVA dessine sa fenêtre en 1920 × 1080. Ces adresses ne suivent pas un changement d’habillage : si elles cessent de répondre, NOVA reprend son propre visuel. La page CANAL+ de l’émission a refusé une lecture faite depuis le PC le 5 décembre 2026 (403) ; elle n’a pas été relue par un autre moyen.

Le catalogue public CANAL+ est facultatif. NOVA privilégie la date publiée la plus récente, même s’il s’agit de la veille. Un lien d’épisode doit être officiel et associé à une date publiée. À défaut, l’action ouvre la fiche publique du magazine, puis l’application si Android refuse le lien. Le catalogue est borné à 1 Mio, réutilisé jusqu’à 24 h et consulté au plus une fois par heure d’activité utile. Aucune adresse de lecture protégée n’est enregistrée.

Sur le TCL, Android résout la fiche dans CANAL+ DeepLinkActivity. La page générale des replays beIN n’a pas de gestionnaire CANAL+ sur cet appareil. Ni la résolution Android ni l’horaire ne prouvent un démarrage depuis le début. Aucun lien officiel confirmant le Start-Over de cette émission n’a été établi. [Magazine CANAL+](https://www.canalplus.com/sport/nba-extra/h/5763519_50009) · [Replays beIN SPORTS](https://www.beinsports.com/fr-fr/replays)

## Essais TCL en 0.6.0

Sur RED, les appuis court et long, l’identification beIN/Prime et le repli League Pass ont fonctionné dans les scénarios essayés. Avec CANAL+ installé, vérifier la destination réelle pour un match identifié et distinguer l’ouverture de l’éditeur du bon canal. Vérifier score, quart-temps et horloge pendant une rencontre réellement en cours. La disponibilité régionale de League Pass et une programmation nominative restent deux preuves distinctes. [Phase F](TCL_FIRST_BOOT_VALIDATION.md)


## Action télécommande en 0.5.1

La 0.5.0 réservait l’ouverture courte au seul état en direct. Un match à venir allait systématiquement à la fiche. En 0.5.1, OK sur un match à venir ou en cours essaie le diffuseur unique ou préféré. Plusieurs offres pertinentes ouvrent le choix du diffuseur. Un appui maintenu garde la fiche. Les événements terminés et les données expirées gardent la consultation des détails. La feuille d’application absente propose Google Play si le magasin répond et une autre offre du match quand son application est installée. Les observations RED établissent l’identification de beIN, Prime et du repli League Pass. Vérifier séparément la destination effectivement ouverte dans chaque application. [Diffusion française par événement](NBA_DATA_PROVIDERS.md)


## Attribution France en 0.4.0

Le 29 novembre à 20 h 59, le propriétaire a relevé sur RED six matchs, une diffusion identifiée et cinq diffuseurs non identifiés. ESPN et TV Sports étaient opérationnels au premier plan. Le guide donnait huit émissions, dont cinq identifiables.

**Prime mondial.** Le calendrier ESPN déjà demandé fournit l’attribution du diffuseur par événement. NOVA exige une rencontre de saison régulière, un identifiant ESPN et une distribution américaine *nationale*, de type streaming, nommée exactement Prime Video. Amazon distribue ce lot de 66 rencontres en France et annonce au moins 20 affiches internationales supplémentaires. La disponibilité française de la première série est donc déduite de deux éléments distincts, l’attribution du match et le territoire du contrat. NOVA ignore les labels génériques, télévisions régionales et playoffs pour cette règle. Chaque réponse est datée, et son attribution automatique expire après six heures. [Contrat et territoires, Amazon](https://www.aboutamazon.com/news/entertainment/prime-video-nba-wnba-streaming-deal) · [Calendrier national, NBA](https://www.nba.com/news/how-to-watch-games-2026-27-season)

**Échantillon du 29 novembre.** Les parseurs de production ont traité 13 réponses ESPN datées du 27 novembre au 5 décembre, du 13 et du 18 décembre, puis du 14 et du 17 janvier. Sur 94 identifiants distincts, le guide identifie cinq matchs beIN et le lot mondial neuf matchs Prime inclus, soit 14 matchs couverts et 80 diffuseurs non identifiés. Les jours ont été choisis pour tester le guide, la Cup et les matchs européens. Cette proportion ne mesure pas la couverture de toute la saison.

| Heure ou date de Paris | Attribution testée | Vérification indépendante |
| --- | --- | --- |
| 28 novembre, 01 h et 03 h 30 | Miami à New York, Lakers à San Antonio, Prime inclus | Les deux affiches figurent au programme français de la Cup. |
| 30 novembre au 4 décembre | Clippers–Warriors, Lakers–Rockets, Wolves–Blazers, Hornets–Celtics, Wizards–Heat, beIN SPORTS 1 | Le programme français indépendant confirme les deux premières affiches et leur horaire. Pour Minnesota–Portland, il donne 04 h au lieu de 05 h dans ESPN et TV Sports. |
| 5 et 6 décembre | Quatre rencontres des quarts de finale, Prime inclus | Le diffuseur confirme les quarts en France. Le contrôle porte sur le tour, les quatre paires viennent du calendrier ESPN. |
| 19 décembre, 01 h | Clippers à Miami, Prime inclus | Attribution événementielle du lot mondial. |
| 14 et 17 janvier, 20 h et 16 h 30 | Pelicans–Spurs à Paris et Spurs–Pelicans à Manchester, Prime inclus | Les deux affiches européennes figurent au programme français. |

**Contrôle nominatif Prime.** Quatre des neuf attributions automatiques ont été recoupées individuellement dans les programmes français ci-dessous (les deux du 28 novembre et les deux de janvier). Deux affiches françaises supplémentaires, Boston à San Antonio et Toronto à Oklahoma City, ont été recoupées manuellement dans le programme français et l’offre événementielle. Soit six affiches Prime contrôlées nominativement sur ces deux parcours. Le guide français conserve la tolérance de 15 minutes. À Boston–San Antonio, la prise d’antenne précède l’entre-deux d’un quart d’heure. Un écart d’une heure entre deux publications ne justifie pas de confondre direct, magazine ou rediffusion. [Programme français et affiches](https://www.insidebasket.com/actu/nba-sur-prime-video-le-programme-complet-de-la-saison-2026-2027-en-france.html) · [Programmation française de SFR](https://actus.sfr.fr/sport/basket/nba-comment-suivre-la-saison-2026-2027_AN-202610200001.html) · [Grille française par match](https://bleublancdunk.com/diffusions)

**Complément français facultatif.** Le [calendrier à importer](nba/prime-fr-2026-27.json) contient les deux affiches régionales, les identifiants, heures UTC, provenance et destinations officielles. Dans **NBA → Options NBA → Importer une grille France**, sélectionner ce fichier. Une nouvelle importation remplace toute la saison locale, y compris les corrections et suppressions. La grille expire le 14 décembre. Un objet valide avec `events: []` la vide. Le champ `entitlement: included` atteste explicitement Prime inclus, son absence indique une offre à vérifier. `PASS` désigne le supplément League Pass via Prime. Les grilles hebdomadaires beIN et l’import classique restent indépendants. Aucune interface publique structurée de Prime France couvrant les affiches supplémentaires et précisant l’abonnement n’a été établie. Les articles et les pages commerciales servent à la vérification manuelle. Les deux liens du fichier ciblent les pages françaises de l’offre Prime. [Boston à San Antonio, fiche française Prime](https://www.primevideo.com/-/fr/region/na/detail/0JFX6HKGZP6770VQZVSP7JAT4T?jic=20%7CCgVQcmltZRIEc3ZvZA%3D%3D&tr=fr) · [Toronto à Oklahoma City, fiche française Prime](https://www.primevideo.com/-/fr/region/na/detail/0G0IEIB9VRBZVGALSQC49QCMAT?jic=20%7CCgVQcmltZRIEc3ZvZA%3D%3D&tr=fr)

**Lecture.** Pour un direct frais, OK ouvre l’unique service, ou le service préféré lorsqu’il est identifiable parmi plusieurs. Sinon, le choix présente les offres disponibles. OK long ouvre la fiche. Une rencontre à venir affiche son horaire et ses options. En France, faute d’attribution beIN ou Prime, une rencontre programmée, retardée ou en direct peut proposer « NBA League Pass · Abonnement requis » selon la règle régionale. Le paquet officiel est `com.nbaimd.gametime.nba2011`. Un lien officiel fourni et résolu précède l’ouverture de l’application. En son absence, une action volontaire peut ouvrir la fiche Play Store si elle est résolue. L’installation, le droit d’accès, l’identité de l’utilisateur et le démarrage du flux restent du ressort des applications officielles. [Restrictions NBA](https://support.watch.nba.com/hc/fr/articles/115002481154-Restrictions-du-League-Pass) · [League Pass via Prime](https://support.watch.nba.com/hc/fr/articles/34813181782679-League-Pass-avec-Amazon-Prime) · [NBA sur Android TV](https://support.watch.nba.com/hc/en-us/articles/13330473833111-Android-TV)

## Event and local-import matching

NOVA matches a French local import to an NBA game using both identified teams, their home/away roles, an explicit UTC tipoff and the event ID when supplied. A fifteen-minute start-time tolerance accommodates small schedule corrections. Postponements outside that window require a fresh listing. Stable team IDs avoid ambiguity across French and English names. Multiple qualifying services appear in the chooser, with configured services first.

## Historical 0.3 automatic French guide, checked 29 November 2026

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
