# Validation and screenshots

## 0.13.1 : corrections du mouvement des arrière-plans (7 décembre 2026)

**Hôte.** Construction propre (`clean assembleDebug assembleRelease assembleDebugAndroidTest testDebugUnitTest lintDebug`) : **402 tests dans 57 suites, 0 échec, 0 ignoré** (390 avant, 12 nouveaux). Lint : 0 erreur, 26 avertissements, 6 filtrés par la base. APK release non signé : 964 061 octets.

Les nouveaux tests couvrent : le Drift parti de l’image affichée, la transition cumulée avec le Drift et avec le Zoom, l’image arrivée en retard, l’image gardée en attendant la suivante, l’image en portrait, deux images très grandes, la source plus grande reçue pendant ou après l’arrivée, la reprise de l’ancien mode, le curseur, l’interrupteur, l’aperçu des réglages et le défilement du panneau avec les flèches.

**Rendu.** [motion-settings.webp](visual-qa/0.13.1/motion-settings.webp) : l’aperçu et les deux lignes sont visibles ensemble (fond neutre en l’absence d’image vue sur l’accueil). Les coins arrondis de l’aperçu n’apparaissent pas dans ce rendu logiciel.

**APK.** `artifacts/NOVA-TV-0.13.1b-release.apk` (versionCode 32), signé avec la clé de débogage du projet, SHA-256 `408FBE95C5E392CCA28F84C7A47D1D5DC75146DA94D4E384A1694A5C180D65A1`.

**Téléviseur (TCL 65C89L, 7 décembre 2026) :** installé avec `install -r --user 0`, journal des plantages vide, touches injectées par ADB. Un premier build 0.13.1 a montré trois défauts, corrigés avant ce build : image de « Ghosts » en retard d’environ 0,5 s avec écran sombre entre les deux, panneau des réglages qui laissait l’interrupteur hors de l’écran en descendant avec les flèches, aperçu presque noir quand aucune carte n’avait encore eu le focus (ce dernier point couvert par le code, non revu sur la TV après correction). Détail : [architecture/BACKGROUND_MOTION.md](architecture/BACKGROUND_MOTION.md).

## 0.13.0 : mouvement des arrière-plans (6 décembre 2026)

**Hôte.** Construction propre (`clean assembleDebug assembleRelease assembleDebugAndroidTest testDebugUnitTest lintDebug`) : **390 tests dans 57 suites, 0 échec, 0 ignoré**. Lint : 0 erreur, 26 avertissements, 6 filtrés par la base. APK release non signé : 962 081 octets. `NovaViewTest` et `NovaVisualQaTest` n’attendent plus que les cartes visibles : la rangée rend l’image des cartes qui sortent de l’écran.

**Tests hôte ajoutés.** `BackgroundMotionPlanTest` (géométrie : zoom, dérive, glissement, images faibles, portrait, recouvrement à chaque fraction), `NovaBackgroundMotionViewTest` (15 : mode statique sans travail, délai de stabilisation, un seul mouvement qui s’arrête sans rappel en attente, attente derrière une autre fenêtre, annulation par un nouveau focus, focus rapide, changement de mode, porte fermée, image trop petite, glissement, sens neutre, inversion, libération de l’image sortante), `NovaCarouselMotionTest` (7 : focus fixe à la première place pour chaque carte, glissement animé et non téléporté, mode selon le choix, mouvement réduit, niveau Économique, sortie de la rangée, page des réglages). Robolectric accélère les images d’animation : le déroulement exact dans le temps n’est pas vérifié par ces tests mais par la procédure sur le téléviseur.

**Sur le téléviseur (6 décembre 2026) :** le build 0.13.0 (versionCode 31, APK `artifacts/NOVA-TV-0.13.0-motion-release.apk`) a été installé sur le TCL 65C89L et les quatre modes ont été essayés et mesurés avec des touches injectées par ADB, **pas avec la télécommande RC933B**. Résultats, mesures et points non testés ou bloqués : [architecture/BACKGROUND_MOTION.md](architecture/BACKGROUND_MOTION.md).

## 0.13.0 : écran NOVA Discover (6 décembre 2026)

**Tests ajoutés.** `DiscoverPersistTest` (7, Robolectric pour `org.json`) : profils déclarés par personne et non vérifiés, profil vide, validation des prénoms, identifiants conservés à l’édition, aller-retour du fichier, fichier absent, corrompu ou plus récent, événement connu ou ignoré. `NovaDiscoverPageTest` (6) : désactivé par défaut et rien n’est lu, formulaire après activation, une reprise reste à attribuer jusqu’au choix et ne fuit pas vers l’autre personne, fichier et effacement, Réglages ↔ page, et le rendu des sept écrans.

**Rendus.** [discover-*.webp](visual-qa/0.13.0/) : désactivé, formulaire vide et rempli, À attribuer, une personne, l’autre, Ensemble. Noms de test : Alice et Bruno.

## 0.12.1 : continuité des menus et aperçu de Discover (6 décembre 2026)

**Hôte.** Construction propre (`clean assembleDebug assembleRelease assembleDebugAndroidTest testDebugUnitTest lintDebug`) : **345 tests dans 52 suites, 0 échec, 0 ignoré** (339 avant, 6 nouveaux). Lint : 0 erreur, 26 avertissements, 6 filtrés par la base. APK release non signé : 935 421 octets.

**Nouveaux tests.** `NovaContinuityTest` (4 : un panneau porté sort de la vue qui avait le focus et revient par Retour en rendant le focus ; un menu simple n’est pas porté ; le menu d’une application montre son contexte local ; l’appui long d’une carte de reprise ouvre le menu porté et l’appui court reste branché), `NovaDiscoverPreviewTest` (2 : données synthétiques, chaque membre à son propre goût, onglet absent tant que l’interrupteur est éteint).

**Rendu.** [continuity-app-context.webp](visual-qa/0.12.0/continuity-app-context.webp) : le panneau d’une application favorite, hors écran, sans le voile ni la vue d’origine. Le mouvement lui-même (départ sur la tuile, retour) n’est vérifié que par les compteurs de `NovaMotion` ; le mode « animations réduites » des tests l’applique d’un coup.

## 0.12.0 : mouvement, qualité, verre, étagère, Quality Lab, Discover (6 décembre 2026)

**Hôte.** Construction propre (`clean assembleDebug assembleRelease assembleDebugAndroidTest testDebugUnitTest lintDebug`) : **339 tests dans 50 suites, 0 échec, 0 ignoré** (283 avant, 56 nouveaux). Lint : 0 erreur, 26 avertissements, 6 filtrés par la base. APK release non signé : 934 601 octets (907 629 pour la 0.11.1) ; APK debug : 2 883 645 octets.

**Nouveaux tests.** `DiscoverFoundationTest` (16, données synthétiques), `NovaMotionTest` (6 : durées par rôle, état final sans animation, retour, interruption, reprise), `NovaQualityTest` (9 : hystérésis, plafond, réglage), `NovaSpatialGlassTest` (10 : contraste du verre, profondeur par niveau, penchée du fond, géométrie du transfert), `NovaTopShelfTest` (7 : choix, fraîcheur, délai, défaut désactivé), `NovaLabTest` (8 : percentiles, export nettoyé, motifs, provenance, onglets, mesure).

**Défaut trouvé et corrigé pendant le travail.** `NovaVisualQaTest.theRevealComesOutFromBehindTheResults` a échoué : le panneau de statistiques n’était plus rogné pendant son transfert. Le rognage revient à la fin du mouvement (et pendant le glissement de repli).

**Rendus.** [docs/visual-qa/0.12.0](visual-qa/0.12.0/README.md) : séquence de la transition NBA, verre, étagère, les huit onglets du Lab. Ce sont des rendus hors écran à données fictives.

**Non fait.** Instrumentation (aucun AVD de télévision) ; toute mesure et tout essai sur le TCL (débogage sans fil injoignable) ; télécommande physique. La recette de 34 contrôles est entièrement `NOT TESTED` : [TCL_0120_VALIDATION.md](TCL_0120_VALIDATION.md). Les tests Robolectric ne prouvent ni la fluidité, ni le rendu des durées, ni la lisibilité sur la dalle.

## 0.11.1 : fond d’écran animé, installée sur le TCL (6 décembre 2026)

**Hôte.** À la demande du propriétaire, la suite complète et lint n’ont pas été relancés. Tests ciblés : `NovaLivingWallTest` (4, nouveaux), `NovaZappingTest` et `NovaSettingsTest`, 37 réussis ; après l’ajout de la pause pendant les appuis, `NovaLivingWallTest` et `NovaZappingTest`, 29 réussis. Les nouveaux tests vérifient que la toile part du fond fixe, ne découvre aucun bord et ne se replie pas ; que le fond bouge sous le menu et s’arrête pendant un appui, sous NOVA Zapping, derrière une autre fenêtre, hors de l’accueil et sous l’image d’un contenu ; que les animations réduites et l’interrupteur le figent. APK release non signé : 907 629 octets.

**Rendus.** Trois instants de l’accueil de démonstration relus (`app\build\reports\nova-wall`) : les rubans ondulent, aucun bord n’apparaît.

**TCL.** 0.11.1 (code 28) installée par-dessus la 0.10.2 le 6 décembre vers 00:19 (APK signé 920 388 octets, SHA-256 `d575fd13…`, identique au `base.apk`) : date de première installation inchangée, mêmes 20 paquets désactivés, NOVA titulaire du rôle Accueil, assistances déliées par la mise à jour, aucune ligne dans le journal des plantages. Deux captures à 8 s d’intervalle diffèrent sur le fond ; interrupteur coupé, elles sont identiques ; derrière le message « Assistances coupées », elles le sont aussi. L’interrupteur a été coupé pour la mesure puis remis sur « Activé ». Mesures : `docs\PERFORMANCE.md`. Touches injectées seulement. Le propriétaire approuve ensuite le mouvement (6 décembre).

**Instrumentation.** Non exécutée : aucun AVD de télévision.

## 0.11.0 : réglages en deux colonnes, fonds sans texte TMDB (6 décembre 2026)

**Hôte.** Construction propre : 278 tests dans 43 suites, sans échec ni test ignoré ; lint : 0 erreur, 26 avertissements, 6 filtrés. APK release non signé : 906 129 octets. APK de debug et d’instrumentation compilés. Quinze tests nouveaux. `NovaSettingsTest` (8) : une seule catégorie affichée à la fois, Droite entre dans le panneau et Retour en sort, chaque panneau retient sa ligne, interrupteurs et choix s’appliquent sans dialogue, une touche tenue depuis la catégorie ne change aucune valeur, une durée de conservation plus courte attend OK, les sous-pages rendent le focus à leur ligne, le texte d’accord météo est à côté de son interrupteur. `NovaTmdbTest` (7) : rien ne part sans accord ni clé ; seul un titre égal et sans ambiguïté est retenu ; seule une image sans langue est prise ; ni épisode ni progression ne sont envoyés ; la clé reste hors des réglages et du fichier de transfert ; les réponses gardées ne contiennent ni titre ni clé et s’effacent avec l’accord ; une clé refusée arrête les demandes ; l’image TMDB n’est jamais copiée dans l’historique. Les réponses TMDB de ces tests sont fabriquées et la clé est inventée : aucun fournisseur n’est contacté.

**Défauts trouvés et corrigés.** Les titres proposés pendant l’essai d’une clé étaient oubliés ; ils sont maintenant demandés après la réponse. Le test de `NovaKeeper` créait sa première image sur un fil de chargement, ce que le moteur graphique de Robolectric refuse : l’image est créée sur le fil du test.

**Rendus.** Captures de `app\build\reports\nova-settings` relues : catégories et panneaux, curseurs, interrupteurs, choix, durée en attente de OK, sous-page de la touche Accueil, thème verre, section TMDB et sa mention d’attribution. La page Applications et l’accueil de démonstration de `nova-views` ont été relus. Le dialogue de saisie de la clé n’a pas été rendu à part.

**TCL.** Non installée. TMDB n’a jamais été contacté : la qualité des correspondances sur les titres réellement publiés, le poids et le temps de chargement des fonds en pleine définition, et la navigation des réglages à la vraie télécommande (dont le clavier à l’écran pour la clé) restent à observer. Aucune clé réelle n’a été saisie ni écrite dans le dépôt ou dans l’APK.

**Instrumentation.** APK compilé, non exécutée : aucun AVD de télévision.

## 0.10.3 : copies des images, données préparées, rangée construite à l’avance (5 décembre 2026)

**Hôte.** Construction propre : 263 tests dans 41 suites, sans échec ni test ignoré ; lint : 0 erreur, 26 avertissements, 6 filtrés. APK release non signé : 889 469 octets. Quatre tests nouveaux pour les données et la rangée (`NovaWarmTest`, `NovaZappingTest`) : rien n’est préparé sans accord ni quand la fenêtre n’a pas le focus, chaque fichier est demandé une fois puis laissé tant qu’il est récent, le guide TV a son propre accord ; la rangée construite à l’avance est celle que la touche affiche, elle est abandonnée après un changement de réglage et quand NOVA quitte l’écran. Les tests ne contactent aucun fournisseur. Deux tests nouveaux (`NovaKeeperTest`) : chaque titre conservé obtient carte et fond sans avoir été affiché, rien ne reste décodé en mémoire, une image indisponible n’est redemandée qu’après 15 minutes, rien n’est demandé sans accord, après l’arrêt ni avant le délai.

