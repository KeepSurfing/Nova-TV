# NOVA TV 0.9.0 : recette sur le TCL 65C89L

**La 0.9.0 est installée depuis le 5 décembre 2026**, par-dessus la 0.8.7, à la demande du propriétaire et sans mesure préalable de la 0.8.7. Les parcours d’usage restent `NOT TESTED` sur le matériel. La colonne de droite dit seulement ce que l’hôte vérifie ; elle ne remplace aucun essai. Une touche injectée par ADB ne prouve rien sur la télécommande, et l’ouverture d’une application ne prouve pas la lecture.

## Installation

| Contrôle | Résultat |
| --- | --- |
| APK installé | release signée par la clé du projet ; SHA-256 du `base.apk` identique au fichier livré (`9e2d84598b5282f35914205c8ef71e9aec3ba02126eda8593aff7f7cf54e4aca`) |
| Version | 0.9.0 (code 19), non débogable ; première installation inchangée (2 décembre) |
| Compilation | `cmd package compile -m speed-profile` accepté ; ART annonce `verify` (profil encore vide) |
| Paquets désactivés | même liste de 20 avant et après |
| Mesure de la 0.8.7 | **non faite**, au choix du propriétaire ; elle ne peut plus l’être sans désinstaller NOVA |
| Premier lancement | non fait : une vidéo Prime Video était en cours |
| Assistance Accueil | coupée par la mise à jour (`accessibility_enabled=0`, aucun service lié), à réactiver à la main |

Reste à faire : ouvrir NOVA, puis désactiver et réactiver l’assistance Accueil dans l’accessibilité de la TV.

## Retours du propriétaire sur la 0.9.0

| Retour | Suite en 0.9.1 | État sur le TCL |
| --- | --- | --- |
| Fond d’écran à la place d’une image de moindre qualité (contrôle 14) | la plus grande image disponible est montrée | à revoir |
| Reprise d’un autre profil Prime sans image | copie privée des images affichées ; cause exacte non établie | à revoir |
| Favorite restée agrandie et éclairée après Haut | cause établie, reproduite sur l’hôte, corrigée | à revoir |
| Logos NBA du jour absents jusqu’à un changement de date | cause établie, reproduite sur l’hôte, corrigée | à revoir |
| Touche 123 sans pavé (contrôle 53) | non corrigée en 0.9.1 ni en 0.9.2 ; cause établie et corrigée en 0.9.3 | à essayer en 0.9.3 |

L’assistance Accueil, réactivée par le propriétaire après l’installation, a été relevée liée le 5 décembre.

## Onglet NBA en 0.9.3

Installée le 5 décembre à 06:08. Retour d’ensemble du propriétaire après essais : « Tout marche », sans détail essai par essai. Les lignes « à faire » restent à détailler si un relevé précis est voulu.

| Essai à la télécommande réelle | Résultat attendu | État |
| --- | --- | --- |
| Bas depuis l’onglet NBA | le premier match prend le focus | à faire |
| Haut depuis ce match, répété | filtres, jours, **Options NBA**, menu | à faire |
| OK court sur un match en cours | le match si un lien est publié, sinon l’application du diffuseur | à faire |
| OK court sur un match à venir ou terminé | l’application du diffuseur, ou League Pass | à faire |
| OK maintenu sur un match | la fiche de détails, sans ouverture d’application au relâchement | à faire |

## Touche 123 en 0.9.3

0.9.3 : retour d’ensemble « Tout marche » le 5 décembre. 0.9.2, installée le 5 décembre à 05:40 : **échec** (assistance activée et liée, la touche n’ouvre pas le pavé). Cause relevée dans le journal : code 4056, non reconnu.

| Essai à la télécommande réelle | Résultat attendu | État |
| --- | --- | --- |
| 123 sur l’accueil de NOVA, sans l’assistance | le pavé de NOVA s’ouvre ; le message de TCL s’affiche aussi | à faire |
| Activer **Touche 123 NOVA** dans l’Accessibilité, revenir à NOVA | la tuile affiche « Masqué » | à faire |
| 123 sur l’accueil de NOVA, avec l’assistance | le pavé de NOVA s’ouvre, sans message de TCL | à faire |
| Volume + et − dans NOVA | un cran par appui | à faire |
| Navigation, OK long, Retour, Accueil dans NOVA | inchangés | à faire |
| 123 dans l’application TV du TCL | le pavé de TCL, comme avant | à faire |
| Après redémarrage de la TV | NOVA signale l’assistance coupée ; désactiver puis réactiver la rétablit | à faire |

