# Architecture

## Onglet « Découvrir » (non publié)

Voir [architecture/NOVA_DISCOVER.md](architecture/NOVA_DISCOVER.md). Section `discover` de l’en-tête (`NovaDiscoverScreen`, composée comme l’accueil : fond, texte et une rangée par genre, déplacées par `NovaMotion`). Les rangées viennent de `DiscoverRows` à partir de `NovaDiscover.watched()` (historique local, reprises et séries marquées « Déjà vue », genres du catalogue ou du cache `NovaTmdb`). Les cartes sont des cadres focalisables remplis à l’approche du focus ; `NovaDiscover.prepare` lit le catalogue à l’avance. Catalogue cherché par `NovaDiscover.refresh` (page au premier plan seulement) et lu par `DiscoverFeed`. Le formulaire du foyer et l’attribution restent sur `settings:discover`, sans effet sur l’onglet.

## Gouverneur mémoire (non publié)

`NovaMemory` réunit ce que NOVA peut reconstruire et ce qu’il rend quand Android le demande : hors écran, le cache d’images (vidé à partir de `TRIM_MEMORY_BACKGROUND`, réduit au quart avant), l’image du fond animé et les logos NBA ; au premier plan avec `onLowMemory`, le cache réduit et les logos, jamais l’image à l’écran.

## 0.13.1 : effet lent et transition cumulables

Voir [architecture/BACKGROUND_MOTION.md](architecture/BACKGROUND_MOTION.md). `BackgroundMotionChoice` lit les deux choix (et reprend l’ancien mode exclusif) ; `NovaBackdrop.motion(mode, porte, transition)` les applique, `NovaBackdrop.sharpen` remplace une image par une source plus grande sans couper la transition. `NovaSettings.backgroundMotion` porte le curseur, l’interrupteur et l’aperçu.

## 0.13.0 : mouvement des arrière-plans et carrousel à focus fixe

Voir [architecture/BACKGROUND_MOTION.md](architecture/BACKGROUND_MOTION.md). `NovaBackdrop` reçoit une caméra (pose d’échelle et de translation) pilotée par `BackgroundMotion` ; `NovaHomePage` choisit le mode, la direction et la porte du cycle de vie. Le carrousel de reprise garde le focus à la première place : `loadWindow(index)` place la carte au bord gauche de la rangée et la rangée glisse toujours (`scrollRow`), avec un espace après la dernière carte (`spanWidth`).

## 0.13.0 : écran NOVA Discover

**Entrée.** Ligne « NOVA Discover » de Réglages → Accueil, route `settings:discover`, interrupteur `discover` (désactivé par défaut, absent de `SettingsTransfer.keys`). Retour revient à la ligne de Réglages. `NovaDiscover` (activité) tient l’état ; `NovaDiscoverPage` dessine : présentation (désactivé), formulaire du foyer, puis l’écran à quatre boutons (une personne, l’autre, Ensemble, À attribuer).

**Foyer saisi, jamais écrit dans le code.** `HouseholdSetup.build` produit deux membres (`member-1`, `member-2`), un compte par fournisseur (Prime Video, Netflix) et une liaison par membre et par fournisseur, `Verification.USER_ASSERTED`, sans identifiant de profil : une étiquette ne désigne personne (`identifiesOneMember` reste faux). Un profil vide prend le prénom. Modifier un prénom garde les identifiants.

**Observation et attribution.** À chaque lecture de Home, si Discover est actif et le foyer défini, `observe` range les reprises Netflix et Prime Video dans « À attribuer » (`Attributor.observe` → `UNKNOWN`), une fois par contenu, 200 au plus. Le foyer choisit : une personne (`EXPLICIT_USER_ASSIGNMENT`), « regardé ensemble » (`SHARED_HOUSEHOLD`) ou ignorer (l’identifiant est retenu pour ne pas revenir). Une correction rend un titre à l’autre personne ou à la boîte. Aucun événement n’entre dans les données d’une personne sans ce choix.

**Séparation.** La page d’une personne lit `store.open(id)` de cette personne seule. Ensemble lit les deux, un à la fois, et ne montre que l’intersection des contenus et les titres partagés : aucun historique fusionné. Les recommandations restent vides, avec la raison.

