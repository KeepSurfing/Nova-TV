# TCL 65C89L : mesures du laboratoire d’accélération

**Mesuré le 7 décembre 2026**, build release 0.13.1 du commit `78dd40d`, télévision au repos, laboratoire au premier plan,
écran fixe. Réseaux **synthétiques** seulement : aucun chiffre ici ne vaut pour un vrai modèle de profondeur ou de
segmentation. État thermique annoncé : `NONE` du début à la fin. Une seule campagne.

Les exports bruts (63 enregistrements) restent hors dépôt, dans `diagnostics/TCL-65C89L/accel-20261207/`.

## Appareil

| | |
| --- | --- |
| Modèle | TCL 65C89L, MT9689 / `merak` |
| Android | 14 (API 34), V8-0015T01-LF1V087 AU08 |
| Empreinte | `TCL/G17_4K_GB/G17:14/UTT2.250416.001/AU08:user/release-keys` |
| Processeur | 4 × Cortex-A73, 32 bits seulement, NEON |
| GPU | Mali-G57, OpenGL ES 3.2, nuanceurs de calcul disponibles |
| RAM | 2 345 140 Kio |
| NNAPI | niveau 1000008, trois appareils : `mtk-mdla_shim` et `mtk-neuron_shim` (accélérateur, version 5.1.1), `nnapi-reference` (CPU, non utilisé par le banc) |

## Opérations prises (réseau de 16 opérations)

| | FP32 | FP16 | INT8 |
| --- | --- | --- | --- |
| `mtk-mdla_shim` | **0/16** (tout refusé) | 16/16 | 16/16 |
| `mtk-neuron_shim` | 16/16 | 16/16 | 16/16 |

## Moteurs, entrée 256 × 256

CPU optimisé : le meilleur nombre de fils de la ligne (2 en FP32, 4 en INT8). Temps de bout en bout, 30 passages.

### INT8

| | CPU référence | CPU optimisé | GPU | MDLA | Neuron |
| --- | --- | --- | --- | --- | --- |
| État | PASS | PASS | non pris en charge (banc FP32 seul) | PASS | PASS |
| Compilation | 0,04 ms | 0,76 ms | — | 87 ms | 88 ms |
| Premier passage | 216 ms | 13,1 ms | — | 8,9 ms | 8,9 ms |
| Médiane / P95 | 211 / 221 ms | 13,2 / 14,3 ms | — | **5,26 / 5,74 ms** | 5,31 / 5,75 ms |
| Cœurs occupés | 1,04 | 1,85 | — | 0,77 | 0,76 |
| Écart maximal relatif | 1,8 × 10⁻² | 1,8 × 10⁻² | — | 1,4 × 10⁻² | 1,4 × 10⁻² |
| Gain sur CPU optimisé | — | 1 | — | ×2,5 | ×2,5 |
| Temps « sur le matériel » déclaré par le pilote | — | — | — | 2,17 ms | 2,19 ms |

### FP32

| | CPU référence | CPU optimisé | GPU | MDLA | Neuron |
| --- | --- | --- | --- | --- | --- |
| État | PASS | PASS | PASS | non pris en charge | PASS |
| Compilation | 0,05 ms | 0,92 ms | 2,8 ms (193 ms au tout premier essai) | — | **8,9 s** |
| Premier passage | 165 ms | 11,4 ms | 51,9 ms | — | 53,8 ms |
| Médiane / P95 | 166 / 175 ms | **9,39 / 10,6 ms** | 51,1 / 52,4 ms | — | 16,2 / 16,8 ms |
| Cœurs occupés | 1,05 | 1,85 | 0,18 | — | 0,25 |
| Écart maximal relatif | 0 (référence) | 3,2 × 10⁻⁷ | 4,9 × 10⁻⁷ | — | 8,1 × 10⁻⁷ |
| Gain sur CPU optimisé | — | 1 | ×0,18 | — | ×0,58 |

### FP16

