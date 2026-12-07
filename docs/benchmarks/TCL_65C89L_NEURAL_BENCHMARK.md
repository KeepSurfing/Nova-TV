# TCL 65C89L : mesures du laboratoire d’accélération

**État au 7 décembre 2026 : aucune mesure. La télévision était occupée et n’a pas été utilisée.**
Les tableaux ci-dessous restent vides jusqu’à une exécution réelle ; rien n’y est estimé.

## Appareil visé

| | |
| --- | --- |
| Modèle | TCL 65C89L, MT9689 / `merak` |
| Android | 14 (API 34), V8-0015T01-LF1V087 AU08 |
| Empreinte | `TCL/G17_4K_GB/G17:14/UTT2.250416.001/AU08:user/release-keys` |
| Processeur | 4 × Cortex-A73, 32 bits seulement |
| RAM | 2 345 140 Kio |
| Affichage | dalle 3840 × 2160, lanceur en 1920 × 1080 |
| Vulkan | `vulkan.mt9690.so` (non utilisé par le banc) |
| Services IA vus au niveau système | `neuralnetworks.IDevice/mtk-mdla_shim`, `.../mtk-neuron_shim`, `vendor.mediatek.hardware.aiexecutor.IAiexecutor/default` |

## Moteurs

| | CPU référence | CPU optimisé | GPU | MDLA | Neuron |
| --- | --- | --- | --- | --- | --- |
| Disponible | non testé | non testé | non testé | non testé | non testé |
| Graphe pris | non testé | non testé | non testé | non testé | non testé |
| État | `NOT_TESTED` | `NOT_TESTED` | `NOT_TESTED` | `NOT_TESTED` | `NOT_TESTED` |
| Précision | — | — | — | — | — |
| Compilation | — | — | — | — | — |
| À froid | — | — | — | — | — |
| Médiane / P95 | — | — | — | — | — |
| Mémoire crête | — | — | — | — | — |
| CPU | — | — | — | — | — |
| Écart / erreur | — | — | — | — | — |
| Gain sur CPU optimisé | — | — | — | — | — |
| Preuve d’accélération physique | — | — | — | — | — |

## Lanceur avant / après

| | Avant (build installé) | Après |
| --- | --- | --- |
| PSS Accueil | non mesuré dans ce jalon | non mesuré |
| `MemAvailable` | non mesuré | non mesuré |
| Démarrage à froid | non mesuré | non mesuré |
| Images lentes en navigation | non mesuré | non mesuré |

## Procédure

À faire seulement quand la télévision est libre. Règles : pas d’arrêt forcé (`am force-stop`, `am start -S`), pas de
désinstallation, pas d’instrumentation sur cette TV, aucun changement de paquet, ne pas la garder éveillée.

1. **Identifier l’appareil.** Le port du débogage sans fil change.

   ```powershell
   adb connect 192.168.1.243:PORT
   ```

   ```powershell
   adb -s 192.168.1.243:PORT shell getprop ro.product.model
   ```

2. **Référence avant installation**, sur le build installé (0.13.1b) : mémoire, démarrage, images, avec le script local
   `audit\mesure_nova.ps1` (`Measure-Nova -Label avant -SansArretForce`, `$env:ANDROID_SERIAL` positionné). Processus
   neuf : ouvrir une autre application, attendre 8 s, `am kill --user 0 dev.novatv.launcher`.
3. **Installer** le build signé avec la même clé, sans désinstaller :

   ```powershell
   adb -s 192.168.1.243:PORT install -r --user 0 CHEMIN.apk
   ```

   Pour comparer la fluidité et la mémoire du lanceur, utiliser un build **release** (R8), pas le debug :
   `artifacts/NOVA-TV-0.13.1-labo-release.apk`, signé avec la clé de debug du projet, comme le build installé.
4. Vérifier `accessibility_enabled` : le propriétaire peut devoir réactiver les deux services.
5. Même série qu’au point 2 (« après »), plus un retour sur l’Accueil depuis une application (fond animé redessiné).
6. **Labo** (aucune application vidéo ouverte) : Réglages > Système > NOVA Quality Lab > Accélération.
   1. « Découvrir » : noter les appareils NNAPI, leur type, leurs opérations prises, le moteur GPU.
   2. Réseau synthétique 64, FP32, « Comparer les moteurs ». Puis INT8, puis FP16.
   3. 128 seulement si 64 est stable, puis 256.
   4. « Exporter », puis récupérer les fichiers :

      ```powershell
      adb -s 192.168.1.243:PORT pull /sdcard/Android/data/dev.novatv.launcher/files/nova-accel-results.json
      ```

      ```powershell
      adb -s 192.168.1.243:PORT pull /sdcard/Android/data/dev.novatv.launcher/files/nova-accel-results.csv
      ```
7. Relever pendant les essais : `dumpsys meminfo` du processus `:accel`, `MemAvailable`, température annoncée. Vérifier
   après « Libérer » que `:accel` n’existe plus.
8. Contrôles de non-régression : télécommande, redirection Home, touche 123 et Zapping, Netflix, Prime Video, Watch
   Next.

## Questions

| Question | Réponse |
| --- | --- |
| NOVA est-il correctement adapté à ARM32 ? | PASS à l’audit (aucun natif dans le lanceur, voir [ARM32](../architecture/NOVA_ARM32_OPTIMIZATION.md)) ; mémoire et fluidité NOT TESTED |
| Dépendance incompatible ou coûteuse ? | PASS : aucune |
| MDLA par les API publiques ? | NOT TESTED |
| Neuron par les API publiques ? | NOT TESTED |
| Meilleure latence de bout en bout ? | NOT TESTED |
| Moindre mémoire ajoutée ? | NOT TESTED |
| Segmentation entièrement sur la TV ? | NOT TESTED (aucun modèle) |
| Profondeur entièrement sur la TV ? | NOT TESTED (aucun modèle) |
| Cohabitation sûre avec l’interface ? | NOT TESTED |
| Living Scene sans TrueNAS ? | NOT TESTED ([étude](../architecture/NOVA_LIVING_SCENE_FEASIBILITY.md)) |