## Accord à donner sur la TV

La météo (onglet Aujourd’hui) et les statistiques de match (panneau d’un match) sont désactivées tant que vous ne les acceptez pas. Les résultats de la nuit suivent l’accord ESPN existant.

## Accueil

| N° | Contrôle | Résultat sur le TCL | Couverture sur l’hôte et remarque |
| ---: | --- | --- | --- |
| 1 | Ouvrir NOVA, focus sur l’onglet Accueil | NOT TESTED | `NovaHomeFocusTest` |
| 2 | Bas | NOT TESTED | `NovaHomeFocusTest` |
| 3 | La première reprise reçoit le focus | NOT TESTED | `NovaHomeFocusTest` |
| 4 | Aller à droite sur plusieurs cartes | NOT TESTED | `NovaHomeFocusTest`, `NovaVisualQaTest` |
| 5 | Revenir à la première carte | NOT TESTED | idem |
| 6 | Bord gauche et contour entiers | NOT TESTED | rendu `04-home-first-card-again` |
| 7 | Cibler une favorite qui n’est pas la première | NOT TESTED | `NovaHomeFocusTest` |
| 8 | Haut | NOT TESTED | `NovaHomeFocusTest` |
| 9 | La première reprise reçoit le focus | NOT TESTED | `NovaHomeFocusTest` |
| 10 | Haut depuis les reprises | NOT TESTED | `NovaHomeFocusTest` |
| 11 | Menu de retour et message de bienvenue | NOT TESTED | `NovaHomeFocusTest` |
| 12 | Aucun texte de titre resté | NOT TESTED | `NovaHomeFocusTest` |
| 13 | Salutation selon l’heure | NOT TESTED | `NovaHomeFocusTest`, trois rendus |
| 14 | Qualité du fond cinéma | NOT TESTED | `NovaBackdropQualityTest` ; tailles réelles des éditeurs inconnues |
| 15 | Visuel NBA Extra | NOT TESTED | rendu `nba-extra-card` |
| 16 | Lueur discrète des favorites | NOT TESTED | `NovaFinishTest` ; opacité à juger sur la dalle |
| 17 | Focus visible sur une bannière blanche | NOT TESTED | `NovaFinishTest` |

Procédure : suivre les numéros dans l’ordre avec la télécommande tenue en main. Pour 13, comparer la salutation à l’heure ; pour 14, relever aussi **Diagnostics → Illustrations**.

## Prime Video

| N° | Contrôle | Résultat sur le TCL | Couverture sur l’hôte et remarque |
| ---: | --- | --- | --- |
| 18 | Relever les reprises Prime Video | NOT TESTED | `NovaHistoryRegressionTest` sur des données fabriquées |
| 19 | Changer de profil Prime avec le propriétaire | NOT TESTED | demande sa présence |
| 20 | Observer les nouvelles entrées | NOT TESTED | séquence A/B puis C/D puis A sur l’hôte |
| 21 | Revenir dans NOVA | NOT TESTED | idem |
| 22 | Les titres déjà observés restent accessibles | NOT TESTED | idem ; cause réelle non confirmée |
| 23 | Redémarrer NOVA | NOT TESTED | idem |
| 24 | Historique conservé | NOT TESTED | idem |
| 25 | Dire exactement ce que font lecture et choix du profil | NOT TESTED | aucune lecture sur l’hôte |

Procédure : noter les titres proposés dans le profil habituel, ouvrir NOVA, passer sur un autre profil existant dans Prime Video, revenir dans NOVA, redémarrer la TV, puis relever le compteur « sans identité stable » dans les diagnostics.

## Navigation