**Défaut trouvé et corrigé.** La première construction a échoué sur deux tests de `NovaZappingTest` : une lecture des publications arrivée avant la première mise en page faisait planter l’activité en calculant la taille des images. Les tailles viennent désormais de la fenêtre, ou à défaut de l’écran.

**Rendus.** Le rendu hors écran de la rangée construite à l’avance (`1080p-01-over-home-first`) a été comparé à celui de la 0.10.0 : mêmes éléments aux mêmes places, seules les heures fictives diffèrent. Les textes d’accord ESPN, guide TV et météo ont changé ; les dialogues n’ont pas été rendus à part.

**TCL.** Non installée, à la demande du propriétaire. Le gain à l’ouverture du zapping, le volume demandé et la mémoire au retour sur NOVA, et la tenue des copies après un changement de profil Prime restent à mesurer.

**Instrumentation.** Non exécutée : aucun AVD de télévision.

## 0.10.2 : images de NBA Extra (5 décembre 2026)

**Hôte.** Construction propre : 257 tests dans 39 suites, sans échec ni test ignoré ; lint : 0 erreur, 26 avertissements, 6 filtrés. APK release non signé : 886 029 octets. Deux tests nouveaux (`NovaExtraPicturesTest`) : une adresse par usage (logo pour la carte, plateau pour le fond), et le prolongement du logo carré sur une carte large, sans ses couleurs sur les côtés ni son pied.

**Rendus.** Relus avec les deux vraies images posées dans l’accueil par un test provisoire non conservé ; un premier prolongement laissait des traînées horizontales, corrigé. La suite normale tourne en démonstration, sans accord des illustrations : elle montre toujours le visuel de NOVA.

**TCL.** Diagnostic fait sur la 0.10.1 installée, avant ce changement : une entrée d’historique Prime Video restée sans visuel n’a ni adresse d’image ni copie (« Champ absent »), les dix copies appartiennent aux cinq titres publiés. La sauvegarde locale du 4 décembre montre l’entrée déjà sans image : le titre avait quitté les publications avant que NOVA garde adresses (0.9.0) et copies (0.9.1). Ce n’est pas corrigeable par NOVA seule.

**TCL, après installation.** 0.10.2 (code 25) installée par-dessus la 0.10.1 à 17:04 : SHA-256 du `base.apk` identique à l’APK signé, date de première installation inchangée, mêmes 20 paquets désactivés, NOVA titulaire du rôle Accueil, assistances coupées par la mise à jour, aucune ligne dans le journal des plantages. Avec des touches injectées : le logo s’affiche sur la carte NBA Extra et le plateau en fond de la carte ciblée. L’entrée d’historique sans visuel le reste, comme attendu. Le retour au visuel de NOVA sans réseau n’a pas été essayé sur la TV.

**Instrumentation.** Non exécutée : aucun AVD de télévision.

## 0.10.1 : fluidité de la rangée (5 décembre 2026)

**Hôte.** Construction propre : 255 tests dans 38 suites, sans échec ni test ignoré ; lint : 0 erreur, 26 avertissements, 6 filtrés. APK release non signé : 885 033 octets. Un test nouveau vérifie que la page n’est gardée en image que tant que la rangée est là, fermeture animée comprise.

**TCL.** Installée par-dessus la 0.10.0 : date de première installation inchangée, mêmes 20 paquets désactivés, NOVA titulaire du rôle Accueil, assistances coupées par la mise à jour. Mesures et captures avec des touches injectées : [performances](PERFORMANCE.md), [recette](TCL_0100_VALIDATION.md). La télécommande physique n’a pas été essayée.

**Instrumentation.** Non exécutée : seul un AVD de téléphone existe.

## 0.10.0 : NOVA Zapping (5 décembre 2026)

**Hôte.** Construction propre : 254 tests dans 38 suites, sans échec ni test ignoré ; lint : 0 erreur, 26 avertissements, 6 filtrés ; APK debug, release et instrumentation construits. APK release non signé : 884 873 octets.

38 tests nouveaux. `NovaZapModelTest` (10) : ordre et numéros éloignés, sélection initiale, bornes et boucle, cadence et arrêt d’une touche maintenue, programmes en cours et suivant, minuit, changement d’heure, horaires impossibles. `NovaZappingTest` (22) : ouverture depuis chaque page, fermeture avec focus rendu et mode cinéma, ±1, ±5, boucle, maintien, sélection après recréation ou chaîne masquée, second appui et OK maintenu vers le pavé et retour, une seule ouverture et garde contre le double OK, menu d’échec, ni lancement ni téléchargement pendant la navigation, informations absentes ou anciennes, reconstruction reportée, interruptions, 0, 1 et 140 chaînes, autres touches, réglages, effacement de l’historique, destination personnalisée, cent ouvertures et fermetures. `NovaZapVisualTest` (5) : captures aux quatre tailles. `NovaNumberKeyTest` couvre le nouveau rôle de la touche ; deux tests plus anciens choisissent désormais explicitement le pavé.

**Limites des simulations.** Les touches maintenues sont des répétitions fabriquées ; les destinations et le guide sont ceux de la démonstration ou de données de test. Les animations ne sont pas observables dans ces rendus.

**Rendus.** Relus aux quatre tailles ; trois défauts trouvés et corrigés. [Galerie et contrôle visuel](visual-qa/0.10.0/README.md)

**Instrumentation.** Non exécutée : seul un AVD de téléphone existe.

**TCL.** Installée le 5 décembre une fois le téléviseur de nouveau joignable, après mesure de la 0.9.3. La navigation mesurée dans la rangée y a montré une trame tardive sur deux, corrigée en 0.10.1. [Recette](TCL_0100_VALIDATION.md)

## 0.9.3 : touche 123 et onglet NBA (5 décembre 2026)

**Cause.** Essai réel de la 0.9.2 par le propriétaire : aucun changement. Relevé en lecture seule : les deux assistances liées, filtre de touches en place, NOVA devant. Journal de la TV : la touche arrive avec le code 4056 et le code matériel 240, et la fenêtre de NOVA la reçoit à l’appui et au relâchement, y compris sur les appuis faits avant l’activation de l’assistance. NOVA exigeait une touche sans code Android.

**Hôte.** `NovaNumberKeyTest` (9 tests, avec les valeurs du journal) : la fenêtre ouvre le pavé sans aucun service ; le même code venant d’une autre télécommande est ignoré ; pendant le test des touches, la touche est enregistrée et non retenue par le service. `NovaNbaPressTest` (4 tests) : bas depuis le menu vers le premier match puis haut par les filtres, les jours et les options ; sans match, bas vers les options ; appui court ouvrant une application pour un match en cours, à venir, terminé ou annulé, et appui long ouvrant la fiche ; lien du match, lien du replay, et application seule sur des données en cache. Construction propre : 216 tests dans 35 suites, sans échec ni test ignoré ; lint : 0 erreur, 27 avertissements, 6 filtrés ; APK debug, release et instrumentation construits. APK release non signé : 873 809 octets (SHA-256 `64dae7c4…0666`). Rendus relus : page Télécommande, menu « Message TCL sur 123 » et page NBA en 1080p. Aucun AVD de télévision : pas d’instrumentation.

**TCL.** 0.9.3 installée le 5 décembre à 06:08 sur la 0.9.2 (release signée par la clé du projet, SHA-256 `c3320947…41d7` identique sur la TV, `--user 0`), première installation inchangée, mêmes 20 paquets désactivés, NOVA titulaire du rôle Accueil. Compilation `speed-profile` demandée, état relevé : `verify`. Accessibilité coupée après l’installation, les deux assistances toujours déclarées ; non modifiée.

**Retour du propriétaire.** Après ses essais sur le TCL avec la 0.9.3, le 5 décembre : « Tout marche ». Retour d’ensemble, sans détail essai par essai ; l’état des assistances pendant ces essais n’a pas été relevé (TV non joignable ensuite).

**Non vérifié.** Aucun relevé instrumenté des essais. Le comportement après redémarrage et ce que les applications des diffuseurs font d’un lien publié ne sont pas établis.

## 0.9.2 : touche 123 (5 décembre 2026)

**Hôte.** `NovaNumberKeyTest` (7 tests) : la touche ouvre le pavé de la fenêtre qui a le focus ; les autres touches et télécommandes passent ; rien n’est retenu quand NOVA n’est pas devant, quand l’option est coupée ou quand le raccourci est rendu au système ; la tuile active l’option et ouvre Accessibilité ; l’assistance coupée est signalée. L’identification du périphérique est remplacée dans ces tests. Construction propre : 210 tests dans 34 suites, sans échec ni test ignoré ; lint : 0 erreur, 27 avertissements, 6 filtrés ; APK debug, release et instrumentation construits. APK release non signé : 873 441 octets. Rendus relus : page Télécommande et menu de la touche 123 en 1080p.

**TCL.** 0.9.2 installée le 5 décembre à 05:40 sur la 0.9.1 (release signée par la clé du projet, SHA-256 `b03d7de6…` identique sur la TV, `--user 0`), première installation inchangée, mêmes 20 paquets désactivés, les deux assistances déclarées. Compilation `speed-profile` demandée, état relevé : `verify`. Accessibilité coupée après l’installation ; non modifiée.

**Essai réel.** Échec : la touche n’ouvre pas le pavé, voir la 0.9.3. Les tests ci-dessus supposaient une touche sans code Android, supposition fausse.

## 0.9.1 : retours du propriétaire (5 décembre 2026)

**Reproduits sur l’hôte avec la 0.9.0** (copie propre du commit `e79034f`, nouveaux tests) : une favorite gardait ou n’obtenait pas son zoom quand le focus passait d’une carte aux favorites ou l’inverse ; les logos NBA restaient en abréviations sur une page reconstruite avec un calendrier déjà connu ; un fond trop petit laissait le fond neutre.

**Causes.** Le mode cinéma annulait l’animateur de chaque favorite, qui porte aussi son zoom et son halo. Les logos étaient demandés avant l’entrée différée de la section, puis plus jamais. La règle de qualité de la 0.9.0 écartait toute source insuffisante.

**Hôte.** `NovaHomeFocusTest`, `NovaReturnsTest`, `NovaBackdropQualityTest`. Construction propre : 203 tests dans 33 suites, sans échec ni test ignoré ; lint : 0 erreur, 27 avertissements, 6 filtrés ; APK debug, release et instrumentation construits. APK release non signé : 870 909 octets (0.9.0 : 868 849). Rendus relus : favorite visée et favorite revenue au repos, mode cinéma en 1080p et 2160p, NBA en 1080p.

**TCL.** 0.9.1 installée le 5 décembre à 05:22 sur la 0.9.0 (release signée par la clé du projet, SHA-256 `285cf9e7…6f37` identique sur la TV, `--user 0`), première installation inchangée, mêmes 20 paquets désactivés. Compilation `speed-profile` demandée, état relevé : `verify`. L’assistance Accueil était coupée après l’installation, comme les fois précédentes.

**Non vérifié.** Aucun comportement de la 0.9.1 n’est encore constaté sur le TCL. La cause des images manquantes d’un autre profil Prime n’est pas établie. Aucun AVD : pas d’instrumentation.

## 0.9.0 : installation sur le TCL (5 décembre 2026)

**Appareil.** Mise à jour en place de la 0.8.7 par la release signée avec la clé du projet (`adb install -r --user 0`) : version 0.9.0 (code 19), `base.apk` identique au fichier livré (`9e2d8459…e4aca`), première installation inchangée, liste des 20 paquets désactivés identique. La compilation `speed-profile` est acceptée mais ART annonce `verify`. L’assistance Accueil est coupée par la mise à jour, comme aux précédentes.

**Non vérifié.** NOVA n’a pas été ouverte (une vidéo Prime Video était en cours) ; aucun parcours, aucune mesure, aucun appel météo ou statistiques. La 0.8.7 n’a pas été mesurée avant la mise à jour, au choix du propriétaire.

## 0.9.0, lot 6 : livraison

**Hôte.** Construction complète depuis un dépôt nettoyé : 198 tests dans 32 suites, sans échec ni test ignoré ; lint : 0 erreur, 27 avertissements, 6 filtrés par la référence ; APK debug, release et instrumentation construits. L’APK debug est signé par le certificat déjà installé (`863a4e8b…5fb0`). `NovaVisualQaTest` produit douze écrans en 720p, 1080p, 1440p et 2160p et six instants de l’ouverture du panneau ([galerie](visual-qa/0.9.0/README.md)). Il a révélé que le panneau glissait par-dessus la liste : corrigé, avec un contrôle au pixel.

**Non exécuté.** Aucun AVD : pas d’instrumentation. Aucune installation, aucune mesure et aucun essai sur le TCL ([recette](TCL_090_VALIDATION.md)).

**Limites connues.** Format des feuilles de match ESPN non confirmé et source non garantie ; cause du cas Prime Video non confirmée ; tailles réelles des images des éditeurs inconnues ; interface en 1 920 × 1 080 même sur une dalle UHD ; après un redémarrage ou une mise à jour, TCL refuse de lier l’assistance Accueil tant qu’on ne la désactive pas puis réactive.

## 0.9.0, lot 5 : résultats et statistiques de la nuit

