# NOVA TV 0.10.0 : recette sur le TCL 65C89L

**La 0.10.0 n’est pas installée.** Le 5 décembre 2026, le téléviseur ne répondait pas sur le réseau (`adb connect 192.168.1.243:5555` : délai dépassé ; ping sans réponse). Aucun des 64 contrôles n’a donc pu être exécuté : tous sont **BLOCKED**. La colonne « Hôte » dit seulement ce que les tests des Views ou la lecture du code vérifient ; elle ne remplace aucun essai.

Résultats possibles : `PASS`, `FAIL`, `BLOCKED`, `NOT TESTED`. Une touche injectée par ADB ne prouve rien sur la télécommande, et l’ouverture d’une application ne prouve pas la lecture.

## Avant d’installer : mesurer la 0.9.3

La comparaison avant et après n’est possible qu’avant la mise à jour. Suivre [la procédure de mesure](PERFORMANCE.md) avec la version installée.

## Installation

Release signée par la clé du projet (`.gradle\android-user\debug.keystore`), par-dessus la version en place. Ne pas désinstaller, ne pas effacer les données. **Ne pas installer l’APK debug sur la TV** : il contient la démonstration, active tant qu’elle n’a pas été coupée, et montrerait des données fictives.

Contrôles : version 0.10.0 (code 23) ; SHA-256 du `base.apk` identique au fichier signé ; date de première installation inchangée ; même liste de 20 paquets désactivés ; NOVA toujours titulaire du rôle Accueil ; réglages, chaînes, guide en cache et reprises présents. La mise à jour coupe les assistances d’accessibilité sur ce TCL : les réactiver à la main.

## Les 64 contrôles

### Ouverture et apparence

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 1 | Ouvrir l’Accueil de NOVA | BLOCKED | oui |
| 2 | Appuyer sur la touche 123 physique | BLOCKED | valeurs du journal de la TV rejouées |
| 3 | La rangée s’ouvre à la place du pavé | BLOCKED | oui |
| 4 | L’écran précédent reste visible derrière | BLOCKED | captures |
| 5 | Assombrissement progressif | BLOCKED | captures |
| 6 | Une seule rangée horizontale | BLOCKED | captures |
| 7 | Logos et numéros | BLOCKED | captures |
| 8 | Agrandissement de la carte ciblée | BLOCKED | captures |
| 9 | Aucune carte rognée | BLOCKED | oui, quatre tailles |
| 10 | Programmes lisibles à distance normale | BLOCKED | à juger sur la dalle |

### Navigation

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 11 | Gauche et Droite, appuis isolés | BLOCKED | oui |
| 12 | Un appui court avance d’une seule chaîne | BLOCKED | oui |
| 13 | Droite maintenu : défilement accéléré | BLOCKED | répétitions simulées |
| 14 | Relâcher Droite | BLOCKED | oui |
| 15 | Arrêt immédiat | BLOCKED | répétitions simulées |
| 16 | Même essai vers la gauche | BLOCKED | oui |
| 17 | Inversions rapides du sens | BLOCKED | oui |
| 18 | Haut et Bas | BLOCKED | oui |
| 19 | Sauts de cinq chaînes | BLOCKED | oui |
| 20 | Première et dernière chaîne | BLOCKED | oui |
| 21 | Mode circulaire facultatif | BLOCKED | oui |

### Programmes

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 22 | Cibler TF1 | BLOCKED | démonstration |
| 23 | Cibler France 2 | BLOCKED | démonstration |
| 24 | Cibler L’Équipe | BLOCKED | démonstration |
| 25 | Programme en cours exact | BLOCKED | calcul testé, guide réel non |
| 26 | Programme suivant exact | BLOCKED | calcul testé, guide réel non |
| 27 | Horaires de début et de fin | BLOCKED | dont minuit et changement d’heure |
| 28 | Barre d’avancement et temps restant | BLOCKED | oui |
| 29 | Chaîne sans information | BLOCKED | oui |
| 30 | La navigation ne provoque aucune requête répétée | BLOCKED | aucun téléchargement dans les tests |

### Ouverture d’une chaîne

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 31 | Sélectionner France 2 | BLOCKED | oui |
| 32 | Appuyer sur OK | BLOCKED | oui, une seule ouverture |
| 33 | Destination configurée | BLOCKED | résolution existante, destination simulée |
| 34 | Même essai avec L’Équipe | BLOCKED | non |
| 35 | Un autre diffuseur disponible | BLOCKED | destination personnalisée testée |
| 36 | La sélection ferme la rangée | BLOCKED | oui |
| 37 | Rouvrir la rangée | BLOCKED | oui |
| 38 | Dernière chaîne retrouvée | BLOCKED | oui, y compris après recréation |

Noter séparément : application ouverte, chaîne affichée, lecture constatée.