**Fichier.** `noBackupFilesDir/discover.json` (`DiscoverFile`, version 1) : foyer, titres, données de chaque personne, boîte, ignorés, sélection. Écriture dans un fichier voisin puis renommage. Un fichier absent, illisible ou plus récent donne un état vide. « Tout effacer et désactiver » supprime le fichier. Rien dans la sauvegarde ni dans le transfert, rien d’envoyé.

## 0.12.1 : continuité des menus et aperçu de Discover

**Menus portés.** `NovaHomeActivity.menu(…, carry=true)` ouvre le panneau dans une fenêtre aussi grande que l’écran, transparente, assombrie à 45 %. `NovaCarry.between` mesure alors source et cible sur l’écran (`getLocationOnScreen`), ce qui permet de passer d’une fenêtre à l’autre. Le panneau sort de la vue qui avait le focus (`dialogReturn`) par `NovaMotion.carryIn` (identifiant `menu`, rôle SHARED) ; Retour le ramène par `reverse`, puis ferme la fenêtre ; sans source ou sans géométrie, il apparaît en fondu (rôle GLASS). Le focus revient sur la vue d’origine. Branché sur : détails d’une chaîne (tuile ou ligne du guide), menu et détails d’une carte de reprise, menu d’une application (avec son contexte local : favorite ou bibliothèque, nombre de reprises publiées). Un appui court sur une carte de reprise reprend toujours la lecture ; l’appui long garde son menu. Aucune image de la source, aucune capture : la vue d’origine reste visible sous le voile.

**Aperçu de Discover.** `DiscoverPreview` n’existe que dans le build de développement (ensemble de sources `debug` ; `release` porte une coquille vide). Interrupteur `discover_preview` (désactivé par défaut) dans « Téléviseur et diagnostics » : il ajoute l’onglet Discover aux diagnostics, qui calcule, sur deux membres et six titres synthétiques, les recommandations de chaque membre et celles d’Ensemble. Il ne lit aucun historique du téléviseur et ne montre aucune donnée réelle.

## 0.12.0 : mouvement, qualité, verre, étagère, Quality Lab et Discover

**Mouvement.** `NovaMotion` démarre, retarge, inverse et interrompt les transitions d’une vue sous un identifiant stable (`run`, `reverse`, `carryIn`, `cancel`) ; une durée appartient à un `MotionRole` (retour 80–120 ms, mise en valeur 100–150, onglets 160–200, verre 180–220, élément partagé 220–300). Sans animation autorisée, l’état final est appliqué tout de suite. Le coordinateur est `NovaHomeActivity.fx.motion`.

**Qualité.** `FxLevel` (Essential, Balanced, Spatial, Experimental) sort de `FxResolve` à partir du réglage « Qualité des effets visuels » (`fx_quality` : auto, economy, balanced, immersive), de la politique `FxPolicy` et du plafond de l’appareil (`FxCapabilities`). `NovaFx` ne mesure les trames (`FrameMetrics`) que depuis un appui de télécommande jusqu’à 2 s après le dernier : rien au repos ni en arrière-plan. Experimental n’est atteint que par le laboratoire (`fx_lab`).

**Profondeur.** `NovaStage.fxLevel` règle la levée au focus (0, 5, 8 px) et la lumière douce du niveau Spatial ; le fond neutre penche de quelques pixels avec le focus (`NovaBackdrop.parallax`, `wallMesh(lean)`), sur les images que le fond animé dessine déjà. Le fond d’un contenu ne bouge jamais.

**Verre.** `NovaGlass.drawable` (Light, Standard, Deep) : dégradé translucide, liseré et, en Spatial, lumière du haut ; aucun flou, aucune capture. Appliqué à NOVA Zapping, au pavé numérique, aux panneaux NBA, aux menus et au guide TV.

**Continuité.** `NovaCarry` calcule le départ d’une vue sur sa source ; `NovaMotion.carryIn` l’y place et l’anime sans prendre d’image de la source. Branché sur les résultats NBA → statistiques (départ de la ligne choisie, retour inversible). Les menus et fiches en boîte de dialogue sont portés depuis la 0.12.1 (voir ci-dessus).