**Hôte.** 16 tests dans `NovaNightTest` : session à l’heure de l’Est et changements d’heure, regroupement et date en français, feuille de match par clés (valeur absente différente de zéro, joueur resté sur le banc, réponse d’un autre match refusée, page non JSON), tri, durées de cache, migration des scores appliquée une seule fois, ouverture au focus après 120 ms, Retour sans réouverture, parcours complet à la télécommande, deux consentements, réponse tardive ignorée, fournisseur bloqué et délai respecté, nuit vide et nuit précédente. Rendus inspectés : `v90-night-overview-motion`, `-detail-motion`, `-sorted`, `-bench`, `-extended`, `-teams`, `-live`, `-consent`, `-loading`, `-failed`, `-empty`. Les tests de délai coupent les animations : sous Robolectric, une animation avance l’horloge de test.

**Non vérifié.** Aucune feuille de match d’ESPN n’a été reçue pendant ce lot (HTTP 403 pour l’outil de lecture web ; aucune autre voie essayée). Le format des scores par quart-temps et de l’état dans la réponse reste à confirmer sur le téléviseur. La fluidité de l’ouverture, la lisibilité du tableau à distance, les logos réels et le comportement derrière Pi-hole restent à vérifier. Aucun AVD : pas d’instrumentation.

## 0.9.0, lot 4 : onglet Aujourd’hui et météo

**Hôte.** 177 tests dans 30 suites, sans échec ; 13 nouveaux dans `NovaWeatherTest` : valeurs absentes, rangée horaire à 16 h 35 et 23 h 35, changements d’heure d’octobre et de mars, observation récente ou prévision, symboles de jour et de nuit, adresses et villes, cache, consentement, rythme des requêtes, attente après échec et 429, révocation, navigation à la télécommande, tic à la minute, en-tête. Rendus inspectés : `v90-today`, `v90-today-off`, `v90-today-stale`, `v90-today-last-hour`. Lint : 0 erreur, 27 avertissements ; APK debug et release construits.

Le test `leavingTheScreenReleasesHiddenPages` échouait par moments : un retour pendant le chargement d’une image reconstruit la page, comme prévu. Il attend désormais la fin des images.

**Non vérifié.** Aucun appel réel à Open-Meteo depuis NOVA : les réponses des tests sont fabriquées d’après la documentation. La saisie d’une ville avec le clavier du téléviseur, la lisibilité à distance et le comportement hors ligne sur le TCL restent à vérifier. Aucun AVD : pas d’instrumentation.

## 0.9.0, lot 3 : fonds haute résolution

**Hôte.** 164 tests dans 29 suites, sans échec ; 5 nouveaux dans `NovaBackdropQualityTest` : classement par dimensions, carte contre fond, remplacement par une source plus grande, repli neutre, source UHD décodée en Full HD.

**Non vérifié.** Les dimensions que Netflix, Prime Video et CANAL+ publient réellement sur le TCL. Si leurs images sont petites, le fond neutre remplacera désormais certains fonds : **Diagnostics → Illustrations** le montre. L’interface reste en 1 920 × 1 080 ; une source 4K ne la rend pas native 4K.

## 0.9.0, lot 3 : reprises conservées

**Défauts reproduits sur l’hôte** par `NovaHistoryRegressionTest` et corrigés : voir [Continuer à regarder](CONTINUE_WATCHING.md). Deux attentes de `NovaObservedHistoryTest` changent volontairement : la liste à voir et la proposition en attente ne suppriment plus la reprise.

**Hôte.** 159 tests dans 28 suites, sans échec ; 12 nouveaux (séquence A,B puis C,D puis A, redémarrage et retrait ; lecture vide, en échec ou partielle ; horloge en retard ; mise à jour de paquet ; métadonnées malformées ; adresses d’images signées ; identité tirée d’un lien).

**Non vérifié.** La cause réelle du cas Prime sur le TCL et la séquence à deux profils.

## 0.9.0, lot 2 : finitions

**Contenu.** Lueur des favorites, pastille du menu, engrenage, durées des transitions, lignes à trois points, visuel NBA Extra.

**Hôte.** 147 tests dans 27 suites, sans échec ; 11 nouveaux dans `NovaFinishTest` : une seule lueur restante après des changements de focus rapides, ordre des calques, opacité maximale et décroissance jusqu’aux bords, couleurs modérées et fond blanc, pastille avec et sans focus, engrenage, fin de la transition, géométrie des lignes à trois points et absence de pixel hors du terrain à 720p, 1080p, 1440p et 2160p, carte et fond NBA Extra. Lint : 0 erreur, 27 avertissements, 6 filtrés. Rendus inspectés : menu ciblé et au repos, engrenage, lueurs, carte et fond NBA Extra, page NBA et terrain.

**Non vérifié.** Rendu de la lueur sur la dalle, réactivité ressentie et mesurée des onglets, instrumentation (sans AVD).

## Accueil : navigation, carrousel et message de bienvenue (0.8.8)

Premier lot de la 0.9.0.

**Défauts reproduits sur l’hôte avec la 0.8.7** (`NovaHomeFocusTest`, avant correction) : Bas depuis l’onglet Accueil menait au bouton « Reprendre », ou au dernier élément utilisé ; Haut depuis le deuxième favori menait à la deuxième carte ; après un aller-retour de sept cartes sans animation, la rangée restait décalée de 20 pixels et la première carte était entamée.

**Cause du décalage.** `HorizontalScrollView` faisait défiler la rangée de son côté, aux flèches et au focus, vers la position non mise à l’échelle des cartes ; la marge de 20 unités correspond au décalage relevé. Son défilement animé continuait après le placement fait par NOVA. Qui l’emportait dépendait du moment, ce qui concorde avec un défaut seulement occasionnel sur la TV. La rangée ne traite plus les flèches, ne calcule plus de défilement et NOVA anime seul sa position, une animation remplaçant la précédente.

**Changements.** Bas depuis l’onglet et Haut depuis tout favori ou « Toutes les apps » mènent à la première carte, rangée revenue à son début ; sans reprise, ils lient l’onglet et les favoris. Hors d’une carte, le héros affiche le message de bienvenue selon l’heure de Paris et le fond neutre. Les boutons « Reprendre » et « Plus d’informations », devenus inatteignables, sont remplacés par une ligne d’indication ; l’activation des illustrations passe par l’appui long ou les réglages. Le bouton « Diagnostic » d’un accueil vide disparaît, les diagnostics restant dans les réglages. Le choix « Conserver le dernier contenu sélectionné » est retiré. L’ouverture de l’accueil place le focus sur l’onglet ; le retour d’une application rend la carte quittée.

**Hôte.** 136 tests dans 26 suites, sans échec au dernier passage, dont 12 dans `NovaHomeFocusTest` (parcours à trois et six cartes visibles, appuis rapides et lents, avec et sans animation, rangée vide, heures et changements d’heure). `NovaPagesTest.leavingTheScreenReleasesHiddenPages` a échoué une fois sur un passage complet intermédiaire, puis a réussi dans trois passages isolés et les passages complets suivants ; la cause n’est pas établie. Lint : 0 erreur, 28 avertissements, 6 filtrés. Rendus inspectés : bienvenue du matin, de l’après-midi et du soir, accueil vide et accès limité, carte ciblée, retour dans le carrousel, trois et six cartes. Release non signée : 814 969 octets, SHA-256 `2003c1ed4bc3ef083ad3dc42f957f5e914ba7026d7d168bf86a802be2bc14e99`.

**Non vérifié.** L’APK d’instrumentation compile, sans AVD. Les tailles 720p, 1440p et 2160p n’ont pas de rendu propre à ces parcours. La 0.8.8 n’est pas installée sur le TCL : navigation, carte, message et retour d’une application de streaming restent à vérifier sur la TV.

## Avertissement d’assistance coupée (0.8.7)

**Ajout.** Quand l’assistance Accueil est choisie dans NOVA mais que le service n’est pas lié deux secondes après l’affichage d’un onglet principal, un message demande de la désactiver puis de la réactiver dans Accessibilité, et propose d’ouvrir cet écran. Il s’affiche une fois par processus de NOVA, ne remplace pas un dialogue déjà ouvert et n’écrit aucun réglage Android.

**Hôte.** 124 tests dans 25 suites, sans échec, dont 5 nouveaux (`NovaAssistNoticeTest`) : message après le délai avec le premier bouton ciblé et l’ouverture d’Accessibilité, une seule fois par processus, absent sans le choix, absent si le service est lié, absent si NOVA quitte l’écran avant le contrôle. Lint : 0 erreur, 28 avertissements, 6 filtrés. Rendu français `assist-off.png` inspecté ; le texte anglais n’a pas de rendu. Release non signée : 813 705 octets, SHA-256 `4d4a9382ba1d8014f1795da946b1bda6aaa3539d10f27360329a80f288527b39`.

**Instrumentation.** L’APK d’instrumentation compile ; aucun AVD utilisable.

**TV.** Release signée avec la clé du projet, 826 124 octets, SHA-256 `0ff563df6ef67f542fae8f1456679914a1e95b6e2cd3e9437e8c290c0dcdf507`, identique sur le TCL après installation en place pour l’utilisateur 0, puis compilée en `speed-profile`. Comme prévu, TCL a refusé de lier le service à l’installation et l’accessibilité s’est désactivée. NOVA a ensuite été lancé par ADB (démarrage à froid en 302 ms, un seul essai) : sur une capture prise environ 7 s plus tard, le message est affiché, avec le focus sur « Ouvrir Accessibilité ». L’ouverture de NOVA n’a pas réactivé l’accessibilité.

**Réactivation depuis le message.** Au journal, NOVA ouvre l’écran d’accessibilité à 00 h 12 min 57, puis le propriétaire entre dans « Assistance Accueil NOVA » et agit sur le réglage : une seule application est journalisée, à 00 h 13 min 05, sans refus de TCL. Le service est lié dans le même processus, `AUTO_START` restant `ignore`. Un appui Accueil injecté depuis les paramètres Android affiche l’accueil Google TV, puis NOVA 0,3 s après. La touche Accueil physique après cette réactivation et l’affichage du message après un redémarrage restent à vérifier.

## Redémarrage complet sur la 0.8.6

**Signalement.** Après un redémarrage, la TV arrive sur Google TV et la touche Accueil y ramène.

**Journal.** À 23 h 21 min 52, environ 6 s après que le système est prêt, TCL refuse de lier `NovaHomeRedirect` : `callee_does't_have_OP_AUTO_START_permission`. À environ 100 s de fonctionnement, NOVA n’a aucun processus, l’accessibilité est désactivée et aucun service n’est lié, bien que le rôle HOME désigne toujours NOVA. `appops` indique `AUTO_START: ignore`.

**Portée.** Le service ne démarre pas : aucun code de NOVA ne s’exécute et le délai de 90 s après démarrage n’entre pas en jeu. Une correction dans l’application ne peut pas lever ce refus. Il faut que le propriétaire autorise NOVA au démarrage automatique de TCL. L’autorisation donnée plus tôt dans la journée n’est pas en vigueur ; le moment où elle l’a perdue, ou si elle a jamais porté sur ce réglage, n’est pas établi. `com.tcl.guard` est désactivé pour l’utilisateur principal ; qu’il héberge l’écran d’autorisation n’est pas vérifié. Rien n’a été modifié sur la TV.

**Nouvel essai d’autorisation.** À 23 h 36, le propriétaire a désactivé puis réactivé le service dans l’accessibilité : TCL a refusé la liaison avec le même motif et `AUTO_START` reste `ignore`.

**Correction d’un constat antérieur.** La liaison obtenue vers 22 h 13 ne prouvait pas une autorisation de démarrage automatique. Le journal porte à 22 h 13 min 29 la même marque `ACCESSIBILITY_APPLY` qu’au passage sur le raccourci d’accessibilité à 23 h 13. Il est probable que ce volet ait lié le service sans le contrôle de TCL et que l’autorisation n’ait jamais été accordée, ce qui expliquerait la perte à chaque réinstallation et au redémarrage. Ce n’est pas établi.

**Piste.** `com.tcl.guard`, désactivé pour l’utilisateur principal, contient un service `autocontrolboot` et détient `UPDATE_APP_OPS_STATS`. Qu’il permette d’accorder ce démarrage n’est pas vérifié.

**Contournement vérifié.** Après le redémarrage, quatre refus ont eu lieu alors que NOVA n’avait aucun processus. NOVA a ensuite été lancé (à 23 h 49), puis le propriétaire a désactivé et réactivé le service : liaison sans refus, accessibilité activée, `AUTO_START` toujours `ignore`, processus alors gelé. Deux appuis Accueil injectés, depuis l’accessibilité puis depuis les paramètres Android, ramènent NOVA. TCL ne refuse donc pas la liaison quand le processus existe déjà : un seul essai après ce redémarrage, cohérent avec les liaisons et les refus relevés plus tôt. Après chaque redémarrage ou mise à jour, il faut ouvrir NOVA puis désactiver et réactiver le service.

## Touche Accueil après la veille (0.8.6)

**Correction.** L’assistance n’ignore plus l’accueil Google TV pendant les 10 s qui suivent le réveil : sa première apparition ouvre NOVA, y compris quand la TV l’affiche d’elle-même. Le délai de 90 s après démarrage, la fraîcheur de l’événement et les contrôles de verrouillage et de configuration restent.

