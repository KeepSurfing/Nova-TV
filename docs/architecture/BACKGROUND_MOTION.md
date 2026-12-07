# Mouvement des arrière-plans (0.13.1)

Deux choix du foyer dans **Réglages → Apparence → Animation des arrière-plans**, qui se cumulent :

- **Mouvement de l’image**, un curseur à trois positions : **Pas d’animation**, **Drift**, **Zoom**. C’est l’effet qui suit l’arrivée d’une image. Clé `bg_motion` (`NONE`, `CINEMATIC_DRIFT`, `CINEMATIC_ZOOM`).
- **Transition directionnelle**, un interrupteur. C’est la façon dont l’image arrive. Clé `bg_slide`.

Au-dessus, un aperçu de 480 × 270 joue exactement ces choix sur la dernière image vue sur l’accueil (le fond neutre s’il n’y en a pas encore), avec le même assombrissement et le même effet cinéma : l’image arrive, puis bouge. Il se rejoue quand une des deux lignes prend le focus et à chaque changement du curseur.

Rien n’est actif tant que le foyer n’a rien choisi. L’ancienne valeur `bg_motion=DIRECTIONAL_TRANSITION` de la 0.13.0 devient « Pas d’animation » avec l’interrupteur activé. Aucune des deux clés n’entre dans le transfert des réglages, comme les autres réglages du fond de l’accueil. Le choix s’applique au prochain focus sur une carte de reprise, sans redémarrage.

## Les effets

| Choix | Comportement | Valeurs |
|---|---|---|
| Pas d’animation | Fond fixe après son arrivée. Le fondu entre deux images existant reste. | — |
| Zoom | Après l’arrivée et 500 ms de focus stable, un seul zoom lent, sans retour ni boucle, qui garde sa position finale. | échelle 1,00 → 1,07 (moins si l’image manque de détail), 15 s, courbe (0,45 ; 0 ; 0,55 ; 1), ancre à 62 % de la largeur et 45 % de la hauteur |
| Drift | Un seul trajet qui joint zoom et déplacement, **parti de l’image telle qu’elle est affichée**. Quatre trajectoires douces, choisies par l’identité de l’image. | échelle 1,00 → 1,08, déplacement de l’ancre au plus 2 % de la largeur et 1 % de la hauteur, 16,5 s, attente 500 ms |
| Transition directionnelle (cumulable) | À chaque changement de carte avec un sens horizontal : la nouvelle image entre du côté vers lequel le carrousel va, l’ancienne part de l’autre côté en s’estompant. Elle finit au repos, là où le Drift ou le Zoom commencent. | 220 ms, déplacement 2 % de la largeur, surcouverture jusqu’à ×1,04 (au plus ×1,1) qui revient à ×1,00 |

Sans sens horizontal (focus venu d’ailleurs, restauration, saut sans carte précédente) le fondu neutre de 280 ms s’applique : aucun sens n’est inventé.

La transition ne dépend plus de ce que l’image précédente soit encore là :

- Image pas encore chargée, transition activée : l’image à l’écran **reste jusqu’à 1 s** (le titre, lui, change tout de suite), puis la transition va directement de l’une à l’autre. Au-delà, l’ancienne part vers le fond neutre et la nouvelle entre quand elle arrive. Des appuis rapides ne rallongent pas ce délai. Sans transition, le comportement d’avant est gardé : fondu vers le fond, puis fondu de la nouvelle image.
- Plusieurs sources pour un même titre : une source plus grande reçue pendant l’arrivée **prend la place** de la première sans interrompre la transition (`NovaBackdrop.sharpen`) ; reçue ensuite, elle se fond sur elle, sans nouveau glissement.
- Image en portrait (« fit ») : elle glisse latéralement sans être agrandie.
- Deux images très grandes (plus de 32 Mio à elles deux) : l’ancienne est rendue tout de suite, la nouvelle arrive quand même avec sa transition.

