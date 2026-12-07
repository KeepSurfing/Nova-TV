# NOVA sur ARM32 : audit, mémoire et optimisations

Cible : TCL 65C89L (MT9689 / `merak`), Android 14 (API 34), micrologiciel V8-0015T01-LF1V087 AU08, 4 × Cortex-A73,
environnement applicatif **32 bits seulement** (`armeabi-v7a`, `armeabi`, `zygote32`), 2 345 140 Kio de RAM, dalle
3840 × 2160, tampon du lanceur 1920 × 1080.

État au 7 décembre 2026 : audit fait sur le PC, puis [mesures sur la télévision](../benchmarks/TCL_65C89L_NEURAL_BENCHMARK.md#lanceur-avant--après)
avant et après installation.

## 1. Compatibilité ARM32 de l’existant

APK release de la 0.13.1 avant ce jalon : 977 732 octets.

| Contenu | Taille | ARM32 |
| --- | --- | --- |
| `classes.dex` | 742 836 o (375 152 o compressés) | indépendant de l’architecture, exécuté par ART 32 bits |
| Ressources | 575 476 o | indépendantes |
| Bibliothèques natives (`.so`) | aucune | sans objet |
| JNI | aucun | sans objet |
| `kotlin-stdlib` 2.2.10, `annotations` 13.0 | seules dépendances d’exécution | Java/Kotlin pur |
| `junit` 4.13.2, `robolectric` 4.16.1 | tests PC uniquement | absents de l’APK |

Conclusion : **rien d’incompatible, aucune dépendance coûteuse à retirer.** NOVA était déjà adapté à un appareil 32 bits
par construction : pas de code natif, pas de `largeHeap`, pas de bibliothèque tierce d’interface ou d’images.

## 2. Mémoire et images (lecture du code)

Constats, sans mesure nouvelle :

- Décodage des illustrations (`NovaArtwork.decodedArt`) : sous-échantillonnage proche de la taille affichée. Un fond TMDB
  « original » de 3840 px est décodé exactement en 1920 px. Seules les sources de 2000 à 2700 px sont décodées plus
  grandes que l’écran.
- Cache mémoire des images : un sixième du tas, borné entre 6 et 48 Mio. Le disque garde les octets compressés.
- Une image affichée existe en deux copies (bitmap natif et texture GPU). Les bitmaps `HARDWARE` éviteraient la copie ;
  **non appliqué** : `NovaGlow`, les copies d’historique et les tests relisent les pixels. Piste à mesurer d’abord.
- **Trouvé :** en quittant NOVA depuis l’Accueil, l’image plein écran du fond animé (1920 × 1080 ARGB, environ 8 Mio)
  restait allouée. Seuls les Accueils non affichés la rendaient.
- Les repères d’équipes NBA ont un cache de 4 Mio, déjà vidé en arrière-plan.

Dernières valeurs connues sur la TV (jalons antérieurs, non remesurées) : PSS ≈ 142 Mio, `MemAvailable` 600 à 750 Mio.

## 3. Changements appliqués

### Gouverneur mémoire (`NovaMemory`)

Un seul endroit dit ce que NOVA garde et peut reconstruire, et ce qu’il rend, **uniquement quand Android le demande**.
Pas de nettoyeur de RAM, pas de ramasse-miettes forcé, pas de tâche périodique.

| Événement | Rendu |
| --- | --- |
| `UI_HIDDEN` et au-delà | cache d’images (un quart gardé, ou rien à partir de `BACKGROUND`), image du fond animé, logos NBA, processus du labo |
| `onLowMemory` (NOVA au premier plan) | cache d’images réduit au quart, logos, processus du labo ; l’image à l’écran reste |
| Pression signalée sans masquage | rien n’est retiré à l’écran affiché |

Les pages cachées restent détruites par l’activité, comme avant.

La ligne « Images reconstructibles gardées » de **Quality Lab > Perfs** donne les octets par catégorie.

Sur la TV, le retour sur NOVA depuis Netflix est passé de 208 à 247 ms. C’est compatible avec ce redessin et la relecture
des images, sans que la cause soit isolée. Le gain de mémoire du gouverneur n’est pas isolé non plus : l’ancien processus
mesuré avait des heures de vie.

### Taille

| APK release non signé | Taille | Écart avec la 0.13.1 |
| --- | --- | --- |
| 0.13.1 avant ce jalon | 977 732 o | |
| Avec le labo, les quatre architectures (défaut) | 1 162 998 o | +185 266 o |
| Avec le labo, `armeabi-v7a` seule | 1 039 924 o | +62 192 o |

`libnovalab.so` pour `armeabi-v7a` pèse 25 072 octets, non compressée dans l’APK.

### Code natif

Il n’existe que pour le [laboratoire d’accélération](NOVA_NEURAL_ACCELERATION.md). Le lanceur ne le charge jamais.
NEON et `-mtune=cortex-a73` pour `armeabi-v7a`. Le build reste possible sans NDK : le labo indique alors
« bibliothèque native absente ».

APK limité à la TCL :

```powershell
.\gradlew.bat :app:assembleRelease -Pnova.abi=armeabi-v7a
```

## 4. Non retenu

- Aucun changement du format des bitmaps, du tampon 1920 × 1080 ou du mode d’affichage.
- Aucune modification de paquets ou de services système, aucun réglage global.
- Pas de gain de démarrage ou de fluidité annoncé : la fluidité mesurée est la même avant et après.

## 5. À regarder ensuite

Le processus mesuré avant installation, en vie depuis environ 8 h 30, tenait 2 activités, environ 1 700 vues et 196 Mio de
tas natif alloué, dont une partie en échange ; un processus de quelques minutes en tient 1, 750 et 91. C’est une
observation, pas un diagnostic : à remesurer après une longue durée de vie.
