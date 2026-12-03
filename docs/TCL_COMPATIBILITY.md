# TCL 65C89L validation

## TCL 65C89L · version 0.8.0

Le rapport de réception couvre cinq appuis physiques sur 123, les deux modes Home, la veille, le redémarrage, la destination des chaînes 2 et 21 et les mesures de composition. La fenêtre normale dessine en Full HD. Une SurfaceView indépendante atteint le compositeur en UHD 1:1. [Réception détaillée](TCL_080_VALIDATION.md) · [Mesures de fluidité](PERFORMANCE.md)

## Réception de la 0.7.0 installée

Sur le TCL 65C89L identifié par le propriétaire, Android 14 API 34 rapporte le micrologiciel `V8-0015T01-LF1V087`. Sur la version livrée, la fenêtre, la racine, le dernier canevas Android dessiné et le tampon actif du compositeur mesurent **1 920 × 1 080**. Le mode physique mesuré est **3 840 × 2 160 à 60 Hz**. Le mode UHD seul signalé et la taille logique commune aux deux lanceurs expliquent la différence observée. La production de texte et de cartes suit la fenêtre fournie par le système.

Le propriétaire avait déjà effectué une partie du nettoyage système. Au relevé, 20 paquets étaient désactivés pour l’utilisateur. Google TV, le fournisseur de programmes, le tuner, le gestionnaire de touches globales et l’appairage Bluetooth TCL restaient activés. Le tableau de bord TCL était désactivé. Le texte exact du message 123 est livré par Android System UI. L’impact éventuel de la désactivation du tableau de bord sur cette touche reste indéterminé. Les vérifications NOVA ont laissé ces états en place.

Google TV reste l’accueil Android. Les essais de Home par injection depuis les applications de diffusion ont atteint le lanceur Google dans les parcours documentés. La liste des candidats HOME comprend NOVA. Le raccourci de NBA Extra a été activé dans les réglages de NOVA sur ce TCL. [Télécommande et touches physiques](REMOTE_CONTROL.md) · [Mesures de démarrage](PERFORMANCE.md)

## Mesures comparées en 0.7.0

Le propriétaire avait relevé environ **1 980 × 1 080**. Les mesures Android donnent **1 920 × 1 080**. Le TCL annonce V8-0015T01-LF1V087, Android 14 API 34, une sortie physique 3 840 × 2 160 à 60 Hz, une densité 320 dpi et une configuration logique Full HD. Les fenêtres de Google TV LauncherX et de NOVA 0.6.0 ainsi que leurs tampons RGBA_8888 ont tous été mesurés à 1 920 × 1 080. Le rapport de déploiement initial donne 1 599 × 900 pour la dernière illustration décodée de démonstration.

