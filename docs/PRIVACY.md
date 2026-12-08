# Privacy

## Hardware acceleration lab

A normal build computes synthetic data only: it reads no picture, title or viewing history and uses no network. A build that carries the depth model can also run a depth model on one photo that the owner copies into NOVA's `nova-depth` folder; it reads no other picture, uses no network, and writes the resized photo and its depth map in that folder, where they stay until the owner deletes them. Its results stay on the TV, outside backups and settings transfer. The JSON and CSV export, written on request, carries the firmware build fingerprint, which is the same on every TV with that firmware. It carries no serial number, Android ID, address or account.

## NOVA 0.12.0 : étagère, Quality Lab, Discover

**Contenu contextuel des applications favorites.** Désactivé par défaut. Il n’utilise que les reprises que les applications ont publiées ou que l’historique local a observées, déjà présentes sur l’accueil. Rien n’est demandé à un service, rien n’est inventé, aucun nouveau consentement réseau n’est nécessaire ; les images suivent le consentement existant aux illustrations.

**NOVA Quality Lab.** Les motifs et le lecteur de diagnostic s’ouvrent à la demande, au premier plan. Le lecteur lit un fichier que le foyer choisit ; aucune adresse n’est ouverte. Aucune mesure de débit n’envoie quoi que ce soit sur Internet. Le rapport (copié ou écrit dans `Android/data/dev.novatv.launcher/files/nova-quality-lab.txt`) ne contient ni titre, ni adresse, ni identifiant, ni clé : il est nettoyé avant écriture et un test le vérifie. Le fichier n’est pas sauvegardé par NOVA ; l’effacer est à la main.

**NOVA Discover.** Fondation sans écran : aucune donnée n’est lue, stockée ni envoyée. Les règles de séparation sont dans [NOVA_DISCOVER.md](architecture/NOVA_DISCOVER.md).

## Fonds sans texte TMDB en 0.11.0

Désactivés par défaut, avec leur propre consentement et la clé ou le jeton TMDB du propriétaire, saisi sur le téléviseur (**Réglages → Images et confidentialité**). NOVA envoie alors à `api.themoviedb.org` le titre des films et séries proposés sur l’accueil et la langue de l’interface ; ni numéro d’épisode, ni progression, ni historique, ni identifiant d’application. Les titres des vidéos de YouTube et de Twitch ne sont pas envoyés. TMDB reçoit l’adresse IP et peut relier ces demandes au compte auquel appartient la clé. Les images viennent de `image.tmdb.org`.

La clé est gardée dans un fichier de préférences distinct, hors des sauvegardes Android et de l’export des réglages ; elle n’est jamais réaffichée, ni écrite dans un diagnostic. Un jeton voyage dans un en-tête ; une clé à 32 caractères ne peut voyager que dans l’adresse de la requête, chiffrée par HTTPS. Sur le disque, un titre n’est qu’une empreinte à côté du chemin de son image (200 au plus). Retirer le consentement efface ces réponses et les images. **Effacer la clé** arrête les demandes. Le mode privé et l’effacement de tout l’historique effacent aussi les réponses.

Seul un titre identique est accepté ; entre plusieurs œuvres de même nom, l’une doit être nettement plus connue, sinon l’image de l’éditeur reste. Un appui long sur une carte permet de revenir à l’image de l’éditeur. Les copies gardées par l’historique restent celles de l’éditeur.

Ce produit utilise l’API TMDB sans être approuvé ni certifié par TMDB. L’usage gratuit de l’API est réservé à un usage non commercial.

## NOVA Zapping en 0.10.0

La rangée n’ajoute ni permission, ni domaine réseau, ni service. Elle lit le guide, les logos et les chaînes déjà présents ; la navigation ne déclenche aucun téléchargement. L’écran affiché derrière n’est ni capturé ni copié. NOVA garde localement l’identifiant de la dernière chaîne sélectionnée dans la rangée ; **Effacer l’historique** des chaînes le supprime. Il n’est ni exporté ni transmis, comme les réglages de la rangée.

## Résultats et statistiques NBA en 0.9.0

Les résultats de la nuit utilisent le consentement ESPN existant : calendrier, scores et logos, quand la page **Aujourd’hui** ou NBA est affichée. Les statistiques d’un match demandent un second consentement, désactivé par défaut, depuis le panneau du match ou les réglages NBA. NOVA envoie alors à `site.api.espn.com` le numéro du match regardé ; ESPN reçoit l’adresse IP. Rien sur vos favoris, vos abonnements ou votre historique n’est transmis. La désactivation efface les feuilles de match en cache. Ce consentement ne figure pas dans les sauvegardes exportées. La source n’est ni documentée ni garantie, et les conditions de Disney limitent l’accès automatisé (voir `NBA_DATA_PROVIDERS.md`).