Seuls MDLA et Neuron calculent en FP16 : médiane / P95 de 6,89 / 7,53 ms et 6,97 / 7,50 ms, compilation 105 à 110 ms,
écart maximal 9,8 × 10⁻⁴. Le Cortex-A73 n’a pas de calcul FP16 et les nuanceurs du banc sont en FP32.

## Médianes selon la taille (ms)

| Entrée, précision | CPU optimisé | GPU | MDLA | Neuron |
| --- | --- | --- | --- | --- |
| 64 FP32 | **0,74** | 3,09 | — | 4,12 |
| 64 FP16 | — | — | 2,20 | **1,92** |
| 64 INT8 | **1,06** | — | 1,93 | 2,01 |
| 128 FP32 | **3,05** | 13,6 | — | 6,06 |
| 128 FP16 | — | — | **2,90** | 2,98 |
| 128 INT8 | 3,48 | — | **2,53** | 2,55 |
| 256 FP32 | **9,39** | 51,1 | — | 16,2 |
| 256 FP16 | — | — | **6,89** | 6,97 |
| 256 INT8 | 13,2 | — | **5,26** | 5,31 |

À 64 pixels le CPU l’emporte ; l’accélérateur prend l’avantage à partir de 128 en INT8.

## Mémoire et cohabitation

- Processus `:accel` : 17 à 43 Mio de PSS pendant les essais (31 Mio relevés par `dumpsys` après la série), RSS proche de
  105 Mio. Le premier essai GPU ajoute environ 11 Mio. **La crête n’a pas été mesurée**, et la mémoire propre au pilote
  NNAPI vit dans un processus du constructeur que le banc ne voit pas.
- `MemAvailable` est resté entre 560 et 645 Mio : jamais sous le plancher de 450 Mio.
- « Libérer » et la sortie de l’écran arrêtent bien `:accel`.
- Le gestionnaire de démarrage TCL a laissé démarrer `:accel` depuis NOVA au premier plan.
- **La navigation pendant un essai n’a pas été testée** (écran fixe). Un indice à surveiller : pendant l’essai GPU en
  256 FP32, les 14 images dessinées par NOVA ont toutes été lentes.

## Preuve d’accélération physique

Les réponses sont justes, le pilote nommé les a calculées seul (`createForDevices`), il déclare un temps « sur le
matériel » et le CPU de NOVA travaille moins. **Cela ne prouve pas** qu’un bloc matériel dédié a calculé : aucune mesure
indépendante n’est accessible à une application. Les temps quasi identiques de MDLA et Neuron en FP16 et INT8 suggèrent
un même chemin sous les deux noms, sans le démontrer.

## Lanceur avant / après

Avant : 0.13.1b, processus en vie depuis environ 8 h 30. Après : build du labo (commit `1a5304b`, même code de lanceur que
`78dd40d`), compilé `speed-profile` comme avant, processus chaud. Trois cycles avec le script local de mesure.

| | Avant | Après |
| --- | --- | --- |
| PSS Accueil | 276 Mio, dont 115 en échange (160 hors échange) | 140 à 151 Mio processus neuf ; 190 Mio après navigation |
| PSS en arrière-plan | 257 Mio (142 hors échange) | 163 Mio |
| `MemAvailable`, NOVA devant | 537 à 574 Mio | 590 à 630 Mio |
| Retour sur NOVA depuis Netflix | 208 ms | 247 ms |
| Démarrage à froid | BLOCKED : `am kill` ne ferme pas NOVA quand ses services d’accessibilité sont liés | 483 à 545 ms (`verify`, services coupés) |
| Images tardives, onglets / conservés | 7,28 % / 5,79 % | 7,56 % / 6,00 % |
| reprises / favoris | 5,94 % / 5,22 % | 5,77 % / 5,39 % |
| Aujourd’hui / Nuit NBA | 6,20 % / 7,09 % | 6,20 % / 8,56 % (première visite 13,3 %, puis 7,1 et 6,0 %) |