**Étagère.** `NovaTopShelf` choisit, dans l’ordre de l’accueil, la première reprise, le prochain épisode ou le nouvel épisode d’une application favorite ; `NovaHomePage.shelfFocus` l’affiche après 200 ms de focus si `topshelf` est actif (défaut : non). Il ne touche ni `a.selected` ni le focus.

**Quality Lab.** `NovaLab` (lignes avec provenance), `NovaLabSurface` (motifs 3840 × 2160, lecteur `MediaPlayer`), `NovaLabMeter` (10 s de trames), `LabExport` (rapport sans titre, adresse ni clé), page `diag:lab-*` dans `NovaDiagnostics`.

**Discover.** Voir [NOVA_DISCOVER.md](architecture/NOVA_DISCOVER.md).

## Réglages et fonds TMDB en 0.11.0

`NovaSettings` dessine toutes les routes `settings*` en deux colonnes : les catégories à gauche, le panneau de la catégorie ciblée à droite, reconstruit sans reconstruire la page. Les anciennes routes (`settings:history`, `settings:homebutton`, `settings:youtube`, `settings:shortcuts`, `settings:zapping`) ouvrent la même page sur leur catégorie ou leur sous-panneau. `NovaPanels` ne garde que la page des applications. Les clés des préférences et le format de sauvegarde ne changent pas.

`NovaTmdb` demande les fonds sans texte après la lecture de l’accueil et ajoute `textlessHero`/`textlessCard` aux programmes après la fusion avec l’historique ; `NovaProgram.images` les place en tête, `plain()` rend le programme tel que l’éditeur le publie. `NovaArtwork` range les images TMDB dans un cache à part et n’en fait jamais de copie d’historique.

## NOVA Zapping en 0.10.0

`NovaZapping` tient les états et les touches ; `dispatchKeyEvent` le consulte avant tout le reste tant que la rangée est ouverte. `NovaZapView` est ajoutée par `overlayHost()` au-dessus de la scène : la page garde sa vue et son focus, `present()` reporte sa reconstruction, `go()`, les menus, la pause et un changement de taille retirent la rangée. Tant que la rangée est là, la page est dessinée depuis une couche graphique matérielle (0.10.1) : sans elle, la page entière était redessinée sous le voile à chaque trame. `NovaZapModel` porte les règles sans vue. La rangée lit les chaînes, le guide et les logos de `NovaLive` (`prepareGuide` ne lit que le cache) et ouvre par `NovaLive.open`, avec un retour possible depuis ses menus d’échec. [Fonctionnement et limites](NOVA_ZAPPING.md)

## Onglet NBA en 0.9.3

`NovaNbaHub` relie le bas des onglets du menu à la première carte de match ; `headerKey` n’y rétablit pas la dernière option utilisée et ramène la liste en haut. Les liens vers le haut restent ceux des rangées : filtres, jours, options, menu. Un appui court passe par `targets` : préférence d’ouverture, puis diffuseurs choisis ; le sélecteur n’apparaît que si deux applications restent en lice. Sans diffuseur identifié, League Pass est proposé. `launch` essaie les liens publiés pour l’état du match, puis l’application. La fiche ne s’ouvre qu’à l’appui long.

## Touche 123 en 0.9.3

`isNumberKey` reconnaît le code matériel 240 de la RC933B, avec le code 4056 de TCL ou sans code Android. La fenêtre la traite dans `NovaRemoteSetup` comme la commande Pavé numérique, ou selon le raccourci enregistré. `NovaNumberKey` est un service d’accessibilité facultatif, distinct de `NovaHomeRedirect`. L’activité se déclare à `onResume` et se retire à `onPause` ; le service pose alors ou retire le drapeau de filtrage des touches. La touche retenue passe par le même `dispatchKeyEvent` de la fenêtre qui a le focus ; si rien ne la prend, ou pendant le test des touches, elle suit son chemin habituel.

## Images en 0.9.1