**Hôte.** 119 tests dans 24 suites, sans échec, dont 3 nouveaux (`NovaHomeRedirectTest`) ; celui du réveil échoue avec la 0.8.5. Lint : 0 erreur, 28 avertissements, 6 filtrés. Release non signée : 813 249 octets, SHA-256 `6ccb715ffc97bf318aa53518d65e88a33a308ec36c7b52364f66b34d7072fe10`.

**TV.** Release signée avec la clé du projet, 826 124 octets, SHA-256 `77c6bd662710cb0fec4ac87c689f92a4ec9838b6d2bb2a3fcd0cbbacaa6263e6`, identique sur le TCL après installation en place pour l’utilisateur 0, puis compilée en `speed-profile`. Démarrage à froid en 295 ms, un seul essai. Comme à la 0.8.5, TCL a refusé de lier le service à l’installation et l’accessibilité s’est désactivée ; l’écran d’accessibilité de la TV a été ouvert pour que le propriétaire la rétablisse. Un premier essai du propriétaire à la télécommande, veille puis Accueil, a mené à Google TV. Le journal montre que l’assistance était restée coupée depuis l’installation : accessibilité désactivée, service non lié, aucune tentative de liaison. La correction du réveil n’a donc pas été testée. Dans cet état, l’écran d’accessibilité de la TV affiche pourtant « Activé » pour le service : il faut le désactiver puis le réactiver.

**Rétablissement avant le nouvel essai.** En parcourant cette liste vers le bas par appuis injectés, sans aucun OK, le passage sur la ligne du raccourci d’accessibilité a réactivé l’accessibilité et lié le service : le journal montre l’ouverture de son volet d’aperçu, puis la liaison dans les 20 ms. Effet de bord non voulu, observé une fois. Un appui Accueil injecté depuis cet écran a ensuite ramené NOVA. La veille suivie de la touche Accueil restait alors à vérifier.

**Essai du propriétaire, assistance active.** Le propriétaire confirme que cela fonctionne. Au journal, un appui Accueil qui interrompt l’économiseur d’écran affiche l’accueil Google TV, puis NOVA 0,2 s après. Après une veille de 7 s, le réveil par la touche Accueil de la télécommande rend directement NOVA : Google TV n’apparaît pas et aucun autre appui Accueil ne suit dans les 36 s. Ce réveil ne sollicite donc pas la correction. Un appui Accueil dans les 10 s suivant un réveil, une veille longue et un redémarrage restent à vérifier sur la TV.

## Grille Applications (0.8.5)

**Défaut.** Dans Applications, la grille défilée passait sur le titre, les filtres et la barre d’onglets : ni le défilement ni la grille ne découpaient leur contenu. Les listes de Réglages avaient le même mécanisme.

**Correction.** Un cadre simple découpe la liste sous le titre, et sous les filtres dans Applications. Les filtres restent en place, hors du défilement. Le défilement réserve de la place autour de l’élément choisi, pour que la tuile agrandie et son nom restent entiers.

**Hôte.** 116 tests dans 23 suites, sans échec, dont 3 nouveaux (`NovaLibraryTest`). Lint : 0 erreur, 28 avertissements, 6 filtrés. Release non signée : 813 353 octets, SHA-256 `e2dda5bf435bc66f29165c8538483926d8e97983c47fe037af0da86015e18f68`.

**Rendus inspectés.** `apps`, `apps-grid-top`, `apps-grid-middle`, `apps-grid-bottom` et `settings-scrolled` : titre, filtres et barre d’onglets restent dégagés, la tuile choisie et son nom sont entiers. Les rendus n’ont pas été comparés pixel à pixel avec la 0.8.4.

**TV.** Release signée avec la clé du projet, 826 124 octets, SHA-256 `ca4ac38ea80923a64d8e5f86dfd801b48e8a1f63965afc68bcd17d078f841306`, identique sur le TCL après installation en place pour l’utilisateur 0, puis compilée en `speed-profile`. Avec le D-pad injecté, la grille défilée jusqu’à la quatrième rangée laisse le titre, les filtres et la barre d’onglets dégagés, la tuile choisie reste entière avec son nom, et la remontée rend la première rangée et les filtres. La liste de Réglages défilée s’arrête sous son titre. Les captures n’ont couvert ni les autres filtres ni la page Masquées.

**Assistance Accueil après réinstallation.** Au moment de l’installation, TCL a refusé de lier le service (`forbid bind service`) et l’accessibilité est restée désactivée, bien que le propriétaire ait autorisé le démarrage automatique. La première capture `uiautomator events` du diagnostic ci-dessous a eu un effet de bord : à sa fin, l’accessibilité était de nouveau activée et le service lié. Aucun réglage n’a été écrit par commande. Le rétablissement sans cet outil n’est pas observé.

**Instrumentation.** Compilée, non exécutée.

## Touche Accueil après la veille · diagnostic sur la 0.8.4 et la 0.8.5

**Signalement.** Après la veille, la touche Accueil mène à Google TV.

**Journal.** Au réveil de 22 h 19, NOVA revient d’abord au premier plan. Deux appuis Accueil, 3,8 s et 5,6 s après le réveil, affichent Google TV. L’assistance ignorait alors tout accueil Google TV pendant 10 s après le réveil. Lors de deux réveils plus anciens, après une veille plus longue, la TV a affiché d’elle-même l’accueil Google TV 0,5 s et 1,1 s après le réveil.

**Événements.** Capture des seuls type, heure, paquet et classe des changements de fenêtre. Un appui Accueil depuis NOVA produit l’événement de `HomeActivity` de Google TV. Un second appui, Google TV déjà affiché, n’en produit aucun, alors que l’ouverture des paramètres juste après est bien captée.

**Cause.** Un accueil Google TV ignoré pendant le délai de réveil laisse l’utilisateur dessus : les appuis suivants ne signalent plus rien à NOVA. Il faut ouvrir une autre application ou NOVA pour en sortir. Le délai de 90 s après démarrage a le même mécanisme, non reproduit ici.

## Étape D · pages de sections conservées (0.8.4)

**Application.** Les cinq pages de section sont construites à la première visite puis gardées, cachées. Un changement d’onglet fait glisser deux pages existantes. Une page cachée est reconstruite quand ce dont elle dépend a changé : dimensions, en-tête, réglages, applications installées, et les données propres à sa section. L’Accueil met ses cartes à jour sans reconstruction. La page Applications est libérée 30 s après avoir été quittée. Quand NOVA quitte l’écran, les pages cachées sont libérées sauf l’Accueil, dont les vignettes hors fenêtre sont rendues. Sur `TRIM_MEMORY_BACKGROUND` et au-delà, tout est libéré.

**Écarts avec la spécification.**

- Une comparaison à la visite suivante remplace les marques « à rafraîchir » et `refresh()`. `draw()` reconstruit seulement la page affichée.
- Les sous-pages restent des pages éphémères distinctes, hors de la page de leur section.
- Sur `TRIM_MEMORY_BACKGROUND`, l’Accueil est libéré lui aussi, comme depuis la 0.8.2.
- La préconstruction des pages TV et NBA pendant l’inactivité n’est pas faite. À décider après la mesure.

**Mise au point.** Après Haut depuis une carte, Bas depuis le menu ne revenait pas à cette carte. NOVA mémorise désormais, par section, l’élément d’où part chaque appui. Le repli de la touche Bas lit le focus de la page affichée, car `Activity.currentFocus` reste vide sous Robolectric.

**Hôte.** Les 113 tests des 22 suites passent. Treize tests nouveaux (`NovaPagesTest`) couvrent la conservation de l’Accueil et du dernier élément focalisé, dix allers-retours sans nouvelle page, les cinq sections, les images des cartes après un retour, une carte entière près de la fin de la rangée, la reconstruction après un réglage, la mise à jour des données, la liste TV, la libération à 30 s et en arrière-plan, le pavé, un glissement interrompu et la libération mémoire des pages remplacées. Le test de fuite de `NovaHeaderTest` porte maintenant sur les pages remplacées, les pages conservées restant vivantes. Les assertions de focus de `NovaEightTest` sont inchangées. Le lint debug signale 28 avertissements, aucune erreur, et en filtre 6. Les APK debug, release et instrumentation sont compilés. L’APK release non signé fait 813 193 octets, SHA-256 `0c9c2b8788d99910f6aeb493ddb903c40b3e43c639bcbb25ba759fae322d6891`.

**Rendus.** 101 rendus comparés à ceux de la 0.8.2. La bande de l’en-tête est identique. Seize images diffèrent plus bas, dont dix qui diffèrent aussi entre deux exécutions du code 0.8.2. Parmi les six autres, `missing.png` garde l’écart faible déjà vu en 0.8.3 (au plus 17 niveaux sur 255). Les cinq restantes sont des vues de l’Accueil où une image de carte ou de fond n’est pas décodée au même instant. Avec une pause réelle ajoutée temporairement avant les captures de `NovaEightTest`, `v80-glow` et `v80-restored` deviennent identiques à la 0.8.2, et `v80-cinema` et `v80-pad` ne diffèrent plus que par le fond désormais chargé. `v70-motion-00-home`, qui montre le fond et des images de cartes plus tôt qu’en 0.8.2, n’a pas été rejoué avec pause. Une première version du correctif de la rangée modifiait aussi trois vues du carrousel ; elles sont redevenues identiques avec la version livrée.

**TCL 65C89L.** La 0.8.4 (code 14, non débogable) est installée en place avec le même certificat. L’APK signé fait 826 124 octets, SHA-256 `b73a7469be5eba5cafce02f3197a4d04ebe8f522b6815395cbeade8d8625ba52`, identique sur la TV. ART indique `verify` juste après l’installation. Les 20 paquets désactivés sont inchangés. Contrôles à la télécommande simulée, sur captures :

- Accueil, TV puis Accueil : la même fenêtre de cartes revient, le focus est sur « Accueil » et Bas ramène à la carte quittée en mode cinéma.
- NBA et Réglages : Bas entre dans la page, Haut revient à l’onglet.
- Applications : Bas revient au dernier élément traversé (le filtre « Vidéo » après une remontée depuis la grille), après un aller-retour comme après la reconstruction de la page.
- Pavé ouvert sur l’Accueil puis fermé : l’Accueil et le focus de l’onglet reviennent.
- Page Applications quittée : 422 vues deux secondes après, 292 après 36 s.
- Netflix pendant 20 s, sans lecture : 119 vues en arrière-plan (l’Accueil seul), PSS de 207,6 Mio avant de partir et 136,8 Mio en arrière-plan. Un seul essai.

**Défaut trouvé et corrigé sur la TV.** Au retour de Netflix, Bas ramenait à une carte proche de la fin de la rangée, coupée à droite : le défilement était demandé avant l’élargissement de la rangée en mode cinéma, et se trouvait limité à l’ancienne largeur. Le mécanisme existait avant l’étape D, que le retour direct à la carte rend plus fréquent. Un test le reproduit, et la version livrée a été recontrôlée sur la TV. Les autres contrôles ci-dessus ont porté sur la 0.8.4 précédant ce correctif.

**Accessibilité.** Pendant ces contrôles, `NovaHomeRedirect` figurait dans les services activés, mais l’accessibilité restait globalement désactivée et aucun service n’était lié. Le journal système montrait le gestionnaire de démarrage automatique de TCL refuser le lancement du service de NOVA à la réinstallation, faute d’autorisation de démarrage automatique. La redirection de la touche Accueil n’a donc été vérifiée qu’ensuite (paragraphe suivant). Les campagnes précédentes démarraient NOVA avec `am start -S`, et un arrêt forcé retire une application des services d’accessibilité activés : c’est la cause probable de l’autorisation absente relevée après les versions précédentes, non vérifiée à l’époque. Les mesures de cette version évitent l’arrêt forcé, à la demande du propriétaire, et la liste des services activés est restée inchangée.

**Touche Accueil, après autorisation.** Le propriétaire a ensuite indiqué avoir autorisé NOVA dans le démarrage automatique de la TV (voir la correction sous « Redémarrage complet »). Le service est alors lié (changements de fenêtre seuls, aucune capacité), l’accessibilité est activée et aucun nouveau refus n’apparaît au journal. Avec un appui Accueil injecté par ADB (`input keyevent 3`), deux essais depuis Netflix et deux depuis les paramètres Android ramènent NOVA au premier plan, constaté à 1 s puis à 4 s. Deux appuis depuis NOVA le laissent au premier plan. Le journal système montre l’accueil d’origine lancé d’abord, puis NOVA par la redirection : une apparition brève de l’accueil d’origine reste possible et n’a pas été mesurée. Après les essais, le service reste activé et lié au même processus. Le propriétaire confirme ensuite que le bouton Accueil de la télécommande physique ramène NOVA depuis Netflix. Ne sont pas vérifiés : la sortie de veille et le démarrage de la TV.

**Mesures.** Voir PERFORMANCE.md. Après la dernière campagne, NOVA reste installé en `speed-profile`.

**Instrumentation.** Compilée, non exécutée.

## Étape C · en-tête unique (0.8.3)

