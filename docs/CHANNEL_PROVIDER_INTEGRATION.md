# Compatibilité des chaînes et des diffuseurs

## Applications accessibles depuis ce TCL

Netflix, Prime Video et YouTube ont pu être ouverts au premier plan. Deux publications Netflix de reprise étaient accessibles. Le changement de profil Prime, le droit de lecture des applications et la reprise à la bonne position demandent une vérification par le propriétaire. [Diagnostic des publications](CONTINUE_WATCHING.md)

## Vérifications TCL en 0.7.0

Sur le TCL, Android a ouvert les liens officiels TF1 et M6 dans les applications correspondantes. Depuis le pavé de NOVA, la confirmation au D-pad de 2 et 21 après affichage de la bonne chaîne a également porté Molotov au premier plan. Les deux liens Molotov de France 2 et L’Équipe ont atteint l’activité de réception Molotov. La fiche NBA Extra a atteint CANAL+. Le test de premier plan ne confirme ni la chaîne réellement jouée ni les droits de l’abonné. La procédure conserve les liens Molotov précédemment validés sur RED.

## Relevé RED et préparation TCL · 0.6.0

Le propriétaire ajoute le bon direct **L’Équipe** dans Molotov après le numéro 21 sur RED 0.5.2. Les cinq directs confirmés sont France 2, ARTE, BFMTV, Franceinfo et L’Équipe. Version Molotov et stratégie finalement résolue non communiquées. Retour ouvre l’accueil Molotov dans cet essai. Les liens utilisés en 0.5.2 sont conservés.

| Éditeur | Essai sur TCL | Preuve à noter |
| --- | --- | --- |
| TF1+ | TF1, TMC, TFX, LCI, TF1 Séries Films, via les pages publiques du tableau | Installation, version, résolution, fiche ou bon direct |
| M6+ | M6, W9, Gulli, 6ter | Même contrôle pour chaque chaîne |
| Molotov | Refaire les cinq directs RED, puis chaque autre chaîne requise | Noter chaîne réellement reçue et retour Home |
| CANAL+ / NBA | beIN par CANAL+, application NBA et accès League Pass | Paquet ouvert, rubrique, bon canal, droit du foyer |
| france.tv / tuner | Essayer les alternatives proposées et l’antenne disponible | Résolution du lien ou de la destination tuner, lecture observée |

