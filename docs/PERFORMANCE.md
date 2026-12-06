# Performance

## 0.12.0 : politique de qualité, mesures du TCL non faites

**État honnête.** Les mesures de référence sur le téléviseur (démarrage à froid et à chaud, processeur au repos, PSS, navigation rapide, transitions de reprise, focus des favoris, Zapping, défilement du guide, statistiques NBA, Aujourd’hui, chargement des images) **n’ont pas été faites** : le débogage sans fil du TCL ne répond plus depuis le dernier redémarrage (le port change à chaque activation) et aucune mesure de la 0.11.1 n’a été prise avant d’installer du nouveau code. La 0.12.0 est donc livrée **sans mesure comparative sur la dalle** ; les effets de profondeur ne s’activent pas seuls au premier lancement (le niveau automatique démarre en Balanced).

**Objectifs, à vérifier sur le TCL :** moins de 5 % de trames en retard pendant la navigation, mémoire bornée, aucune charge permanente en arrière-plan.

**Politique `FxPolicy`.** Fenêtres de trames prises pendant l’usage de la télécommande (au plus 5 s, arrêt 2 s après le dernier appui). Une fenêtre est mauvaise au-delà de 8 % de trames en retard ou d’un 95e centile à 1,5 fois le budget ; bonne en dessous de 2 % et 1,1 fois. Descente d’un niveau après deux mauvaises fenêtres de suite ; remontée après cinq bonnes fenêtres (huit après une descente) et pas avant 30 s. Jamais au-dessus de Spatial en automatique ; plafond Essential sur un appareil à mémoire limitée ou sous 96 Mio de classe mémoire. Neuf tests de politique (`NovaQualityTest`).

**Coût attendu des ajouts.** Verre : un dégradé translucide par panneau, sans passe de flou. Profondeur : un changement de drawable au focus. Penchée du fond : aucune trame de plus, calculée dans les trames du fond animé. Étagère : un `postDelayed` et une demande d’image par focus stable. Moniteur de trames : un écouteur pendant l’usage de la télécommande seulement. Ces coûts sont des **hypothèses de conception**, pas des mesures.

## 0.11.1 : fond d’écran animé, mesuré sur le TCL (6 décembre 2026)

Le fond est une image à la taille de la fenêtre, dessinée à travers une toile de 32 × 18 cases : une passe texturée, comme le fond fixe, à 30 images par seconde. Compteurs `dumpsys gfxinfo`, mêmes touches injectées (54 appuis dans l’accueil).

| Version, état | Trames | En retard | 99e centile |
| --- | --- | --- | --- |
| 0.10.2, avant | 603 | 43 (7,1 %) | 42 ms |
| 0.11.1, interrupteur coupé (avant la pause) | 599 | 40 (6,7 %) | 34 ms |
| 0.11.1, animé sans pause, deux passes | 1241 et 1243 | 43 et 41 | 46 ms |
| 0.11.1 livrée, animé avec pause, deux passes | 688 et 701 | 44 et 43 | 42 et 34 ms |

Sans la pause, le pourcentage baissait seulement parce que les trames du fond s’ajoutaient ; le 99e centile montait. La version livrée fige donc le fond 0,7 s après chaque appui. La première passe suit de peu l’installation.

Au repos sur l’accueil, 20 s : 606 et 607 trames, 0 et 4 en retard, 15 ms par trame dont 12 ms de GPU ; fil de rendu environ 10 % d’un cœur et fil principal environ 3,5 %. Sans animation, aucune trame n’est dessinée au repos : ce coût est celui de l’effet. Le fond s’arrête sous l’image d’un contenu, sous NOVA Zapping, derrière un dialogue ou une autre application. La consommation électrique et la température n’ont pas été mesurées.

## 0.10.3 : rangée construite à l’avance, non mesurée

**Diagnostic, sur les traces de la 0.10.1.** Dans les cinq ouvertures tracées, le fil principal restait 38 à 41 ms dans le traitement de la touche avant la première image : c’est la construction de la rangée (vues, textes, vérification des applications de chaque chaîne). Les traces ne détaillent pas la part de chacune.

**Changement.** La rangée est construite 1,5 s après la dernière touche, hors de la fenêtre ; l’appui l’attache et la place. Deux sections de trace (`NovaZap:prepare`, `NovaZap:show`) permettront d’attribuer le temps restant.

**Non mesuré.** Aucun relevé sur le TCL : ni le taux de trames tardives à l’ouverture (8,9 % en 0.10.1), ni la première image (57 ms), ni la mémoire de la rangée gardée en réserve. Le dessin de la deuxième image (environ 12 ms de rendu) n’est pas modifié.

**Bornes.** Une tâche différée unique après le calme du clavier, et une mise à jour des données quatre secondes après le retour à l’écran. Rien de répété, rien en arrière-plan. La borne de la 0.9.0 « aucune requête quand la page n’est pas affichée » ne vaut plus pour NBA et Aujourd’hui.

## 0.10.0 et 0.10.1 : NOVA Zapping mesurée sur le TCL (5 décembre 2026)

TCL 65C89L, interface en 1920 × 1080, 20 paquets désactivés, releases signées par la clé du projet. Trois cycles par version, touches injectées par ADB (234 ouvre, 4 ferme). Une trame « tardive » est celle que `gfxinfo` compte comme janky.

**Défaut trouvé en 0.10.0.** Pendant la navigation dans la rangée, une trame sur deux était tardive. Des versions d’essai, un réglage à la fois, ont désigné la cause : la page restée sous le voile translucide était redessinée en entier à chaque trame. Retirer les ombres du texte, le fondu des programmes, la tache sombre ou la lueur ne changeait rien ; masquer la page ramenait le taux sous 1 %. La 0.10.1 garde la page comme une seule image graphique tant que la rangée est là.

| Parcours (3 cycles) | 0.10.0, trames tardives | 0.10.0, p50 / p90 | 0.10.1, trames tardives | 0.10.1, p50 / p90 |
| --- | ---: | ---: | ---: | ---: |
| 10 ouvertures et fermetures | 133 / 692 (19 %) | 31–32 / 46 ms | 61 / 687 (8,9 %) | 20 / 32–36 ms |
| 20 appuis isolés | 317 / 618 (51 %) | 46 / 57 ms | 17 / 652 (2,6 %) | 12–14 / 16–24 ms |
| 6 sauts de cinq | 93 / 186 (50 %) | 46–48 / 65 ms | 4 / 201 (2,0 %) | 12–13 / 24 ms |
| 20 appuis rapprochés (150 ms) | 243 / 484 (50 %) | 57 / 65 ms | 2 / 588 (0,3 %) | 12–24 / 14–24 ms |

