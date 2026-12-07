# Laboratoire d’accélération matérielle

**Réglages > Système > NOVA Quality Lab > Accélération.** Inactif par défaut. Le laboratoire répond à une question :
quelles voies d’exécution d’un petit réseau de vision fonctionnent réellement sur la télévision, avec quelle latence et
quelle mémoire. Ce n’est pas une fonction du lanceur et il ne traite aucune image de l’utilisateur.

## Principes

- Rien n’est chargé au démarrage. Ouvrir l’onglet lit seulement des faits publics (processeur, ABI, mémoire).
- Un essai ou la découverte des pilotes part d’un bouton, dans le processus `:accel` (service non exporté).
- Quitter l’onglet, quitter NOVA ou « Libérer » arrête ce processus. Un plantage natif ou de pilote ne touche que lui.
- Chaque moteur est mesuré seul. **Aucun repli silencieux** : un échec reste un échec.
- Pas de réseau, pas de modèle téléchargé, pas de LLM, pas de service distant.
- Aucune valeur estimée : un chiffre absent s’affiche « — » et reste `null` dans les exports.

## Charge synthétique

Réseaux construits par code à partir de graines fixes (`Graph.kt`), identiques pour tous les moteurs.

| Identifiant | Opérations | Entrée | Sortie |
| --- | --- | --- | --- |
| `nova-synth-conv-v1` | 3 convolutions | N × N × 3 | N × N × 4 |
| `nova-synth-net-v1` | convolutions, profondeur par profondeur, pooling moyen, additions, ReLU, agrandissement au plus proche | N × N × 3 | N/2 × N/2 × 1 |

N vaut 64, 128 ou 256. Les tailles supérieures attendent des mesures. Ces réseaux ressemblent à un petit
encodeur-décodeur ; ils n’estiment ni profondeur ni segmentation.

Quantification INT8 : activations signées avec échelle et point zéro par tenseur, calibrées sur l’exécution FP32 de
référence ; poids symétriques par opération ; biais 32 bits ; arrondi à l’opposé de zéro (`Reference.kt`).

## Moteurs

| Moteur | Réalisation | FP32 | FP16 | INT8 |
| --- | --- | --- | --- | --- |
| CPU de référence | Kotlin, un fil, écrit pour être relu | oui | non | oui |
| CPU optimisé | C, NEON sur ARM, 1, 2 ou 4 fils (`cpu.c`) | oui | non (Cortex-A73 sans calcul FP16) | oui |
| GPU | nuanceurs de calcul OpenGL ES 3.1 (`Gpu.kt`) | oui | non | non |
| MediaTek MDLA | NNAPI, l’appareil dont le nom contient `mdla` | oui | oui | oui |
| MediaTek Neuron | NNAPI, l’appareil dont le nom contient `neuron` | oui | oui | oui |

Les noyaux CPU et GPU sont écrits pour ce banc. Leurs temps ne valent pas ceux d’une bibliothèque d’inférence de
production ; les comparaisons restent entre eux.

NNAPI passe par son interface C publique, résolue à l’exécution (`dlopen`), pour garder `minSdk 26`. La compilation est
faite pour **un seul appareil** (`createForDevices`), sans le CPU de référence de NNAPI. Le pilote annonce d’abord les
opérations qu’il prend : zéro donne `UNSUPPORTED`, une partie `PARTIAL_DELEGATION` et rien n’est exécuté. NNAPI est
obsolète à partir d’Android 15 : c’est une expérience pour cet Android 14, pas une fondation.

Les services `mtk-mdla_shim`, `mtk-neuron_shim` et `IAiexecutor` vus au niveau système ne sont pas appelés
directement. Seul ce que NNAPI expose à une application compte. Le nom public d’un appareil NNAPI peut différer du nom
du service : la découverte liste tous les noms.

Pas de moteur « NNAPI automatique » : il était facultatif et brouillerait l’attribution.

## Protocole

Pour chaque combinaison : contrôle mémoire, sonde, compilation, un passage à froid, 5 échauffements, 30 passages
chronométrés, comparaison avec la référence FP32.

- Médiane, P95 (rang le plus proche), maximum. P99 seulement à partir de 100 échantillons : jamais ici.
- Réponse fausse au premier passage : `INVALID_OUTPUT`, sans chronométrage.
- Au-delà de 2 s par passage : 1 échauffement et 5 échantillons, pour ne pas charger la TV longtemps.
- Mémoire : refus ou arrêt sous 450 Mio disponibles (prudence provisoire, non prouvée), ou si Android signale une
  pression.
