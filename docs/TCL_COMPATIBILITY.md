# TCL 65C89L validation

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
