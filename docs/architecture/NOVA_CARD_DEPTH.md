# Relief de la carte sélectionnée

Quand une carte de « Continuer à regarder » a le focus, son image se sépare en trois plans (loin, milieu, près) qui
glissent lentement les uns devant les autres. Le titre, la plateforme et la barre de progression ne bougent pas.

## Choix arrêtés le 8 décembre 2026

| Sujet | Choix | Pourquoi |
| --- | --- | --- |
| Profondeur | MiDaS v2.1 small INT8, dans l’APK | seul modèle mesuré sur la TV ; licence MIT ; rien à copier à la main |
| Moteur | TensorFlow Lite 2.16.1, CPU (XNNPACK, un fil) | 0,84 s par image, une fois. Neuron calcule en 0,4 s mais compile 3 s à chaque démarrage et passe par NNAPI, abandonné, et un pilote constructeur |
| Processus | `:depth`, lié seulement quand une image est à calculer | un plantage natif n’emporte pas l’accueil ; la mémoire est rendue avec le processus |
| Rendu | maillage 48 × 27 (`drawBitmapMesh`), trois plans rigides reliés par une bande souple | voir ci-dessous |
| Cadence | 33 ms, un balancement de 6,5 s, 23 pixels d’écart au plus entre loin et près sur une carte de 524 | lisible depuis le canapé, sans agiter l’accueil |

Un premier rendu découpait vraiment trois calques et peignait les trous. Sur l’illustration d’essai, les bords flous
du modèle laissaient des bandes brumeuses, et un mur qui fuit en profondeur aurait été déchiré à la coupure. Le
maillage garde la netteté de l’image d’origine, ne laisse aucun trou et coûte un seul dessin texturé. En contrepartie,
le fond s’étire de quelques pixels au bord d’un sujet au lieu d’être réellement dévoilé.

## Déroulement

1. La carte prend le focus. Rien ne se passe pendant 450 ms : une touche maintenue ne lance aucun calcul.
2. La partie visible de l’image est réduite à 256 × 256. L’empreinte de ces pixels et du modèle nomme la carte de
   profondeur dans le cache (`cache/nova-depth-v1`, 64 Kio chacune, 64 au plus).
3. Absente, elle est calculée par `NovaDepthService`. Le modèle n’est pas chargé sous 350 Mio disponibles.
4. Deux coupures (Otsu à trois classes) donnent le plan de chaque point du maillage. Une carte plate ou sans
   séparation utile laisse la carte immobile.
5. Les deux cartes suivantes sont calculées d’avance.
6. Le focus part, une fenêtre couvre l’accueil ou NOVA quitte l’écran : le mouvement s’arrête, le processus est lâché.

## Quand rien ne bouge

Animations réduites ou désactivées, effets en mode Économique (`FxLevel.ESSENTIAL`), réglage « Relief de la carte
sélectionnée » coupé (Réglages, Accueil et reprises), carte du raccourci NBA Extra, build sans le modèle. Le niveau
Équilibré suffit : c’est un réglage choisi par le foyer, et la TCL, qui montre une image lente sur dix-huit pendant la
navigation, n’atteindrait jamais le niveau Spatial en mode automatique.

Trois échecs de suite du processus (arrêt, silence ou calcul impossible) arrêtent les essais jusqu’au prochain démarrage de NOVA.

## Mesuré sur la TCL 65C89L (8 décembre 2026, commit 644587c)

Même parcours avant et après : cinq cartes à droite, cinq à gauche (2,5 s sur chacune), puis 10 s sur une carte. Une
campagne de chaque, deux après installation (cartes à calculer, puis en cache).

| Mesure | Avant | Avec relief |
| --- | --- | --- |
| Images en retard en naviguant | 18 sur 1628 (1,11 %) | 12 sur 1674 (0,72 %), puis 12 sur 1690 (0,71 %) |
| 95e centile d’une image en naviguant | 32 ms | 31 ms |
| Images en retard, 10 s sur une carte | 0 sur 614 | 0 sur 612, puis 1 sur 611 |
| Images dessinées en 10 s | 614 | 612 et 611 : l’accueil dessinait déjà à 60 par seconde |

- Le processus `:depth` démarre à la première carte à calculer, occupe 115 Mio de RSS (PSS non relevé), puis
  disparaît après son délai d’inactivité. Au second passage il n’a pas été relancé.
- `MemAvailable` entre 604 et 704 Mio avant comme après. Le PSS de NOVA n’est pas comparable : l’ancien processus,
  ancien, avait 55 Mio en échange, le neuf n’en a presque pas.
- Carte déjà en cache : le mouvement commence environ 1 s après la dernière touche (enregistrement d’écran). Premier
  calcul : environ 2 s attendues d’après le journal et le banc, non chronométrées.
- Sur trois affiches enregistrées, le premier plan glisse d’environ 18 pixels sur 1080 lignes ; ni déchirure ni visage
  déformé aux deux extrémités du balancement. Trois affiches ne disent rien des autres.
- Aucun plantage.

## Pas encore établi

Délai du premier calcul, PSS et crête de `:depth`, une soirée d’usage réel, les affiches dont le titre est dans
l’image, et le comportement quand la mémoire manque. Voir [la faisabilité](NOVA_LIVING_SCENE_FEASIBILITY.md). Le fond
plein écran n’a pas ce relief.

## Code

`NovaDepthPlanes.kt` (calcul pur), `NovaDepth.kt` (cache, processus), `NovaRelief.kt` (vue et carte),
`accel/DepthService.kt`. Tests : `NovaReliefTest`, `NovaReliefHomeTest`.
