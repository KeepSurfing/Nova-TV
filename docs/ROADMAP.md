# Milestone record

## Non publié · onglet « Découvrir » : séries d’après les genres regardés

Onglet composé comme l’accueil, une rangée par genre regardé, séries de Netflix et Prime Video prises dans TMDB, rangée au focus toujours à la même place. Remplace les pages par membre : aucune liste de recommandations par profil n’est publiée. Comptes constatés sur le TCL 65C89L le 8 décembre 2026 : Netflix publie deux reprises, aucune chaîne ni aperçu ; Prime Video publie deux reprises, une chaîne et 21 aperçus, dont NOVA n’a lu ni les titres ni la nature.

Retours du foyer traités le 8 décembre : ouverture de l’onglet accélérée, rangées abaissées (seul le haut de la suivante dépasse), « Déjà vue » dans le menu d’une série, mentions TMDB et JustWatch déplacées dans les réglages.

Construction : 59 suites et 414 tests réussis, lint sans erreur ; après un dernier élargissement de la ligne des genres, seuls les tests de Découvrir ont été relancés. Sur le TCL, avec TMDB réel et des touches ADB : cinq rangées, translation dans les deux sens, menu des séries affiché sans rien choisir. Durée de traitement de la touche qui ouvre l’onglet : 350 à 414 ms avant, 176 ms à la première ouverture après un démarrage normal puis 71 à 83 ms (55 à 135 ms pour les autres onglets). L’appui long, « Déjà vue » sur de vraies données et l’ouverture de Netflix ou de Prime Video restent à essayer à la télécommande.

Animation regroupée ensuite le 8 décembre : rangée « Animation et mangas » (tout le genre Animation de TMDB), absente des autres rangées, et aucune série en double. Construction : 59 suites et 415 tests réussis, lint sans erreur. Sur le TCL, avec TMDB réel et des touches ADB : six rangées ; neuf cartes relevées dans chacune des cinq autres sans aucun dessin animé ni doublon.


## Non publié · touches Netflix, Prime Video et YouTube de la RC933B

Relevé du 9 décembre 2026 sur le TCL 65C89L, NOVA étant l’accueil : les trois touches arrivent à Android (Netflix code 4062, Prime Video 4099, YouTube `KEYCODE_BUTTON_3`, toutes en code de balayage 240), le système TCL les passe au lanceur Google TV, et Android 14 abandonne son lancement (« Background activity launch blocked », code 102) parce qu’il n’a aucune fenêtre visible. Réactiver `com.tcl.ttvs` n’y change rien ; il a été remis désactivé. Le premier relevé, le 9 décembre à 13 h 58, ne montrait qu’un appui d’application.

Service d’accessibilité facultatif `NovaAppKeys`, séparé de la touche 123 et de l’assistance Accueil : filtre de touches demandé seulement quand NOVA est devant, uniquement ces trois touches de la RC933B (fournisseur 0417, produit 0304), aucun événement de fenêtre ni contenu. L’application visée est épinglée par son paquet ; un raccourci appris dans NOVA pour la même touche la remplace, « commande native » rend la touche au système. Application absente : message visible. Page **Télécommande** : une tuile de plus, lignes d’état abaissées, trois événements du test affichés au lieu de cinq.

Menu complété le 9 décembre : quand le service est déjà actif dans Accessibilité, la tuile affiche « Service actif, option coupée » et le menu propose « Activer » sans rouvrir Accessibilité ; le menu liste les trois touches avec leur application, et chacune se teste, se change, se rend au système ou se rétablit.

