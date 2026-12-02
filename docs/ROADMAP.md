# Milestone record

## 0.6.0 · préparation finale du TCL

Base 0.5.2 au commit 97fd3d0. Cette livraison rend l’historique accessible, indépendant de la rangée visible et contrôlable par compteurs. Elle expose le rôle HOME, l’apprentissage YouTube local, l’aperçu cinéma et le diagnostic matériel. La campagne sur téléviseur précède toute décision sur le décodeur. [Réception TCL](TCL_FIRST_BOOT_VALIDATION.md) · [Vérifications de livraison](TESTING.md)


## 0.5.2 · stabilisation

La 0.5.1 livrée à `1a07afa` a obtenu 36 réussites sur 37 contrôles applicables exécutés sur RED, dont quatre directs Molotov. La 0.5.2 sépare l’ouverture de la première page TV de la mémoire de zapping. Elle compare les publications du fournisseur et permet de conserver localement des titres déjà observés, avec statut explicite, échéance et effacement. La campagne suivante porte sur les applications et le système d’origine du TCL. [Navigation](NOVA_LIVE.md) · [Protocole Prime](CONTINUE_WATCHING.md) · [Validation](TESTING.md)

## 0.5.1 · intégration télévision et reprise

Base livrée 0.5.0, commits locaux `6ad776c`, `2f7c8cd`, `b4ae7ce` et `5cd32ab`. La saisie numérique mono et multichiffre et l’ouverture de Molotov ont été observées sur RED. Cette version relie les 26 identités au guide français et aux logos locaux, ajoute les essais de destination par version d’application et prépare les fonds cinéma avant le focus. La validation du direct et du temps de première image sur la RED précède la décision de remplacement du décodeur sur TCL. [États par chaîne](CHANNEL_PROVIDER_INTEGRATION.md) · [Preuves de livraison](TESTING.md)


## 0.5.0 · NOVA Live

Le catalogue national personnalisable, les lancements bornés au diffuseur, les commandes numériques locales, le guide XMLTV et la lecture des entrées tuner sont implémentés. La suite sur hôte et la galerie couvrent l’interface Full HD/UHD. Les prochaines preuves à recueillir sont la lecture exacte chez chaque éditeur, les chaînes indispensables du foyer, les événements de la télécommande TCL et le chemin tuner avec antenne. La portée globale des touches reste suspendue à une distinction fiable entre lecture et saisie sensible chez le diffuseur. [État par chaîne](CHANNEL_PROVIDER_INTEGRATION.md) · [Validation du remplacement](DECODER_REPLACEMENT_CHECKLIST.md)


## 0.4.0 · intégration sur téléviseur

Les observations de la RED en 0.3 distinguent les deux lignes Prime accessibles, les images désormais lisibles, la sélection du profil par Prime et les zéro lignes Netflix. La 0.4 ajoute la trace de lecture, le comptage facultatif des aperçus Netflix, l’attribution NBA Prime par événement, l’import français daté et le repli régional League Pass. Le fond de l’accueil remplit maintenant la fenêtre et suit le focus réel. La vérification des destinations et du cadrage physique sur RED, puis de la surface UHD sur TCL, reste ouverte. [Validation de la livraison](TESTING.md)

## First milestone · 0.1.0 historical baseline

| Phase | Implemented or observed | Open work |
| --- | --- | --- |
| 0 · Baseline | Clean fork identified at b911f064, upstream documentation and code audited, APK built and 311 JVM tests run | Device baseline for startup, frames, idle CPU and memory |
| 1 · Foundation | Distinct application ID, GPL continuity, manual updates, local default art, release isolation and first-use French UI | Broader upstream personalization migration |
| 2 · Cinematic home | Native hero, three synchronized 16:9 cards, local actions, favorites, empty/denied states, reduced motion, glass and obsidian, original debug artwork, host render suite | Device screenshots and remote feel on an accelerated television AVD |
| 3 · Continue watching | Watch Next and continue channels, nullable progress, source-aware ranking, package-bound playback, lifecycle refresh, hide/restore | Publisher-specific validation, optional next-episode grouping, deeper provider diagnostics |
| 4 · Navigation and settings | Focus links and restoration, app grid, pin/unpin/move to first, clock, language, accessibility-friendly TV focus | Categories, search, richer order editing, custom art, portable versioned backup, local folders/video, safe remote remapping and optional accessibility |
| 5 · NBA | Score-free local demo fixtures, device-zone times and CANAL+ shortcut | User-consented schedule source, freshness/backoff, favorite teams and verified broadcaster details |
| 6 · Hardening | Regression tests, host render inspection, restricted manifest, bounded image decoder, package-only installation and recovery | Longer device navigation, process and network stress, on-device performance |
| 7 · TCL | Hardware checklist prepared | All physical testing pending delivery |

## Premium application and NBA milestone · 0.2.0

The app library, Watch Next episode transitions, optional live ESPN scoreboard, French event mapping, cached team art, local sports preferences and resolution-aware native Views now ship together. See [test evidence](TESTING.md), [source coverage](NBA_DATA_PROVIDERS.md) and [display measurements](PERFORMANCE.md).

The next device checks are the RED Connect TV V3 update, real publisher next episodes, real broadcaster app landing and persistent focus. Repeat on the TCL after delivery and record output mode separately from the UI window. Broader automated French listings depend on an authorized event-level feed.

## Real-world integration · 0.3.0

Shipped the adaptive media row, clock/date, provider-compatible projections, publisher image retries, foreground French calendar, automatic event matching and five remote-accessible diagnostic views. The single local configuration accepts entries from every visible streaming profile. The official app handles profile choice. Future devices or publishers can be evaluated with the same diagnostics. The outstanding hardware checks are the Netflix raw counts, Prime Video images and official playback destinations on RED, followed by the TCL display and performance measurements. [Provider investigation](CONTINUE_WATCHING.md) · [French coverage](BROADCASTER_INTEGRATION.md)