Fluidité équivalente ; l’objectif de moins de 5 % d’images tardives n’était atteint ni avant ni après. Le retour plus lent
d’environ 40 ms est compatible avec le fond animé redessiné et les images relues, sans que la cause soit isolée. **Les
écarts de mémoire ne sont pas attribuables au gouverneur** : l’ancien processus avait des heures de vie (2 activités,
environ 1 700 vues, 196 Mio de tas natif alloué), le nouveau quelques minutes (1 activité, 750 vues, 91 Mio).

## Défauts trouvés sur la TV, corrigés dans `78dd40d`

- NNAPI refusait tout le modèle (`BAD_DATA`) : l’entrée « disposition des données » de l’agrandissement au plus proche
  manquait. Invisible sur PC, qui n’a pas NNAPI.
- Le tableau défilait par-dessus les boutons du labo.

## Contrôles de non-régression

| Contrôle | Résultat |
| --- | --- |
| Navigation à la télécommande (touches injectées) | PASS |
| Redirection Accueil depuis Netflix (`input keyevent 3`) | PASS |
| Reprises publiées sur l’Accueil | PASS |
| Ouverture de Netflix | PASS (lecture non testée) |
| Aucun plantage de NOVA dans le journal `crash` | PASS |
| Services d’assistance liés après les essais | PASS |
| Touche 123 à la télécommande, Prime Video, Cast, HDMI/CEC, eARC, HDR, veille, redémarrage | NOT TESTED |

## Questions

| Question | Réponse |
| --- | --- |
| NOVA est-il correctement adapté à ARM32 ? | PASS : aucun natif dans le lanceur, fluidité inchangée ([ARM32](../architecture/NOVA_ARM32_OPTIMIZATION.md)) |
| Dépendance incompatible ou coûteuse ? | PASS : aucune |
| MDLA par les API publiques ? | PASS en FP16 et INT8 ; FP32 refusé |
| Neuron par les API publiques ? | PASS en FP32, FP16 et INT8 ; compilation FP32 de 9 s |
| Meilleure latence de bout en bout ? | 64 : CPU FP32 (0,74 ms) ; 128 et 256 : MDLA INT8 (2,53 et 5,26 ms), Neuron au même niveau |
| Moindre mémoire ajoutée ? | CPU optimisé (de l’ordre du Mio à 64) ; crêtes NOT TESTED |
| Segmentation entièrement sur la TV ? | NOT TESTED (aucun modèle) |
| Profondeur entièrement sur la TV ? | PASS : 0,4 s par image avec Neuron (partiel), 0,84 s au CPU |
| Cohabitation sûre avec l’interface ? | Isolation, mémoire et température : PASS ; navigation pendant un essai : NOT TESTED |
| Living Scene sans TrueNAS ? | Calcul de la profondeur : PASS ; effet non construit ([étude](../architecture/NOVA_LIVING_SCENE_FEASIBILITY.md)) |

## Modèle de profondeur (MiDaS small INT8)

**Mesuré le 8 décembre 2026**, variante labo du commit `f033169` (armeabi-v7a, TensorFlow Lite 2.16.1), entrée
256 × 256, 30 passages, une campagne puis un passage Neuron sur une image. Exports et journaux hors dépôt, dans
`diagnostics/TCL-65C89L/profondeur-20261208/`.

| | CPU référence | CPU optimisé (XNNPACK, 1, 2, 4 fils) | GPU | MDLA | Neuron |
| --- | --- | --- | --- | --- | --- |
| État | PASS | PASS | non pris en charge | délégation inconnue | **partielle** |
| Délégation annoncée | noyaux de base | 131 / 138 | — | aucune ligne | **121 / 138**, 7 morceaux |
| Compilation | 92 ms | 232 à 236 ms | — | 104 ms | 3,1 s |
| Premier passage | 1,04 s | 0,89 à 0,90 s | — | 1,03 s | 458 ms |
| Médiane / P95 | 957 / 971 ms | 839 / 850 ms | — | 958 / 972 ms | **397 / 405 ms** |
| Cœurs occupés | 0,98 | 0,99 | — | 0,98 | 0,95 |
| Écart quadratique relatif | 0 (référence) | 2,3 % | — | 0 | 2,5 % (1,6 % sur l’image) |
| PSS de `:accel` après | 75 Mio | 63 à 78 Mio | — | 98 Mio | 102 Mio |