**Le « flash sans transition » sur une série précise, constaté sur le TCL le 7 décembre 2026.** Au premier passage, son image n’est pas prête : elle arrive environ 0,5 s après la touche, alors que les autres sont déjà en mémoire. En 0.13.0, l’image précédente s’effaçait pendant ce temps, puis la nouvelle apparaissait sur le fond neutre sans glisser. Le délai d’attente ci-dessus corrige ce cas. Pourquoi cette image-là n’est pas préchargée à temps n’est pas établi (une piste non vérifiée : elle sort du cache mémoire et le préchargement ne la redemande pas).

Un second défaut, trouvé à la lecture du code et reproduit en test hôte, est aussi corrigé : une source plus grande reçue aussitôt après la première rendait l’image affichée transparente d’un coup.

## Géométrie

La caméra est une pose `(échelle, x, y)` écrite autour de l’origine de la vue. Une image qui couvre la vue (`backdropGeometry`) la couvre encore pour toute pose dont l’échelle est au moins 1 et dont la translation reste dans les limites de `BackgroundMotion.limits`. Ces limites sont linéaires : toute pose intermédiaire entre deux poses valides reste valide. Chaque plan est calculé avec la taille réelle de l’image et de la vue, jamais avec un facteur fixe, et la pose est de nouveau bornée au moment du dessin. Une image « fit » (portrait) n’a ni zoom ni dérive ; seule la transition la déplace de côté.

## Qualité d’image

L’image n’est jamais dessinée à plus de 1,5 fois sa taille décodée. Au-delà, l’échelle finale est réduite, ou le mouvement n’a pas lieu (image statique). Aucune mise à l’échelle artificielle, aucune copie 4K supplémentaire, aucun tampon par image : la caméra change la matrice de dessin d’une image déjà décodée. Les dégradés, textes, cartes et le verre NOVA sont d’autres vues et ne bougent pas.

## Ancre

Aucune métadonnée de point focal n’existe dans le dépôt. L’ancre est donc prudente : à droite du centre, loin du titre qui occupe la gauche de l’accueil. Aucune IA.

## Cycle de vie

- Le mouvement ne démarre que si la page d’accueil est affichée, une carte de reprise a le focus, l’image est présente, la fenêtre a le focus et aucun menu ni zapping ne couvre l’écran.
- Un nouveau focus annule le délai et le mouvement en cours ; une réponse d’image périmée est ignorée (génération, identité de la carte) ; l’image qui part continue de là où elle était, même au milieu d’un glissement.
- Le mouvement s’arrête, image en place, quand une porte se ferme (menu, zapping), quand la page est quittée ou rendue, et attend derrière une autre fenêtre (mise en veille, application externe) pour reprendre au retour.
- Hors carte (barre, applications favorites, autre onglet) l’image est remplacée par le fond neutre existant.
- Mouvement réduit (réglage NOVA ou Android) ou niveau d’effets Économique : le mouvement et la transition sont suspendus, aperçu compris ; les choix du foyer restent enregistrés.
- Fin de mouvement : plus aucune demande d’image. Le zoom et la dérive s’arrêtent à leur fin, le glissement à ses 220 ms.

## Tests hôte

Voir [TESTING.md](../TESTING.md). Ils vérifient la géométrie à chaque fraction du trajet pour sept formats d’image, la persistance du choix, l’absence de travail en mode statique, l’annulation, le focus rapide, l’inversion et le nettoyage.

## Mesures sur le TCL 65C89L (0.13.0, quatre modes exclusifs)

Ces mesures datent de l’interface précédente. La 0.13.1 n’a pas été mesurée sur le téléviseur, en particulier le cumul d’une transition et d’un mouvement.