Direct NBA Extra et matchs en cours : **non fait, faute de lien vérifié.** CANAL+ 5.74.0 (TCL 65C89L) déclare `mycanaltvlauncher://com.canal.android.canal/content` et `/startapp`, `tvchannels://…` et les adresses https de `www.canalplus.com` et `www.mycanal.fr`, toutes traitées par `DeepLinkActivity` ou `TvMainActivity`. Aucun format de lien vers un flux en direct n’est documenté et l’APK n’en contient pas de modèle lisible (les chemins viennent du CMS de CANAL+). Essais avec ADB, l’application épinglée par son paquet : `https://www.canalplus.com/live/` ouvre l’accueil ; `https://www.canalplus.com/live/bein-sports-1/` ouvre `TvPageActivity`, une grille des directs beIN SPORTS (pas le lecteur `TvPlayerLiveActivity`), où un OK injecté ne lance rien ; `https://www.canalplus.com/chaines/bein-sports/bein-sports-1/` et `mycanaltvlauncher://…/startapp` ouvrent seulement l’application. Décision du foyer le 9 décembre : pendant le direct, la carte NBA Extra ouvre la grille `https://www.canalplus.com/live/bein-sports-1/` (libellé « Grille des directs »), faute de lien vers le lecteur ; hors direct, elle ouvre la dernière édition, sinon la page de l’émission. Les trois autres liens ne sont pas retenus. Prime Video et League Pass : aucune source de lien par match.

Construction : 60 suites et 427 tests réussis, lint sans erreur nouvelle ; APK debug installé sur le TCL le 9 décembre, accessibilité remise à 0 par l’installation.

## Non publié · ARM32 et laboratoire d’accélération : abandonné et retiré

Chantier essayé les 7 et 8 décembre 2026 puis abandonné par le foyer : le code était déjà adapté à l’ARM32 et les effets de profondeur n’ont pas plu. Laboratoire, code natif, modèle d’essai et documents retirés ; ils restent dans l’historique Git (commits `500f11f` à `481e9d1`). Seul le gouverneur mémoire est conservé.

## 0.13.1 · corrections du mouvement des arrière-plans

Le Drift part de l’image affichée, l’effet lent et la transition directionnelle se cumulent, les réglages offrent un curseur, un interrupteur et un aperçu. Testé sur l’hôte et sur le TCL avec des touches ADB ; **à juger à l’œil et à la télécommande par le foyer**.

## 0.13.0 · écran NOVA Discover, mouvement des arrière-plans, carrousel à focus fixe

Écran Discover facultatif (Réglages → Accueil), désactivé par défaut : deux personnes saisies par le foyer, un profil Prime Video et un profil Netflix déclarés pour chacune, une page par personne scindée par fournisseur, une page Ensemble et une boîte « À attribuer ». Stockage fichier hors sauvegarde. Le même développement porte le moteur de mouvement des arrière-plans (quatre modes exclusifs, voir [architecture/BACKGROUND_MOTION.md](architecture/BACKGROUND_MOTION.md)) et le carrousel de reprise dont le focus reste à la première place, les cartes glissant dessous. Mouvement essayé et mesuré sur le TCL le 6 décembre 2026 avec des touches injectées (pas la télécommande RC933B) ; restent le jugement à l’œil et les appuis rapides à la télécommande. Restent aussi : panneaux de reprise propres à chaque fournisseur, import d’un export Netflix par l’écran, source de métadonnées pour les recommandations, vérification d’un fournisseur sur le téléviseur.

## 0.12.1 · continuité des menus, aperçu de Discover

Les menus et fiches (détails de chaîne, reprise, application) sortent de la vue choisie et y reviennent avec Retour ; le menu d’une application montre son contexte local ; aperçu synthétique de NOVA Discover dans le build de développement. Livrée le 6 décembre 2026 (voir CHANGELOG). Restent : stockage fichier de Discover, écran Discover, panneaux de reprise propres à chaque fournisseur.

## 0.12.0 · mouvement, verre, étagère, Quality Lab, fondation Discover

Coordinateur de mouvement et politique de qualité des effets, verre NOVA, profondeur au focus, continuité NBA, étagère facultative des applications favorites, NOVA Quality Lab et fondation de NOVA Discover (modèle, attribution, import, recommandations, sans écran). Livrée le 6 décembre 2026 **sans mesure de référence sur le TCL** (voir [PERFORMANCE.md](PERFORMANCE.md)). Hors de cette version : fiches de chaîne et menus en transition partagée (ce sont des boîtes de dialogue), panneau d’information local de la reprise, contexte local d’une application depuis sa bannière, stockage fichier de Discover.

## 0.10.0 · NOVA Zapping