| De l’appui injecté (médiane de 5 traces) | 0.9.3, pavé | 0.10.0 | 0.10.1 |
| --- | ---: | ---: | ---: |
| Ouverture : touche traitée / première image envoyée | 11 / 25 ms | 43 / 56 ms | 42 / 57 ms |
| Appui isolé | sans objet | 6 / 21 ms | 7 / 12 ms |
| Saut de cinq | sans objet | 5 / 23 ms | 6 / 15 ms |
| Fermeture | 15 / 24 ms | 3 / 40 ms | 3 / 39 ms |

« Première image envoyée » est le premier `queueBuffer` après l’appui : il ne compte ni la composition ni l’affichage par la dalle, ni le trajet Bluetooth de la télécommande.

**Mémoire (0.10.1).** PSS rangée fermée : 133 puis 142 Mio, sans progression entre le deuxième et le troisième cycle ; 134 à 143 Mio rangée ouverte. L’image de la page ajoute environ 9 Mio de mémoire graphique (54,6 puis 63,2 Mio) ; le moteur de rendu la garde en réserve après la fermeture et la rend quand NOVA passe en arrière-plan (4,5 Mio de graphique, 78 Mio de PSS, relevé unique). CPU au repos : 0 à 0,2 % d’un cœur, rangée ouverte ou fermée.

**Face aux objectifs du cahier des charges.** Tenu : moins de 5 % de trames tardives pendant la navigation, pas de croissance de mémoire d’un cycle à l’autre, aucune activité mesurable au repos. **Non tenu :** 8,9 % de trames tardives à l’ouverture et à la fermeture (environ deux par aller-retour) ; première image à 57 ms pour un objectif d’environ 50. **Non mesuré :** durée complète de l’ouverture, défilement par touche maintenue (le TCL n’accepte pas `input keyevent --duration` et refuse `sendevent`), fluidité jugée à l’œil.

**Comparaison avec la 0.9.3.** La touche 123 y ouvrait le pavé, une page et non une superposition : les parcours ne sont pas équivalents (environ 20 trames pour dix allers-retours, presque toutes tardives, p50 26 ms). Campagne générale de la 0.9.3, relevée juste avant la mise à jour : PSS au repos 201,8 Mio, en arrière-plan 183,4 Mio ; trames tardives : onglets 7,8 %, onglets conservés 5,1 %, reprises 8,7 %, favoris 9,7 %, Aujourd’hui 4,4 %, nuit NBA 7,7 % ; retour sur NOVA 146 ms. **La même campagne reste à faire sur la 0.10.1**, après réactivation des assistances.

| Mesure sur l’hôte | 0.9.3 (`900ec49`) | 0.10.0 | 0.10.1 |
| --- | ---: | ---: | ---: |
| APK release non signé | 873 809 octets | 884 873 octets | 885 033 octets |
| Tests des Views | 216 | 254 | 255 |

**Bornes par construction.** Aucun bitmap de l’écran produit par NOVA, aucun flou, aucun service ni minuterie quand la rangée est fermée ; ouverte, une seule tâche à la minute. Seules les cartes proches de la fenêtre existent, avec une réserve de 24. Les logos passent par le cache existant. Durées d’animation : voile 150 ms, entrée 200 ms, focus 120 ms, glissement 160 ms (100 ms en défilement rapide), sortie 160 ms. Un test vérifie que cent ouvertures et fermetures ne laissent aucune vue dans la fenêtre.

### Refaire la mesure

Campagne habituelle, assistances actives :

```powershell
$env:ANDROID_SERIAL = "192.168.1.243:5555"; . .\audit\mesure_nova.ps1; Measure-Nova -Label "0.10.1-release" -SansArretForce
```

Dix ouvertures et fermetures, NOVA devant sur l’Accueil (remplacer le port) :

```powershell
$t = "192.168.1.243:5555"; adb -s $t shell "dumpsys gfxinfo dev.novatv.launcher reset >/dev/null; for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent 234; sleep 1; input keyevent 4; sleep 1; done; dumpsys gfxinfo dev.novatv.launcher | head -40"
```

Vingt appuis isolés dans la rangée :