### Pavé numérique

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 39 | Ouvrir la rangée | BLOCKED | oui |
| 40 | Rappuyer sur 123 | BLOCKED | oui |
| 41 | Le pavé existant s’ouvre | BLOCKED | oui |
| 42 | Retour | BLOCKED | oui |
| 43 | Sélection précédente retrouvée | BLOCKED | oui |
| 44 | Composer une chaîne à numéro élevé | BLOCKED | oui |

### Retour au contexte

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 45 | Ouvrir depuis l’onglet NBA | BLOCKED | oui |
| 46 | Fermer sans choisir | BLOCKED | oui |
| 47 | État exact retrouvé | BLOCKED | focus vérifié |
| 48 | Depuis Aujourd’hui | BLOCKED | oui |
| 49 | Depuis le guide TV | BLOCKED | oui |
| 50 | Depuis une reprise | BLOCKED | mode cinéma et focus vérifiés |
| 51 | Depuis un autre écran de NOVA | BLOCKED | toutes les pages parcourues |

### Autres applications

NOVA 0.10.0 n’affiche pas la rangée hors de son écran ([étude](NOVA_ZAPPING.md#autres-applications--étude-et-limite)). Ces essais servent à relever le comportement réel de TCL et des applications.

| # | Contrôle | Résultat | Attendu |
| --- | --- | --- | --- |
| 52 | Molotov en direct, appuyer sur 123 | BLOCKED | pas de rangée NOVA ; noter ce que TCL affiche |
| 53 | TF1+, M6+, CANAL+ | BLOCKED | même relevé |
| 54 | La lecture continue-t-elle derrière ? | BLOCKED | sans objet tant qu’aucune rangée ne s’affiche ; noter l’effet de **Home** puis **123** |
| 55 | Restrictions par application | BLOCKED | à consigner |
| 56 | Aucun contenu protégé capturé | BLOCKED | aucun code de capture ni permission d’écran dans l’application |

### Système et non-régression

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 57 | Touche Home physique | BLOCKED | inchangée dans le code |
| 58 | Accueil par défaut | BLOCKED | inchangé |
| 59 | Autres raccourcis de télécommande | BLOCKED | tests existants |
| 60 | Retour à Google TV | BLOCKED | inchangé |
| 61 | Réglages conservés | BLOCKED | oui pour la recréation |
| 62 | Historique des chaînes conservé | BLOCKED | oui pour la recréation |
| 63 | Paquets désactivés inchangés | BLOCKED | aucune commande de paquet dans l’application |
| 64 | Performances et mémoire comparées à la 0.9.3 | BLOCKED | [procédure](PERFORMANCE.md) |

## Parcours manuel proposé (environ 10 minutes)

Télécommande RC933B en main, TV allumée, NOVA à l’écran.

1. Accueil, descendre sur une reprise. Appuyer sur **123**. Contrôles 2 à 10 ; juger la lisibilité depuis le canapé.
2. **Droite** trois fois, puis maintenir trois secondes et relâcher. Même chose à gauche, puis alterner vite. Contrôles 11 à 17.
3. **Bas**, **Bas**, **Haut**. Aller au début et à la fin. Contrôles 18 à 20.
4. S’arrêter sur 1, 2 et 21, comparer les programmes à un guide de référence. Contrôles 22 à 29.
5. **Retour** : la reprise d’avant doit avoir le focus. Contrôles 46, 47 et 50.
6. **123**, aller sur 2, **OK**. Noter ce que l’application montre. **Home**, **123** : la même chaîne doit être ciblée. Recommencer avec 21. Contrôles 31 à 38.
7. **123**, **123** : pavé. **Retour** : rangée sur la même chaîne. **123**, composer un numéro à deux chiffres, **OK**. Contrôles 39 à 44.
8. Répéter ouverture et **Retour** depuis NBA, Aujourd’hui et le guide. Contrôles 45 à 49 et 51.
9. **Réglages → NOVA Zapping** : activer le mode circulaire, vérifier les bouts, puis le désactiver. Contrôle 21.
10. Lancer un direct dans Molotov, appuyer sur **123**, noter l’écran. Contrôles 52 à 55.
11. Appuyer sur **Home**, vérifier Google TV par **Réglages → Ouvrir un autre écran d’accueil**. Contrôles 57 à 60.

Les assistances ne sont pas nécessaires pour ouvrir la rangée. Avec **Touche 123 NOVA** autorisée, vérifier en plus que le message de TCL n’apparaît plus au relâchement.

## Vérification possible par ADB, sans valeur pour la télécommande

`adb shell input keyevent 234` envoie la commande Android « pavé numérique », que NOVA traite comme la touche 123. Elle permet de vérifier l’ouverture et les captures, pas la touche physique.