`NovaArtwork.program` essaie les adresses d’un programme et garde la meilleure source du fond ; à défaut d’une source suffisante, il montre la plus grande obtenue. `NovaStills` tient les copies privées des images des titres que `ObservedHistory` conserve : l’historique déclare les titres à chaque écriture, et les copies des autres sont effacées. Les adresses `still:` sont ajoutées par NOVA aux seules reprises retirées et refusées si un éditeur les publie. La page d’accueil déplace les favorites avec des animateurs distincts de ceux du zoom et du halo. Depuis la 0.10.3, `NovaKeeper` reçoit la liste après chaque lecture et fait copier, une image à la fois, les titres conservés qui n’ont pas encore de copie ; l’activité l’arrête en pause. `NovaWarm` met à jour une fois par retour à l’écran les fichiers que lisent les pages NBA et Aujourd’hui ; `NovaWeather.prefetch` fait de même pour la prévision. `NovaZapping` garde hors de la fenêtre la rangée de la prochaine ouverture.

## Aujourd’hui en 0.9.0

`NovaTodayPage` est une section conservée comme les autres : elle se met à jour en place, ne reconstruit la zone météo que si une valeur affichée change, et garde le focus et le défilement. `NovaWeather` détient le consentement, la ville, un cache d’une seule prévision et les requêtes : une à la fois, rafraîchissement après 45 minutes, attente doublée après un échec (au plus une heure), délai respecté sur 429 et 503. Un tic à la minute, posé seulement pendant l’affichage, fait avancer la rangée horaire sans réseau. `NovaWeatherData` analyse la réponse Open-Meteo (`timeformat=unixtime`, changements d’heure compris) ; `NovaSkyIcon` dessine les symboles localement, avec la lune la nuit.

## Résultats de la nuit en 0.9.0

`NovaOvernight` détient la session affichée, les consentements, une requête de scoreboard à la fois et la feuille du match choisi ; il partage le cache du hub NBA et les logos (`NovaTeamLogos`). Chaque sélection prend un numéro : une réponse d’une sélection précédente est jetée. `NovaNightData` regroupe la session à l’heure de l’Est, analyse la feuille de match par clés et trie les joueurs sans en retirer. `NovaNightSection` (`NovaNightViews`) construit les cartes, la liste et le panneau, retarde l’ouverture de 120 ms, retient la réouverture après Retour et ne reconstruit une zone que si une valeur affichée change. Rien ne tourne hors de la page.

## Accueil depuis la 0.8.8

NovaHomePage lie explicitement les rangées : Bas depuis le menu et Haut depuis le dock mènent à la première reprise, Haut depuis une reprise rend l’onglet Accueil. La rangée horizontale ne défile que par NOVA, avec une seule animation à la fois. Le héros n’a que deux états, déduits du focus : le titre de la carte ciblée, sinon le message de bienvenue de NovaWelcome. Une seule tâche différée, posée tant que le message est affiché, change la salutation ; la page la retire en partant et la reprise de l’activité la recalcule.

## Entrées actives en 0.8.0

NovaHomeActivity pilote l’onglet courant et son focus. Gauche/Droite sélectionnent et affichent la page, Bas entre dans le contenu et Haut revient au menu. NovaStage déplace le contenu et son fond sous l’en-tête fixe. NovaHomePage conserve l’identité de la reprise, ajuste le défilement à la taille de toute la rangée et rend les contrôles masqués inaccessibles au focus. NovaGlow utilise un cache mémoire de 96 teintes, borné à la durée du processus. NovaLivePage conserve la page sous le pavé et actualise l’aperçu à chaque chiffre.

NovaRemoteSetup interroge séparément RoleManager et la résolution du véritable intent HOME. NovaHomeRedirect exige le choix local et la liaison Android. Son filtre accepte une seule activité de Google TV et ne demande ni touches globales ni contenu des fenêtres. La sonde NovaSurfaceProbe appartient uniquement à l’instrumentation. [Contrôles matériels](TCL_080_VALIDATION.md) Depuis la 0.8.7, quand le choix local est actif sans liaison, NovaHomeActivity affiche un message deux secondes après la reprise d’un onglet principal, une fois par processus, avec l’ouverture d’Accessibilité.