**Application.** Le logo, les onglets, l’indicateur, le badge d’état et les horloges sont construits une fois par `NovaHeader`, puis déplacés dans la page affichée. La spécification prévoit une couche racine distincte. Les vues sont ici rattachées à l’en-tête de chaque `NovaStage`, car les pages et les tests cherchent les onglets dans la page courante. L’étape D devra revoir ce rattachement si deux pages conservées glissent ensemble. Un changement d’horloge, de langue, d’échelle ou d’animation reconstruit l’en-tête.

**Défaut trouvé et corrigé.** La première 0.8.3 retenait en mémoire les pages Accueil quittées : l’Accueil enveloppe les écouteurs de focus des onglets, qui sont désormais conservés. La campagne de mesure l’a révélé (voir PERFORMANCE.md). Un test a reproduit la fuite avec trois pages retenues, puis passe après la remise en place des écouteurs propres aux onglets à chaque rattachement.

**Hôte.** Les 100 tests des 21 suites passent. Quatre tests nouveaux vérifient l’identité des onglets et des deux horloges après dix changements d’onglet, les sous-pages et le pavé, la libération des pages Accueil quittées et la reconstruction après un réglage d’horloge. Les assertions de focus de `NovaEightTest` sont inchangées. Le lint debug signale 28 avertissements, aucune erreur, et en filtre 6. Les APK debug, release et instrumentation sont compilés. L’APK release non signé fait 810 761 octets, SHA-256 `a68166b23cc3a5077c96bb10ab548887af25c14d7a1bcd2a0ab2001155efdf8e`.

**Rendus.** 101 rendus comparés à ceux de la 0.8.2. La bande de l’en-tête, soit les 126 pixels du haut, est identique sur tous. Onze images diffèrent plus bas. Dix d’entre elles diffèrent aussi entre deux exécutions du code 0.8.2. La onzième, `missing.png`, présente un écart reproductible et faible sur un aperçu de papier peint : au plus 16 niveaux sur 255.

**TCL 65C89L.** La 0.8.3 corrigée (code 13, non débogable) est installée en place avec le même certificat. L’APK signé fait 822 028 octets, SHA-256 `b873b3d1f8ce46bb8f8d879b77e1d9057d20ecd36f71cd0018f223b3212114bf`, identique sur la TV. ART indique `verify` juste après l’installation, puis `speed-profile` après usage et compilation. Sur cet APK, Haut depuis l’Accueil atteint l’onglet « Accueil », un aller-retour vers TV et NBA revient à l’Accueil, deux appuis sur Bas masquent l’en-tête en mode cinéma et Haut le rétablit avec « Accueil » sélectionné. Les 20 paquets désactivés sont inchangés. Android n’accorde toujours pas l’accessibilité à NOVA.

Les contrôles suivants ont porté sur la première 0.8.3, avant la correction de la fuite, et n’ont pas été rejoués : focus des onglets sur chaque section, aller-retour entre l’onglet Applications et ses filtres, pavé ouvert par-dessus l’en-tête puis refermé sur son bouton, et capture vidéo d’un glissement montrant un en-tête immobile et un indicateur mobile sur 37 images.

**Instrumentation.** Compilée, non exécutée.

## 0.8.2 sur le TCL 65C89L

Contrôles physiques du 4 décembre, pilotés par ADB, après la validation sur l’hôte décrite plus bas.

**Installation.** Mise à jour en place par la 0.8.2 release (code 12, non débogable), signée sans signature v4 avec la clé debug du projet `.gradle\android-user\debug.keystore`, certificat `863a4e8b…df5fb0`. L’APK fait 822 028 octets, SHA-256 `b00425570cd6d752a8aeb745488c9d3dfd86834bf2224d3d97f234c61d3c50e4`, identique sur la TV. L’historique local reste activé avec sept entrées, comptées dans l’interface sans exporter les titres. Les 20 paquets désactivés sont inchangés. ART indique `verify`, motif `cmdline`, juste après l’installation, puis `speed-profile` après usage et nouvelle compilation. Cette première installation, lancée sans nom d’utilisateur, a aussi inscrit le paquet pour le profil secondaire 10 de la TV, sans données.

**Affichage.** Les cartes, tuiles d’applications et tuiles de chaînes ont des coins arrondis, contrairement aux rendus de l’hôte. Une capture vidéo d’un aller-retour Accueil et TV montre un glissement progressif sur 38 images, sans saut ni page bloquée. Au changement de minute sur l’onglet TV, seuls un chiffre de l’horloge et la barre de progression de la chaîne sélectionnée changent, le focus reste en place et une seule trame est rendue en 12 s.

**Libération en arrière-plan.** Avec le signal envoyé par ADB derrière les réglages Android, le PSS passe de 136,9 à 74,2 Mio et les vues de 116 à 8. Après Retour, l’écran est identique et la carte sélectionnée garde le focus. Après trois minutes de lecture réelle d’une reprise Netflix, la page était libérée. Au retour, le fond, le titre et la rangée étaient reconstruits. Ce retour a été provoqué par un lancement explicite de l’activité, qui place le focus sur « Reprendre » comme tout nouvel appel sans catégorie Home.

**Parcours.** Les onglets TV, NBA, Applications et Réglages s’ouvrent. Le guide affiche la grille. Le pavé à l’écran propose France 2 pour 2 et L’Équipe pour 21, puis se ferme sans rien ouvrir. Les touches numériques 2 puis 21, injectées, ouvrent Molotov après le délai de saisie. Molotov affichait alors son écran de connexion : ni la chaîne demandée ni la lecture des directs ne sont vérifiées. Molotov et YouTube démarrent depuis la bibliothèque et Retour depuis YouTube ramène NOVA.

**Home.** Android n’accorde pas l’accessibilité à NOVA, avant comme après la mise à jour. La touche Home injectée ouvre Google TV. La réactivation de l’assistance revient au propriétaire et reste à vérifier.

**Défaut observé.** Sur l’onglet Applications, la grille défilée recouvre le titre et les filtres et passe sous la barre d’onglets, car la zone défilante ne découpe pas son contenu. D’après l’historique git, ce code est antérieur à la 0.8.2. La comparaison à l’écran avec une version précédente n’a pas été faite. Non corrigé.

**Instrumentation.** Non exécutée, ni sur la TV ni sur un AVD.

## Lot 2 de l’audit · 0.8.2 sur l’hôte

**Application.** Les correctifs 08 à 12, 14, 15, les tests et la version 0.8.2 (code 12) sont commités. Le 13 est remplacé par l’étape A déjà en place. Le 08 est adapté : le fond garde la reprise de l’image du fond remplacé, copie aussi le fond neutre et affiche sans fondu une image déjà en mémoire.

**Défaut trouvé et corrigé.** `AuditLotTwoTest` n’avait jamais été exécuté. Un test ajouté a montré que la libération en arrière-plan du correctif 11 perdait la carte sélectionnée : au retour, le focus revenait au bouton principal. Le focus est maintenant relevé avant la libération.

**Compilation et tests.** Le wrapper, avec le JDK 21 d’Android Studio, a produit les APK debug, release non signé et instrumentation. Les 96 tests des 20 suites passent sans échec, erreur ni test ignoré. Le lint debug signale 28 avertissements et en filtre 6 par le fichier de référence. L’APK release non signé fait 810 189 octets, SHA-256 `6a39326ac0661779169e10a6aa5a5a7bce92b6ea23fd4c970adcffd2058c9239`.

**Rendus.** Inspection de l’accueil, des applications, d’une page TV et de la page NBA pendant un changement d’onglet. Le canevas logiciel de l’hôte n’applique pas le découpage par contour du correctif 09 : cartes, tuiles de chaînes et illustrations y apparaissent à coins carrés. Une sonde temporaire a aussi montré que l’hôte termine le glissement immédiatement, avec ou sans le correctif 15. Les arrondis et le glissement restent à vérifier sur la TV.

**TCL et instrumentation.** La TV a cessé de répondre à ADB après le diagnostic ART. La 0.8.2 n’est pas installée. Aucun contrôle physique, aucune mesure et aucune instrumentation ne lui sont attribués.

## Fluidité A · mises à jour de l’accueil

**Compilation.** Le wrapper a produit les APK debug, release et instrumentation. La release installée sur le TCL est la 0.8.1 (code 11), signée avec le certificat de test convenu. Son SHA-256 est `14696515d93670593e4f2e354480d0270db7c65a30a8bf0dbcdfefc943fedfaa`. Après mise à jour en place avec vérification de l’APK installé, `pm art dump` indique `arm: verify`, motif `cmdline`.

**Hôte.** Les 89 tests debug de 19 suites passent. Sur un accueil de trois cartes, le scénario renouvelle le titre de la troisième puis supprime la première. Il vérifie l’identité de la page, le maintien du focus sur le même contenu et le repli sur la voisine si le contenu sélectionné disparaît. Un test de dessin contrôle le pixel de la première image reprise après reconstruction. Le parcours de l’activité vérifie aussi la présence immédiate du fond après reconstruction forcée. Inspection des rendus de l’accueil, du fond brut, des rangées de trois et six cartes et des applications.

**TCL physique.** Une carte sélectionnée a ouvert Netflix, dont la session Android indiquait une lecture active. Un lancement explicite de l’activité NOVA a ramené le focus sur la carte Netflix. Une capture de huit secondes commencée une seconde avant le retour a fourni 74 images. La comparaison d’une zone du fond à droite, avec des références prises sur l’accueil neutre puis sur la carte, a trouvé zéro image correspondant au papier peint neutre. La zone finale concorde avec le fond avant lecture. Ce contrôle porte sur une reprise et une région de l’écran. Seuls les résultats numériques sont conservés. Les mesures de démarrage, mémoire et trames figurent dans PERFORMANCE.md.

**Instrumentation.** L’AVD Android TV API 34 requiert un pilote d’accélération absent sur cet hôte. L’essai en émulation logicielle est resté hors ligne au cours de la fenêtre d’essai de cinq minutes. L’instrumentation est compilée, son exécution reste à vérifier.

## Étape 4 · retrait du code Plume inactif

L’étiquette locale `archive/plume-1.8` conserve le commit `4447ef6` avant nettoyage. Les 36 fichiers Plume inventoriés, l’ancienne activité, CueSports, Remap et leurs ressources inutilisées ont été retirés. NOVA conserve le tri des applications TV, l’affichage des numéros d’épisode, la lecture des horaires et la construction des requêtes NBA, l’identité des touches et le transfert versionné des chaînes.

**Compilation.** Le wrapper a produit les APK debug, release et instrumentation depuis un répertoire de compilation nettoyé en 2 min 53 s, tests et lint compris. Le lint debug signale 27 avertissements hors baseline. Les deux APK release ont les mêmes attributs de paquet, activités de lancement, permissions et exigences matérielles selon aapt2. Les assets de la release précédente sont identiques octet pour octet. Les 72 identifiants de ressources disparus appartenaient aux anciens écrans.

**Tests sur l’hôte.** Les 87 tests des 19 suites passent, dont les scénarios d’audit, le catalogue TV, la NBA, le transfert des réglages et huit cas couvrant les fonctions déplacées. Le total précédent était de 382 tests avec les suites Plume. Les suites de vues ont produit 124 rendus. L’inspection d’un échantillon couvre notamment l’accueil, les applications, la NBA et le pavé numérique. L’APK d’instrumentation a été compilé. Les contrôles physiques ci-dessous utilisent la release.

**Vérifications sur le TCL 65C89L.** La mise à jour en place avec le certificat de test convenu a conservé les sept entrées de l’historique. La 0.8.1 release nettoyée (code 11, non débogable) installée a le SHA-256 `066e80d9794e323f884047ea44497fc0a233cf6a1e8de3604f741b8a6a7243af`. ART arm indique `verify`, motif `cmdline`, après la demande de compilation en mode speed. Vingt paquets sont désactivés pour l’utilisateur principal.

Les onglets TV, NBA, Applications et Réglages s’ouvrent. Le guide affiche la grille. Les numéros 2 et 21 affichent la bonne chaîne puis ouvrent Molotov après OK. La bibliothèque lance Molotov et YouTube. Depuis YouTube, Home ouvre Google TV. Une reprise Netflix ouvre le lecteur avec une session en lecture. La sélection d’une carte Netflix change le fond. Le mode de sortie est 3840 × 2160 à 60 Hz, la fenêtre et le canevas mesurent 1920 × 1080. La campagne de trois cycles figure dans PERFORMANCE.md.

## Étape 3 · réception physique de la release 0.8.1

**Compilation et hôte.** Les APK construits à l’étape 2 utilisent le code version 11 au commit applicatif `b5614e9`. Les 382 tests de 51 suites ont réussi. L’APK release non signé de 831 485 octets a ensuite été signé avec la clé debug expressément autorisée. L’empreinte du certificat est `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0`. L’APK signé fait 842 508 octets.

**Installation.** Avant la mise à jour en place, le certificat de l’APK installé a été comparé à celui de la clé. Les fichiers de préférences et d’historique ont été sauvegardés avec run-as, relus et validés comme XML dans un dossier privé ignoré par Git. Après installation et après la campagne, le SHA-256 du paquet installé correspond à l’APK signé : `ed13936cfd9133e40e644f0e3be73ed2dfdf5fdd82d817b460b5c8cfd5115a80`. La version installée est **0.8.1 release**, sans indicateur DEBUGGABLE. ART arm indique **verify** avec motif **cmdline** malgré le succès retourné pour la demande speed.