La 0.9.0 affiche les scores : elle désactive une fois la protection anti-spoiler et active les scores en direct et finaux. Aucun autre réglage ne change, et la protection peut être réactivée.

## Données préparées à l’avance en 0.10.3

À la demande du propriétaire, les données des pages **NBA** et **Aujourd’hui** n’attendent plus l’ouverture de ces pages. Quatre secondes après son retour à l’écran, et seulement si sa fenêtre a le focus, NOVA met à jour une fois : le calendrier et les scores ESPN (consentement ESPN), le calendrier français des diffusions (consentement du guide TV NBA) et la prévision (consentement météo). Seul ce qui est plus ancien que ce que la page accepterait est redemandé. Il n’y a ni minuterie, ni service, ni tâche quand NOVA n’est pas à l’écran. Les feuilles de match et les logos d’équipes restent demandés à l’affichage. Les accords donnés avant la 0.10.3 couvrent désormais ces demandes ; retirer un accord les arrête.

La rangée de NOVA Zapping est aussi construite à l’avance : avec l’accord des illustrations, les logos des chaînes proches peuvent être demandés avant le premier appui sur **123**.

## Météo en 0.9.0

La météo est désactivée tant que son consentement propre n’est pas donné, dans l’onglet **Aujourd’hui** ou dans **Réglages → Météo**. Après accord, et seulement quand NOVA est à l’écran (avant la 0.10.3 : quand la page était affichée), NOVA interroge `api.open-meteo.com` avec les coordonnées de la ville choisie, arrondies à deux décimales, et son fuseau. La recherche d’une ville envoie le texte saisi à `geocoding-api.open-meteo.com`. Open-Meteo (OpenMeteo GmbH, Suisse) reçoit l’adresse IP et indique conserver ses journaux 90 jours sans les partager. NOVA ne demande aucune localisation Android, n’utilise ni compte ni clé, et n’ajoute ni identifiant ni titre aux requêtes (`User-Agent` générique `NOVA-TV/` suivi du numéro de version).

Une seule prévision est gardée dans le cache de l’application. La désactivation l’efface. Le consentement et la ville ne figurent pas dans les sauvegardes exportées. Usage gratuit non commercial, données sous licence CC BY 4.0, mention « Open-Meteo.com » affichée avec les données ; les villes proviennent de la base GeoNames. Limites publiées : moins de 10 000 appels par jour ; aucune garantie de disponibilité.

### Domaines contactés par NOVA, et seulement après le consentement correspondant

Toutes les requêtes sont en HTTPS, faites au premier plan, sans compte ni clé, sauf TMDB avec la clé que le propriétaire saisit lui-même. Chaque hôte voit l’adresse IP. Cette liste sert aussi au diagnostic d’un filtrage comme Pi-hole : NOVA ne le contourne pas.

