# NOVA TV 0.10.x : recette sur le TCL 65C89L

**Bilan au 5 décembre 2026 : 38 PASS, 0 FAIL, 1 BLOCKED, 25 NOT TESTED.** La 0.10.0 puis la 0.10.1 sont installées sur le téléviseur.

**Portée des PASS.** Toutes les touches ont été injectées par ADB (la commande 234 tient lieu de touche 123) : **aucun PASS ne prouve le comportement de la télécommande**. Ouvrir une application ne prouve pas la lecture d’une chaîne : les trois ouvertures se sont arrêtées à un écran de connexion. Les contrôles marqués 0.10.0 n’ont pas été rejoués en 0.10.1, qui ne change que le rendu.

Résultats possibles : `PASS`, `FAIL`, `BLOCKED`, `NOT TESTED`.

**Défaut trouvé et corrigé.** En 0.10.0, une trame sur deux était tardive pendant la navigation dans la rangée. Corrigé en 0.10.1 ([mesures](PERFORMANCE.md)). Il ne figure pas comme un contrôle de cette liste, sauf le 64.

## Installation

Release signée par la clé du projet (`.gradle\android-user\debug.keystore`), par-dessus la version en place. Ne pas désinstaller, ne pas effacer les données. **Ne pas installer l’APK debug sur la TV** : il contient la démonstration, active tant qu’elle n’a pas été coupée, et montrerait des données fictives.

Relevé : 0.9.3 vers 0.10.0 (code 23), puis 0.10.1 (code 24) ; SHA-256 du `base.apk` identique au fichier signé ; date de première installation inchangée (2 décembre) ; mêmes 20 paquets désactivés ; NOVA titulaire du rôle Accueil. Chaque mise à jour coupe les assistances d’accessibilité sur ce TCL : **les réactiver à la main**.

## Les 64 contrôles

### Ouverture et apparence

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 1 | Ouvrir l’Accueil de NOVA | PASS | 0.10.0 et 0.10.1 |
| 2 | Appuyer sur la touche 123 physique | NOT TESTED | télécommande en main |
| 3 | La rangée s’ouvre à la place du pavé | NOT TESTED | avec la commande 234 injectée, la rangée s’ouvre |
| 4 | L’écran précédent reste visible derrière | PASS | captures de la TV |
| 5 | Assombrissement progressif | PASS | captures ; à juger sur la dalle |
| 6 | Une seule rangée horizontale | PASS | captures |
| 7 | Logos et numéros | PASS | captures ; lettrage « la chaîne » de L’Équipe peu contrasté |
| 8 | Agrandissement de la carte ciblée | PASS | captures |
| 9 | Aucune carte rognée | PASS | première (0.10.0) et dernière (0.10.1) carte entières |
| 10 | Programmes lisibles à distance normale | NOT TESTED | à juger depuis le canapé |

### Navigation

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 11 | Gauche et Droite, appuis isolés | PASS | injectés |
| 12 | Un appui court avance d’une seule chaîne | PASS | injecté |
| 13 | Droite maintenu : défilement accéléré | NOT TESTED | maintien impossible à injecter sur ce TCL |
| 14 | Relâcher Droite | NOT TESTED | idem |
| 15 | Arrêt immédiat | NOT TESTED | idem |
| 16 | Même essai vers la gauche | NOT TESTED | idem |
| 17 | Inversions rapides du sens | NOT TESTED | à faire à la télécommande |
| 18 | Haut et Bas | PASS | injectés |
| 19 | Sauts de cinq chaînes | PASS | injectés |
| 20 | Première et dernière chaîne | PASS | « Première chaîne » (0.10.0) et « Dernière chaîne » (0.10.1) |
| 21 | Mode circulaire facultatif | NOT TESTED | testé sur l’hôte seulement |

### Programmes

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 22 | Cibler TF1 | PASS | guide réel de la TV |
| 23 | Cibler France 2 | PASS | guide réel de la TV |
| 24 | Cibler L’Équipe | PASS | guide réel de la TV |
| 25 | Programme en cours exact | NOT TESTED | non comparé à un guide de référence |
| 26 | Programme suivant exact | NOT TESTED | idem |
| 27 | Horaires de début et de fin | NOT TESTED | affichés, non comparés à une référence |
| 28 | Barre d’avancement et temps restant | PASS | cohérents avec les horaires et l’heure de la TV |
| 29 | Chaîne sans information | NOT TESTED | aucune rencontrée ; testé sur l’hôte |
| 30 | La navigation ne provoque aucune requête répétée | NOT TESTED | trafic non observé ; testé sur l’hôte |

### Ouverture d’une chaîne

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 31 | Sélectionner France 2 | PASS | 0.10.0 |
| 32 | Appuyer sur OK | PASS | 0.10.0, injecté |
| 33 | Destination configurée | PASS | Molotov ouvert, sur son écran de connexion : aucune lecture |
| 34 | Même essai avec L’Équipe | PASS | Molotov, écran de connexion : aucune lecture |
| 35 | Un autre diffuseur disponible | PASS | TF1 ouvre TF1+, écran de connexion : aucune lecture |
| 36 | La sélection ferme la rangée | PASS | 0.10.0 |
| 37 | Rouvrir la rangée | PASS | 0.10.0 |
| 38 | Dernière chaîne retrouvée | PASS | TF1, France 2 et L’Équipe retrouvées |