Faites le 6 décembre 2026 sur le TCL 65C89L (192.168.1.243), build 0.13.0 versionCode 31, **touches injectées par ADB, pas la télécommande RC933B**. Réglages de la TV : Qualité graphique « Qualité », Qualité des effets visuels « Immersive », densité Cinéma, assombrissement Prononcé. Source : `dumpsys gfxinfo dev.novatv.launcher` remis à zéro avant chaque série, `dumpsys meminfo`, `top`.

Série : huit fois DROITE puis GAUCHE (une touche par appel ADB, environ 0,8 s d’écart, soit 16 déplacements de focus dans « Continuer à regarder »), après 22 s de repos sur l’accueil pour laisser finir un zoom éventuel.

| Mode | Images | En retard (gfxinfo) | Temps d’image p50 / p90 / p99 | PSS totale | Mémoire graphique |
|---|---|---|---|---|---|
| Désactivée | 288 | 16 (5,56 %) | 31 / 31 / 31 ms | 296 Mio | 97 Mio |
| Zoom cinématographique | 987 | 17 (1,72 %) | 28 / 31 / 31 ms | 307 Mio | 107 Mio |
| Cinematic Drift | 934 | 17 (1,82 %) | 28 / 31 / 31 ms | 297 Mio | 107 Mio |
| Transition directionnelle | 272 | 16 (5,88 %) | 31 / 31 / 32 ms | 309 Mio | 103 Mio |

Lecture, sans extrapolation :

- Le nombre absolu d’images en retard est le même (16 à 17) dans les quatre modes. Le pourcentage baisse en Zoom et en Drift parce que le mouvement ajoute environ 650 images régulières, pas parce que l’interface serait plus fluide. La cible de moins de 5 % d’images lentes est atteinte en Zoom et en Drift et dépassée en Désactivée et en Directionnelle (5,6 à 5,9 %) : ce taux est dû aux changements de focus eux-mêmes, qui existent sans le mouvement.
- Le temps d’image médian est de 31 ms en Désactivée et de 28 ms en mouvement : le mouvement ne rend pas l’image plus chère. Le temps d’image reste supérieur à 16,7 ms sur cet appareil et ce niveau d’effets, y compris sans mouvement.
- Le temps GPU par image n’est exploitable qu’en mouvement (50e centile 24 ms) ; les autres centiles GPU de gfxinfo (4 950 ms) sont des valeurs sentinelles, pas des mesures.
- **Au repos après la fin du mouvement : 0 image en 5 s**, en Désactivée, en Zoom (3 relevés de 5 s : 355, 312, 237 images pendant les 15 s du zoom, puis 0 après 20 s) et en Drift. Aucune image n’est demandée une fois le mouvement terminé.
- Pendant un Drift en cours, `top` (fenêtre de 5 s) donne 32,6 % d’un cœur pour le processus NOVA. Ce chiffre n’a pas été relevé pour les trois autres modes.
- PSS : un premier relevé du Drift a donné 403 Mio, après des lancements d’applications de fournisseurs. Un second relevé, dans les mêmes conditions que les trois autres, a donné 297 Mio. La PSS varie de plus de 100 Mio selon l’historique du processus ; la différence entre modes (296 à 309 Mio) est dans ce bruit et n’est pas une mesure du coût des modes. Le processus n’a pas pu être arrêté de force (règle du projet), donc pas de relevé à froid par mode.
- Sur la barre d’onglets, le fond redevient le mur neutre et animé (126 images en 4 s, soit le mur à rubans existant) ; ce n’est pas le mouvement de la caméra.

## Limites connues

- L’aperçu est petit : le glissement de 2 % y est d’une dizaine de pixels.
- Les points de repère focaux n’existent pas : l’ancre ne s’adapte pas à l’image.
- Les mouvements ne sont pas pris en compte par le Quality Lab.
- Robolectric accélère les animations : seul le résultat final et les états sont testés sur l’hôte.

## À vérifier sur le téléviseur (0.13.1)

Essais du 7 décembre 2026, **touches injectées par ADB, pas la télécommande RC933B**, jugés sur des captures et un enregistrement d’écran découpé image par image.

