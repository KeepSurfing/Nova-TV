# NOVA TV 0.12.0 : recette sur le TCL 65C89L

**Bilan au 6 décembre 2026 : 0 PASS, 0 FAIL, 0 BLOCKED, 34 NOT TESTED sur la dalle.** La 0.12.0 n’est pas installée : le débogage sans fil du téléviseur ne répond plus (port changé après un redémarrage ou une veille), et aucune mesure de référence de la 0.11.1 n’a été prise.

Résultats possibles : `PASS`, `FAIL`, `BLOCKED`, `NOT TESTED`. Distinguer une touche de la télécommande physique d’une touche injectée par ADB : un maintien ne s’injecte pas. La colonne « Hôte » nomme le test automatique (Robolectric) qui couvre l’intention ; il ne prouve rien sur la dalle.

## Installation prévue

Release signée par la clé du projet (`.gradle\android-user\debug.keystore`), par-dessus la 0.11.1 (code 28 vers 29), `adb install -r --user 0`. Ne pas désinstaller, ne pas effacer les données, ne pas toucher aux paquets système. Avant : mesurer la 0.11.1 (`dumpsys gfxinfo`, `meminfo`) avec les mêmes touches. Après : réactiver « Assistance Accueil NOVA » et « Touche 123 NOVA » dans l’accessibilité.

## Ouverture et navigation

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 1 | NOVA s’ouvre en rôle Accueil après la mise à jour (services d’accessibilité à réactiver) | NOT TESTED | — |
| 2 | Bas depuis l’onglet Accueil : première carte de Continuer à regarder entièrement visible | NOT TESTED | NovaHomeFocusTest |
| 3 | Haut depuis un favori : première carte | NOT TESTED | NovaHomeFocusTest |
| 4 | Haut depuis une carte : onglet Accueil | NOT TESTED | NovaHomeFocusTest |
| 5 | Les onglets changent au focus, sans OK | NOT TESTED | NovaHomeFocusTest |
| 6 | Appui court sur OK d’une carte : reprise ou ouverture de l’éditeur | NOT TESTED | NovaHomeFocusTest |
| 7 | Appui long sur OK : menu des options inchangé | NOT TESTED | — |

## Profondeur et qualité

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 8 | Réglage « Qualité des effets visuels » dans Apparence, choix conservé après redémarrage | NOT TESTED | NovaSettingsTest |
| 9 | Anneau de focus visible à distance de salon (niveau Équilibrée) | NOT TESTED | NovaSpatialGlassTest |
| 10 | Niveau Immersive : levée, reflet doux et penchée du fond, sans à-coup | NOT TESTED | NovaSpatialGlassTest |
| 11 | Niveau Économique : pas d’ombre, échelle immédiate, aucune perte de lisibilité | NOT TESTED | NovaSpatialGlassTest |
| 12 | Niveau Automatique : descend sous charge, remonte lentement, sans oscillation | NOT TESTED | NovaQualityTest |
| 13 | Animations réduites : aucune transition animée, interface complète | NOT TESTED | NovaMotionTest |
| 14 | Moins de 5 % de trames en retard pendant la navigation rapide (gfxinfo) | NOT TESTED | — |

## Verre

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 15 | NOVA Zapping : verre lisible, assombrissement conservé | NOT TESTED | NovaZappingTest, NovaSpatialGlassTest |
| 16 | Pavé numérique : verre lisible, liseré doré | NOT TESTED | NovaSpatialGlassTest |
| 17 | Panneaux NBA : texte lisible sur fond clair et sombre | NOT TESTED | NovaVisualQaTest |
| 18 | Menus contextuels : verre Deep lisible | NOT TESTED | — |
| 19 | Guide TV : panneau et fiche lisibles | NOT TESTED | — |

## Continuité

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 20 | NBA : les statistiques sortent de la ligne choisie | NOT TESTED | NovaVisualQaTest |
| 21 | NBA : Retour inverse la transition, même en cours de route | NOT TESTED | NovaSpatialGlassTest |
| 22 | Appuis rapides OK/Retour : pas d’état bloqué, focus correct | NOT TESTED | — |

## Étagère des favoris

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 23 | Désactivée par défaut : l’accueil de bienvenue reste | NOT TESTED | NovaTopShelfTest |
| 24 | Activée : le contenu publié apparaît après environ 200 ms de focus stable | NOT TESTED | NovaTopShelfTest |
| 25 | Traversée rapide des favoris : rien ne clignote | NOT TESTED | NovaTopShelfTest |
| 26 | Favori sans contenu publié : l’accueil de bienvenue reste | NOT TESTED | NovaTopShelfTest |
| 27 | OK sur le favori ouvre l’application comme avant | NOT TESTED | — |

## NOVA Quality Lab

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 28 | Réglages, Téléviseur et diagnostics : le Lab s’ouvre, huit onglets atteignables | NOT TESTED | NovaLabTest |
| 29 | Onglet Écran : sortie, fenêtre mesurée et HDR concordent avec dumpsys display | NOT TESTED | — |
| 30 | Motif 3840 × 2160 : buffer obtenu, confirmé par dumpsys SurfaceFlinger | NOT TESTED | — |
| 31 | Quadrillage 1 pixel : net, sans moiré, à regarder de près | NOT TESTED | — |
| 32 | Lecteur de diagnostic : lit un fichier local, affiche taille, codec et images perdues | NOT TESTED | — |
| 33 | Mesure de 10 s et export : fichier créé, aucun titre ni adresse | NOT TESTED | NovaLabTest |

## Non-régression du téléviseur

| # | Contrôle | Résultat | Hôte |
| --- | --- | --- | --- |
| 34 | Après installation : mêmes paquets désactivés, OTA, Widevine, HDMI-CEC, Cast, Play Store et tuner intacts | NOT TESTED | — |