| N° | Contrôle | Résultat sur le TCL | Couverture sur l’hôte et remarque |
| ---: | --- | --- | --- |
| 26 | Pastille bleu ardoise | NOT TESTED | `NovaFinishTest`, `NovaHeaderTest` |
| 27 | Aucun contour blanc dans le menu | NOT TESTED | `NovaFinishTest` |
| 28 | Engrenage des réglages | NOT TESTED | rendu `header-gear` |
| 29 | Onglets ouverts par le focus | NOT TESTED | `NovaHeaderTest`, `NovaPagesTest` |
| 30 | Changement d’onglet plus vif | NOT TESTED | durées réduites ; non mesuré |
| 31 | Gauche et Droite rapides | NOT TESTED | `NovaFinishTest` |
| 32 | Lignes NBA dans le terrain | NOT TESTED | `NovaFinishTest`, quatre tailles |

## Aujourd’hui

| N° | Contrôle | Résultat sur le TCL | Couverture sur l’hôte et remarque |
| ---: | --- | --- | --- |
| 33 | Ouvrir Aujourd’hui par le focus | NOT TESTED | `NovaWeatherTest` |
| 34 | Météo réelle de Bordeaux | NOT TESTED | aucun appel réel depuis NOVA |
| 35 | Heures à partir de l’heure locale | NOT TESTED | `NovaWeatherTest` |
| 36 | Sept jours | NOT TESTED | `NovaWeatherTest` |
| 37 | Aucun graphique météo | NOT TESTED | rendu `07-today` |
| 38 | Résultats NBA réels de la nuit | NOT TESTED | `NovaNightTest` sur des réponses fabriquées |
| 39 | Tous les matchs accessibles | NOT TESTED | `NovaNightTest` |
| 40 | Cibler un match sans OK | NOT TESTED | `NovaNightTest` |
| 41 | Statistiques ouvertes automatiquement | NOT TESTED | `NovaNightTest` ; **format ESPN à confirmer** |
| 42 | Animation de gauche à droite | NOT TESTED | `NovaVisualQaTest` ; fluidité à voir |
| 43 | Changer souvent de match | NOT TESTED | `NovaNightTest` |
| 44 | Les statistiques suivent le match | NOT TESTED | `NovaNightTest`, réponse tardive comprise |
| 45 | Choisir les deux équipes | NOT TESTED | `NovaNightTest` |
| 46 | Listes de joueurs complètes | NOT TESTED | `NovaNightTest` |
| 47 | Statistiques et tri | NOT TESTED | `NovaNightTest` |
| 48 | Scores visibles dans les pages NBA | NOT TESTED | `NovaNightTest` |
| 49 | Retour | NOT TESTED | `NovaNightTest` |
| 50 | Hors ligne et cache ancien | NOT TESTED | `NovaWeatherTest`, `NovaNightTest` |

Procédure : un matin après une nuit de matchs, comparer trois scores et une feuille de match complète (quarts-temps compris) avec le site de la NBA. Pour 50, couper le réseau de la TV après une consultation, puis rouvrir la page. Si une feuille reste « indisponible », relever la ligne de source : le format d’ESPN ou le filtrage Pi-hole peut être en cause.

## Matériel et performances

| N° | Contrôle | Résultat sur le TCL | Couverture sur l’hôte et remarque |
| ---: | --- | --- | --- |
| 51 | Touche Accueil physique | NOT TESTED | assistance vue en 0.8.7 avec un Accueil injecté ; la touche physique n’a pas été relevée alors |
| 52 | Démarrage et veille, si autorisés | NOT TESTED | **échec connu en 0.8.7 après redémarrage** : TCL refuse de lier l’assistance ; contournement manuel |
| 53 | Touche 123 physique | NOT TESTED | voir « Touche 123 en 0.9.3 » |
| 54 | Pavé numérique virtuel | NOT TESTED | tests existants conservés |
| 55 | Autres raccourcis de télécommande | NOT TESTED | tests existants conservés |
| 56 | Retour à Google TV | NOT TESTED | inchangé dans le code |
| 57 | Démarrage comparé | NOT TESTED | voir `PERFORMANCE.md` |
| 58 | Trames aux changements d’onglet | NOT TESTED | voir `PERFORMANCE.md` |
| 59 | Mémoire comparée | NOT TESTED | voir `PERFORMANCE.md` |
| 60 | Liste des applications désactivées inchangée | PASS | 20 paquets, liste identique avant et après l’installation |
| 61 | Réglages et historique conservés après la mise à jour | NOT TESTED | mise à jour en place : première installation, répertoire de données et autorisation des listes TV conservés ; contenu à voir dans NOVA |
