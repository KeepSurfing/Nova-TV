# NOVA TV 0.12.0 : recette sur le TCL 65C89L

**Bilan au 6 décembre 2026 : 0 PASS, 0 FAIL, 0 BLOCKED, 34 NOT TESTED sur la dalle (la checklist n’a pas été déroulée).** La 0.12.0 (code 29) est installée depuis 18:46 par-dessus la 0.11.1 (`adb install -r --user 0`, cible `192.168.1.243:46737`) ; le SHA-256 du `base.apk` sur le téléviseur est celui de l’artefact signé (`4d4d1ff4…`). Mesures ci-dessous, relevées avec `audit\mesure_nova.ps1` (3 cycles, touches injectées, assistances non réactivées).

Résultats possibles : `PASS`, `FAIL`, `BLOCKED`, `NOT TESTED`. Distinguer une touche de la télécommande physique d’une touche injectée par ADB : un maintien ne s’injecte pas. La colonne « Hôte » nomme le test automatique (Robolectric) qui couvre l’intention ; il ne prouve rien sur la dalle.

## 0.12.1 sur la dalle (6 décembre 2026)

La 0.12.1 (code 30) est installée vers 20:20 par-dessus la 0.12.0 (`adb install -r --user 0`) ; le SHA-256 du `base.apk` sur le téléviseur est celui de l’artefact signé (`96e5d97c…`). Contrôles faits avec des gestes injectés (toucher long de 900 ms, touche Retour), pas avec la télécommande physique : un appui long de la télécommande reste à essayer.

| Contrôle | Résultat |
| --- | --- |
| Appui long sur la tuile Netflix : panneau de verre au centre, voile, « Application favorite de l’accueil », « 2 reprises publiées par cette application », actions habituelles | PASS (capture) |
| Retour : le panneau se ferme, NOVA reste devant, aucun plantage (`logcat -b crash` vide) | PASS |
| Appui long sur la carte « Ghosts » : menu porté avec « Plus d’informations », « Ouvrir l’application », « Masquer », « Image de l’éditeur » | PASS (capture) |
| Mouvement de départ depuis la tuile et retour animé | NOT TESTED : seules des images fixes ont été prises |
| Détails d’une chaîne (tuile ou ligne du guide) | NOT TESTED sur la dalle |
| Aperçu de Discover | NOT APPLICABLE : la version release n’en porte pas |

Les mesures de fluidité n’ont pas été refaites pour la 0.12.1 : le changement ne touche que les panneaux ouverts à la demande.

## Mesures sur la dalle (0.11.1 contre 0.12.0)

Même téléviseur, même protocole, variante release. La 0.12.0 est mesurée deux fois : juste après l’installation (`run-from-apk`) puis après `cmd package compile -m speed-profile -f` sur le seul paquet NOVA, pour comparer à la 0.11.1 qui était en `speed-profile`.

| Mesure (moyennes de 3 cycles) | 0.11.1 | 0.12.0 `run-from-apk` | 0.12.0 `speed-profile` |
| --- | ---: | ---: | ---: |
| Démarrage à froid | non mesuré (HOT) | 444 ms (médiane) | 329 ms |
| PSS au repos | 193 Mio | 153,8 Mio | 150,9 Mio |
| PSS en arrière-plan | 165,4 Mio | 165,8 Mio | 163,6 Mio |
| Onglets, trames tardives | 6,59 % (p99 40 ms) | 8,94 % (p99 77 ms) | 7,67 % (p99 69 ms) |
| Onglets conservés | 5,87 % | 7,33 % | 4,92 % |
| Droite maintenue | 5,38 % | 4,8 % | 4,5 % |
| Reprises | 6,51 % | 5,87 % | 5,87 % |
| Favoris | 7,38 % | 6,58 % | 6,33 % |
| Aujourd’hui | 5,78 % | 5,37 % | 5,85 % |
| Nuit NBA | 7,75 % (p99 57 ms) | 8,23 % | 7,71 % (p99 69 à 97 ms) |
| Retour sur NOVA | 152 ms | 168 ms | 180 ms |

Lecture honnête : aucun scénario n’atteint l’objectif de l’audit (moins de 5 % de trames tardives), ni en 0.11.1 ni en 0.12.0, hors la touche maintenue. Le PSS au repos est plus bas en 0.12.0 (151 à 154 Mio contre 193 Mio), mais la 0.11.1 a été mesurée sans démarrage à froid : ce chiffre ne se compare pas. Les p99 des onglets et de la Nuit NBA sont plus hauts dans la campagne (69 à 77 ms contre 40 et 57 ms), mais l’enquête du même jour ne retrouve pas cet écart : voir la section suivante. Le retour sur NOVA est plus lent de 16 à 28 ms. Touches injectées, pas la télécommande physique ; l’écart entre cycles atteint 2 à 4 points, donc une différence plus faible ne prouve rien.

Écran : mode physique 3840 × 2160 à 60 Hz (HDR 1 à 4), fenêtre de l’application à 1920 × 1080 (`wm size` surchargé, déjà le cas avant l’installation). Le tampon 3840 × 2160 du Quality Lab n’a pas été vérifié : il faut ouvrir les motifs depuis le Quality Lab, à la télécommande.

Capture de l’Accueil après installation : onglets, Continuer à regarder et applications favorites affichés ; `logcat -b crash` vide.

## Enquête sur le p99 des onglets (6 décembre 2026)

Hypothèse : la profondeur du focus (élévation, lumière) ou le verre alourdit le RenderThread. Test : même parcours des onglets (Droite et Gauche, 600 ms entre deux appuis, NOVA déjà lancé), 500 trames par passage, `dumpsys gfxinfo framestats`.

| Réglage des effets | Passages | Trames tardives | p95 | p99 |
| --- | ---: | ---: | ---: | ---: |
| Économique (aucune élévation, aucune échelle) | 2 | 5,77 % et 5,87 % | 29 et 30 ms | 36 et 36 ms |
| Automatique (palier de départ Équilibré) | 2 | 5,94 % et 5,77 % | 31 et 30 ms | 40 et 36 ms |

Conclusion : la profondeur du focus ne coûte rien de mesurable, et le p99 en régime établi (36 à 40 ms) égale celui de la 0.11.1 (40 ms). L’écart de la campagne vient de ses conditions : les trois cycles de la 0.12.0 partent d’un démarrage à froid (`COLD`), ceux de la 0.11.1 d’un démarrage à chaud (`HOT`), et sur une fenêtre de 130 trames le p99 est la deuxième plus lente, donc la première trame après le lancement (jusqu’à 80 ms, 40 à 48 ms d’attente avant la saisie, de la compilation et du décodage). Les autres trames lentes sont des trames de l’affichage final (`swap` ou `issue draw commands` de 15 à 43 ms au moment du changement d’onglet), identiques dans les deux réglages. Limite : la 0.11.1 n’a pas été remesurée dans les mêmes conditions (retour en arrière impossible sans désinstaller), et les trames tardives restent autour de 5,8 %, au-dessus de l’objectif de 5 % de l’audit.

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
