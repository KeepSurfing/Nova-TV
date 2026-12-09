# NOVA Discover

> Les écrans sont venus après la fondation : le formulaire du foyer en 0.13.0, puis l’onglet « Découvrir » (voir plus bas). Le texte qui suit décrit la fondation telle qu’elle a été livrée en 0.12.0.

NOVA Discover est la couche de découverte personnalisée de NOVA pour un foyer de **deux personnes au plus**. Cette version livre la **fondation** : le modèle de données, les règles d’attribution, la capacité des fournisseurs, l’import de données exportées par l’utilisateur, le catalogue partagé, un moteur de recommandation déterministe et le mode « Ensemble ». Il n’y a **aucun écran de production** : l’accueil, la reprise de lecture, les favoris, la TV, la NBA et la météo restent communs et inchangés. Le code vit dans `app/src/main/java/dev/plume/discover/`, séparé du lanceur, et n’est relié à aucune page tant qu’un indicateur de fonctionnalité ne l’active pas.

## Ce qui est volontairement absent

- Aucun identifiant, mot de passe, cookie ou jeton de service de streaming n’est lu ni stocké.
- Aucune API non officielle, aucune automatisation d’accessibilité dans les sélecteurs de profil, aucune capture d’écran.
- Aucun nom réel de personne ni de profil : les membres sont des étiquettes locales choisies par le foyer. Les données de test sont synthétiques (`DiscoverFoundationTest`).
- Aucune clé de service dans l’APK. Une source de métadonnées (par exemple TMDB) utilise la clé du foyer, saisie sur la TV, et ne reçoit jamais d’historique ni de membre (`CatalogQuery` ne porte qu’un titre, une année, un type).
- Aucun profil de streaming n’est déduit d’un identifiant de fournisseur, d’un nom de profil, du dernier utilisateur ou d’un lancement.

## Modèle

| Élément | Rôle |
| --- | --- |
| `HouseholdMember` | Étiquette locale (jusqu’à deux) et préférences (`MemberPreferences` : genres aimés ou évités, durée maximale, langues, revisionnage). Ce n’est pas un compte. |
| `ProviderAccount` | Abonnement du foyer chez un fournisseur (territoire, formule). Un compte peut servir plusieurs membres. |
| `ProviderProfileBinding` | Lien entre un profil d’un compte et un ou deux membres. `Verification` dit d’où vient le lien : confirmé par le fournisseur, affirmé par l’utilisateur ou simple nom. Un profil partagé n’identifie aucun membre. |
| `ViewingEvent` | Un visionnage observé ou importé, avec son attribution et, jamais déduite, sa complétion. |
| `Title`, `ContentId` | Catalogue partagé : identité stable `source:type:clé`, sans aucune donnée de membre. |
| `Availability`, `Entitlement` | Où un titre se trouve et ce que le foyer peut en dire. |

## Attribution et provenance

`Attribution` est une énumération de provenances, sans score de confiance :

- `VERIFIED_PROVIDER_IDENTITY`, `EXPLICIT_USER_ASSIGNMENT`, `PROFILE_IMPORT`, `LOCAL_MEDIA_ACCOUNT` : **comptent** pour les recommandations d’un membre ;
- `INTENDED_LAUNCH`, `SHARED_HOUSEHOLD`, `UNKNOWN` : **ne comptent pas**. Un événement dont personne n’est établi propriétaire reste dans `DiscoverStore.unattributed()` et n’est jamais lu par un moteur.

Invariants imposés par le constructeur de `ViewingEvent` : un membre n’est renseigné que si l’attribution compte ; `intendedMember` n’existe que pour `INTENDED_LAUNCH` ; `completed` reste nul tant que la source ne le dit pas. Le foyer peut corriger (`reassign`, `correct`) : l’événement passe d’une partition à l’autre et change de provenance.

## Capacité des fournisseurs

`ProviderRegistry.declared()` décrit, pour Netflix, Prime Video, CANAL+, Disney+ et Jellyfin, ce que NOVA **sait** : `Support.VERIFIED` n’est attribué qu’après un essai réel sur appareil, et **aucune capacité n’est vérifiée dans cette version**. `Support.relied` n’est vrai que pour VERIFIED et USER_AUTHORIZED_IMPORT ; le reste (PARTIAL, UNVERIFIED, UNSUPPORTED, UNAVAILABLE_ON_DEVICE) ne sert jamais de fondement. Les notes de chaque déclaration disent ce qui est inconnu, par exemple que les lignes « Watch Next » ne portent pas de profil.

## Résultat de lancement

