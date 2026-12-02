# RED by SFR Connect TV V3

## Retour du propriétaire sur la 0.5.2

La version fonctionne globalement comme attendu. Le propriétaire confirme le direct L’Équipe via 21 dans Molotov, puis le retour à l’accueil Molotov avec Back. Il signale la difficulté à trouver l’historique et le sélecteur Prime à chaud, avec reprise correcte après sélection. Aucun nouveau total de contrôles n’a été communiqué. Les 36 réussites sur 37 essais applicables exécutés concernent la campagne 0.5.1. La RED est sous Android 12 sur écran Full HD, sans accès ADB autorisé.


## Acceptation physique 0.5.1

Le propriétaire a effectué 40 contrôles sur RED Connect TV V3, Android 12 et dalle Full HD. 36 réussites, un échec, deux sans objet et un non testé, soit 36/37 (97,3 %) sur les essais applicables exécutés. France 2, ARTE, BFMTV et Franceinfo ont démarré exactement en direct dans Molotov. La version installée de Molotov n’a pas été communiquée. Le pavé, les numéros à plusieurs chiffres et CH± disponibles, les logos, le guide EPGShare (horaires, progression, lendemain, lancement et persistance), le cache cinéma après redémarrage, la navigation rapide et le fond neutre ont fonctionné. Le cadre blanc Netflix est lisible et la tuile sélectionnée reste entière. Les actions courte/longue NBA, les replis CANAL+/League Pass, la reprise Prime et le retour à NOVA ont fonctionné. Aucun plantage ni ralentissement significatif observé.

L’unique échec applicable est le sélecteur de profil Prime à chaud. La reprise fonctionne après choix du profil. Le testeur de destination, la sauvegarde de liens personnalisés, la perception de l’agrandissement et les autres chaînes Molotov restent à essayer. TF1+ et M6+ sont indisponibles sur cette RED, CANAL+ est absent. Les essais de la 0.5.2 et du TCL constituent des campagnes distinctes.

## Résultats physiques communiqués avant la 0.5.1

RED Connect TV V3, Android 12, écran Full HD. En 0.4.0, le propriétaire a réalisé **38 contrôles, dont 26 réussis, 8 en échec et 4 sans objet**. Plusieurs échecs portent sur une même interaction ou sur le comportement d’une application externe. Installation, réglages, fond plein écran, synchronisation du focus, données et images Prime, reprise à froid après le profil, calendrier et diffuseurs NBA, navigation et utilisation prolongée ont été validés. Le premier fond arrivait tard, le cadre Netflix blanc se distinguait mal, Prime redemandait le profil à chaud et le clic NBA ouvrait la fiche. Netflix ne publiait aucune reprise accessible.

En 0.5.0, les chiffres 1–9, les numéros à plusieurs chiffres, l’onglet TV et les associations de diffuseurs fonctionnaient. Molotov ouvrait son accueil. L’utilisateur ne disposait pas d’une trace de la stratégie Android sur cette version. Les logos et les programmes étaient insuffisants. Sur cette RED, TF1+ et M6+ sont indisponibles et CANAL+ est absent.

En 0.5.1, relever la version Molotov, lancer le candidat de France 2 puis celui d’ARTE, consigner le résultat de chaque essai et refaire l’essai par numéro. Vérifier le guide, puis refaire le même parcours hors connexion avec le cache. Comparer les temps du premier et du second focus sur la même carte Prime. ADB reste inaccessible sur la box. [Tableau par chaîne](CHANNEL_PROVIDER_INTEGRATION.md)


## NOVA Live 0.5 · essai sans ADB

1. Installer le debug 0.5 en mise à jour par la méthode déjà utilisée sur la RED. Conserver les données et le lanceur d’origine. Si « Démo » est visible, choisir Réglages → Télévision → Utiliser les données du téléviseur.
2. Depuis Google Play sur la box, vérifier la disponibilité de TF1+, M6+ et Molotov. Installer manuellement les applications souhaitées, puis revenir à NOVA. Noter les versions visibles dans le diagnostic, l’offre du compte et les écrans de connexion sans les photographier.
3. Dans TV, essayer 1, 6, 2, 15 et 25 par tuile puis par pavé. Distinguer arrivée sur la bonne chaîne en direct, fiche, guide, accueil, demande de compte et absence d’application. Refaire après retour et après redémarrage des applications.
4. Dans Réglages → Diagnostics → Télécommande, démarrer le test et photographier une pression brève, une pression maintenue et CH±. Revenir dans TV, essayer un numéro avec le pavé, une chaîne cachée et un changement de groupe. Mesurer le temps jusqu’à la première image correcte.
5. Dans Réglages → Télévision, importer un XMLTV autorisé. Vérifier l’identifiant exact d’une chaîne, ses deux prochains horaires et la possibilité d’ouvrir le direct sans guide. Contrôler le retour à la même sélection, un favori d’application existant et la reprise Prime.
6. Noter les résultats séparément pour chaque application. Le contrôle local ne nécessite aucune modification du PIN développeur, des services système ou de la sortie HDMI. [Tableau à compléter](CHANNEL_PROVIDER_INTEGRATION.md)