**Parcours sur le TCL par ADB.** Les quatre onglets TV, NBA, Applications et Réglages ont été ouverts. Deux cartes de reprise Netflix étaient visibles. En ciblant une carte Netflix depuis l’accueil neutre, le fond change sur la zone contrôlée à droite du héros. L’ouverture d’une reprise a lancé Netflix et une session multimédia Netflix a indiqué lecture en cours. L’historique local est activé, avec sept entrées dans la sauvegarde et sept dans l’interface après mise à jour. Ce contrôle compare les nombres sans exporter les titres. Le guide affiche la grille. Les numéros 2 et 21 proposent France 2 et L’Équipe et la confirmation de chacun ouvre Molotov. La lecture vidéo de ces deux directs reste à confirmer dans Molotov. Depuis la bibliothèque, Molotov et YouTube démarrent. Le Home injecté depuis YouTube ramène Google TV. Au dernier contrôle, Android n’accordait pas l’autorisation d’accessibilité à NOVA. Les 20 paquets désactivés sont identiques à la liste de référence.

Les trois cycles complets et la régression de mémoire sont consignés dans [les résultats de performance](PERFORMANCE.md). Aucune nouvelle mesure à la télécommande physique n’est attribuée à cette étape.

## Audit · correctifs 0.8.1

Avec le seul patch 05, AuditScenarioTest a exécuté quatre scénarios. Le masquage passe. B3 perd le chiffre 1, B5 conserve la vue périmée après reprise et Droite maintenue atteint Réglages au lieu de TV. Le test livré par l’audit nécessitait une signature Unit pour JUnit 4. Le scénario B5 utilise Applications et annule les images en attente pour isoler le rafraîchissement différé du redessin indépendant des illustrations.

Le wrapper a ensuite compilé les APK debug, release non signé et instrumentation en version 0.8.1 (code 11). Les 382 tests de 51 suites passent sans erreur, échec ou test ignoré, dont les quatre scénarios et les cinq tests logiques applicables. Les deux tests propres au patch 03 reporté sont restés dans le dossier d’audit. Les parcours existants TV et NBA passent avec le chargement différé de 320 ms. Le contrôle critique release ne rapporte aucune erreur ni avertissement. Inspection visuelle des transitions, de la rangée cinéma, du catalogue, du calendrier NBA et du guide parmi les 124 rendus. À la fin de cette étape sur hôte, le paquet effectivement installé sur le TCL était toujours 0.8.0 debug, ART arm verify (bg-dexopt).

## Audit du 4 décembre · étape 1

La campagne `20261204-014318-0.8.0-debug` a terminé ses trois cycles sur le TCL avec NOVA 0.8.0 debug et ART arm `verify` (`bg-dexopt`). Cette étape mesure l’APK déjà installé, sans nouvelle compilation ni suite sur hôte. Les actions ont été injectées par ADB. Les rapports bruts et les CSV sont sous `diagnostics/TCL-65C89L/performance-nova/`.

Le script local lit la cible dans `ANDROID_SERIAL`, transmet directement les arguments ADB pour préserver `am start -W` et vérifie la présence de `--duration` avant d’employer le repli `--longpress`. Le premier essai s’était arrêté sur le conflit PowerShell avec `-W`. Le script et ses corrections restent dans le dossier d’audit non suivi. [Référence chiffrée](PERFORMANCE.md)

## 0.8.0 · compilation, hôte et téléviseur

Le wrapper du dépôt a construit le debug, l’APK de production non signé et l’instrumentation sur une extraction propre du commit applicatif `23d8a08`. Les 125 tâches ont réussi en 3 min 29 s. Les 373 tests de 49 suites ont réussi, avec zéro échec, erreur ou test ignoré. Les 4 tests de l’installateur et les 2 tests du collecteur matériel ont également réussi. Debug et release rapportent chacun 0 erreur et 147 avertissements après le filtre historique de 7 erreurs et 18 avertissements. Le contrôle `lintVitalRelease` exécuté indépendamment a rapporté zéro erreur et zéro avertissement.

Un second passage complet a utilisé les instantanés locaux ESPN, calendriers français et XMLTV de référence. Les 101 rendus généraux et les 23 rendus NOVA Live couvrent aussi les parcours avec données publiées. La grille de référence retient 26 chaînes du catalogue sur les 574 identifiants et 48 918 émissions de la source.

Les tests de régression couvrent les onglets, le focus, le pavé, les couleurs des favoris et deux événements Home distincts rapprochés. Le contrôle des APK vérifie les quatre permissions existantes, l’activité principale, le service protégé par BIND_ACCESSIBILITY_SERVICE, les 26 logos et leurs crédits et les neuf WebP de démonstration propres au debug. Version 10, minimum API 26, cible 36. L’APK debug fait 3 468 994 octets (SHA-256 `3537cd652e19e438716f97ed46d051b2e7dc07fd10f42a1e49c49c8b46d0e325`). L’APK de production fait 831 005 octets (SHA-256 `12fbc17d943790d14de0c9c51cbc6d42858cbcc57cf021aaa93657aaecb844e2`). La signature v2 correspond au certificat du debug 0.7.0. Le vérificateur de signature rejette comme attendu le paquet de production non signé. Les empreintes SHA-256 du paquet livré et du paquet installé sont identiques. Sur cet APK, le test matériel a obtenu RESULT_OK pour les onglets, le mode cinéma, le pavé, le guide et les dimensions de fenêtre. Avec le choix local d’historique conservé, il a lu deux reprises Netflix et constaté NBA Extra en première position. [Réception et limites](TCL_080_VALIDATION.md) · [Mesures](PERFORMANCE.md) · [Galerie](visual-qa/0.8.0/README.md)

## NOVA TV 0.7.0 · validation sur TCL 65C89L

**Compilation.** Le wrapper a exécuté 125 tâches sur une extraction propre du commit applicatif `f3dc19e` en 6 min 8 s. Les 370 tests de 48 suites ont réussi, avec zéro erreur, échec ou test ignoré. Les quatre tests de l’installateur et les deux tests du collecteur matériel ont également réussi. Le SDK a vérifié la signature de mise à jour, les quatre permissions, l’unique activité exportée et les 26 logos avec leurs crédits. L’APK installé a la même empreinte que l’APK debug livré.

**Lint.** Debug et release rapportent chacun 0 erreur et 146 avertissements après application du fichier de référence historique qui filtre 7 erreurs et 18 avertissements. Le nouvel avertissement `VectorRaster` porte sur le dessin vectoriel. Le contrôle critique de production `lintVitalRelease` a terminé avec zéro erreur et zéro avertissement.

**Vues Android.** Les 95 rendus de l’interface et les 23 rendus NOVA Live ont été inspectés. Les tests exercent la continuité du défilement, le retour vers la première carte, la dernière carte, le focus indépendant de la sélection, les interruptions de transition, la saisie lente du pavé, les changements d’horaire de NBA Extra et le repli en l’absence de programme. Les captures UHD de laboratoire utilisent une fenêtre UHD et des données de test. [Galerie et comparaison](visual-qa/0.7.0/README.md)

**Instrumentation physique.** Le premier parcours s’est arrêté sur Guide. Un second essai au commit `d7e4e89` a distingué la commande adressée à la fenêtre et la touche injectée dans le système. Sur le TCL, l’injection Android de 234 a ouvert le pavé. La saisie de 2, l’attente de 1,7 s, la saisie de 1, l’effacement et le retour à l’accueil ont réussi. L’enchaînement TV, NBA, Applications et Accueil a atteint sa destination. La fenêtre NOVA a ouvert le guide à la réception de GUIDE. L’injection système de GUIDE a laissé sa page sur Accueil en lui faisant perdre le focus. Le parcours isolé a terminé avec RESULT_OK. Le test par injection et l’appui physique RC933B sont documentés séparément. [Télécommande](REMOTE_CONTROL.md) · [Mesures](PERFORMANCE.md)

**Parcours à l’écran sur le TCL.** L’entrée Guide TV du catalogue a ouvert la grille. Le pavé a présenté France 2 puis L’Équipe et la confirmation de chaque numéro a lancé Molotov. Pour 21, le déplacement de 2 à 1 a inclus une pause de deux secondes. L’accueil, le guide, le pavé et le diagnostic ont été capturés localement. Ces fichiers de l’installation personnelle sont exclus des sources distribuées.

**Réception restant à effectuer devant le téléviseur.** Vérifier les premières images et les droits de lecture des éditeurs, le profil et la position repris par Prime, l’édition de NBA Extra pendant une diffusion, les chaînes d’un tuner accordé, les boutons natifs et le cycle veille/réveil. Le choix de NOVA comme accueil d’Android reste à la main du propriétaire. [Procédure à la télécommande](TCL_FIRST_BOOT_VALIDATION.md)

## NOVA TV 0.6.0 · validation avant réception

**Compilation et tests.** Le wrapper a exécuté 125 tâches en 3 min 59 s sur une extraction propre du commit applicatif `68f170d`. Les 365 tests Android/JVM ont réussi dans 47 suites, sans échec, erreur ni test ignoré. Les quatre tests de l’installateur et les deux tests du collecteur matériel sur données simulées ont aussi réussi. L’APK d’instrumentation compilé pèse 122 844 octets. [APK et empreintes](PERFORMANCE.md)

**Lint.** Les contrôles complets debug et production rapportent chacun 0 erreur et 145 avertissements. Le fichier de référence historique filtre en plus 7 erreurs et 18 avertissements par variante. Le contrôle critique de production exécuté séparément (`lintVitalRelease`) ne relève aucun problème.

**Rejeux de référence.** Le lecteur du guide a trouvé 48 918 programmes et 574 chaînes dans le fichier France du 30 novembre. Après association de 26 chaînes et conservation de 2 396 émissions, 25 chaînes avaient un programme en cours et un suivant. Lecture du cache et analyse ont pris 837 ms sur cet hôte. Sur les 94 matchs du jeu NBA, 14 comportaient une diffusion française identifiée, dont 5 via TVSports et 9 via Prime.

**Parcours vérifiés sur hôte.** Les tests exercent l’activation depuis les réglages, la collecte avant la limite des cartes, le passage A/B/A avec changement de numéro de ligne, la recréation du dépôt, la lecture vide ou indisponible, le choix de durée et de capacité, le retrait puis la nouvelle progression. Les liens de catalogue sont reconstruits à partir d’identifiants publics contrôlés. L’intention HOME retourne à Accueil. Les essais de télécommande couvrent le choix du système, la touche apprise, les répétitions, la suppression d’association et le passage des touches protégées. Le banc TV existant rejoue l’ouverture de 21, le retour en page 1, CH± et le guide.

**Rendus des vues Android.** Les 86 rendus généraux et les 23 rendus NOVA Live ont été inspectés. La sélection ci-dessous en conserve 21 à leur définition d’origine. Les images proviennent du jeu de données de test, à l’exception de la grille de programmes qui rejoue le fichier de référence daté du 30 novembre. Les captures UHD proviennent d’une fenêtre de test mesurée à 3 840 × 2 160. La mesure sur téléviseur reste à effectuer.

| Parcours | Rendus |
| --- | --- |
| Cinéma et cadrage | [Classique](visual-qa/0.6.0/classic.webp), [Naturel](visual-qa/0.6.0/natural.webp), [Cinéma 55 %](visual-qa/0.6.0/cinema-55.webp), [Intense](visual-qa/0.6.0/intense.webp), [Intense UHD](visual-qa/0.6.0/intense-uhd.webp), [image sombre](visual-qa/0.6.0/dark.webp), [portrait](visual-qa/0.6.0/portrait.webp) |
| Apparence et fonds locaux | [Aperçu cinéma](visual-qa/0.6.0/cinema.webp), [collection](visual-qa/0.6.0/wallpapers.webp), [Horizon](visual-qa/0.6.0/horizon.webp), [Aurore](visual-qa/0.6.0/aurora.webp) |
| Historique | [Réglages](visual-qa/0.6.0/history.webp), [rangée mixte](visual-qa/0.6.0/observed.webp), [menu contextuel](visual-qa/0.6.0/actions.webp) |
| Télécommande et diagnostic | [Home](visual-qa/0.6.0/home-button.webp), [YouTube](visual-qa/0.6.0/youtube.webp), [événements](visual-qa/0.6.0/remote.webp), [téléviseur](visual-qa/0.6.0/hardware.webp), [affichage](visual-qa/0.6.0/display.webp) |
| NOVA Live | [Première page](visual-qa/0.6.0/catalogue.webp), [guide](visual-qa/0.6.0/guide.webp) |

**Matériel.** ADB n’a signalé aucun appareil connecté. Le seul émulateur configuré est un Pixel 9 Pro et le pilote d’accélération est absent (code 6). L’acceptation physique 0.5.1 et le retour 0.5.2 proviennent du propriétaire de la RED. La première installation de la 0.6.0 et la campagne TCL restent à faire sur matériel. [Résultats RED](RED_CONNECT_TV_COMPATIBILITY.md) · [Réception TCL](TCL_FIRST_BOOT_VALIDATION.md)


## NOVA TV 0.5.2 · stabilisation du 1er décembre 2026

**Base physique.** Sur la RED Connect TV V3, la 0.5.1 a réussi 36 des 37 contrôles applicables exécutés. Le sélecteur Prime à chaud a été l’unique échec. La base locale était propre à `1a07afa`. Les confirmations de direct Molotov concernent France 2, ARTE, BFMTV et Franceinfo. [Procès-verbal RED](RED_CONNECT_TV_COMPATIBILITY.md)