| Domaine | Fonction et données envoyées | Fréquence | Cache | En cas d’échec | Mention | Consentement |
|---|---|---|---|---|---|---|
| `api.open-meteo.com` | prévision : coordonnées arrondies de la ville, fuseau | page affichée ou retour de NOVA à l’écran, au plus toutes les 45 min | une prévision | dernière prévision datée ; attente doublée jusqu’à 1 h, 15 min au moins sur 429 ou 503 | « Open-Meteo.com · CC BY 4.0 » | Météo |
| `geocoding-api.open-meteo.com` | recherche d’une ville : texte saisi | à la demande | aucun | message | GeoNames | Météo |
| `site.api.espn.com` | calendrier et scores : date | page NBA ou Aujourd’hui affichée : 25 à 30 s en direct, 1 min avant un match, 10 min puis 6 h ; une mise à jour au retour de NOVA à l’écran si les données sont périmées | une réponse par jour | données datées, attente doublée | « ESPN » | ESPN |
| `site.api.espn.com` | feuille de match : numéro du match | un match ciblé : 30 s en direct, puis 5 min, 1 h, 1 jour | 20 en mémoire, cache disque effacé au retrait | données datées ou « indisponible » | « Statistiques ESPN » | Statistiques NBA |
| `a.espncdn.com` | logos d’équipes | à l’affichage, relus après 30 jours | disque et mémoire bornés | abréviation dessinée par NOVA | aucune licence accordée sur les marques | ESPN |
| `tv-sports.fr` | calendrier des diffusions en France | page NBA ou retour de NOVA à l’écran, toutes les 6 h | dernier calendrier | diffuseur inconnu | source citée dans le rapport d’intégration | Guide TV NBA |
| `epgshare01.online` ou l’adresse XMLTV saisie | programme des chaînes | onglet TV, guide de plus de 24 h, au plus une fois par heure | un guide | guide signalé ancien, abandonné après 48 h | voir `EPG_INTEGRATION.md` | Guide TV |
| `www.canalplus.com` | page publique de NBA Extra | au plus une fois par heure | dernière information | carte sans horaire confirmé | aucune | Catalogue CANAL+ |
| `artworks.360.audion.fm` | logo de NBA Extra, adresse fixe de la page podcast beIN SPORTS (800 × 800) | carte NBA Extra affichée | cache des illustrations, 24 h | visuel dessiné par NOVA | marques beIN SPORTS et NBA, aucune licence accordée | Illustrations |
| `static-cdn.tv.sfr.net` | plateau de NBA Extra, adresse fixe d’une image du guide TV (1920 × 1080) | fond de la carte NBA Extra, préparé avec les cartes voisines | cache des illustrations, 24 h | visuel dessiné par NOVA | image de la chaîne, aucune licence accordée | Illustrations |
| `api.themoviedb.org` | titre d’un film ou d’une série de l’accueil, langue ; clé ou jeton du propriétaire | après la lecture de l’accueil, NOVA à l’écran ; un titre trouvé est redemandé après 30 jours, un titre sans image après 7 | empreintes et chemins d’images, 200 titres | image de l’éditeur ; 15 min d’attente, arrêt si la clé est refusée | mention TMDB dans les réglages | Fonds TMDB |
| `image.tmdb.org` | images trouvées | à l’affichage, relues après 30 jours | disque 96 Mio et mémoire bornés | image de l’éditeur | mention TMDB | Fonds TMDB |
| hôtes des images publiées par les éditeurs | illustrations, à l’adresse fournie par l’éditeur | à l’affichage ; pour les titres conservés par l’historique, dès leur lecture à l’écran de NOVA | disque et mémoire bornés | fond neutre | marques des éditeurs | Illustrations |

Les liens vers Molotov, TF1+, M6+, Netflix, Prime Video, la NBA, ESPN ou Open-Meteo ne sont ouverts que sur votre demande, dans l’application concernée.

Pages consultées le 5 décembre 2026 pour la météo : <https://open-meteo.com/en/terms>, <https://open-meteo.com/en/licence>, <https://open-meteo.com/en/pricing>, <https://open-meteo.com/en/docs>, <https://open-meteo.com/en/docs/geocoding-api>. Pour les restrictions d’accès automatisé : les conditions d’utilisation de Disney (<https://disneytermsofuse.com>).

## Touche 123 en 0.9.2 et 0.9.3

Depuis la 0.9.3, la touche ouvre le pavé sans autorisation ; l’assistance ne sert qu’à éviter le message de TCL. L’assistance facultative **Touche 123 NOVA** est désactivée par défaut et s’autorise dans l’Accessibilité d’Android. Android la présente comme un service capable d’observer les touches. NOVA ne demande ce filtrage que lorsque son écran est au premier plan, ne retient que la touche 123 et laisse passer les autres sans les lire, les compter ni les enregistrer. Elle ne lit aucun écran et n’envoie rien. La désactiver dans NOVA ou dans Android arrête le filtrage.

## Copies de toutes les reprises en 0.10.3

Avec l’accord des illustrations et l’historique activé, NOVA demande aussi les images des titres conservés dont la carte n’a pas encore été affichée, aux adresses publiées par l’éditeur. Ces demandes ont lieu seulement pendant que NOVA est à l’écran, une à la fois, et ne sont pas répétées avant 15 minutes après un échec. L’hôte de l’éditeur peut donc recevoir une demande pour une image que vous n’avez pas vue. La demande ne porte que l’adresse publiée. Retirer l’accord ou désactiver l’historique arrête ces demandes.

## Copies d’images des reprises en 0.9.1

Quand l’historique facultatif est activé, NOVA enregistre sur le téléviseur une copie des images qu’elle a affichées pour les titres conservés. Les fichiers portent des empreintes, sans titre ni adresse, dans le stockage privé exclu des sauvegardes, avec un plafond de 48 Mio. Retirer un titre, effacer ou désactiver l’historique, ou retirer l’accord des illustrations efface les copies correspondantes. Elles ne quittent jamais le téléviseur et ne figurent dans aucun export. La 0.9.1 n’ajoutait aucune requête.

