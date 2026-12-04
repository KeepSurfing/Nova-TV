# NOVA TV 0.8.0 sur le TCL 65C89L

Le téléviseur de réception utilise Android 14 (API 34), le micrologiciel `V8-0015T01-LF1V087`, l’utilisateur Android 0 et la télécommande Bluetooth RC933B. La sortie active mesure 3 840 × 2 160 à 60 Hz. Les essais distinguent la télécommande tenue en main, les commandes injectées au niveau Android et les événements adressés directement à la fenêtre. Les captures contenant les données personnelles du foyer restent locales.

## Télécommande physique 123

Le périphérique `BT_RC933B_B1 Consumer Control` (identifiants fabricant/produit Bluetooth `0417:0304`, identifiant lecteur 10, `/dev/input/event6` pendant cet essai) émet l’usage HID `0x000c0052` et le code Linux `EV_KEY 240`. Les identifiants de périphérique peuvent changer au démarrage. Chacun des cinq appuis comportait un enfoncement et un relâchement. Aucun auto-repeat observé sur ces appuis courts.

| Application au premier plan | Appui physique | Écran observé |
| --- | ---: | --- |
| NOVA, test des touches ouvert | 241 ms | Le TCL affiche « La télécommande virtuelle n’est pas disponible pour cette page ». La fenêtre NOVA reste au premier plan et indique « Aucun événement exploitable reçu ». |
| Google TV | 202 ms | Même message, confirmé sur le téléviseur. |
| Application TV du TCL | 191 ms | Le pavé TCL apparaît, confirmé sur le téléviseur. |
| Molotov | 202 ms | Signal Linux confirmé. Le pavé de l’essai précédent restait affiché. Résultat visuel indéterminé. |
| YouTube | 203 ms | Signal Linux confirmé. Résultat visuel indéterminé pour la même raison. |

Le fichier actif `Vendor_0417_Product_0304.kl` ne mappe ni cet usage ni le scan 240 à une touche Android. Les ressources de `com.android.systemui` contiennent le message exact. Le service `com.tcl.keyhelp.virtualkey.KeysService` de ce paquet déclare l’action `com.tcl.virtualkey.SHOW_WINDOW`. Ses traces d’activation coïncident avec les appuis dans l’application TV et les essais suivants. Ces éléments localisent le traitement dans l’interface TCL. Ils n’identifient pas l’instruction précise qui affiche le message dans NOVA. Aucun contrat public permettant à NOVA de recevoir cet événement n’a été établi. L’assistance Home n’écoute aucune touche.

Si un appareil transmet effectivement le scan 240 comme touche inconnue depuis cette RC933B, NOVA le reconnaît dans sa fenêtre au premier plan. Le code Android TV_NUMBER_ENTRY (234) injecté ouvre le pavé NOVA. **TV → Pavé numérique** reste accessible avec la télécommande du TCL. Saisir de 1 à 3 chiffres, puis utiliser OK à l’écran. Retour retrouve la sélection précédente. Les essais 2 et 21 affichent respectivement France 2 et L’Équipe puis ouvrent Molotov. La réception de la chaîne et le démarrage du flux dans Molotov nécessitent une observation de la vidéo.

## Applications système et dépendances

Les 20 paquets ci-dessous étaient installés et désactivés pour l’utilisateur 0 (`enabled=3`) lors de l’audit. Les observations proviennent des composants et filtres déclarés par le micrologiciel installé. Un point d’entrée voisin du lanceur ou des touches ne suffit pas à démontrer une dépendance du pavé. L’application TV ouvre le pavé avec ces 20 paquets désactivés. Aucune réactivation A/B n’a été effectuée. L’influence d’une personnalisation propre à NOVA ne peut donc pas être exclue expérimentalement.