Noter séparément : application ouverte, chaîne affichée, lecture constatée.

### Pavé numérique

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 39 | Ouvrir la rangée | PASS | commande 234 |
| 40 | Rappuyer sur 123 | NOT TESTED | un second 234 injecté ouvre le pavé |
| 41 | Le pavé existant s’ouvre | PASS | 0.10.0 |
| 42 | Retour | PASS | 0.10.0 |
| 43 | Sélection précédente retrouvée | PASS | 0.10.0 |
| 44 | Composer une chaîne à numéro élevé | NOT TESTED | testé sur l’hôte |

### Retour au contexte

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 45 | Ouvrir depuis l’onglet NBA | PASS | 0.10.1 |
| 46 | Fermer sans choisir | PASS | 0.10.1 |
| 47 | État exact retrouvé | PASS | captures avant et après identiques |
| 48 | Depuis Aujourd’hui | PASS | 0.10.1, captures avant et après identiques |
| 49 | Depuis le guide TV | PASS | 0.10.1, captures avant et après identiques |
| 50 | Depuis une reprise | PASS | 0.10.0, mode cinéma et focus retrouvés |
| 51 | Depuis un autre écran de NOVA | PASS | onglet TV (0.10.1) |

### Autres applications

NOVA n’affiche pas la rangée hors de son écran ([étude](NOVA_ZAPPING.md#autres-applications--étude-et-limite)). Ces essais servent à relever le comportement réel de TCL et des applications.

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 52 | Molotov en direct, appuyer sur 123 | NOT TESTED | attendu : pas de rangée NOVA ; noter ce que TCL affiche |
| 53 | TF1+, M6+, CANAL+ | NOT TESTED | même relevé |
| 54 | La lecture continue-t-elle derrière ? | NOT TESTED | sans objet tant qu’aucune rangée ne s’affiche ; noter l’effet de **Home** puis **123** |
| 55 | Restrictions par application | NOT TESTED | à consigner |
| 56 | Aucun contenu protégé capturé | NOT TESTED | aucun code de capture ni permission d’écran dans l’application |

### Système et non-régression

| # | Contrôle | Résultat | Précision |
| --- | --- | --- | --- |
| 57 | Touche Home physique | NOT TESTED | assistances à réactiver |
| 58 | Accueil par défaut | PASS | NOVA titulaire du rôle Accueil après les deux mises à jour |
| 59 | Autres raccourcis de télécommande | NOT TESTED | télécommande en main |
| 60 | Retour à Google TV | NOT TESTED | à faire à la télécommande |
| 61 | Réglages conservés | PASS | reprises, favoris et réglages présents après les mises à jour |
| 62 | Historique des chaînes conservé | NOT TESTED | pas de relevé avant la mise à jour permettant de le prouver |
| 63 | Paquets désactivés inchangés | PASS | mêmes 20 paquets avant et après chaque installation |
| 64 | Performances et mémoire comparées à la 0.9.3 | BLOCKED | rangée mesurée ; campagne générale en attente des assistances |

## Parcours manuel proposé (environ 10 minutes)

Télécommande RC933B en main, TV allumée. D’abord, dans **Paramètres → Accessibilité**, désactiver puis réactiver **Assistance Accueil NOVA** et **Touche 123 NOVA**.

1. Accueil, descendre sur une reprise. Appuyer sur **123** : la rangée s’ouvre, sans message de TCL au relâchement. Juger la lisibilité depuis le canapé. Contrôles 2, 3 et 10.
2. Maintenir **Droite** trois secondes et relâcher : le défilement accélère puis s’arrête net. Même chose à gauche, puis alterner vite. Contrôles 13 à 17.
3. Comparer les programmes de 1, 2 et 21 à un guide de référence. Contrôles 25 à 27.
4. **123**, **123** : pavé. Composer un numéro à deux chiffres, **OK**. Contrôles 40 et 44.
5. **Réglages → NOVA Zapping** : activer le mode circulaire, vérifier les bouts, puis le désactiver. Contrôle 21.
6. Lancer un direct dans Molotov ou TF1+, appuyer sur **123**, noter l’écran. Contrôles 52 à 55.
7. Appuyer sur **Home**, essayer les autres raccourcis, vérifier Google TV par **Réglages → Ouvrir un autre écran d’accueil**. Contrôles 57, 59 et 60.

## Vérification possible par ADB, sans valeur pour la télécommande

`adb shell input keyevent 234` envoie la commande Android « pavé numérique », que NOVA traite comme la touche 123. Elle permet de vérifier l’ouverture et les captures, pas la touche physique. Ce TCL ignore `input keyevent --duration` et refuse `sendevent` : un maintien ne s’essaie qu’à la main.