Pour chaque essai ouvrir le testeur de destination dans le diagnostic TV, lancer puis revenir et confirmer ou rejeter. Une confirmation est propre à une chaîne, un éditeur et sa version installée. Une page officielle consultable ne garantit pas la résolution Android. [Direct M6](https://www.m6.fr/m6/direct) · [Direct TF1](https://www.tf1.fr/tf1/direct)


## Après acceptation 0.5.1 sur RED

Le propriétaire confirme le démarrage du bon direct pour France 2, ARTE, BFMTV et Franceinfo. La version installée de Molotov et le détail du lien finalement résolu n’ont pas été communiqués. Le testeur de destination et la sauvegarde personnalisée restent à valider. La 0.5.2 conserve les destinations de la 0.5.1. Les autres chaînes restent candidates. [Bilan physique](RED_CONNECT_TV_COMPATIBILITY.md)

## Destinations du catalogue

La version 0.5.0 essayait un ACTION_VIEW HTTPS ciblé, éventuellement la chaîne tuner correspondante, puis l’application officielle. Elle n’essayait pas le protocole Molotov historiquement rapporté. La RED a ouvert l’accueil de Molotov. La trace nécessaire pour attribuer cette arrivée à un lien accepté par Molotov ou à un repli explicite n’a pas été relevée. Le paquet attendu est `tv.molotov.app`. La version installée et ses activités publiques sont vérifiées par NOVA au moment de l’essai. [Discussion d’origine, novembre 2023](https://community.home-assistant.io/t/android-tv-remote-app-links-deep-linking-guide/567921?page=10) · [Molotov sur Google Play](https://play.google.com/store/apps/details?id=tv.molotov.app) · [Page actuelle France 2](https://www.molotov.tv/fr_fr/c/19/france-2)

La colonne « Candidat » décrit une destination publique à essayer. Les douze adresses de 2023 utilisent le paramètre `amazon-livetv`. L’association numéro/chaîne correspond à la page publique Molotov. La prise en charge par l’application Android TV actuelle reste à mesurer. Les pages TF1+ et M6+ reprennent les routes officielles de direct. Le TCL reste à tester pour chacune des 26 lignes.

| Chaîne | Application sur RED | Candidat | Résolution physique | Bonne fiche ouverte | Direct exact physique | Repli application |
| --- | --- | --- | --- | --- | --- | --- |
| 1 · TF1 | TF1+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 2 · France 2 | Molotov · présente | URI 2023 n° 19 + HTTPS | Stratégie non relevée | Étape intermédiaire non relevée | Confirmé sur RED 0.5.1 | Prévu¹ |
| 3 · France 3 | Molotov · présente | URI 2023 n° 49 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 4 · France 4 | Molotov · présente | URI 2023 n° 18 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 5 · France 5 | Molotov · présente | URI 2023 n° 42 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 6 · M6 | M6+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 7 · ARTE | Molotov · présente | URI 2023 n° 34 + HTTPS | Stratégie non relevée | Étape intermédiaire non relevée | Confirmé sur RED 0.5.1 | Prévu¹ |
| 8 · LCP / Public Sénat | Molotov · présente | Page HTTPS | À tester | À tester | À tester | Prévu¹ |
| 9 · W9 | M6+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 10 · TMC | TF1+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 11 · TFX | TF1+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 12 · Gulli | M6+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 13 · BFMTV | Molotov · présente | URI 2023 n° 35 + HTTPS | Stratégie non relevée | Étape intermédiaire non relevée | Confirmé sur RED 0.5.1 | Prévu¹ |
| 14 · CNEWS | Molotov · présente | URI 2023 n° 2 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 15 · LCI | TF1+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 16 · Franceinfo | Molotov · présente | URI 2023 n° 136 + HTTPS | Stratégie non relevée | Étape intermédiaire non relevée | Confirmé sur RED 0.5.1 | Prévu¹ |
| 17 · CSTAR | Molotov · présente | URI 2023 n° 38 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 18 · T18 | Molotov · présente | Page HTTPS | À tester | À tester | À tester | Prévu¹ |
| 19 · NOVO19 | Molotov · présente | Page HTTPS | À tester | À tester | À tester | Prévu¹ |
| 20 · TF1 Séries Films | TF1+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 21 · L’Équipe | Molotov · présente | URI 2023 n° 56 + HTTPS | Stratégie non relevée | Étape intermédiaire non relevée | Confirmé sur RED 0.5.2 | Prévu¹ |
| 22 · 6ter | M6+ · indisponible sur RED | Page HTTPS | S.O. sur RED | S.O. sur RED | À tester sur TCL | Si installée |
| 23 · RMC Story | Molotov · présente | URI 2023 n° 48 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 24 · RMC Découverte | Molotov · présente | URI 2023 n° 12 + HTTPS | À tester | À tester | À tester | Prévu¹ |
| 25 · RMC Life | Molotov · présente | Page HTTPS | À tester | À tester | À tester | Prévu¹ |
| 26 · Paris Première | Molotov · présente | Page HTTPS | À tester | À tester | À tester | Prévu¹ |

¹ Le propriétaire a observé l’accueil de Molotov sur RED en 0.5.0. Les essais n’établissent pas un résultat individuel pour chaque chaîne. Le test intégré distingue refus, absence de gestionnaire, ouverture Android, verdict « accueil », bonne fiche et lecture directe. La mémorisation est locale à la chaîne et à la version testée. Une application absente présente les autres destinations configurées et Google Play si le magasin répond.

## Pages et offres du catalogue 0.5.0

Vérification documentaire du 30 novembre 2026. Chaque lien renvoie à la page officielle précise essayée en priorité. Les sites Molotov et M6 exposent ces pages dans leur catalogue. Les adresses TF1+ sont publiquement indexées, le site a refusé la consultation automatisée directe pendant la recherche. Les liens Android exacts garantissant le démarrage d’une chaîne restent à confirmer pour les 26 lignes. Les tests avec un paquet simulé couvrent une activité acceptant la page, une activité non exportée, une ouverture générique et une application manquante. Aucun compte, droit, profil, niveau de qualité ou démarrage réel RED/TCL n’a été observé pour cette version.

| Diffuseur | Identité Android attendue | Comportement quand la page ne s’ouvre pas |
| --- | --- | --- |
| TF1+ | fr.tf1.mytf1 | Accueil de l’application TV installée, puis choix manuel. |
| M6+ | fr.m6.m6replay | Accueil de l’application TV installée, puis sélection du direct. |
| Molotov | tv.molotov.app | Rubrique du direct si prise en charge, sinon accueil de l’application. |
| france.tv | fr.francetv.pluzz | Ouverture générique disponible comme autre destination des chaînes publiques. |
| CANAL+ et autre application installée | com.canal.android.canal ou paquet choisi | Ouverture de l’application, droits et sélection manuels. |
| TNT | Activité système du téléviseur | URI locale de la chaîne reconnue. Une absence d’entrée affiche les autres destinations utilisables. |

NOVA reconstruit un ACTION_VIEW HTTPS et le borne au paquet du diffuseur. Le système doit trouver une activité exportée, active, avec une permission accessible. Si la page préférée échoue et que la TNT est configurée, NOVA essaie une chaîne locale appariée et résolue avant le guide Molotov ou l’accueil de l’application. Le repli générique ne vise qu’un composant de lancement du même paquet. Google Play, si disponible, est un choix explicite du menu. Sur Molotov, les groupes TF1 et M6 demandent une autre offre que la formule de base, d’où les applications de groupe configurées en premier. Les conditions de chaque éditeur et la région déterminent l’accès réel. La TNT gratuite par antenne et la disponibilité dans une offre Internet sont deux vérifications distinctes. [TF1+ sur Google TV](https://help.tf1.fr/hc/fr/articles/16126517547922-TF1-sur-GOOGLE-TV) · [Directs M6+](https://www.m6.fr/m6plus/direct-m6-f_999) · [Offre de base Molotov](https://aide.molotov.tv/hc/fr/articles/7729126838673-Offre-de-base-de-Molotov-gratuite) · [Rubrique direct Molotov](https://www.molotov.tv/regarder-tv-direct)

| N° | Chaîne | Première destination officielle | Accès à vérifier | Alternatives initiales | Lecture RED / TCL |
| ---: | --- | --- | --- | --- | --- |
| 1 | TF1 | [TF1+](https://www.tf1.fr/tf1/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 2 | France 2 | [Molotov](https://www.molotov.tv/fr_fr/c/19/france-2) | Offre de base, compte | france.tv, TNT | À vérifier / à vérifier |
| 3 | France 3 | [Molotov](https://www.molotov.tv/fr_fr/c/49/france-3) | Offre de base, compte | france.tv, TNT | À vérifier / à vérifier |
| 4 | France 4 | [Molotov](https://www.molotov.tv/fr_fr/c/18/france-4) | Offre de base, compte | france.tv, TNT | À vérifier / à vérifier |
| 5 | France 5 | [Molotov](https://www.molotov.tv/fr_fr/c/42/france-5) | Offre de base, compte | france.tv, TNT | À vérifier / à vérifier |
| 6 | M6 | [M6+](https://www.m6.fr/m6/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 7 | ARTE | [Molotov](https://www.molotov.tv/fr_fr/c/34/arte) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 8 | LCP / Public Sénat | [Molotov](https://www.molotov.tv/fr_fr/c/8/lcp-public-senat) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 9 | W9 | [M6+](https://www.m6.fr/w9/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 10 | TMC | [TF1+](https://www.tf1.fr/tmc/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 11 | TFX | [TF1+](https://www.tf1.fr/tfx/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 12 | Gulli | [M6+](https://www.m6.fr/gulli/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 13 | BFMTV | [Molotov](https://www.molotov.tv/fr_fr/c/35/bfm-tv) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 14 | CNEWS | [Molotov](https://www.molotov.tv/fr_fr/c/2/cnews) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 15 | LCI | [TF1+](https://www.tf1.fr/lci/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 16 | Franceinfo | [Molotov](https://www.molotov.tv/fr_fr/c/136/franceinfo) | Offre de base, compte | france.tv, TNT | À vérifier / à vérifier |
| 17 | CSTAR | [Molotov](https://www.molotov.tv/fr_fr/c/38/cstar) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 18 | T18 | [Molotov](https://www.molotov.tv/fr_fr/c/2425/t18) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 19 | NOVO19 | [Molotov](https://www.molotov.tv/fr_fr/c/2430/novo-19) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 20 | TF1 Séries Films | [TF1+](https://www.tf1.fr/tf1-series-films/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 21 | L’Équipe | [Molotov](https://www.molotov.tv/fr_fr/c/56/l-equipe) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 22 | 6ter | [M6+](https://www.m6.fr/6ter/direct) | Direct grand public, compte et droits à vérifier | TNT | À vérifier / à vérifier |
| 23 | RMC Story | [Molotov](https://www.molotov.tv/fr_fr/c/48/numero-23) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 24 | RMC Découverte | [Molotov](https://www.molotov.tv/fr_fr/c/12/rmc-decouverte) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 25 | RMC Life | [Molotov](https://www.molotov.tv/fr_fr/c/2465/rmc-life) | Offre de base, compte | TNT | À vérifier / à vérifier |
| 26 | Paris Première | [Molotov](https://www.molotov.tv/fr_fr/c/21/paris-premiere) | Offre payante | TNT | À vérifier / à vérifier |

Sur chaque appareil, relever la version installée et la résolution du lien dans Diagnostics → Télévision, puis essayer à froid et à chaud. Noter séparément « application ouverte », « rubrique ouverte », « bonne chaîne en lecture » et « accès refusé par l’offre ». Un programme TV ou une page web ne garantit pas que la version Android TV accepte le lien. [Protocole du foyer](DECODER_REPLACEMENT_CHECKLIST.md)