- Annulation et mémoire sont regardées entre deux passages. Un appel bloqué dans un pilote ne s’interrompt pas : le
  délai NNAPI est de 15 s, et le processus est arrêté 3 s après une annulation sans réponse.

Tolérances, rapportées à l’étendue de la référence : FP32 `1e-3` (écart maximal), FP16 `2e-2` (maximal), INT8 `6e-2`
(écart quadratique moyen). Un NaN refuse le résultat.

## États

`NOT_TESTED`, `UNAVAILABLE`, `UNSUPPORTED`, `COMPILATION_FAILED`, `EXECUTION_FAILED`, `INVALID_OUTPUT`,
`PARTIAL_DELEGATION`, `EXECUTION_VERIFIED`, `ABORTED_MEMORY_PRESSURE`, `CANCELLED`.

`EXECUTION_VERIFIED` veut dire : le moteur demandé a rendu une réponse dans la tolérance. **Pour NNAPI, cela ne prouve
pas qu’un accélérateur dédié a calculé.** Le temps « sur le matériel » annoncé par le pilote est conservé comme une
déclaration. Une preuve physique demanderait des compteurs que l’application n’a pas.

## Résultats et confidentialité

- Stockés dans `noBackupFilesDir/nova-accel.json` (dernier essai de chaque combinaison, 200 au plus).
- « Exporter » écrit `nova-accel-results.json` et `.csv` dans le dossier de NOVA sur la TV. Rien n’est envoyé.
- Les enregistrements portent l’**empreinte du micrologiciel** (`Build.FINGERPRINT`), demandée par la spécification.
  Elle est commune à tous les téléviseurs sous le même micrologiciel ; il n’y a ni numéro de série, ni identifiant
  Android, ni adresse, ni compte, ni titre. Le rapport texte du Quality Lab ne la contient pas.
- Les choix du labo sont dans `nova.accel`, hors des réglages de NOVA et du transfert de réglages.

## Code

| Fichier (`dev.plume.accel`) | Rôle |
| --- | --- |
| `Graph.kt`, `Reference.kt` | graphes synthétiques et référence |
| `Results.kt`, `Runner.kt` | états, précision, latences, protocole |
| `Native.kt`, `app/src/main/jni/` | CPU optimisé et NNAPI |
| `Gpu.kt` | contexte hors écran et nuanceurs |
| `Device.kt` | faits matériels, mesures du processus, garde mémoire |
| `Service.kt`, `Client.kt`, `Store.kt` | processus `:accel`, liaison, résultats |
| `NovaAccelPage.kt` (`dev.plume`) | écran |

## Build

Le natif demande le NDK `28.2.13676358` dans le SDK Android. Gradle l’utilise s’il est présent ; sinon l’application se
construit sans bibliothèque et les moteurs natifs répondent `UNAVAILABLE`. Chaque enregistrement porte le commit du
build.

## Ce qui est vérifié, et ce qui ne l’est pas

Vérifié sur le PC le 7 décembre 2026 :

- tests unitaires (Robolectric) : graphes, référence, INT8, états, protocole, annulation, mémoire, sérialisation, vie
  du processus (liaison simulée), écran, gouverneur mémoire ;
- `graph.c` et `cpu.c` compilés avec MSVC x86-64 (`tools/accel-host`) : validation des graphes, et réponses identiques
  bit à bit à la référence Kotlin sur 8 jeux (FP32 et INT8, 64 et 128) avec 1, 2 et 4 fils ;
- compilation avec le NDK r28c (`-Wall -Wextra -Werror`) pour les quatre architectures. La bibliothèque `armeabi-v7a`
  contient des instructions NEON, exporte les sept fonctions JNI et ne lie que `libdl`, `libc` et `libm`. Aucun code
  tiers n’est ajouté.

Vérifié sur le TCL 65C89L le 7 décembre 2026 ([mesures](../benchmarks/TCL_65C89L_NEURAL_BENCHMARK.md)) : noyaux NEON,
nuanceurs GPU, NNAPI sur MDLA et Neuron, frontière JNI et démarrage du processus `:accel`, avec des réponses dans la
tolérance. La TV a révélé une entrée manquante dans le modèle NNAPI, corrigée.

**Non vérifié :** la navigation pendant un essai, les crêtes de mémoire, la preuve physique d’un accélérateur, et tout
modèle réel.

Reproduire la vérification PC :

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests dev.plume.accel.AccelCoreTest
```

```powershell
powershell -File tools\accel-host\check.ps1
```