`LaunchResult` enregistre les étapes atteintes : demande, fournisseur ouvert, lien profond envoyé, sélecteur affiché, profil confirmé, lecture confirmée, progression confirmée. Le `Recorder` n’enregistre « profil confirmé » que si le fournisseur offre un lancement ciblé sur profil **vérifié**. L’événement est attribué `VERIFIED_PROVIDER_IDENTITY` seulement avec profil **et** lecture confirmés ; sinon c’est `INTENDED_LAUNCH`, qui ne compte pas.

## Import de données exportées

L’utilisateur choisit un fichier qu’il a lui-même téléchargé ; le fichier est une entrée non fiable.

- `SafeArchive` : nombre d’entrées (2 000), taille par entrée (64 Mio) et totale décompressée (128 Mio), noms sans `..`, `\`, `:` ni chemin absolu ; les entrées ignorées comptent dans le total, aucune écriture sur disque.
- `Csv` : RFC 4180 borné (200 000 lignes, 4 096 caractères par champ), guillemet non fermé refusé.
- `NetflixViewingActivity` : colonnes `Title`, `Start Time`, `Profile Name` **supposées** d’après l’export documenté, **non éprouvées sur un vrai fichier**.
- `HistoryImporter.preview` rapproche sans rien enregistrer ; deux titres égaux restent **ambigus** et le foyer tranche. `commit` est atomique, annulable, incrémental (doublon : même contenu, fournisseur, jour) et chaque événement porte l’identifiant de l’import, qui permet de le supprimer. Aucune complétion n’est déduite.

## Stockage et séparation

`DiscoverStore.open(member)` est la seule porte vers les données d’un membre ; aucun appel ne renvoie les données de deux membres. `deleteMember` n’efface que ce membre. Depuis la 0.13.0, `DiscoverFile` écrit les données dans un fichier hors sauvegarde et hors transfert de réglages ; `MemoryDiscoverStore` reste le moteur en mémoire. L’accueil, la reprise de lecture, les favoris, la TV, la NBA, la météo et les réglages d’appareil restent **partagés**.

## Catalogue et disponibilité

`CatalogStore` est partagé et sans historique. `Availabilities.entitlement` ne dit « inclus dans l’abonnement connu » que si le foyer déclare un abonnement correspondant dans ce territoire ; une apparition dans un catalogue public donne `ON_PLATFORM_ENTITLEMENT_UNVERIFIED`. Un format (UHD, Dolby Vision, Atmos) n’est affirmé que si `FormatEvidence` le dit pour **ce titre sur ce fournisseur** ; la capacité de la TV n’est pas une preuve.

## Recommandation

Moteur déterministe et explicable (`DeterministicEngine`) : composantes `genre`, `similar`, `people`, `keywords`, `availability`, `duration`, `novelty`, `quality`, pondérées (0,30 / 0,20 / 0,08 / 0,10 / 0,12 / 0,06 / 0,04 / 0,10), puis diversité par pénalité gloutonne. Il rejette en entrée l’historique d’un autre membre ou non compté (`RecommendationInput`). Les titres déjà vus, exclus ou au-delà de la durée maximale sont écartés. Chaque résultat porte une explication en français (« Parce que … ») bâtie sur ses composantes. `SemanticSimilarity` est une couture pour un futur calcul local, absent ici.

`EnsembleRecommender` (mode « Ensemble ») combine deux entrées : pondération du **minimum** (0,6) plus la moyenne, **veto** sous 0,3 pour l’un des deux, fournisseurs en commun uniquement, titres vus par les deux écartés, et une explication générique « Plaît à vous deux » qui ne nomme rien de privé. Un titre vu par un seul reste proposé et signalé `seenByOne` sans dire qui.

## NOVA Core (TrueNAS) — documenté seulement

Une future « NOVA Core » sur le serveur du foyer pourrait héberger le catalogue, des importeurs plus lourds et un calcul sémantique. Elle n’est ni écrite ni requise : le moteur de ce document fonctionne sans serveur ni réseau (test `recommendationsNeedNoServerAndNoNetwork`). Toute synchronisation devra rester locale au foyer, chiffrée, révocable et sans identifiant de streaming.

## Écran (0.13.0)

L’écran existe : facultatif, désactivé par défaut, sous Réglages → Accueil. Le foyer saisit deux prénoms et, pour chacun, un profil Prime Video et un profil Netflix (étiquettes déclarées). Chaque personne a une page scindée par fournisseur ; Ensemble montre l’intersection et les titres partagés ; « À attribuer » reçoit les reprises publiées. Le stockage est un fichier hors sauvegarde (`noBackupFilesDir/discover.json`). Détails dans [ARCHITECTURE.md](../ARCHITECTURE.md).

## Onglet « Découvrir » : séries à découvrir

**Ce qui s’affiche.** La même composition que l’accueil : la série qui a le focus occupe le fond, avec son titre et son synopsis, et le menu s’efface dès qu’une rangée a le focus. Une rangée par genre regardé (cinq au plus, quinze séries chacune, aucune répétée), le genre le plus regardé en premier ; chaque rangée nomme jusqu’à deux séries qui l’expliquent. Chaque carte porte l’image large, le titre, deux lignes de synopsis et la plateforme. La rangée au focus reste à la même place : « Bas » la fait partir vers le haut et amène la suivante, dont seuls le titre et le bord des cartes dépassent sous elle ; « Haut » la ramène. « Haut » sur la première rangée ou « Retour » rend le menu. Sans genre connu, deux listes générales (populaires, mieux notées).

**Animation et mangas.** Toute l’animation (genre « Animation » de TMDB, quel que soit le pays) a sa propre rangée, en plus des cinq autres, et n’apparaît dans aucune d’elles. Ce qui en a été regardé ne compte que pour elle et décide de sa place ; sans rien, elle ferme la page. Une série n’apparaît qu’une fois, même listée sous deux identifiants du même nom ; un dessin animé et la série en prises de vues réelles qui en est tirée restent deux séries.

L’onglet ne dépend plus des membres du foyer : il part des reprises de tout le monde. La page Réglages → Accueil → NOVA Discover (deux personnes, attribution des reprises) reste, sans effet sur lui.

**Ce qui a été regardé.** Les reprises publiées et l’historique local, lus sur le téléviseur. Le genre d’une série vient du catalogue chargé (rapprochement par le nom), ou de la réponse que TMDB a déjà donnée pour son fond sans texte : seul le genre est ajouté au cache de ces fonds, aucune demande nouvelle n’est faite pour Découvrir. Sans l’accord « Fonds sans texte », seules les séries présentes au catalogue sont reconnues.

**Déjà vue.** L’appui long propose « Déjà vue » : l’identifiant TMDB, le nom, les genres et la date sont gardés dans `discover.json` (500 au plus). La série n’est plus proposée et compte, comme une reprise, dans les genres regardés. C’est un choix du foyer, attribué à personne et jamais envoyé ; Réglages → Images et confidentialité permet de l’oublier, « Tout effacer » aussi.

**Ouverture de l’onglet.** Seules les cartes en vue sont construites, les autres à l’approche du focus. Le catalogue gardé est lu hors du fil d’affichage quand NOVA est au repos.

**Crédits.** La mention de TMDB et de JustWatch est dans Réglages, avec les choix TMDB ; l’onglet ne l’affiche pas.

**Source.** `/discover/tv` de TMDB, filtré par fournisseur (8 Netflix, 119 Prime Video), pays de l’appareil, offre par abonnement : pour chacun, deux pages populaires, une page bien notée, la première page de neuf genres fixes et celle de l’animation en japonais, vingt-six demandes. La disponibilité vient de JustWatch et ne prouve pas que la formule du foyer l’inclut.

**Consentement et envoi.** Interrupteur `discover_tmdb` (aussi sous Réglages → Images et confidentialité), distinct de celui des fonds sans texte, absent du transfert ; même clé. Une demande porte le fournisseur, le pays, la langue, des filtres fixes et la clé. Elle ne dépend pas de ce que le foyer a regardé.

**Moment et conservation.** Recherche seulement quand la page est à l’écran, si la liste a plus d’un jour ; jamais en mode privé ni en démonstration, aucune relance automatique après un échec. Fichier `noBackupFilesDir/discover-catalog.json`, gardé six mois au plus, effacé avec l’accord ou par « Tout effacer ». Images dans le cache d’images TMDB. « Pas intéressé » est gardé dans `discover.json` et se défait dans les réglages.

**Ouvrir.** NOVA n’a pas de lien vers la fiche : OK ouvre l’application et affiche le titre à chercher.

## Aperçu de développement

Aucun aperçu n’est exposé par la version de production. Le lot suivant pourra ajouter une page de laboratoire dans NOVA Quality Lab, **derrière un indicateur de fonctionnalité désactivé par défaut** et alimentée seulement de données synthétiques du jeu de sources debug.

## Tests

`DiscoverFoundationTest` (16 tests, données synthétiques) : deux membres et liens partagés ; nom de profil, lancement et dernier utilisateur n’attribuent jamais ; correction ; isolation et suppression par membre ; honnêteté des capacités ; étapes de lancement ; limites CSV et zip ; aperçu, validation, incrément, suppression et annulation d’import ; explication, exclusions, diversité, isolation entre membres ; droit d’accès contre simple listage ; Ensemble ; indépendance du serveur.

## Limites connues

Aucun fournisseur n’est vérifié sur la TV. L’export Netflix n’a pas été essayé sur un vrai fichier. La recherche de séries n’a pas été essayée avec le vrai TMDB ni sur le téléviseur. Les listes ne valent que ce que les reprises permettent de reconnaître.