| Point | État |
|---|---|
| Carte dont la source 4K est la plus lente à décoder : transition directe, sans écran sombre | PASS (ADB), écran sombre puis apparition sèche ensuite signalés par le foyer à la télécommande, **puis plus reproduits le même jour ; cause inconnue, aucun correctif** |
| Drift après transition : aucun saut entre deux images, mouvement progressif | PASS (ADB), à confirmer à l’œil |
| Zoom après transition | NON TESTÉ sur la TV (tests hôte) |
| Curseur et interrupteur ; aperçu et les deux lignes visibles ensemble en descendant avec les flèches | PASS (ADB) ; changement du curseur NON TESTÉ sur la TV |
| Ancien choix « Transition directionnelle » repris après mise à jour | NON TESTÉ sur la TV (le réglage était sur Drift) |

## Procédure d’acceptation de la 0.13.0 sur le téléviseur

Tous les essais ci-dessous ont été faits avec des touches injectées par ADB et jugés sur des captures d’écran et des compteurs `gfxinfo`. **Aucun n’a été fait avec la télécommande RC933B**, et aucun jugement de fluidité à l’œil n’a été porté : à refaire par le foyer.

| # | Point | État |
|---|---|---|
| 1–4 | Désactivée : défaut, ligne « ● Sélectionné », image fixe, 0 image au repos | PASS (ADB) ; aucune translation ni échelle non mesurée au pixel |
| 5–11 | Zoom : démarre après stabilisation, agrandit l’image sans bord noir visible, 15 s puis plus aucune image, relance à chaque nouvelle illustration | PASS (ADB) sur captures et compteurs ; lenteur et naturel à juger à l’œil |
| 12–18 | Drift : mouvement actif ~16,5 s puis 0 image ; cadrage sans bord noir visible | PASS (ADB) ; naturel des trajectoires non jugé, une seule série d’illustrations vue |
| 19–27 | Directionnelle : capture en plein glissement montrant l’image entrante qui recouvre la précédente, sans bord noir ; 0,8 s d’écart seulement | PARTIEL : droite et gauche vus une fois chacun ; pas de test d’appuis rapides ni d’inversion en cours de glissement sur la TV |
| 28 | Barre d’onglets : fond neutre, mouvement arrêté | PASS (ADB) |
| 29–30 | Favoris, NOVA Zapping, changement d’onglet | NON TESTÉ |
| 31 | Lancer une application de fournisseur et revenir : avec le build corrigé (d4ca5a8, APK `NOVA-TV-0.13.0-motion2-release.apk`), l'image revient au repos, le zoom redémarre (411 images dans les 4 premières secondes), se termine, puis 0 image au repos. Avant la correction, l'image restait fixe après le retour | PASS (ADB, Zoom) ; Drift et Directionnelle non refaits |
| 32 | Persistance du choix : le mode choisi reste coché en quittant et rouvrant les Réglages, et au retour d’une application | PASS (ADB) ; redémarrage complet du processus BLOCKED (arrêt forcé interdit) |
| 33–36 | CPU, mémoire, temps d’image des quatre modes | Mesuré, voir ci-dessus ; CPU relevé pour le Drift seulement |
| 37 | Rien ne bouge hors accueil et au repos | PASS pour 0 image au repos ; autres pages NON TESTÉ |
| 38–40 | Régressions diverses (rognage du carrousel, etc.) | NON TESTÉ |
| — | Carrousel : le focus reste à la première place et les cartes glissent (18 images pour une pression) | PASS (ADB) |

Incident pendant l’essai : une séquence de touches mal ciblée a désactivé « Afficher la date » dans Réglages → Horloge, puis des OK sur l’accueil ont lancé Canal+ et Prime Video (sans choisir de profil). La date a été réactivée et vérifiée ; le mode d’animation a été remis sur Désactivée (défaut).