## RED Connect TV V3 · point de contrôle 0.4

Le test physique fourni porte sur la 0.3.0, sous Android 12 sur téléviseur Full HD. Prime publie deux reprises et leurs illustrations fonctionnent. Netflix publie zéro ligne accessible. Prime présente ses profils. Le guide identifie beIN. L’accès développeur reste protégé par PIN. L’installation de la 0.4 se fait manuellement par-dessus la 0.3.

Après installation, vérifier la version dans Diagnostics, ouvrir successivement deux cartes Prime puis leur menu et leur application source. Comparer le décor de la même carte en mode brut, équilibré et depuis le dock. Vérifier le haut, le bas et le retour à la même carte. Pour la NBA, essayer un direct beIN, une affiche Prime, un match sans diffuseur identifié et l’appui long. Noter ce qu’ouvre effectivement chaque application et la présence éventuelle de l’écran de profils. Aucun résultat physique 0.4 n’est encore enregistré. [Pas à pas Prime et Netflix](CONTINUE_WATCHING.md) · [Correspondances NBA](BROADCASTER_INTEGRATION.md)

## Historique avant la 0.3

Le propriétaire a installé NOVA sur un téléviseur Full HD et validé le style de l’accueil. Après autorisation TV, de vraies séries Prime Video apparaissent. Les affiches et le fond manquaient, Netflix était absent et le diffuseur NBA restait à confirmer. Ces observations concernent la version précédente. La box protège le mode développeur par un code SFR. La 0.3 se teste avec la télécommande et la méthode d’installation déjà utilisée.

## Essai de la 0.3 en cinq minutes

1. Installer **NOVA-TV-0.3.0-debug.apk** en mise à jour. Garder les données de l’application. Ouvrir NOVA depuis Applications, puis **Réglages → Démonstration → Utiliser les données du téléviseur**. Vérifier un favori existant et la permission TV.
2. Interrompre un épisode Netflix, revenir à NOVA et attendre quelques secondes. Dans **Réglages → Diagnostics → Continuer à regarder**, choisir **Actualiser**. Photographier la permission et les compteurs, puis descendre jusqu’à la ligne du paquet Netflix. Répéter pour Prime Video. Aucun titre personnel n’est nécessaire.
3. Sur un épisode Prime, choisir **Activer les illustrations** si proposé. Dans **Diagnostics → Illustrations**, choisir **Réessayer les images**. Photographier les champs présents, les protocoles, les résultats et les dimensions pour la carte et le fond. Revenir sur la carte et contrôler l’image en changeant de sélection.
4. Dans **Réglages → Accueil → Continuer à regarder**, choisir six cartes puis parcourir la rangée. Vérifier le retour au même titre, l’accès au dock, l’heure et la date. Avec moins de six entrées admissibles, compter uniquement les titres publiés.
5. Dans **NBA**, activer ESPN et le guide TV Sports. Choisir une date avec une affiche nommée par le guide. Ouvrir la fiche et noter la chaîne puis la destination réellement ouverte sur la box. Photographier **Réglages → Diagnostics → NBA** après cette visite. Un match non apparié doit rester à confirmer. [Calendrier public](https://tv-sports.fr/basket/nba/match-direct)

La lecture directe, les publicités éventuelles des applications officielles, le profil actif et les droits d’abonnement relèvent de chaque éditeur. Noter séparément le résultat de l’ouverture de l’application, de sa rubrique Sport et d’un éventuel lien d’événement. L’écran **Diagnostics → Affichage** fournit le mode de sortie et les dimensions de la fenêtre pour une photo. [Rétablir l’accueil d’origine](RECOVERY.md)