| Paquet | Indice observé sur cet appareil |
| --- | --- |
| com.tcl.partnercustomizer | TKeyActivity, TKeyChannel, LauncherDefaultService et récepteurs de personnalisation du lanceur |
| com.tcl.dashboard | MainActivity, DismissService, récepteurs de messages et action quickmenu.dismiss |
| com.tcl.guard | Gestionnaire d’applications, récepteur USB, écran de permissions et service d’usage |
| com.tcl.smartlink.core | CustomInstallService, action custominstall.keycode et récepteur de démarrage |
| com.tcl.interactive | InteractiveTclService et TTvInteractiveAppService pour applications TV interactives |
| com.tcl.tv.tclhome_passive | HomePassiveActivity, BootCompleteReceiver, SwitchChangeReceiver et UserStateReceiver |
| com.tcl.waterfall.overseas | Activités bibliothèque multimédia, détails, navigation et lecture web |
| com.tcl.ttvs | CoreService, services Alexa, awareness, cast et clavier logiciel |
| com.google.android.feedback | BugReportService et FeedbackActivity |
| com.tcl.exhibit | MinimalistLauncherReceiver et ModeChangeActivity |
| com.android.tv.feedbackconsent | Le relevé de filtres expose ProfileInstallReceiver. Il ne permet pas de caractériser davantage son rôle. |
| android.autoinstalls.config.google.gtvpai | DummyReceiver sur PLAY_AUTO_INSTALL |
| com.tcl.logkit | CaptureLogActivity, UpLoadLogActivity, récepteurs de stockage et USB |
| com.tcl.messagebox | MainActivity, ImagePlayerActivity et LocalCompactReceiver |
| com.tcl.ocean.instructions | GuideService, SupportActivity et SpecificationSliceProvider |
| com.tcl.esticker | EStickerService, ShowModeService et démonstration de barre de son |
| com.tcl.usercenter | Activités de compte et UserCenterService |
| com.tcl.channelplus | InputService, PlayActivity et service d’initialisation de l’entrée TV |
| com.tcl.repairguide | Diagnostics Bluetooth, image, audio, HDMI et réseau |
| com.mirakulo.astrotv.service | AstroTVService et son action éponyme |

Du côté actif, le système expose SystemUI et KeysService, la surcouche de ressources globalkeyoverlay, le récepteur d’appairage RcuServiceReceiver, le lecteur TV TCL et TunerInputService. Les données disponibles étayent un traitement dépendant de l’application au premier plan par TCL. Elles ne démontrent pas que le debloat cause le refus.

## Accueil Android et récupération

Au début de l’essai, le rôle HOME et l’activité préférée désignaient déjà NOVA. La résolution effective était Google TV. Les priorités mesurées des candidats étaient Google TV 2, assistant d’installation 1, NOVA 0 et accueil de secours Android −1000. La commande Android `set-home-activity` a annoncé son succès pour NOVA. La résolution et le premier plan effectif sont restés Google TV. Deux Home simulés depuis NOVA, Réglages, Netflix, Prime Video, Molotov, YouTube, TF1+ et M6+ ont donné **16 retours sur Google TV** avant activation de l’assistance.