**Compilation et régressions.** Le wrapper a compilé les APK debug, production non signée et instrumentation (122 880 octets) depuis une extraction propre du commit applicatif `6b14877`. Les 360 tests Android/JVM ont réussi dans 46 suites, sans échec, erreur ni test ignoré. Les quatre tests séparés de l’installateur ont réussi. Les 94 rendus Android ont été inspectés, dont 71 pour les parcours généraux et 23 pour NOVA Live, jusqu’en 3 840 × 2 160. [APK et empreintes](PERFORMANCE.md)

**Lint.** Les analyses complètes debug et production donnent chacune zéro erreur et 145 avertissements après application du fichier de référence historique. Celui-ci filtre 7 erreurs et 18 avertissements dans chaque variante. Le contrôle des problèmes critiques de production (`lintVitalRelease`) ne signale aucun problème.

Le rejeu du guide France du 30 novembre retrouve les 48 918 programmes du fichier et 25 chaînes avec émission en cours et suivante, sur 26. Le rejeu NBA retrouve 94 matchs et 14 avec une couverture française identifiée. Ces résultats portent sur les fichiers de référence datés.

**Navigation.** Le test ouvre 21 depuis l’accueil, entre puis revient dans l’onglet TV, change de page, revient du guide, déclenche un lien de chaîne et simule le retour du diffuseur. Il vérifie la première chaîne active avec TF1 désactivée, l’indépendance du curseur du guide et la conservation de la demande 21 pour CH±. Le rendu de référence montre le catalogue d’origine sur sa première page. [Catalogue](visual-qa/0.5.2/catalogue.webp)

**Reprises.** Les tests suivent l’activation à la télécommande, deux épisodes distincts, leur remplacement dans le fournisseur, le repli vers l’application, la republication et la suppression. Les scénarios couvrent aussi la fin de lecture, le retrait explicite, l’épisode suivant publié simultanément, les délais de conservation, la limite de 48 titres, la révocation, la désinstallation et l’exclusion du transfert de réglages. Le diagnostic garde le dernier changement entre deux relevés vides. Les rendus montrent la carte historique avec son contour entier et les actions disponibles. [Carte historique](visual-qa/0.5.2/observed.webp) · [Menu à l’appui long](visual-qa/0.5.2/actions.webp)

**Essai sur téléviseur.** ADB n’a signalé aucun appareil. Le seul émulateur configuré est un Pixel 9 Pro et le pilote d’accélération est absent (code 6). L’installation manuelle de la 0.5.2, le parcours Prime A/B/A et la réception du TCL restent à vérifier sur matériel. [Protocole Prime](CONTINUE_WATCHING.md) · [Feuille de réception TCL](TCL_COMPATIBILITY.md)

## NOVA TV 0.5.1 · livraison du 1er décembre 2026

**Compilation.** Extraction Git propre de `1955827`, après le commit applicatif `7cdc0cc`. Le wrapper a exécuté 123 tâches en 2 min 49 s. Les APK debug, production non signée et instrumentation ont été générés. Le SDK a vérifié l’identité, la signature du debug et les 26 ressources de chaîne dans chacun des deux APK applicatifs. [Fichiers et empreintes](PERFORMANCE.md)

**Régressions.** 354 tests Android/JVM réussis dans 45 suites, zéro erreur, échec ou test ignoré. Les quatre tests de l’installateur ont réussi séparément. Les contrôles incluent les chiffres et CH± historiques, le changement de version de Molotov, le rejet des destinations non autorisées, la confirmation manuelle, les identités régionales et UHD, le passage à l’heure d’hiver, le cache partagé, corrompu et expiré, le contraste des logos et les appuis NBA courts, répétés, maintenus et annulés. Le rejeu des données NBA de référence retrouve 94 matchs, dont 14 avec une couverture française identifiée.

**Lint.** Debug donne zéro erreur et 145 avertissements. Le fichier de référence historique filtre séparément 7 erreurs et 18 avertissements. Lint vital de production donne zéro problème.

**Intégrations réelles.** Le client compilé de NOVA a reçu l’archive France par HTTPS, puis HTTP 304. Les octets décomprimés sont identiques à ceux utilisés pour la comparaison indépendante et le rejeu par le lecteur XMLTV. À 20 h 05, le rejeu conserve 2 396 émissions après fenêtrage et dédoublonnage, 25 chaînes avec émission en cours et 25 avec une suivante. Lecture du cache, analyse et remise du résultat aux Views ont pris 562 ms sur cet hôte. Cette durée inclut l’attente du banc de test. L’activation réseau sur la RED et le TCL reste à essayer. [Sources, échantillon et limites](EPG_INTEGRATION.md)

**Images.** 69 rendus des parcours généraux et 23 de NOVA Live, dont des fenêtres natives Full HD et UHD. La galerie livre 22 scènes de cette version et renvoie à la référence 0.5.0. Contrôles visuels sur la sélection Netflix blanche jusqu’au bord de la première colonne, la lisibilité des marques, l’overlay numérique, les programmes réels, la géométrie cinéma, la fiche NBA et le test de destination. [Galerie de comparaison](visual-qa/0.5.1/README.md)

**Appareils.** APK d’instrumentation compilé (122 988 octets). Aucun appareil ADB connecté. Le seul AVD déclaré est un Pixel 9 Pro et le pilote d’accélération de l’émulateur est absent (code 6). L’instrumentation sur téléviseur et l’installation physique de la 0.5.1 restent à faire. La RED a été essayée par le propriétaire avec les versions 0.4.0 et 0.5.0. Le TCL reste à réceptionner. [RED](RED_CONNECT_TV_COMPATIBILITY.md) · [TCL](TCL_COMPATIBILITY.md)

Pour répéter le rejeu exact, placer l’archive France du relevé sous `.gradle/share-051.gz` et exécuter `gradlew.bat :app:testDebugUnitTest`. Vérifier l’empreinte du XML décomprimé donnée dans le dossier EPG. La grille du jour évolue. Sans ce fichier local, les tests de régression autonomes restent exécutables et les rendus complémentaires du guide téléchargé sont omis.


## NOVA Live 0.5.0 · 30 novembre 2026

**Compilation.** Le wrapper du dépôt a recompilé une extraction propre du commit applicatif `b4ae7ce`. Les 123 tâches ont abouti en 3 min 28 s. Les APK debug, production non signée et instrumentation ont été construits. Le certificat et les versions de manifeste ont été vérifiés sur les fichiers APK. [Octets et empreintes](PERFORMANCE.md)

**Tests.** Les rapports XML comptent 350 tests réussis dans 44 suites, zéro échec, erreur ou test ignoré. Les quatre tests de l’installateur ont également réussi. Les 11 nouveaux tests répartis entre NovaLiveTest et NovaLiveViewTest portent sur le registre, le transfert des réglages, la saisie, CH±, le choix du paquet Android et le refus d’une activité non exportée, XMLTV, les changements d’heure, le cache expiré, les erreurs d’import, le tuner et les Views. Un second passage complet a utilisé les instantanés locaux ESPN, calendriers français et XMLTV de référence. Les 101 rendus généraux et les 23 rendus NOVA Live couvrent aussi les parcours avec données publiées. La grille de référence retient 26 chaînes du catalogue sur les 574 identifiants et 48 918 émissions de la source.

Les tests de régression couvrent toujours la reprise, les illustrations et la NBA. Le rejeu de la grille NBA de la 0.4 retrouve 94 matchs, dont 14 avec couverture française attribuée dans l’échantillon enregistré.

**Lint.** Zéro erreur et 145 avertissements debug après application du fichier de référence historique qui filtre 7 erreurs et 18 avertissements. Le contrôle Lint vital de production ne signale aucun problème.

**Rendu.** Les tests ont produit 67 rendus des parcours existants et 18 rendus NOVA Live. Les 18 vues de la nouvelle galerie ont été inspectées, dont deux calculées nativement en 3 840 × 2 160. Les dimensions des WebP livrés correspondent aux PNG originaux. [Galerie](visual-qa/0.5/README.md)

**Appareils.** Aucun appareil connecté dans ADB. Le seul AVD enregistré est un téléphone Pixel 9 Pro. Le contrôle d’accélération retourne 6, pilote hyperviseur absent. L’APK d’instrumentation a été compilé, son exécution sur téléviseur reste en attente. Le test hôte utilise des doublures d’applications pour les destinations et le repli. La lecture de la bonne chaîne, le passage d’une application à l’autre, les droits, la latence et la télécommande physique doivent encore être vérifiés sur la RED et sur le TCL. [RED](RED_CONNECT_TV_COMPATIBILITY.md) · [TCL](TCL_COMPATIBILITY.md) · [État de chaque chaîne](CHANNEL_PROVIDER_INTEGRATION.md)

Pour reproduire les vérifications, exécuter `gradlew.bat :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:assembleDebug :app:assembleRelease :app:lintDebug` et `python -B tools/test_nova_install.py`. Les rendus TV se trouvent sous `app/build/reports/nova-live-views/`. Les réponses publiques utilisées pour le rejeu NBA facultatif sont décrites dans la section 0.4 ci-dessous.


## 0.4.0 · livraison du 30 novembre 2026

**Compilation.** Le wrapper a généré le debug signé, la production non signée et l’APK d’instrumentation depuis une extraction propre du commit applicatif `0cef112`. La déclaration de paquet demeure `dev.novatv.launcher`, version 4 / 0.4.0, min 26, cible 36. Le certificat de mise à jour, les permissions et l’isolation des exemples ont été contrôlés dans les fichiers distribués. [Fichiers et empreintes](PERFORMANCE.md)

**Tests et Lint.** 339 tests Android/JVM dans 42 suites, zéro échec, erreur ou test ignoré. Les quatre tests de l’installateur ont réussi. La suite a produit 67 images, inspectées hors écran. La galerie présente 30 rendus et une planche comparative. La compilation propre a exécuté 123 tâches en 2 min 41 s. Lint debug a signalé zéro erreur et 144 avertissements, avec 7 erreurs et 18 avertissements filtrés par la référence historique. Lint vital de production a signalé zéro problème.

**Visuel.** [Galerie avant/après, six étapes et mires natives](visual-qa/0.4/README.md). Les dimensions du fond et les quatre coins de la mire sont vérifiés sur les surfaces 720p, 1080p, 1440p et 2160p. Le contenu, le dock, la navigation et les trois réglages d’intensité sont rendus sur les Views de l’activité. Les contrôles couvrent également l’annulation d’une ancienne requête, la conservation du focus au rafraîchissement, les changements rapides avec la télécommande et le chargement borné des images. Des doubles du fournisseur Android et des applications officielles vérifient séparément les chemins lien reconnu, repli et application manquante.