La taille logique imposée par WindowManager se retrouve dans les deux lanceurs. NOVA utilise des Views accélérées mesurées à la taille reçue, puis décode ses fonds en fonction de cette taille et de la mémoire disponible. Une préférence de Display.Mode ne change pas cette configuration logique. Aucun mécanisme public propre à cette application n’a été établi pour obtenir un tampon UHD complet sur ce micrologiciel. La mesure porte sur les interfaces de ces deux lanceurs dans cette configuration. Le chemin vidéo HDR des applications a ses propres surfaces. [Préférence de mode Android](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#preferredDisplayModeId) · [Interfaces TV 4K](https://android-developers.googleblog.com/2021/07/android-12-beta-3-for-tv-is-now.html) · [Mémoire des applications TV](https://developer.android.com/training/tv/playback/memory)

Le propriétaire a modifié certains paquets entre les essais. Lors de la reprise, Google TV, le fournisseur de programmes, le tuner, les composants TCL de touches globales et d’appairage étaient activés. Les états détaillés restent dans le dossier de diagnostic local. NOVA n’a effectué aucun changement d’état sur les paquets système.

## Campagne de réception 0.6.0

Le 2 décembre 2026, NOVA 0.6.0 a été installée et lancée sur le TCL par ADB sans fil. Le système rapporte Android 14 (API 34) et un mode actif 3 840 × 2 160 à 60 Hz. Sur la configuration d’origine, la taille logique Android, la fenêtre NOVA, sa racine mesurée et le tampon graphique de son activité sont tous en 1 920 × 1 080. Google TV est resté l’accueil par défaut. Les essais avec la télécommande physique, le direct des éditeurs, le tuner, la veille et les entrées HDMI restent à effectuer.

Le dossier local `diagnostics/TCL-65C89L/` conserve séparément les inventaires avant installation, le rapport de déploiement et l’audit des paquets. Il est exclu de Git et des archives source. [Procédure de réception](TCL_FIRST_BOOT_VALIDATION.md) · [Diagnostic local et ADB](HARDWARE_DIAGNOSTICS.md)


## Réception du TCL 65C89L · campagne 0.5.2

| Contrôle sur la configuration d’origine | À relever |
| --- | --- |
| Système et matériel | Version Android/Google TV, micrologiciel, modèle exact de télécommande, taille de fenêtre de NOVA et mode vidéo de sortie |
| Télécommande | Entrée locale mono/multichiffre, CH±, Home et Back. Dans une application tierce, noter qui reçoit les touches, ainsi que l’éventuel changement de chaîne permis par la TV |
| Chaînes | Disponibilité sur Play de TF1+ et M6+, liens de direct pour chaque chaîne requise, version et destination de Molotov à froid et à chaud, réception tuner et choix d’entrée |
| NBA | Installation de CANAL+, accès autorisé du foyer, appuis court/long vers beIN, Prime et League Pass |
| Reprise | Lignes Netflix accessibles, comparaison Prime A/B/A, choix du profil Prime à chaud, suppression des reprises locales |
| Écran et ressources | Qualité UHD des fonds, cadre et bord des tuiles, délai première image, fluidité et occupation CPU/GPU/mémoire en usage prolongé |
| Cycle de vie | Veille/réveil, HDMI, retour des applications, page 1 du catalogue et conservation de CH± |

Toutes ces mesures sont en attente du téléviseur. L’interception globale des touches reste hors de l’application livrée. Relever le comportement du système au premier essai. La modification des applications système relève d’une décision ultérieure.

## Campagne 0.5.1 à réception

TCL 65C89L de 65 pouces encore attendu. Relever le micrologiciel, Android TV, la résolution de fenêtre, la sortie vidéo et les versions des applications proposées par Play. Refaire sur ce téléviseur les essais Molotov, TF1+, M6+, CANAL+ et NBA. Contrôler la lisibilité à distance, le délai de première image en UHD, la mémoire en défilement, l’antenne et les changements HDMI. La galerie contient une fenêtre Android native de 3 840 × 2 160. La résolution d’affichage effective de NOVA sur ce modèle reste à mesurer. [Campagne de réception](DECODER_REPLACEMENT_CHECKLIST.md)


## NOVA Live 0.5 · à la réception du TCL

1. Relever le modèle exact et le micrologiciel du téléviseur et de la télécommande. Photographier la taille de la fenêtre NOVA et le mode de sortie depuis Diagnostics → Affichage. Une sortie vidéo UHD peut héberger une interface Full HD.
2. Ouvrir Diagnostics → Télécommande → Tester les touches TV. Comparer chiffres physiques, pavé virtuel du fabricant, pavé NOVA et CH±. Relever source, code, répétitions et capacité observée pour chaque commande. Le téléviseur peut conserver certaines touches.
3. Sur les applications officielles installées et en mode réel, tester les canaux 1, 6, 10, 15, 21, 25 et une chaîne ajoutée au 110. Répéter en lancement froid puis chaud. Noter la première image effectivement reçue, le profil demandé, le besoin d’une offre et le délai en secondes. Réessayer CH± parmi les favoris puis sur tout le catalogue.
4. Comparer le comportement dans NOVA et pendant la lecture chez le diffuseur. En 0.5, hors NOVA, le diffuseur conserve ses touches. Tester le retour par Accueil, le changement entre trois diffuseurs, le retour au lanceur TCL et le maintien des contrôles de volume et d’alimentation.
5. Avec une antenne accordée, relever les nombres d’entrées et de chaînes dans Diagnostics → Télévision. Choisir TNT comme destination d’une chaîne connue et vérifier chaîne, son, guide et logos réellement disponibles. Comparer le même service dans l’application TV d’origine.
6. Refaire après veille, sans réseau puis après reconnexion. Parcourir le guide et les trois pages TV pendant dix minutes. Relever saccades, temps de retour, mémoire si accessible et résolution réelle. Comparer les programmes aux directs. [Critères du remplacement du décodeur](DECODER_REPLACEMENT_CHECKLIST.md)


## Essais 0.4 à la livraison

Le TCL 65C89L reste à tester. Photographier le mode de sortie, la taille de la fenêtre et le cadrage brut sur la même image 16:9. Vérifier la composition des coins et du centre, la restauration du paysage depuis le dock, les différents niveaux de contraste, la fluidité lors de pressions rapides et le retour de veille. Refaire les essais de publication Netflix, de sélection de profil Prime et de destination beIN / Prime / NBA. La suite hôte a un rendu natif 3 840 × 2 160. La résolution réellement accordée par le firmware à la fenêtre NOVA se mesure sur le téléviseur.

Hardware is pending delivery. Record the firmware, Android version, reported UI surface size/density, available RAM and remote model before testing. The expected Android 14 version is unconfirmed.

- [ ] Open NOVA from Apps, optionally choose it through the system Home picker and return to the original home. Test recovery before changing the default.
- [ ] Check Watch Next visibility with permissions granted, denied and absent. Record each provider's actual publishing package, accessible fields and profile behavior without logging personal history.
- [ ] With a deliberately unfinished test movie and episode, test Netflix and Prime direct resume, expired links, app fallback, returning Home and removal of a publisher.
- [ ] Verify CANAL+ installation identity and opening its official application. Record actual live/replay behavior and broadcaster availability separately.
- [ ] Navigate Home, cards, apps, settings and dialogs with the stock D-pad, rapid repeats, long OK, Back and Home. Observe standby, wake, reboot and post-update recovery.
- [ ] Verify HDMI switching, CEC, eARC, HDR, Dolby Vision, Wi-Fi, Bluetooth, DRM playback, Google Play and OTA remain functional through the TV's own interfaces.
- [ ] Measure cold start, warm return, frame times, idle CPU and PSS with static wallpaper. Repeat under several display scaling modes.
- [ ] Open the debug display diagnostics on the 65C89L. Record output mode, window and root dimensions independently, including the observed PSS at each graphics preset.
- [ ] Complete a test episode across a season boundary and record which publisher supplies NEXT or NEW. Verify both Score options and focus during a live-to-final transition.
- [ ] Inspect app-banner edges, translucent team marks, French hero text and backdrop detail at viewing distance. Check live refresh, disabled networking, stale-cache labels, sports-section fallback, official event launch and the stock system settings.
- [ ] Compare the RED results against this television using the same APK and game. Record whether a verified event URI lands on an event, channel, login or application home.

- [ ] Photograph Diagnostics → Continue watching and Artwork after returning from Netflix and Prime. Record raw counts, accepted counts, image scheme and card/hero results. Select 6 visible items and 12 retained, move past the first screen, then verify focus after standby. Check the optional full date and XL clock against the effective window at viewing distance.