## Reprises conservées en 0.9.0

L’historique reste facultatif, local, borné et effaçable. Il conserve désormais le titre d’épisode, la date de première observation, le type de reprise et, lorsqu’elles ne portent ni paramètre, ni signature, ni jeton, les adresses HTTPS des images publiées. L’affichage de ces images demande toujours le consentement des illustrations. Un identifiant de contenu lu dans un lien de l’éditeur n’est gardé que sous forme d’empreinte ; le lien de lecture n’est jamais enregistré.

## Assistance Accueil facultative en 0.8.0

Cette fonction est désactivée à la première installation. Après activation dans NOVA et confirmation dans Accessibilité, Android lui signale les changements de fenêtre du seul paquet Google TV. NOVA vérifie le nom de l’activité d’accueil, l’état de l’écran, la fin de la configuration et le verrouillage. Le service ne lit aucun contenu de fenêtre, ne sollicite aucune touche, ne conserve aucun historique de navigation et n’émet aucune requête réseau. **Rétablir l’accueil d’origine** désarme la redirection. L’autorisation Android se révoque indépendamment dans Accessibilité. [Récupération](RECOVERY.md)

## Conservation consentie en 0.6.0

L’historique privé est désactivé à la première installation. Il peut mélanger les titres publiés par plusieurs profils et les rend visibles au foyer. Les deux quotas (durée et nombre) sont indépendants du nombre de cartes à l’écran. Le stockage conserve le paquet, les empreintes de contenu/série, le titre, la saison, l’épisode, l’état de dernière offre, la position/durée connues et les dates. Il peut retenir une ressource d’illustration locale de l’éditeur et un identifiant public de catalogue strictement reconnu. Il n’enregistre aucune URL de lecture ni adresse d’image réseau. Les marqueurs de retrait, bornés et expirables, contiennent uniquement les informations nécessaires pour reconnaître une nouvelle progression. Effacement, révocation, mode privé ou désinstallation entraînent le nettoyage correspondant. Les transferts de configuration et les sauvegardes système excluent les données personnelles. [Commandes et rétention](CONTINUE_WATCHING.md)

Le diagnostic matériel se lit sur l’appareil. Le banc de trames dure cinq secondes et s’arrête à la sortie de l’écran. La télécommande n’observe que les touches TV prévues pendant un test explicite au premier plan. Le rôle d’accueil est un choix Android. La sélection des fonds est locale à NOVA.


## Mémoire locale des reprises en 0.5.2

L’option « Reprises précédemment détectées » demande une activation sur ce téléviseur et démarre désactivée. Un fichier de préférences privé contient jusqu’à 48 observations pendant 7, 14 ou 30 jours. Seuls le paquet éditeur, le titre, les numéros d’épisode disponibles, la date et les empreintes des identifiants de contenu et de série sont conservés. Une ancienne suggestion ouvre l’application officielle si le fournisseur n’a plus de destination actuelle. Le cache d’images de 32 Mio reste indépendant.

Un appui long retire une observation. Effacer l’historique supprime les titres locaux et laisse le choix de conservation actif. Désactiver supprime les titres et arrête l’enregistrement. La perte d’autorisation ou le mode privé efface les observations. Les applications désinstallées sont retirées au signal Android ou au contrôle suivant des paquets. Les sauvegardes Android et le transfert de configuration excluent les observations. Le diagnostic de comparaison montre des nombres et des noms de paquets. Les numéros de ligne servent à observer des changements de publication, sans attribution à un profil.

## Guide, images et observations locales en 0.5.1

Activer le guide France autorise une requête HTTPS vers EPGShare au premier plan. Le serveur reçoit l’adresse IP du téléviseur. Ce choix est indépendant des images éditeur et des sources NBA. Les caches XMLTV et images sont privés à Android. Les fichiers d’images compressées utilisent des clés hachées par paquet et adresse. Durée de validité de 24 h, limite de 72 fichiers et de 32 Mio. Désactiver les images réseau déclenche la purge de leur cache. Les diagnostics d’image montrent dimensions, source et durées. Le verdict d’un test de chaîne et sa date sont conservés sur l’appareil avec la version de l’application. La sauvegarde du catalogue exclut observations, consentements et dernières sélections. [Conditions du guide](EPG_INTEGRATION.md)