## Entrées actives en 0.7.0

NovaStage regroupe les Views de contenu dans un FrameLayout natif et conserve l’en-tête séparément. NovaHomeActivity pilote l’ordre des sections, désactive le focus sortant et libère la vue précédente à la fin ou à l’interruption de la transition. NovaHomePage utilise un HorizontalScrollView, une fenêtre de préchargement bornée, la clé de média sélectionnée et l’index de la première carte. Le quadrillage de conception 1 920 × 1 080 est converti en pixels de la fenêtre mesurée. Il n’existe pas de bitmap de page de cette taille.

NovaRemoteSetup complète le routeur de premier plan. ChannelDigits conserve le délai des touches physiques et fournit la composition explicite du pavé. NovaExtra lit les horaires XMLTV de beIN SPORTS 1 et, sur consentement spécifique, les métadonnées publiques de la page CANAL+. Le raccourci est composé pour l’affichage après la réconciliation des observations. Le rapport d’affichage distingue mode, WindowMetrics, configuration en dp, racine et dernier canevas effectivement dessiné.

## Entrées actives en 0.6.0

Le fournisseur prépare la liste admissible et les candidats dédoublonnés avant la limite d’affichage. ObservedHistory réconcilie le stockage 0.5.2 et les états courants pour la génération de lecture acceptée. Une lecture incomplète préserve les observations existantes. NovaRemoteSetup réutilise l’identité de touche de Plume au premier plan et ouvre le choix HOME par le système. NovaHardware compose les mesures locales. NovaCinema ajoute le traitement colorimétrique après NovaBackdrop, indépendamment de sa matrice. Une seule activité reste exportée. [Architecture amont auditée](UPSTREAM_AUDIT.md) · [Diagnostic](HARDWARE_DIAGNOSTICS.md)


## Entrées actives en 0.5.2

À l’ouverture de l’onglet TV, `NovaHomeActivity` initialise la page et la sélection du catalogue. Le retour depuis une sous-page TV utilise la sélection interne. `NovaLive` lit séparément la dernière chaîne demandée pour CH±. La position du guide possède ses propres champs.

`NovaProvider` normalise les données Android pendant une lecture de premier plan. Une lecture complète fournit une empreinte par ligne à `PublicationComparison`. Seul le résultat de la requête encore active peut remplacer la comparaison en mémoire. Avec l’accord de l’utilisateur, `ObservedHistory` rapproche ensuite les publications actuelles et les titres déjà observés avant de composer la rangée. Son stockage privé est indépendant du transfert de configuration. [Conservation et diagnostic](CONTINUE_WATCHING.md)

## Chemins actifs en 0.5.1

`StationLinks` reconstruit les destinations publiques permises avant la résolution Android. `NovaLive` associe le verdict au canal, au diffuseur et à sa version. Le parseur XMLTV partage le travail hors interface entre la source France et les imports, avec budgets et caches distincts. `NovaStationArt` fournit les identités locales et le contraste. `NovaArtDisk` mutualise les octets compressés entre variantes de carte et de fond. `NovaHomePage` prépare les fonds voisins dans la fenêtre de navigation. Les clés et la géométrie du média sélectionné sont conservées au rafraîchissement.


## Entrées NOVA Live · 0.5.0

`NovaHomeActivity` possède le contrôleur `NovaLive`, sélectionne `NovaLivePage` pour les routes TV et transmet les touches locales quand la fenêtre est active. Le catalogue est indexé par identifiants stables. `NovaChannels` valide les modifications, recompose les valeurs par défaut et interprète les préfixes numériques avec une horloge injectable. Les options sont dans le même fichier nova.v1 que le reste de NOVA. Le transfert de réglages versionné accepte le catalogue et ses commandes portables.

`NovaLiveGuide` lit, hors du fil d’affichage, XMLTV et les entrées tuner système. Le contrôleur garde les programmes par identifiant, sépare les consentements et annule le travail lors des changements de cycle de vie. Les pages officielles sont reconstruites depuis le registre et limitées au paquet. Une destination tuner repose sur un appariement et une activité système. Les événements diagnostiques ne quittent pas la mémoire. [Formats et limites](EPG_INTEGRATION.md) · [Destinations](CHANNEL_PROVIDER_INTEGRATION.md)