- **Neuron est environ deux fois plus rapide que le meilleur CPU.** Il occupe encore un cœur à 95 % : une bonne part
  des 397 ms reste vraisemblablement au CPU.
- **MDLA seul ne prend rien** : le journal du pilote refuse les entrées et sorties FP32 du modèle. Son temps est celui
  du CPU, et le labo ne l’a pas présenté comme accéléré.
- Le pilote Neuron nomme les opérations qu’il laisse : la quantification d’entrée et les cinq agrandissements
  bilinéaires (`HalfPixelCenters is unsupported`). TensorFlow Lite en laisse 17 au CPU sans toutes les nommer.
- Le nombre de fils ne change rien : TensorFlow Lite n’a occupé qu’un cœur. Cause non établie.
- `MemAvailable` entre 570 et 594 Mio, thermique `NONE`, une image lente de NOVA sur 17 à 19 par essai, aucun plantage.

**Défaut trouvé sur la TV, corrigé dans `f033169`.** Le modèle était projeté en mémoire depuis le dossier partagé de
NOVA. SELinux interdit au pilote MediaTek de lire ce fichier : `getSupportedOperations` échouait et tout restait sur le
CPU (958 ms pour les deux appareils, état « délégation inconnue »). Le modèle est maintenant lu dans la mémoire du
processus, et un échec annoncé du pilote donne `COMPILATION_FAILED` sans chronométrage. Ce second point n’est vérifié
que par un test sur PC.

**Qualité, un seul essai** sur une illustration fictive du projet (`nova_glasshouse`, ni photo ni contenu de
l’utilisateur), calculée par Neuron : la silhouette est nettement détachée, le fond de la verrière recule, la paroi de
droite reste proche ; les détails fins (chaises, plantes, ferronnerie) sont lissés. Cela ne dit rien de la qualité sur
des affiches variées.

Après l’essai : build précédent réinstallé (`46b47c37…`), dossier `nova-depth` effacé. Les installations ont coupé les
assistances d’accessibilité, à réactiver par le propriétaire.

Pour refaire l’essai : installer la variante labo, ouvrir une fois l’onglet Accélération (il crée le dossier), copier
le modèle et éventuellement une image (`photo.jpg`, `.png` ou `.webp`) :

```powershell
adb -s 192.168.1.243:PORT push artifacts\models\midas-v2.1-small\midas_v2_1_small_quant.tflite /sdcard/Android/data/dev.novatv.launcher/files/nova-depth/
```

```powershell
adb -s 192.168.1.243:PORT push CHEMIN_PHOTO.jpg /sdcard/Android/data/dev.novatv.launcher/files/nova-depth/photo.jpg
```

## Procédure

Règles : pas d’arrêt forcé (`am force-stop`, `am start -S`), pas de désinstallation, pas d’instrumentation sur cette TV,
aucun changement de paquet, ne pas la garder éveillée. Après une installation, NOVA ouvre une boîte « Assistances NOVA
coupées » dont le bouton sélectionné mène à Accessibilité : regarder l’écran avant d’envoyer des touches.

1. Identifier l’appareil (le port du débogage sans fil change), puis mesurer **avant** d’installer avec le script local
   `audit\mesure_nova.ps1` (`Measure-Nova -Label avant -SansArretForce`).
2. Installer sans désinstaller :

   ```powershell
   adb -s 192.168.1.243:PORT install --no-incremental -r --user 0 CHEMIN.apk
   ```

3. Labo (aucune application vidéo ouverte) : Réglages > Téléviseur et diagnostics > NOVA Quality Lab > Accélération.
   « Découvrir », puis « Comparer les moteurs » pour chaque taille et précision, « Exporter », « Libérer ».
4. Récupérer les exports :

   ```powershell
   adb -s 192.168.1.243:PORT pull /sdcard/Android/data/dev.novatv.launcher/files/nova-accel-results.json
   ```