## Télévision, télécommande et guide

Les choix de chaînes, trois derniers identifiants (demande, ouverture, confirmation manuelle), favoris et options sont stockés localement. Le diagnostic des touches exige un démarrage explicite et ne conserve que les touches TV en mémoire le temps du test. Aucune observation d’une application tierce. Le menu Télévision permet d’effacer les dernières sélections. La sauvegarde choisie par l’utilisateur exclut ces sélections, les événements, l’URL du guide, les consentements et les autorisations de lecture des logos.

Le guide de chaînes n’effectue aucune requête réseau par défaut. Un fichier local ou un téléchargement HTTPS expressément autorisé est nécessaire pour XMLTV. Le fournisseur HTTPS voit l’IP de la requête manuelle. Déconnecter retire son autorisation et son adresse. Une action distincte efface le cache. Le fournisseur TV système est lu au premier plan avec les droits déjà disponibles. [Détails et durée du cache](EPG_INTEGRATION.md)


## Diagnostics et diffusion en 0.4

La dernière tentative de lecture reste en mémoire avec l’heure, le paquet, l’action, la famille d’URI et le résultat Android. Le diagnostic omet le chemin, les paramètres, les jetons, les identifiants de contenu et les titres. Les variables de cadrage ne contiennent que dimensions et état. Le diagnostic Netflix compte sur demande les lignes selon leur propriétaire, sans conserver l’historique ni accéder aux sessions protégées. Les règles France utilisent une région de programmation déclarée. L’attribution mondiale Prime réutilise la réponse ESPN déjà autorisée. L’import de saison est local et volontaire. Ouvrir la boutique pour une application absente demande une action distincte.

The default launcher performs no Internet requests. It needs no account or backend. Android's TV Provider and package manager supply local listings, launch intents, optional progress and artwork. Android may restrict listings or publishers may publish nothing. The clock and local network-state indicator work without connecting to a service.

Settings → Privacy → Movie and series artwork grants consent to fetch an image URL supplied by an app. A request discloses the device IP and the requested image to its host, which may identify the program. Requests use HTTPS, short timeouts, a 6 MiB encoded limit and at most three individually checked HTTPS redirects. Local publisher-owned content URIs can load without this option. Image data and complete URLs remain in memory. NOVA never submits title searches or sends a list of viewing history.

Android does not consistently expose streaming profile identity. The launcher shows the records made visible to the current Android user and cannot establish which Netflix profile owns a record. Hide viewing history skips the query and clears artwork. Locally hidden records use bounded SHA-256 keys. Restore hidden programs clears that set. Local hidden IDs are not anonymous to someone who already knows possible titles. The app maintains no per-title playback activity log and opts out of Android cloud backup. Android 12+ extraction rules explicitly exclude preferences from cloud and device transfers.

Default system launcher selection remains under Android control. This milestone declares no accessibility service, notification listener, installer permission, overlay or secure-settings permission. The NBA hub offers independent consent for ESPN schedules and team images, and for the TV Sports France calendar. Score notifications, geolocation, updates, enrichment, wallpaper downloads and LAN uploads have no registered runtime entry.

NBA network access starts from its own opt-in. ESPN receives the requested league/date and the client IP. Its image CDN receives the requested team image. Favorite teams, service selections, TV Provider history and local broadcast mappings stay on device. Freshness timestamps and public sports responses are cached in the app cache. Disable access in NBA options. Clearing NOVA’s cache through Android removes sports files. A chosen application illustration uses a persisted, read-only Android document grant. Replacing or restoring the illustration releases the unused grant.

The guide request discloses the client IP and the public NBA calendar to TV Sports. It does not include the focused game, team favorites or viewing history. Its six-hour cache lives in the app cache. Publisher images use an in-memory LRU and a short failed-request cache. The diagnostics display protocol, publisher package, fields present and result categories. The user can copy the displayed report locally. The production app omits the debug package inventory and hardware model detail.

## Depth of the selected card

In a build that carries the depth model, NOVA parts the picture of the focused resume card into planes. It reads only the pictures its cards already show (the focused one and the next two), only while Home is in front, and computes on the TV in a separate process. Nothing is sent and nothing is downloaded. That process receives 256 × 256 pixels, with no title, address or identifier. The resulting depth maps are kept in NOVA's cache, at most 64, under names made from the pixels and the model. Turning the setting off, or withdrawing publisher artwork, erases them. They are outside backups, settings transfer and diagnostics.