```powershell
$t = "192.168.1.243:5555"; adb -s $t shell "input keyevent 234; sleep 2; dumpsys gfxinfo dev.novatv.launcher reset >/dev/null; for k in 22 22 22 22 22 22 22 22 22 22 21 21 21 21 21 21 21 21 21 21; do input keyevent `$k; sleep 0.7; done; dumpsys gfxinfo dev.novatv.launcher | head -40; input keyevent 4"
```

Un maintien ne s’essaie qu’avec la télécommande : lancer `dumpsys gfxinfo dev.novatv.launcher reset`, maintenir **Droite**, puis relire `dumpsys gfxinfo`.

## 0.9.0 : rien n’est encore mesuré sur le TCL

La 0.9.0 est installée depuis le 5 décembre 2026, mais n’a pas été mesurée. Aucune des cibles du cahier des charges (moins de 5 % de trames tardives, démarrage à froid d’environ 1,5 s au plus, mémoire bornée) n’est vérifiée pour elle.

| Mesure possible sur l’hôte | 0.8.7 (`b6d85e1`) | 0.9.0 |
| --- | ---: | ---: |
| APK release non signé | 813 705 octets | 868 849 octets (+6,8 %) |
| Tests des Views | 124 | 198 |

**Bornes ajoutées, par construction.** Une seule prévision météo en cache ; vingt feuilles de match en mémoire ; logos limités à 4 Mio par page et libérés sous pression mémoire ; deux tâches au plus pour les données de la nuit NBA ; aucune requête ni minuterie quand la page n’est pas affichée.

**La 0.8.7 n’a pas été mesurée avant la mise à jour**, au choix du propriétaire ; elle ne peut plus l’être sans désinstaller NOVA. La dernière référence mesurée reste la 0.8.4 (section suivante). Pour mesurer la 0.9.0 :

```powershell
. .\audit\mesure_nova.ps1; Measure-Nova -Label "0.9.0-release" -SansArretForce
```

Le script suit désormais le chemin propre à chaque version (depuis la 0.8.8, Bas depuis le menu mène à la première reprise). Les onglets font quatre pas dans les deux cas, sur des pages différentes. Pour la 0.9.0 il ajoute les scénarios `aujourdhui` et `nuit-nba`, qui supposent la météo et les statistiques activées. Il écrit dans `comparaison-v2.csv`. Ces parcours n’ont pas encore été exécutés sur la TV.

## Étape D · pages de sections conservées, 0.8.4 mesurée sur le TCL

Campagnes du 4 décembre sur le même TCL : release non débogable livrée (SHA-256 `b73a7469…5ba52`), trois cycles, Netflix en arrière-plan sans lecture. La référence est la 0.8.3 corrigée.

**Protocole modifié.** À la demande du propriétaire, NOVA n’est plus arrêté de force, ce qui le retirerait des services d’accessibilité.

- `verify` (`20261204-215907-0.8.4-release-sans-arret-v2`) : le processus est conservé et chaque cycle repart d’un aller-retour vers Netflix. Le démarrage à froid n’est pas mesuré, et la comparaison avec la 0.8.3, mesurée sur un processus neuf, est moins stricte.
- `speed-profile` (`20261204-220518-0.8.4-release-sans-arret-speed-profile`) : NOVA est mis en arrière-plan puis fermé par `am kill` avant chaque cycle, qui commence donc à froid.
- Bas depuis le menu revient désormais au dernier élément utilisé. Avant les scénarios Reprises et Favoris, la mesure rétablit le chemin de la 0.8.3 par le bouton Reprendre. Une première campagne `verify` sans cette mise en place (`20261204-215237-0.8.4-release-sans-arret`) suivait d’autres chemins ; elle est écartée du tableau.
- Depuis la 0.8.8, Bas depuis le menu Accueil mène à la première reprise et le bouton Reprendre n’existe plus : les scénarios Reprises et Favoris doivent être adaptés avant la prochaine campagne.
- Un scénario s’ajoute : un second passage sur les onglets, aussitôt après le premier.

| Mesure | 0.8.3 verify | 0.8.4 verify | 0.8.3 speed-profile | 0.8.4 speed-profile |
| --- | ---: | ---: | ---: | ---: |
| Démarrage à froid | 333 ms | non mesuré | 309 ms | 295 ms |
| Retour depuis Netflix | 153 ms | 82 ms | 148 ms | 82 ms |
| PSS au repos, Accueil seul | 117,9 Mio | 130,9 Mio | 116,0 Mio | 125,4 Mio |
| PSS en arrière-plan | 149,4 Mio | 153,4 Mio | 149,7 Mio | 144,7 Mio |
| Trames tardives aux changements d’onglet | 8,77 % | 5,64 % | 8,57 % | 6,59 % |
| Onglets, durée au 90ᵉ percentile | 34 ms | 32 ms | 34 ms | 32 ms |
| Onglets, durée au 99ᵉ percentile (médiane) | 61 ms | 42 ms | 48 ms | 46 ms |
| Onglets déjà visités, trames tardives | non mesuré | 4,28 % | non mesuré | 4,05 % |
| Trames tardives sur appui long simple | 5,41 % | 4,05 % | 5,41 % | 4,95 % |
| Trames tardives sur la rangée Reprises | 6,19 % | 6,12 % | 6,35 % | 6,12 % |
| Trames tardives sur les favoris | 8,47 % | 9,19 % | 8,47 % | 8,94 % |
| Vues au repos / en arrière-plan | 119 / 238 | 119 / 119 | 119 / 238 | 119 / 119 |

**Fluidité.** Les changements d’onglet gagnent 2 à 3 points. Le premier passage, qui construit encore les pages TV, NBA, Applications et Réglages, reste au-dessus de 5 % : ce critère n’est pas atteint. Sur des pages déjà visitées, il l’est. Le critère de 99ᵉ percentile sous 100 ms est atteint dans les deux cas. Les favoris perdent 0,5 à 0,7 point, soit environ une trame par cycle, sans cause établie. Les trois autres scénarios sont égaux ou meilleurs.

**Mémoire.** Au repos sur l’Accueil, en `speed-profile`, l’écart avec la 0.8.3 est de +9,4 Mio, sous le plafond de 15 Mio. Le critère d’un PSS en arrière-plan inférieur de 30 % au repos n’est pas atteint : il reste supérieur au repos, comme dans les versions précédentes. La mesure « au repos » ne contient que l’Accueil. Après un parcours des cinq onglets sans quitter NOVA, un relevé unique donne 190 Mio et 422 vues, puis 188 Mio et 292 vues après la libération de la page Applications : les pages conservées coûtent de la mémoire pendant l’usage, au-delà de l’objectif de 150 Mio de l’audit. Ces deux relevés précèdent le correctif de la rangée.

**Préconstruction.** Non faite. L’écart entre les deux passages sur les onglets est d’environ une trame tardive par première visite. Construire à l’avance les seules pages TV et NBA ramènerait donc le premier passage à environ 5 %, au prix de plus de mémoire au repos : c’est une estimation, non mesurée.

## Étape C · en-tête unique, 0.8.3 mesurée sur le TCL

Campagnes du 4 décembre sur le même TCL et avec le même protocole que la 0.8.2 : release non débogable, trois cycles, Netflix en arrière-plan sans lecture. La 0.8.3 (code 13) est mesurée par `20261204-191024-0.8.3-fix-release` (`verify`) et `20261204-191422-0.8.3-fix-release-speed-profile`.

| Mesure | 0.8.2 verify | 0.8.3 verify | 0.8.2 speed-profile | 0.8.3 speed-profile |
| --- | ---: | ---: | ---: | ---: |
| Démarrage à froid | 336 ms | 333 ms | 314 ms | 309 ms |
| Retour depuis Netflix | 167 ms | 153 ms | 158 ms | 148 ms |
| PSS au repos | 117,9 Mio | 117,9 Mio | 114,9 Mio | 116,0 Mio |
| PSS en arrière-plan | 162,4 Mio | 149,4 Mio | 180,9 Mio | 149,7 Mio |
| Trames tardives aux changements d’onglet | 9,64 % | 8,77 % | 8,61 % | 8,57 % |
| Onglets, durée au 90ᵉ percentile | 36 ms | 34 ms | 34 ms | 34 ms |
| Trames tardives sur appui long simple | 5,83 % | 5,41 % | 5,41 % | 5,41 % |
| Trames tardives sur la rangée Reprises | 6,19 % | 6,19 % | 6,17 % | 6,35 % |
| Trames tardives sur les favoris | 8,17 % | 8,47 % | 7,92 % | 8,47 % |
| Vues au repos / en arrière-plan | 116 / 232 | 119 / 238 | 116 / 232 | 119 / 238 |

**Lecture.** L’étape C prépare l’étape D et ne produit pas de gain de fluidité net : les écarts restent de l’ordre de la variation entre campagnes. L’objectif de moins de 5 % de trames tardives aux changements d’onglet n’est pas atteint. Les trois vues supplémentaires par activité viennent de la fabrique qui a construit l’en-tête. L’écart de PSS en arrière-plan n’est pas attribué à l’étape C, pour la raison exposée dans la section 0.8.2.

**Fuite mesurée puis corrigée.** La première 0.8.3 (`20261204-185758-0.8.3-release` et `20261204-190157-0.8.3-release-speed-profile`) retenait les pages Accueil quittées. En `verify`, par rapport à la 0.8.2 : PSS au repos de 117,9 à 136,9 Mio, mémoire graphique de 36,5 à 45,1 Mio, vues au repos de 116 à 149, vues en arrière-plan de 232 à 793, PSS en arrière-plan de 162,4 à 217,2 Mio. La version corrigée l’a remplacée sur la TV. Les chiffres du tableau sont ceux de la version corrigée.

## Lot 2 · 0.8.2 mesurée sur le TCL

Campagnes du 4 décembre sur le TCL 65C89L, release non débogable, trois cycles, Netflix ouvert en arrière-plan sans lecture, 20 paquets désactivés. La 0.8.2 (code 12) comprend le correctif 14 (étape B) et les correctifs 08 à 12 et 15. Les colonnes `verify` sont les campagnes `20261204-171940-0.8.1-release-A` et `20261204-182751-0.8.2-release`. Les colonnes `speed-profile` sont `20261204-180508-0.8.1-release-A-speed-profile` et `20261204-183201-0.8.2-release-speed-profile`. Temps et PSS sont des médianes, les pourcentages agrègent les trames de chaque scénario.

| Mesure | 0.8.1 A verify | 0.8.2 verify | 0.8.1 A speed-profile | 0.8.2 speed-profile |
| --- | ---: | ---: | ---: | ---: |
| Démarrage à froid | 350 ms | 336 ms | 394 ms | 314 ms |
| Retour depuis Netflix | 149 ms | 167 ms | 163 ms | 158 ms |
| PSS au repos | 124,6 Mio | 117,9 Mio | 121,6 Mio | 114,9 Mio |
| PSS en arrière-plan | 187,9 Mio | 162,4 Mio | 188,9 Mio | 180,9 Mio |
| Trames tardives aux changements d’onglet | 10,71 % | 9,64 % | 10,75 % | 8,61 % |
| Onglets, durée au 90ᵉ percentile | 38 ms | 36 ms | 40 ms | 34 ms |
| Trames tardives sur appui long simple | 6,06 % | 5,83 % | 6,06 % | 5,41 % |
| Trames tardives sur la rangée Reprises | 6,35 % | 6,19 % | 6,19 % | 6,17 % |
| Trames tardives sur les favoris | 7,92 % | 8,17 % | 8,17 % | 7,92 % |

**Fluidité.** Les changements d’onglet gagnent de 1 à 2 points. Aucun scénario n’atteint l’objectif de moins de 5 % de trames tardives. Les étapes C et D de la spécification des pages persistantes restent à faire.

**Mémoire en arrière-plan.** Le tas natif relevé 20 s après l’ouverture de Netflix varie fortement entre les cycles d’un même APK : 108,9 à 109,1 Mio sur deux cycles de la 0.8.2 en `speed-profile`, 91,6 Mio sur le troisième. La même alternance apparaît sur la 0.8.1. Trois cycles ne permettent donc pas d’attribuer un écart de PSS en arrière-plan à une version, y compris les +25,6 Mio relevés après l’étape A. La mémoire graphique reste vers 36 Mio dans ce scénario : la libération du correctif 11 n’a pas lieu dans ce délai.

**Libération observée.** Après trois minutes de lecture réelle dans Netflix, le PSS de NOVA passe de 133,4 à 69,2 Mio, la mémoire graphique de 38,1 à 0,4 Mio et le nombre de vues de 116 à 8. Au retour, le PSS remonte à 124,5 Mio. Il s’agit d’un seul essai.

## Compilation ART sur le TCL · cause du statut verify

Diagnostic du 4 décembre sur la 0.8.1 avec l’étape A (`diagnostics/TCL-65C89L/art-diag-20261204-174229.txt`). NOVA détient le rôle Android Home. La commande demandait le filtre `speed`, le journal montre un lancement de dex2oat avec `--compiler-filter=speed-profile`. Ce comportement correspond à la règle du service ART qui impose `speed-profile` au détenteur du rôle Home. Sans profil d’usage, ce filtre retombe en `verify`, comme dans les essais faits juste après installation. Après la campagne et les contrôles, la même commande a produit `speed-profile` et le fichier compilé est passé de 475 276 à 1 039 028 octets. Le rapport ne montre ni refus d’artd ni propriété TCL en cause, et `/data` dispose de 44 Go libres.

Sauf mention de `speed-profile`, les campagnes consignées ici ont été mesurées en `verify`. Après une mise à jour, il faut utiliser NOVA puis lancer `cmd package compile -m speed-profile -f dev.novatv.launcher` et relever `pm art dump`. Les écarts mesurés entre les deux filtres figurent dans le tableau de la 0.8.2 ci-dessus. La 0.8.2 puis la 0.8.3 installées sont restées en `speed-profile`.

## Fluidité A · accueil actualisé en place

Comparaison sur le TCL 65C89L de la release nettoyée et de la release A, toutes deux en version 0.8.1, code 11, ART arm `verify`. Les campagnes `20261204-171513-0.8.1-release-avant-A` et `20261204-171940-0.8.1-release-A` comportent chacune trois cycles. Elles utilisent le même port, le même scénario Netflix et le même script d’audit. Les pourcentages agrègent les trames de chaque scénario. L’appui long utilise la commande simple acceptée par le TCL.

| Mesure | Avant A | Après A | Écart |
| --- | ---: | ---: | ---: |
| Démarrage à froid | 368 ms | 350 ms | -18 ms |
| Retour depuis Netflix | 147 ms | 149 ms | +2 ms |
| PSS au repos | 139,4 Mio | 124,6 Mio | -14,8 Mio |
| PSS en arrière-plan | 162,3 Mio | 187,9 Mio | +25,6 Mio |
| Trames tardives aux changements d’onglet | 10,97 % | 10,71 % | -0,26 pt |
| Onglets, durée au 90ᵉ percentile | 46 ms | 38 ms | -8 ms |
| Trames tardives sur appui long simple | 6,09 % | 6,06 % | -0,03 pt |
| Trames tardives sur la rangée Reprises | 6,36 % | 6,35 % | -0,01 pt |
| Trames tardives sur les favoris | 8,2 % | 7,92 % | -0,28 pt |

Médianes des rubriques de mémoire en arrière-plan, avant puis après A : Java Heap 6,6 → 7 Mio, Native Heap 83,6 → 108,6 Mio, Code 21,3 → 22,8 Mio, Graphics 36,6 → 35,9 Mio, System 11,3 → 9,9 Mio. Les relevés décrivent deux campagnes successives et ne permettent pas d’attribuer l’écart à une allocation précise. L’étape B est suspendue à la suite des hausses mesurées.

## Étape 4 · release 0.8.1 avant et après le nettoyage Plume

Les campagnes `20261204-103713-0.8.1-release` et `20261204-163703-0.8.1-release-cleanup` portent sur le même TCL, en release non débogable (code 11), avec ART arm `verify`, trois cycles et Netflix en arrière-plan. Les pourcentages agrègent toutes les trames de chaque scénario. Les temps et les PSS sont des médianes. La commande disponible sur ce TCL permet un appui long simple.

| Mesure | Avant nettoyage | Après nettoyage | Écart |
| --- | ---: | ---: | ---: |
| Démarrage à froid | 388 ms | 336 ms | -52 ms |
| Retour depuis Netflix | 160 ms | 128 ms | -32 ms |
| PSS au repos | 140,5 Mio | 151,2 Mio | +10,7 Mio |
| PSS en arrière-plan | 177,2 Mio | 200,8 Mio | +23,6 Mio |
| Trames tardives aux changements d’onglet | 10,95 % | 10,53 % | -0,42 pt |
| Onglets, durée au 90ᵉ percentile | 40 ms | 36 ms | -4 ms |
| Trames tardives sur appui long simple | 6,09 % | 6,06 % | -0,03 pt |
| Trames tardives sur la rangée Reprises | 6,19 % | 6,36 % | +0,17 pt |
| Trames tardives sur les favoris | 7,63 % | 8,2 % | +0,57 pt |

Les mesures en hausse sont le point d’arrêt avant A. Trois cycles sur deux sessions du même appareil décrivent l’écart observé, sans en isoler la cause. La rubrique code de meminfo passe de 18,7 à 34,4 Mio au repos, le tas natif de 52,9 à 53,2 Mio et la mémoire graphique reste à 46,1 Mio. Chaque valeur est la médiane de sa rubrique. Le DEX de la release est légèrement plus petit (444 196 puis 442 164 octets). Ces données ne suffisent pas à attribuer la hausse mémoire à une fuite ou au retrait des ressources.

L’APK debug passe de 3 470 926 à 2 515 521 octets (−955 405, soit −27,5 %). La release non signée passe de 831 485 à 807 709 octets, et la release signée de 842 508 à 817 932 octets. L’ancien build incrémental a duré 2 min 12 s. Le build après nettoyage a duré 2 min 53 s, depuis un répertoire nettoyé avec lint et instrumentation inclus. Cette différence de protocole empêche d’en déduire un gain de compilation.

## Étape 3 · 0.8.1 release sur TCL

La campagne `20261204-103713-0.8.1-release` comprend trois cycles sur le même TCL avec Netflix, comparés à la référence `20261204-014318-0.8.0-debug`. Les deux paquets avaient ART arm `verify` pendant les mesures. Sur la release, la commande de compilation forcée en mode speed a renvoyé Success. Le journal dex2oat et pm art dump indiquent verify, avec le motif cmdline.

| Mesure | 0.8.0 debug | 0.8.1 release |
| --- | ---: | ---: |
| Démarrage à froid médian | 771 ms | 388 ms |
| Retour médian depuis Netflix | 378 ms | 160 ms |
| PSS au repos après 10 s | 134,6 Mio | 140,5 Mio |
| PSS en arrière-plan après 20 s | 160,7 Mio | 177,2 Mio |
| Trames tardives, onglets | 17,02 % | 10,95 % (44/402) |
| Durée p90 des onglets, médiane des passages | 250 ms | 40 ms |
| Appui long simple et retour | 9,62 % | 6,09 % (12/197) |
| Reprises | 6,84 % | 6,19 % (36/582) |
| Favoris | 8,40 % | 7,63 % (28/367) |

Démarrages individuels de la release en 388, 408 et 322 ms. Retours en 157, 160 et 161 ms, avec une seule trame enregistrée par retour. La PSS augmente de 5,9 Mio au repos et 16,5 Mio en arrière-plan. Au repos, les médianes de la rubrique code passent de 6,3 à 18,7 Mio et celles du tas natif de 45,2 à 52,9 Mio. Les rubriques Java, système et graphique diminuent. Ces relevés localisent une partie de l’écart sans permettre de l’attribuer à un correctif précis ou à une fuite. La variante, la version et la session du téléviseur diffèrent entre les deux campagnes. Point d’arrêt avant nettoyage pour conserver cette référence. Tous les scénarios de navigation restent au-dessus de 5 % de trames tardives.

## Audit · correctifs sur hôte

La référence matérielle reste la 0.8.0 debug, ART verify. Les résultats des scénarios Robolectric ne mesurent pas la fluidité du téléviseur.

Avant nettoyage, l’APK 0.8.1 debug mesure 3 470 926 octets et la release non signée 831 485 octets. Les effets des correctifs sur les temps de trame restent à mesurer sur le téléviseur.

## Audit du 4 décembre · référence physique 0.8.0 debug

Le TCL exécute la variante debuggable, ART arm `verify` (raison `bg-dexopt`). Les mesures historiques sur ce TCL caractérisent la variante debug. La pénalité éventuelle reste à quantifier à code et protocole identiques.

Trois cycles ADB avec Netflix. Démarrages à froid 1 005, 771 et 699 ms, médiane 771 ms. PSS médiane au repos après 10 s de 134,6 Mio, dont 48 Mio graphiques. PSS médiane après 20 s en arrière-plan de 160,7 Mio. Retours explicites depuis Netflix en 398, 378 et 371 ms, médiane 378 ms (HOT). Les quatre trames NOVA comptées sur ces retours étaient tardives.

| Parcours injecté | Tardives / total | Taux |
| --- | ---: | ---: |
| Onglets | 40/235 | 17,02 % |
| Appui long simple et retour à gauche | 15/156 | 9,62 % |
| Reprises | 40/585 | 6,84 % |
| Favoris | 31/369 | 8,40 % |

Le p90 des onglets atteint 250 ms à chacun des trois passages. La répétition physique sur deux secondes reste à tester.

## TCL 65C89L · version 0.8.0

Sur le même téléviseur et avec la même liste de 20 paquets désactivés, chaque version a subi trois lancements à froid depuis un processus arrêté. La 0.7.0 a pris 726, 683 et 703 ms (médiane **703 ms**). La 0.8.0 avant la correction limitée à Home a pris 993, 921 et 936 ms (médiane **936 ms**). Trois séquences de trois ouvertures/fermetures du pavé donnent 46/163 trames tardives en 0.7.0 (**28,22 %**, p50 de 44 à 46 ms, p90 de 150 à 200 ms) et 21/186 en 0.8.0 (**11,29 %**, p50 de 34 à 36 ms, p90 de 61 à 65 ms). Le changement du numéro actualise seulement l’aperçu. Un instantané tuner identique ne reconstruit plus la page. L’échantillon historique mixte guide/pavé de la 0.7.0 était de 26/134. Sur l’APK livré après la correction Home, le parcours mixte guide, chaînes 2 et 21, retour de Molotov et affichage a donné 36/117 (30,77 %, p50 28 ms, p90 150 ms, p95 300 ms). Ce parcours diffère de la séquence dédiée au pavé. Le premier lancement immédiatement après l’installation du correctif a pris 1 620 ms. Cette mesure isolée dépasse 1,5 s.

Trois passages par scénario, sortie 60 Hz. Les déplacements sont injectés depuis ADB. Les pourcentages utilisent le nombre total de trames tardives et le total des trois passages. Les percentiles sont les plages des mesures par passage. Le chiffre de retour externe compte uniquement les trames enregistrées pour NOVA.

| Scénario en 0.8.0 | Tardives / total | Taux | p50 | p90 |
| --- | ---: | ---: | ---: | ---: |
| Changements d’onglet | 76/708 | 10,73 % | 32 ms | 61–150 ms |
| Entrée et sortie du mode cinéma | 32/519 | 6,17 % | 32–34 ms | 34–42 ms |
| Défilement des reprises avec changement de fond | 59/897 | 6,58 % | 27–34 ms | 27–48 ms |
| Déplacement entre favoris et halos | 47/528 | 8,90 % | 27 ms | 27 ms |
| Navigation dans la grille EPG | 0/60 | 0,00 % | 8 ms | 9–11 ms |
| Retour explicite à NOVA après ouverture de Molotov | 6/6 | 100,00 % | 150 ms | 150 ms |

La grille seule respecte l’objectif de moins de 5 % sur ces trois passages. Le mode cinéma et surtout les transitions d’onglets dépassent le budget. Les deux trames tardives de chaque retour externe décrivent la reprise de la fenêtre NOVA. Leur faible effectif ne permet pas une estimation du rendu continu chez le diffuseur. La PSS a varié de 217 818 à 276 632 Kio sur ces scénarios. Les trois derniers relevés après retour externe sont 276 496, 276 504 et 276 632 Kio. Les instantanés ne démontrent ni une fuite ni la stabilité à long terme.

Les temps du système incluent le coût de création de page, les transitions, la composition et les autres activités du téléviseur. Les mesures ne permettent pas d’attribuer à elles seules la part de chaque cause. Les images du carrousel sont préchargées avec un budget borné. Les animations modifient translation, échelle et opacité. La sonde UHD statique est compilée uniquement dans les tests. [Validation et limites](TCL_080_VALIDATION.md)

## 0.7.0 · fichiers et mesures du TCL

| APK | Octets | SHA-256 |
| --- | ---: | --- |
| Debug signé | 3 454 274 | `27fad82fd89dfc3b66b064255146ab34cd68d73c22e8f17268593fb12a486a75` |
| Production sans signature | 822 445 | `57ded082aa3ae4c16abe8d5e278988d2fd1a4c0567f4b1f7439abf1282d085ce` |

La mise à jour conserve le certificat debug v2 de la 0.6.0. Android a vérifié le paquet `dev.novatv.launcher`, version 0.7.0, code 9. Minimum API 26, cible 36. Les neuf illustrations WebP de démonstration sont réservées au debug.

| Échantillon sur le TCL à 60 Hz | Démarrage à froid | PSS du processus | Trames en retard | Durée médiane |
| --- | ---: | ---: | ---: | ---: |
| 0.6.0, première installation | 1 607 ms | 101 430 Kio | 4 / 26 | 36 ms |
| 0.6.0, session chaude après modifications du propriétaire | — | 178 564 Kio | 11 / 21 | 93 ms |
| 0.7.0, premier lancement après mise à jour | 1 446 ms | 179 706 Kio | 7 / 34 | 40 ms |

Sur un autre échantillon de 134 trames pendant l’ouverture du guide, la composition de 2 et 21, les retours de Molotov et le diagnostic d’affichage, gfxinfo a compté 26 trames en retard (19,40 %), une médiane de 27 ms et un 90e percentile de 125 ms.

Le processus 0.7.0 occupait 262 088 Kio en RSS. Le contrôle de démarrage n’a relevé aucune exception fatale. Le médian de 40 ms dépasse le budget de 16,7 ms correspondant à 60 Hz. La durée des sessions, l’état des caches et le contenu variaient entre relevés. Ces échantillons courts ne permettent pas d’attribuer un gain de fluidité au lanceur ou aux modifications système. [Affichage](TCL_COMPATIBILITY.md) · [Essais](TESTING.md)

## 0.6.0 · livraison avant réception du TCL

| Fichier | Octets | SHA-256 |
| --- | ---: | --- |
| NOVA-TV-0.6.0-debug.apk | 3 435 405 | `7ee62e5b84f40e5d0524d7b80ae8ce300d14451f913bd8592700eb744ec0bbe1` |
| NOVA-TV-0.6.0-release-unsigned.apk | 812 001 | `374bf669bd84a01986ae1ea6670c35d0730f0102b78c5d3e8bc700951ebae76f` |

Le SDK retrouve le même certificat v2 sur les APK debug 0.5.2 et 0.6.0 (SHA-256 `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0`). L’APK de production est livré sans signature. Les deux APK portent le paquet `dev.novatv.launcher`, le code 8, les API minimum 26 et cible 36, les quatre permissions et l’unique activité exportée. Chacun contient les 26 logos de chaîne et leurs crédits. Le contrôle de production vérifie l’exclusion des neuf images WebP de démonstration et des marqueurs de fiction recherchés dans le code compilé.

L’historique propose une limite de 24, 48 ou 96 titres. Le cache d’illustrations sur disque conserve son plafond de 32 Mio. Le réglage cinéma réutilise le fond disponible pour l’aperçu. Sur le banc Android, une source de 1 599 × 900 pixels a été décodée en 400 × 225 pixels en 19 ms. La mémoire du processus, les délais de dessin, les trames et la définition réelle de la fenêtre restent à relever sur le TCL. [Diagnostic matériel](HARDWARE_DIAGNOSTICS.md) · [Validation de la livraison](TESTING.md)

## 0.5.2 · livraison et mémoire des reprises

| Fichier | Octets | SHA-256 |
| --- | ---: | --- |
| NOVA-TV-0.5.2-debug.apk | 3 399 515 | `5eb3daedd1305d04257f2a39a50c97d0339437a6a1939ad1ebc21ba39bed482b` |
| NOVA-TV-0.5.2-release-unsigned.apk | 779 397 | `3d885d2a74451471d909bd7a4cd40de8b499e16f75629bc3a69fdcfe87380ba3` |

L’outil de signature du SDK confirme le même certificat debug v2 que celui de la 0.5.1. La production est livrée sans signature. Le SDK retrouve le paquet `dev.novatv.launcher`, le code 7, les API minimum 26 et cible 36, les quatre permissions et l’unique activité exportée. Les 26 logos de chaîne sont présents dans les deux APK. La production exclut les neuf illustrations de démonstration et les marqueurs de fiction contrôlés. La mémoire des reprises contient au maximum 48 observations textuelles. Les images du fournisseur utilisent le cache d’illustrations existant de 32 Mio. Les performances GPU, CPU et mémoire sur le TCL restent à mesurer. [Validation](TESTING.md)

## 0.5.1 · APK vérifiés et mesures sur hôte

| Fichier | Octets | SHA-256 |
| --- | ---: | --- |
| NOVA-TV-0.5.1-debug.apk | 3 379 939 | `1af74638141f849d010ae490abccbd3f30d5717cdd905b19aeb1a9f117c92e68` |
| NOVA-TV-0.5.1-release-unsigned.apk | 769 949 | `444376a5cbb3329178c609b3b2ee06c055dbad89d5749c2532eb7fcdc18033aa` |

Application `dev.novatv.launcher`, code 6, API minimum 26 et cible 36. Certificat debug Android v2 identique à la 0.5.0 (SHA-256 `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0`). Le SDK confirme l’absence de signature de production. Une activité exportée et les quatre permissions historiques. Les deux APK comprennent les crédits des chaînes. La production exclut les neuf WebP debug et les marqueurs de fiction contrôlés dans le DEX.

Sur le banc Android, une source image de test de 1 599 × 900 pixels a produit un décodage de 400 × 225 pixels (360 000 octets en mémoire). Première lecture de 101 986 octets comprimés, décodée en 12 ms. Deuxième lecture en mémoire sans décodage. Après vidage mémoire, lecture sur disque décodée en 8 ms. Un seul transfert simulé pour l’image valide. Les durées du réseau réel des éditeurs et le délai de présentation sur la RED/TCL restent à mesurer. La valeur de zéro du compteur de présentation du banc virtuel ne représente pas une latence de téléviseur.

### Préparation du fond

En 0.5.0, les miniatures disposaient de leur propre taille en mémoire et le fond de la carte était demandé au focus. Une première visite pouvait donc attendre l’ouverture de la source, le transfert et le décodage. La trace de la RED ne permet pas de répartir son délai entre ces étapes.

Le premier chargement de la rangée prépare le fond de la sélection restaurée et les premiers médias visibles, en fonction du nombre de cartes et de la largeur réelle. Maximum trois préparations de fond en Full HD et deux en UHD. Les miniatures incluent la voisine de la fenêtre. La mémoire décodée est partagée avec un budget de 6 à 48 Mio. Deux travailleurs chargent les images. Pour HTTPS, les requêtes simultanées d’une même image partagent le fichier privé comprimé entre les tailles. Le cache sur disque comprend au plus 72 fichiers, 32 Mio et 24 h. Les traces montrent séparément l’origine, la préparation, le transfert, le décodage et la durée jusqu’à la remise du bitmap. Le téléviseur et sa première présentation GPU restent à chronométrer. [Mesures de la livraison](TESTING.md)


## NOVA Live 0.5.0 · 30 novembre 2026

Le SDK Android a vérifié `dev.novatv.launcher`, version 5 / 0.5.0, minimum API 26, cible 36. Le debug utilise le même certificat v2 que la 0.4.0, empreinte SHA-256 `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0`. Les deux manifestes contiennent quatre permissions et une activité exportée. L’APK de production ne contient aucun WebP de démonstration. Les marqueurs de fiction du cinéma et de NOVA Live recherchés sont absents de son DEX. Le répertoire artifacts conserve les fichiers des versions précédentes.

| Fichier | Octets | SHA-256 |
| --- | ---: | --- |
| `NOVA-TV-0.5.0-debug.apk` | 2 724 385 | `0b95a92060ee2413d62dbc759bfdd3b1135ad1b2a998d785cc8df363b3f07353` |
| `NOVA-TV-0.5.0-release-unsigned.apk` | 183 734 | `3333ae889605e73fab3ccb45dde066eaabc242dd56d855c6b9b7cb61258f5453` |

L’APK d’instrumentation pèse 122 912 octets. Le guide affiche au plus six chaînes et deux heures simultanément. Les images de chaînes passent par le décodeur borné déjà utilisé par NOVA. Les programmes sont regroupés par chaîne après lecture asynchrone. Le marqueur de temps se rafraîchit à la minute lorsque la TV est visible. La durée réelle du changement de chaîne, la mémoire et la fluidité en usage prolongé restent à mesurer sur les appareils. [Compilation et tests](TESTING.md) · [Protocole physique](DECODER_REPLACEMENT_CHECKLIST.md)


## Fichiers 0.4.0 · 30 novembre 2026

Compilation propre du commit applicatif `0cef112`. Les champs du manifeste et les fichiers distribués ont été contrôlés avec les outils du SDK Android 36. Le debug signé en v2 accepte le même certificat que la 0.3, SHA-256 `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0`. Les deux variantes contiennent quatre permissions et une seule activité. La production contient zéro WebP et aucun des marqueurs de démonstration contrôlés dans le DEX.

| Fichier distribué | Octets | SHA-256 |
| --- | ---: | --- |
| `artifacts/NOVA-TV-0.4.0-debug.apk` | 2 643 341 | `2f9a185d182483fa7888c1266654744b026c12803115e50b717e4fce6b53f1b9` |
| `artifacts/NOVA-TV-0.4.0-release-unsigned.apk` | 142 190 | `78806cde43f5b56c8b4f92705021bded29934d4699718277b4e0a09595c017b6` |

L’APK d’instrumentation compilé pèse 122 292 octets. L’archive des sources et les deux APK figurent dans le relevé local `artifacts/SHA256SUMS`. Le budget des bitmaps reste de 6 à 48 Mio selon le tas disponible. Le fondu de 280 ms garde au plus deux images et se désactive au-delà de 32 Mio pour la paire. La navigation stable ne lance aucune boucle de dessin. Les mesures PSS et de cadence sur RED et TCL attendent un essai physique.

The upstream 1.8 debug APK measured **1,861,075 bytes** at b911f064. The NOVA debug package includes three local WebP stills, testable fictional metadata and unminified upstream classes. Production uses R8 and resource shrinking. APK byte counts below are compressed files on disk, not installed sizes or memory measurements. See the milestone figures in the build record at the end of this document.

Home draws at the Android UI surface resolution using native Views. The hero and thumbnails request independently sampled sizes. A heap-budgeted 6–48 MiB LRU, two decode workers, a bounded work queue, coalesced requests, a brief failure retry interval, a 6 MiB encoded limit and sampled decoding cap artwork cost. Obsolete provider queries are canceled. The screens do not request live blur or video decoding.

## Device procedure

Use matching AVD/device, firmware, display resolution, wallpaper, application list, power state and data mode for every comparison. Install the unchanged upstream source build and NOVA side-by-side. Use a fresh, dedicated test device when changing defaults or app data. Record the exact commit, debug/release signing and build variant.

```sh
adb -s SERIAL shell am start -W -S -n dev.novatv.launcher/dev.plume.NovaHomeActivity
adb -s SERIAL shell dumpsys meminfo dev.novatv.launcher
adb -s SERIAL shell dumpsys gfxinfo dev.novatv.launcher reset
adb -s SERIAL shell input keyevent KEYCODE_DPAD_DOWN
adb -s SERIAL shell input keyevent KEYCODE_DPAD_RIGHT
adb -s SERIAL shell input keyevent KEYCODE_DPAD_LEFT
adb -s SERIAL shell dumpsys gfxinfo dev.novatv.launcher framestats
```

The first command force-stops only NOVA to measure cold start. For warm return, open an official app manually, then return Home without the force-stop option. Record multiple samples, a median and slow frames. For Plume, use its own package/component from the baseline checkout. Measure idle CPU and PSS after the home settles. Confirm resource cleanup after launching another app and after standby.

Physical engineering targets are 60 Hz navigation, visual response below 100 ms, warm return below 300 ms, cold start below 1.5 seconds, ordinary static PSS below 150 MB and APK below 10 MB. Frame timing, startup, PSS and physical energy use have no measurements yet. Host-render test duration is unsuitable for these comparisons.

## First milestone build record

Both NOVA variants were rebuilt from a clean Git archive of application commit `a4122a5`. Gradle executed all 76 tasks. The installed Build Tools verified the debug APK's v2 signature and application ID. Inspection of release DEX and resources found neither fixture identifier nor any bundled WebP files.

| Artifact | Bytes | SHA-256 of delivered file |
| --- | ---: | --- |
| Upstream Plume debug | 1,861,075 | Baseline size only |
| NOVA 0.1.0 debug | 2,488,064 | `473d4a894f1d906f27bcec7c4b434719a3d7da862b4cdb96fda169f1cd8dac06` |
| NOVA 0.1.0 release, unsigned | 63,535 | `179949dd921ac76a3eb710665117f97a06e2bbaa332acb317e176a0e5025f15d` |

The development APK grew by 626,989 bytes against the unchanged debug baseline. The three compressed original artworks account for 563,932 bytes of source assets. A fresh build on another machine can use a different debug signing key.

## Window and memory in 0.2

The root draws in the measured app window. A 3840 × 2160 window doubles native text, vector and shape dimensions from the 1080p design. Hero decoding permits a genuine UHD source when the heap budget permits. The performance preset caps the decode at 1920 and suppresses focus/hero animations. Automatic also respects Android’s low-RAM classification. Quality allows a larger native source up to the same heap ceiling. Sources smaller than their destination retain their original detail. The debug diagnostics show the active output mode, supported modes, window bounds, root size, refresh, density and font scale. Panel hardware, HDMI negotiation and compositor buffer resolution still require device observation.

NBA keeps a separate 4 MiB team mark LRU and up to 24 MiB / 128 disk entries. Score updates reuse card Views when identity and status are stable. The app holds a foreground HTTP connection only while the sports screen is active. For physical measurements, use the same source date and settings on both builds and record the results beside the display mode.

## Delivered 0.2.0 packages

Both artifacts were taken from a fresh build of application commit `dba2fe6`. They are available locally in the workspace’s ignored `artifacts/` directory. SHA256SUMS retains the hashes for both versions.

| Artifact | Bytes | Change from 0.1.0 | SHA-256 |
| --- | ---: | ---: | --- |
| `NOVA-TV-0.2.0-debug.apk` | 2,574,675 | +86,611 | `580f56008ec2f359a4812f69f6972faa1a882194ceff6d6d75a100bdb6d6ffd9` |
| `NOVA-TV-0.2.0-release-unsigned.apk` | 107,946 | +44,411 | `d21911182f42376d0fa0daa14bb9998b5108c74645b9824051ee0bc498d426f1` |

The debug signing certificate SHA-256 fingerprint is `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0` for the two delivered development versions. The production artifact requires a production signature for installation. The measured size changes are compressed APK byte counts. RED and TCL startup time, PSS, frame pacing, idle CPU and actual graphics resolution still require a device session.

A second build in the normal working directory produced the identical unsigned release SHA-256. The two debug APKs have the same signing certificate and all 198 uncompressed archive entries compare byte-for-byte equal. Their complete signed file hashes differ. Use the checksum above for the named delivery under `artifacts/`.

## Livraison 0.3.0

| Fichier issu du commit applicatif d0964aa | Octets | Évolution depuis la 0.2 | SHA-256 |
| --- | ---: | ---: | --- |
| `NOVA-TV-0.3.0-debug.apk` | 2 613 921 | +39 246 | `309179e674f834124a63fb9010da48217b3ac15e408867a9631868eb0d6bcd42` |
| `NOVA-TV-0.3.0-release-unsigned.apk` | 129 054 | +21 108 | `744f2ed6442d91cd1ce71b76ad8e70c90e5ec71926bb7f28532026e600a88e2c` |

Le vérificateur Android confirme la signature v2 du debug et le même certificat que la 0.2, empreinte SHA-256 `863a4e8bb9c2e81e58b3ea5d6a412bcedb7402519da211bac8fb863e00df5fb0`. La distribution locale comprend aussi les sources correspondantes et leur licence. La variante de production nécessite une signature pour l’installation.

La limite de 6, 12 ou 24 s’applique aux fiches conservées. Le décodeur charge les cartes visibles et au plus une voisine de chaque côté. La sélection dispose de sa propre demande de fond. Le cache est borné en octets et les échecs transitoires expirent au bout de 30 secondes. Le calendrier français est revalidé toutes les six heures au premier plan et son actualisation manuelle est limitée en fréquence. Les mesures PSS, consommation au repos et cadence d’affichage en usage réel restent à effectuer sur appareil.