**Réglages → Télécommande → Bouton Home** indique séparément l’éligibilité, le titulaire du rôle, la destination résolue, la connexion de l’assistance et la présence du lanceur de secours. L’assistance demande un choix local dans NOVA et une autorisation distincte à l’écran Android. Le service réagit uniquement au changement de fenêtre de l’activité d’accueil Google TV connue. Il ignore les événements périmés, les fenêtres verrouillées, la configuration initiale, les 90 premières secondes après démarrage et les 10 premières secondes après réveil. Il n’inspecte ni contenu d’écran ni saisie. Google TV conserve la résolution système. [Procédure de récupération](RECOVERY.md) · [Rôle HOME Android](https://developer.android.com/reference/android/app/role/RoleManager#ROLE_HOME)

### Home sur la télécommande physique

Après activation par le propriétaire dans Accessibilité, la RC933B a été testée depuis YouTube, Molotov puis Netflix. Aucun événement Home n’a été injecté pendant cette séquence. Le premier plan a été observé jusqu’à stabilisation deux secondes après chaque retour. **Trois appuis physiques sur trois ont ramené NOVA.** Depuis YouTube, l’utilisateur a vu un bref passage par Google TV, également détecté à la mesure. Depuis Molotov et Netflix, il a vu directement NOVA. Un écran noir prolongé a précédé l’ouverture de Netflix entre les deuxième et troisième essais. Sa durée et sa cause n’ont pas été isolées.

Une première version de l’assistance a renvoyé NOVA au premier Home simulé depuis huit applications, mais six des huit Home répétés étaient encore sur Google TV au point de mesure suivant. Le correctif conserve l’horodatage des événements déjà traités et accepte une nouvelle ouverture authentique de Google TV, même rapprochée. Sur l’APK livré, les deux Home simulés depuis chacune des huit applications ont ramené NOVA au point de mesure environ 0,9 s après l’appui, soit 16 sur 16.

### Veille, réveil et redémarrage

Depuis NOVA, la commande Android de veille a interrompu le débogage sans fil. Le propriétaire a réveillé le téléviseur avec la RC933B. **Google TV est apparu en premier.** Le temps écoulé depuis le démarrage est passé de 71 157 à 71 269 s, ce qui confirme un réveil du même système. Le rôle HOME appartenait toujours à NOVA et les 20 paquets désactivés étaient identiques. L’assistance était toujours autorisée. Après l’instrumentation qui arrête le processus du lanceur, Android la classait parmi les services interrompus et elle n’était plus liée lors de ce premier essai. Cela limite l’attribution de ce retour à Google TV à une cause précise.

Le redémarrage suivant est parti de la fenêtre NOVA. Android a signalé un redémarrage complet (`reboot,shell`), la fin du démarrage et 49 s de fonctionnement. Google TV était au premier plan. Le rôle était toujours attribué à NOVA. À 102 s, la fenêtre active était toujours HomeActivity de Google TV. Le service NOVA était autorisé, mais Android n’avait pas créé son processus. Le journal du gestionnaire d’activités contient le refus explicite `[TclAppBoot]:forbid bind service` pour `dev.novatv.launcher/dev.plume.NovaHomeRedirect`. La restriction OEM s’ajoute à la temporisation de prudence de NOVA. Le réglage de démarrage documenté par TCL propose l’accueil Google TV ou la dernière entrée utilisée. [Options de mise sous tension TCL](https://support.tcl.com/google-tv-power-on-options)

À 190 s, l’assistance restait déconnectée. Ouvrir NOVA une fois a réussi. Le Home simulé ensuite depuis YouTube a ramené Google TV. Lancer NOVA manuellement ne rétablit donc pas la liaison sur cet essai.

Au contrôle suivant, Android indiquait de nouveau le service autorisé et lié. Depuis YouTube, deux Home simulés successifs ont affiché NOVA, vérifié deux secondes après chaque appui. La cause exacte de la reconnexion entre les sessions reste inconnue.

La version installée et sa signature de mise à jour avaient été conservées. Le SHA-256 du paquet est resté identique à la livraison et la comparaison de la liste complète des paquets désactivés a confirmé les 20 entrées précédentes.

## Expérience graphique UHD

La mire statique comporte du texte fin, des lignes d’un pixel, des damiers et des diagonales. Le pilote de test dessine la même composition dans une View puis dans une SurfaceView à tampon fixe. La racine, la fenêtre et la disposition de la SurfaceView mesurent 1 920 × 1 080, à 320 dpi (960 × 540 dp). Les relevés du compositeur ont été réalisés pendant chaque phase.

| Mesure | View de l’application | Surface indépendante |
| --- | --- | --- |
| Canevas et tampon RGBA actifs | 1 920 × 1 080 | 3 840 × 2 160 |
| Découpe source → destination physique | 1 920 × 1 080 → 3 840 × 2 160 | 3 840 × 2 160 → 3 840 × 2 160 |
| Espace logique / framebuffer déclaré | 1 920 × 1 080 | 1 920 × 1 080 |
| Mémoire PSS / graphique, relevé instantané | 156 361 / 59 024 Kio | 137 595 / 37 516 Kio |
| Trames de la fenêtre enregistrées | 9 tardives sur 11 | 10 tardives sur 13 |

**Conclusion.** Le compositeur présente la couche indépendante en UHD avec une correspondance source/destination 1:1. L’interface complète reste dessinée en Full HD et agrandie. La capture système des deux mires fait 1 920 × 1 080. Le traitement interne de la dalle au-delà du compositeur n’est pas observable ici. Les fenêtres du relevé CPU recouvrent des périodes antérieures et les compteurs GPU sont indisponibles. L’échantillon statique ne permet pas de comparer les coûts GPU, CPU ou vidéo soutenus. La sonde reste réservée à l’instrumentation. [Mires](visual-qa/0.8.0/README.md) · [Dimension du tampon Android](https://developer.android.com/reference/android/view/SurfaceHolder#setFixedSize(int,%20int))

## Réception des vingt critères

PASS indique le résultat du parcours décrit, FAIL un objectif manqué, BLOCKED un obstacle identifié et NOT TESTED l’absence de vérification physique suffisante.

| # | Critère sur TCL | État | Preuve et portée |
| ---: | --- | --- | --- |
| 1 | La touche physique 123 ouvre NOVA | BLOCKED | Cinq appuis observés au niveau Linux. NOVA ne reçoit aucun événement exploitable. Le TCL ouvre son propre pavé dans son application TV. |
| 2 | Résolution des chaînes 2 et 21 | PASS | Le pavé affiche France 2 et L’Équipe avant confirmation. Le paquet de destination des deux numéros est Molotov. Lecture du direct à confirmer. |
| 3 | Home physique depuis des applications externes | PASS | Avec l’assistance activée par le propriétaire, trois retours sur NOVA depuis YouTube, Molotov et Netflix. Le premier est passé brièvement par Google TV. |
| 4 | NOVA au démarrage complet | FAIL | Après un redémarrage système, Google TV était au premier plan à 49 s. Android avait terminé le démarrage et le rôle HOME appartenait toujours à NOVA. |
| 5 | Veille et réveil | PASS | La veille depuis NOVA puis le réveil physique par la RC933B fonctionnent. Le premier écran vu est Google TV. Le retour automatique à NOVA au réveil échoue sur ce parcours. |
| 6 | Google TV disponible comme secours | PASS | Candidat HOME actif et destination native observée 16 fois. Le réglage de récupération désarme l’assistance. Le rôle d’origine du propriétaire est documenté. |
| 7 | Droite ouvre TV sans OK | PASS | Commande Android sur le téléviseur et contrôle de la page TV par instrumentation. |
| 8 | Le focus reste sur l’onglet | PASS | Le focus reste sur TV, y compris après OK. Bas atteint une chaîne. |
| 9 | Transitions rapides fluides | FAIL | Les destinations et l’inversion sont correctes. Les onglets enregistrent 76 trames tardives sur 708, au-delà de l’objectif de 5 %. |
| 10 | Agrandissement de toute la rangée | PASS | L’échelle du conteneur passe à 1,18 pour toutes les cartes, avec parcours cinéma exécuté sur le TCL et rendu d’hôte. |
| 11 | Le menu disparaît entièrement | PASS | Translation hors du cadre, contrôles retirés du parcours du focus et chevron visible au rendu. |
| 12 | Haut restaure le menu et son focus | PASS | L’instrumentation sur l’APK installé vérifie la restitution de l’onglet Accueil. |
| 13 | Couleur du halo des favoris | NOT TESTED | Rendus d’hôte Netflix, Prime et CANAL+, test des pixels transparents et essai de déplacement sur le TCL. Appréciation chromatique sur la dalle non recueillie. |
| 14 | Cartes sélectionnées non coupées | NOT TESTED | Dernière carte et retour à gauche vérifiés sur les rendus. Contrôle visuel exhaustif aux extrémités sur la dalle non recueilli. |
| 15 | Raccourcis physiques conservés | NOT TESTED | Le service ne demande aucune interception des touches. GUIDE livré à la fenêtre ouvre le guide. GUIDE injecté au niveau système ouvre une interface TCL/Google. L’ensemble volume, entrées et boutons éditeurs n’a pas été essayé à la main. |
| 16 | Reprises Netflix accessibles | PASS | Permission de lecture présente. Deux entrées Watch Next de type CONTINUE, zéro chaîne de reprises et zéro aperçu Netflix. |
| 17 | Réglages et historique après mise à jour | PASS | Mise à jour en place avec le certificat existant. Historique local activé, publications et option NBA Extra observées après installation. Pas d’export privé pour comparer chaque ligne. |
| 18 | NBA Extra reste en tête lorsque l’option est active | PASS | L’instrumentation sur TCL renvoie extra_first=true. |
| 19 | Absence de régression mesurable | FAIL | Le pavé progresse, mais le démarrage comparable est plus lent et plusieurs scénarios dépassent le budget de trames. |
| 20 | Classification du rendu UHD | PASS | Les tampons et la composition distinguent l’interface 1080p agrandie et la surface indépendante UHD 1:1. |

Les parcours de régression sur hôte couvrent aussi la découverte des applications, les favoris personnalisés, le nombre de cartes, le fond neutre, les données NBA sans divulgation du score, le catalogue, les logos, le guide local, les transferts de configuration et les modes hors ligne. Le lancement de Netflix, Prime, YouTube, Molotov, TF1+ et M6+ confirme leur accessibilité sur le TCL. La reprise du bon profil Prime, le direct exact chez chaque éditeur, l’audio HDMI/eARC et un essai spécifique avec ou sans filtrage Pi-hole ne disposent pas d’une nouvelle validation physique dans ce cycle.

L’application de test séparée utilisée pour l’instrumentation est encore installée. Les traces d’entrée privées, les captures du foyer, l’espace de travail du SDK et les clés de signature sont exclus de la distribution. [Résultats de compilation et tests](TESTING.md) · [Détail des mesures](PERFORMANCE.md) · [Galerie](visual-qa/0.8.0/README.md)