The exported entry point is `dev.plume.NovaHomeActivity` inside `dev.novatv.launcher`. Android dispatches HOME, Leanback, launcher and ALL_APPS to this component. The fork retains the Kotlin namespace so upstream code and tests stay recognizable. It uses framework Views and the existing Android Gradle module.

| Boundary | Runtime responsibility |
| --- | --- |
| NovaHomeActivity | Foreground lifecycle, package broadcasts, TV content observers, permissions, language, selection, dialogs, the five kept section pages and package-bound playback actions |
| NovaBackdrop | Measured full-window bitmap matrix, portrait composition, two-layer transition and numeric debug inspection |
| NovaViewingOptions | Event-scoped Prime package, validated regional season import, subscription evidence and regional League Pass fallback |
| NovaHeader | Mark, section tabs, status badge and clocks, built once and moved to the stage being shown |
| NovaPages | Kept section pages: the enter, leave, trim and release contract, and the stamp that decides when a hidden page is built again |
| NovaDesign, NovaHomePage, NovaPanels | Window-relative layouts, focus graph, hero and cards, app grid and settings |
| NovaProvider, NovaContent | Narrow TV Provider projections, eligible channels, nullable metadata, source-aware filtering, deterministic ranking, content deduplication and episode-offer suppression |
| NovaApps | Shared Plume activity discovery, installed labels, activity/application banners, logos, icons, safe reconstruction of ACTION_VIEW |
| NovaArtwork | Two-worker decoder, heap-budgeted 6–48 MiB bitmap LRU with destination-specific keys, in-flight request coalescing, bounded encoded images and selection checks |
| NovaNbaHub, NovaNbaController | Foreground calendar, date and focus retention, score presentation, local service/team choices and lifecycle cancellation |
| NovaNbaData, NovaNbaCache | ESPN parsing, French event matching, package-bound viewing destinations and atomic, validated scoreboard/logo cache |
| NovaDemo | Variant-specific implementation. Only debug compiles fixture records and images. |
| SharedPreferences nova.v1 | Local appearance, language, dock order, consent and bounded hashed hidden IDs |

The pre-cleanup tree is available at the local tag `archive/plume-1.8`. NovaApps owns TV activity ordering and NovaProvider validates episode display numbers. NovaNbaData holds the ESPN endpoint and date/query helpers. NovaRemoteSetup owns remote key identity. SettingsTransfer retains the versioned document codec and legacy validation used by ChannelBook, including ClockFormat validation for older imports. The production manifest registers NovaHomeActivity and the optional NovaHomeRedirect service.

The TV Provider is queried off the UI thread. A new refresh cancels the previous signal and future. A generation check prevents obsolete results from updating a new screen. Changes debounce for 180 ms. Stable content keys restore focus and selection. Missing history is never replaced by demo records in live mode.

For published Watch Next categories see [Android's publisher guide](https://developer.android.com/training/tv/discovery/watch-next-add-programs). The publishing API does not guarantee another launcher permission to read the same data.

## Version 0.3 read paths

NovaProvider negotiates optional columns only after a schema error. A successful empty read clears the row. A temporary failure can retain eligible entries in memory. A denied read clears inaccessible history. The debug diagnostic screen distinguishes raw, normalized, eligible and displayed totals. NovaHomePage requests card images only around the visible window and cancels obsolete hero work. NovaArtwork enforces consent before cache lookup, checks redirects and connected destinations, and emits sanitized image outcomes. Android.resource images use ContentResolver. All these paths run under the launcher UID.

NovaFrenchGuide uses the same bounded, atomic sports cache through a separate opt-in, worker, freshness budget and retry timer. It joins the two teams in either published order and compares UTC instants with a 15-minute tolerance. Only the foreground NBA screen can schedule further requests. Package changes, provider observers and explicit refresh converge on the same foreground reader. Read-only diagnostics and local copy are reached through Settings. [Source and evidence](BROADCASTER_INTEGRATION.md)