**Sources NBA en intégration.** Les nombres de couverture sont calculés en rejouant des réponses publiques avec les parseurs de production. Pour répéter la mesure, placer manuellement sous `.gradle/nova4-probe/` la [grille iCalendar](https://tv-sports.fr/calendrier/competition/149/nba?direct=1) sous le nom `guide.ics` et les [réponses ESPN par date](https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard?dates=20261127) sous le nom `AAAAMMJJ.json`. Utiliser du 27 novembre au 5 décembre 2026 inclus, le 13 et le 18 décembre, le 14 et le 17 janvier 2027. Exécuter `gradlew.bat :app:testDebugUnitTest`. Le rapport se trouve sous `app/build/reports/nova4-coverage.txt`. Le guide change au fil du temps. Le test hors ligne synthétique reste indépendant de cet échantillon optionnel. Le test des interactions vérifie aussi que l’appui long ouvre la fiche sans ouvrir le diffuseur, qu’un match à venir reste consultable et qu’une application NBA absente n’ouvre rien automatiquement.

**Appareils.** ADB n’a listé aucun appareil connecté. Le seul AVD déclaré est un téléphone Pixel 9 Pro et le contrôle d’accélération a renvoyé le code 6. L’instrumentation a été compilée. Les essais physiques 0.4 restent à exécuter sur la RED sans ADB, puis sur le TCL après livraison. Les mesures de fluidité, de mémoire réelle et d’entrée dans le lecteur des diffuseurs restent ouvertes. [Protocole RED](RED_CONNECT_TV_COMPATIBILITY.md) · [Protocole TCL](TCL_COMPATIBILITY.md)

## 0.3.0 · essais et galerie

**Compilation.** Le wrapper du dépôt a exécuté les 123 tâches sur une extraction propre du commit applicatif `d0964aa`. Les variantes debug, tests sur appareil et production non signée ont été générées. Le contrôle Android confirme le paquet `dev.novatv.launcher`, le code version 3, l’API minimale 26 et la cible 36. Le certificat de l’APK debug est identique à celui de la 0.2. Le manifeste de chaque variante contient quatre permissions et une seule activité exportée. La production ne contient aucun WebP et les marqueurs de démonstration contrôlés sont absents de son DEX. [Tailles et empreintes](PERFORMANCE.md)

**Tests.** 333 tests JVM/Android réussis dans 40 suites, zéro échec, erreur ou test ignoré. Les quatre tests de l’outil d’installation ont également réussi. La suite a produit 46 rendus natifs hors écran, dont 19 figurent dans la galerie 0.3. Elle couvre notamment une projection OEM incomplète, le diagnostic avant et après filtrage, la conservation temporaire des lignes, une miniature rejetée suivie d’une affiche valide, le refus HTTP 403, les deux consentements image/sport indépendants, l’annulation d’une image obsolète, la navigation au-delà de la rangée visible et le retour depuis le dock.

**Appareils.** ADB a renvoyé une liste vide. Le contrôle de l’émulateur a renvoyé le code 6 pour le pilote d’accélération indisponible. L’APK d’instrumentation a été compilé. Les essais physiques RED et TCL et les mesures de fluidité restent à effectuer. [Protocole RED](RED_CONNECT_TV_COMPATIBILITY.md) · [Protocole TCL](TCL_COMPATIBILITY.md)

**Audit Lint.** La compilation propre compte 144 avertissements contre 148 en 0.2, zéro nouvelle erreur. La référence historique filtre toujours 7 erreurs et 18 avertissements. Le contrôle vital de production signale zéro problème. Aucune règle n’a été désactivée pour cette livraison.

| Catégorie | Interprétation des 144 avertissements |
| --- | --- |
| Ressources et compatibilité | 107 ressources détectées comme inutilisées, deux usages Exif historiques, un attribut de compatibilité, un avertissement vectoriel, un dossier de densité et une API déconseillée. Le code et les ressources en amont restent disponibles dans les sources. |
| Cycle de vie et mémoire | Neuf références statiques signalées dans CueOverlay, CueSports, CueTimers et CueWeather. L’accueil NOVA ne démarre pas ces composants historiques. Toute réactivation demanderait un nouveau contrôle de leur cycle de vie. |
| Langue et interface | Huit formes de pluriel, trois compositions de texte, deux candidats au pluriel, une faute typographique, une configuration de locales et un alignement historique. La nouvelle horloge et les valeurs des réglages utilisent l’alignement logique. |
| Performance et outils | Une allocation pendant le dessin, un poids de mise en page et une superposition dans les vues historiques, un appel relatif à l’espace de stockage et un constructeur de composant créé en code que l’outil de prévisualisation ne sait pas instancier. |
| Confidentialité | Un avertissement propose une configuration de sauvegarde supplémentaire pour API 26–30. Le manifeste désactive déjà la sauvegarde. Les règles Android 12+ excluent explicitement les préférences du cloud et du transfert entre appareils. |

Le retour du propriétaire de la RED décrit la version précédente. Les images ci-dessous sont des rendus de véritables vues Android API 34 sur le poste de développement. L’heure et la date des écrans de démonstration proviennent de l’horloge de test. Le test dédié fait passer cette horloge de dimanche 23 août à lundi 24 août, dans le fuseau Europe/Paris.

| Parcours vérifié | Rendus |
| --- | --- |
| Accueil approuvé, nouvelle horloge et jour complet | [Référence 0.2](visual-qa/home.webp) · [0.3 cinéma](visual-qa/0.3/home.webp) · [Horloge XL](visual-qa/0.3/clock-xl.webp) |
| Rangée avec douze entrées fictives | [3 cartes](visual-qa/0.3/cards-3.webp) · [4 cartes](visual-qa/0.3/cards-4.webp) · [5 cartes](visual-qa/0.3/cards-5.webp) · [6 cartes](visual-qa/0.3/cards-6.webp) |
| Affiche d’éditeur et repli | [Champ poster via ContentResolver](visual-qa/0.3/publisher-fixture.webp) · [Visuel absent](visual-qa/0.3/missing.webp) |
| Bibliothèque et favoris | [Application supplémentaire au focus](visual-qa/0.3/apps-new.webp) |
| NBA | [Appariement TV Sports–ESPN](visual-qa/0.3/nba-automatic.webp) · [Chaîne confirmée](visual-qa/0.3/nba-automatic-details.webp) · [Match sans chaîne](visual-qa/0.3/nba-unknown.webp) · [Direct simulé](visual-qa/0.3/nba-live.webp) |
| Diagnostics à la télécommande | [Continuer à regarder](visual-qa/0.3/diag-watch.webp) · [Illustrations](visual-qa/0.3/diag-art.webp) · [NBA sur les données collectées](visual-qa/0.3/diag-nba.webp) |
| Fenêtres natives, anglais | [1280 × 720](visual-qa/0.3/home-1280x720.webp) · [2560 × 1440](visual-qa/0.3/home-2560x1440.webp) · [3840 × 2160](visual-qa/0.3/home-3840x2160.webp) |

Le scénario d’illustration attribue à une ligne de test étiquetée Prime Video une miniature illisible et une affiche lisible via ContentResolver. Il montre le décodage, la carte et le fond à partir d’un visuel fictif. Un essai HTTPS indépendant a utilisé le transport de production sur le poste pour télécharger une image publique de 82 070 octets, décodée en 500 × 500. La cause des illustrations absentes sur la RED reste à relever dans son diagnostic. L’application Studio TV et le score en direct sont également des scénarios contrôlés. Le match Clippers–Warriors et sa chaîne proviennent des réponses publiques datées rechargées dans le cache local. [Résultats sur neuf dates ESPN](BROADCASTER_INTEGRATION.md)

La vérification visuelle a entraîné deux corrections de la rangée dense. Les cartes suivantes sont découpées aux limites de la rangée et la touche Haut depuis le dock ramène à la carte récemment sélectionnée, y compris après défilement.

## 0.2.0 verification · 29 November 2026

The clean source archive of `dba2fe6` built debug, debug instrumentation and unsigned release variants. Gradle executed all 123 tasks. Across 39 suites, **328 Android/JVM tests passed** with zero failures, errors or skips. The four Python installer tests passed. Debug lint reported 0 new errors and 148 warnings. Its existing baseline also filtered 7 errors and 18 warnings. Release vital lint reported zero findings.

The phase 2 suite covers artwork resolution order, unavailable resources, channel and Watch Next ranking, the completion/next-episode handoff, a season change, stale/empty data, DST, actual score changes and focus across live-to-final reordering. A fake transport exercises cancellation with a cached scoreboard still visible. Native View tests exercise the app menu, hiding a tile and finding it in the hidden-app filter, the date/filters, details/chooser and score masking. The API probe and the cached real-logo render are separate from the synthetic live-status tests. [Provider observations](NBA_DATA_PROVIDERS.md)

The signed debug certificate matches the 0.1.0 artifact. Build Tools verified the v2 signature, package `dev.novatv.launcher`, version code 2, min API 26 and target API 36. Both manifests have four permissions and the single launcher activity. The unsigned release APK contains the team directory; inspection of DEX and packaged resources found no tested fixture markers or debug WebP artwork. See [artifact hashes](PERFORMANCE.md).

ADB listed zero devices at delivery. The emulator acceleration check returned code 6 (hypervisor driver unavailable). The instrumentation APK was compiled. Hardware startup, sustained frame rate, actual streaming destinations and the TCL UI surface remain pending. [RED checklist](RED_CONNECT_TV_COMPATIBILITY.md) · [TCL checklist](TCL_COMPATIBILITY.md)

## Phase 2 visual evidence

The [side-by-side comparison](visual-qa/comparison.webp) includes the 0.1 and 0.2 home, library and NBA dashboard. The gallery contains **33 individual phase 2 renders**. All frames below were drawn by the actual Android API 34 Views in the host test. Full-size PNGs are available in the Gradle build report. The compressed gallery keeps the source dimensions. Demo frames show fictional content. The published-game frame exercises the real parser, local cache, image decoder and match view using recorded public responses.

| Compare | Earlier build | Phase 2 |
| --- | --- | --- |
| Cinema and dock | [Home 0.1](visual-qa/before-0.1/home.webp) | [Home 0.2](visual-qa/home.webp), [Netflix focused](visual-qa/dock-0.webp), [Prime Video](visual-qa/dock-1.webp), [CANAL+](visual-qa/dock-2.webp) |
| Application library | [Apps 0.1](visual-qa/before-0.1/apps.webp) | [Apps 0.2](visual-qa/apps.webp), [missing native artwork](visual-qa/apps-fallback.webp) |
| NBA | [NBA 0.1](visual-qa/before-0.1/nba.webp) | [Calendar](visual-qa/nba.webp), [recorded Magic–Wizards with provider logos](visual-qa/nba-published.webp) |

| Inspect | Actual View renders |
| --- | --- |
| Continue watching | [Interrupted movie](visual-qa/focus-1.webp), [interrupted episode](visual-qa/focus-2.webp), [publisher next episode](visual-qa/next-episode.webp), [mixed NEXT/NEW](visual-qa/mixed.webp) |
| Sports and actions | [Live](visual-qa/nba-live.webp), [upcoming](visual-qa/nba-upcoming.webp), [details](visual-qa/nba-details.webp), [broadcaster chooser](visual-qa/nba-broadcasters.webp), [full spoiler protection](visual-qa/nba-protected.webp), [stale](visual-qa/nba-stale.webp), [empty](visual-qa/nba-empty.webp) |
| Layout matrix | [1280 × 720 at 320 dpi](visual-qa/home-1280x720.webp), [1920 × 1080 at 320 dpi](visual-qa/home.webp), [2560 × 1440 at 160 dpi](visual-qa/home-2560x1440.webp), [3840 × 2160 at 320 dpi](visual-qa/home-3840x2160.webp) |
| Settings and recovery states | [Settings](visual-qa/settings.webp), [context menu](visual-qa/context-menu.webp), [empty listing](visual-qa/empty.webp), [restricted provider](visual-qa/denied.webp), [offline](visual-qa/offline.webp), [missing artwork](visual-qa/missing.webp) |

The gallery uses name-based fallbacks for the three streaming apps in the host environment. The fictional Atelier tile exercises a supplied landscape banner. The recorded NBA panel shows real provider marks. The image comparison caught an asynchronous capture with the previous hero behind the new title. Captures now wait for the selected program artwork. Review also led to rounded image clipping, a legible long-name fallback and bounded enlargement of tiny icons.

## First milestone host checks

On the Windows validation host, commit `a4122a5` passed all **321 Android/JVM tests** and **4 installer tests**. Debug, debug instrumentation and unsigned release APKs compiled. Debug lint completed with 0 errors and 144 warnings outside the inherited baseline; the baseline also filters 7 errors and 18 warnings. French and English key sets and format placeholders matched for all 62 main and 10 debug strings. Android's APK signature verifier accepted the debug signing block. An emulator installation remains outstanding.

The debug suite combines the original Plume JUnit tests, NOVA ranking tests, a real ContentResolver read against an in-process fixture TV provider, and Robolectric API 34 Activity tests with native graphics. The original unmodified baseline had 310 passes in 311 tests. The Windows HTTP rejection regression has a fix in the fork.

The native View suite covers the three selected cards, repeated left/right focus movement, the long-click menu, refresh, English and French resources, 720p/1080p/4K layout, state restoration and clearing demo data when switching to live sources. The provider test exercises Continue versus Next, matching channel ownership, rejection of a promotional channel, nullable progress and a thrown permission denial. Additional JVM tests cover ranking, invalid engagement times, duplicate content/series, duration edge cases and package-specific URI schemes. The intent test verifies that a fresh launch does not carry the supplied extras or flags.

Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest`. Run `python -B tools/test_nova_install.py` for four installer checks with simulated ADB and APK metadata. The installer tests verify the serial and command, dry-run, rejection of another package and rejection of a non-TV device.

## First milestone visual inspection

The original sixteen frames are archived in Git at `9c53cec`. The [three comparison source frames](visual-qa/before-0.1/) preserve the older home, library and NBA screenshots in this checkout. Phase 2 images and the current matrix are linked above.

Visual iteration fixed the hero crop escaping its bounds beneath the cards, a truncated French dock action, focus clipping in panel rows and capturing fixtures before card art settled. Long titles use ellipsis on Home; the context sheet can show the expanded title. The dark scrims preserve text contrast on all three original images.

## Emulator checks

This Windows host reported firmware virtualization disabled, HypervisorPresent false and no Android hypervisor driver. The official API 34 x86 Android TV image revision 3 was downloaded and checksum-verified. Emulator 36.1.9 exited with an access violation under software CPU emulation. Emulator 37.3.10 with software emulation explicitly enabled failed to produce a booted ADB device. The instrumentation APK was compiled. No emulator installation, framebuffer, device-navigation result or hardware timing is counted as passed.

For a booted accelerated AVD, run the following against its serial. Use a dedicated test AVD because the suite changes demo settings. The captures are written by the test runner.

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w dev.novatv.launcher.test/dev.plume.NovaHomeTest
adb -s emulator-5554 pull /sdcard/Android/data/dev.novatv.launcher/files/visual-qa docs/device-qa/api34
```

The runner sends D-pad key events, checks focus and synchronized selection, and captures Home, each card, the context menu, applications, settings, NBA, empty, missing, offline, denied and glass views. A single-device Gradle invocation is `./gradlew :app:connectedDebugAndroidTest`. Treat the runner's reported failure or timeout as a failed suite. Compare captured images at normal viewing distance.

## Manual and physical checks

Still pending on a working TV device: physical long-press timing, rapid remote repeats, app removal during launch, actual streaming deep links, profile switching, standby, HDMI, sustained memory use and recovery after changing the default Home app. Use [the TCL checklist](TCL_COMPATIBILITY.md). Performance limits are targets until measured on the same physical setup.