La touche 123 ouvre une rangée cinématographique des chaînes par-dessus l’écran NOVA affiché, avec les programmes, un défilement accéléré, des sauts de cinq et le pavé en second appui. Livrée le 5 décembre 2026. La 0.10.1 corrige les saccades mesurées sur le TCL pendant la navigation ; elle y est installée. Essais faits avec des touches injectées : **la télécommande physique reste à constater**. La rangée au-dessus des autres applications n’est pas faite. [Fonctionnement](NOVA_ZAPPING.md) · [Recette](TCL_0100_VALIDATION.md) · [Galerie](visual-qa/0.10.0/README.md)

## 0.9.3 · touche 123 corrigée et appuis de l’onglet NBA

Onglet NBA : bas depuis le menu vers le premier match ; appui court vers le match ou son application, appui long vers la fiche. NOVA reconnaît le code 4056 que TCL donne à la touche et ouvre son pavé sans autorisation ; l’assistance facultative sert à éviter le message de TCL. À vérifier à la télécommande réelle. [Touche 123](REMOTE_CONTROL.md)

## 0.9.2 · touche 123

Assistance facultative pour la touche 123 de la RC933B. Sans effet à l’essai : NOVA n’acceptait pas le code que TCL lui donne.

## 0.9.1 · retours sur la 0.9.0

Fond cinéma : la plus grande image disponible remplace le fond neutre. Reprises retirées par l’éditeur : copies privées des images affichées. Favorites remises au repos dès que le focus les quitte. Logos NBA redemandés à l’entrée de la section. Touche 123 : refus établi dans l’interface système de TCL, sans lien avec les paquets désactivés ; non corrigé. [Essais](TESTING.md) · [Touche 123](REMOTE_CONTROL.md)

## 0.9.0 · soirée et tableau du jour

La version reprend la navigation de l’Accueil, conserve mieux les reprises, juge les fonds sur leur taille réelle et ajoute l’onglet Aujourd’hui : météo Open-Meteo et nuit NBA avec feuilles de match, chacune sous accord séparé. Elle est construite, testée sur l’hôte et installée sur le TCL le 5 décembre 2026. La réception sur le TCL, la mesure de performances (la 0.8.7 n’a pas été mesurée avant) et la confirmation du format des feuilles d’ESPN restent à faire. [Recette](TCL_090_VALIDATION.md) · [Galerie](visual-qa/0.9.0/README.md) · [Mesures](PERFORMANCE.md)

## 0.8.0 · navigation et réception matérielle

Les onglets s’activent au focus, les reprises disposent d’un mode cinéma et les favoris d’un halo issu de leur illustration. Le TCL accepte une couche UHD indépendante. Le rôle HOME attribué et la destination réellement lancée y divergent. Les essais de la RC933B et de l’assistance facultative sont consignés par méthode. Les essais de lecture réelle chez les diffuseurs et la cible de fluidité restent ouverts. [Résultats matériels](TCL_080_VALIDATION.md) · [Mesures](PERFORMANCE.md)

## 0.7.0 · intégration TCL et carte NBA Extra

La version livre le pavé à confirmation explicite, les raccourcis locaux, la navigation animée, la rangée continue et la carte NBA Extra facultative. La mise à jour est installée sur le TCL. Le pavé a ouvert Molotov pour 2 et 21. Les essais suivants portent sur les directs soumis à abonnement, le choix du lanceur par défaut et la disponibilité d’un lien de reprise au début de l’émission. [Réception TCL](TCL_COMPATIBILITY.md) · [NBA Extra](BROADCASTER_INTEGRATION.md)

### Demande initiale · carte NBA Extra

Proposer en option une carte permanente **NBA Extra** en première position de « Continuer à regarder ». Entre 12 h 45 et 13 h 30 (Europe/Paris), vérifier la programmation effective dans le guide ou auprès du diffuseur, y compris les décalages et annulations. Afficher le témoin LIVE uniquement pendant la diffusion confirmée. Étudier les destinations officielles CANAL+ et beIN SPORTS et vérifier si elles permettent de démarrer au début. Une ouverture sur le direct de la chaîne doit être annoncée comme telle.

En dehors de la diffusion, ouvrir le dernier replay officiel disponible, y compris l’édition précédente si celle du jour attend sa publication. Respecter les réglages anti-spoiler, les abonnements, l’authentification et les DRM. Cette demande a été enregistrée après la 0.6.0.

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
