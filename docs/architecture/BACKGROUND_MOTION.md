# Mouvement des arrière-plans (0.13.0)

Quatre modes exclusifs, au choix du foyer dans **Réglages → Apparence → Animation des arrière-plans**. Le mode est `NONE` tant que le foyer n’a rien choisi : les installations existantes gardent leur apparence. La clé est `bg_motion` (valeurs `NONE`, `CINEMATIC_ZOOM`, `CINEMATIC_DRIFT`, `DIRECTIONAL_TRANSITION`) ; elle n’entre pas dans le transfert des réglages, comme les autres réglages du fond de l’accueil. Le choix s’applique au prochain focus sur une carte de reprise, sans redémarrage.

## Les modes

| Mode | Réglage | Comportement | Valeurs |
|---|---|---|---|
| `NONE` | Désactivée | Fond fixe. Aucun mouvement, aucune demande d’image. Le fondu entre deux images existant reste. | — |
| `CINEMATIC_ZOOM` | Zoom cinématographique | Après le fondu et 500 ms de focus stable, un seul zoom lent, sans retour ni boucle, qui garde sa position finale. | échelle 1,00 → 1,07 (moins si l’image manque de détail), 15 s, courbe (0,45 ; 0 ; 0,55 ; 1), ancre à 62 % de la largeur et 45 % de la hauteur |
| `CINEMATIC_DRIFT` | Cinematic Drift | Un seul trajet qui joint zoom et déplacement. Quatre trajectoires douces, choisies par l’identité de l’image : la même image dérive toujours de la même façon. | échelle 1,02 → 1,08, déplacement de l’ancre au plus 2 % de la largeur et 1 % de la hauteur, 16,5 s, attente 500 ms |
| `DIRECTIONAL_TRANSITION` | Transition directionnelle | À chaque changement de carte avec un sens horizontal : la nouvelle image entre du côté vers lequel le carrousel va, l’ancienne part de l’autre côté en s’estompant. Rien ne bouge ensuite. | 220 ms, déplacement 2 % de la largeur, surcouverture jusqu’à ×1,04 (au plus ×1,1) qui revient à ×1,00 |

Sans sens horizontal (focus venu d’ailleurs, restauration, saut sans carte précédente) le fondu neutre de 280 ms s’applique : aucun sens n’est inventé.

## Géométrie

La caméra est une pose `(échelle, x, y)` écrite autour de l’origine de la vue. Une image qui couvre la vue (`backdropGeometry`) la couvre encore pour toute pose dont l’échelle est au moins 1 et dont la translation reste dans les limites de `BackgroundMotion.limits`. Ces limites sont linéaires : toute pose intermédiaire entre deux poses valides reste valide. Chaque plan est calculé avec la taille réelle de l’image et de la vue, jamais avec un facteur fixe, et la pose est de nouveau bornée au moment du dessin. Une image « fit » (portrait) ne bouge pas.

## Qualité d’image

L’image n’est jamais dessinée à plus de 1,5 fois sa taille décodée. Au-delà, l’échelle finale est réduite, ou le mouvement n’a pas lieu (image statique). Aucune mise à l’échelle artificielle, aucune copie 4K supplémentaire, aucun tampon par image : la caméra change la matrice de dessin d’une image déjà décodée. Les dégradés, textes, cartes et le verre NOVA sont d’autres vues et ne bougent pas.

## Ancre

Aucune métadonnée de point focal n’existe dans le dépôt. L’ancre est donc prudente : à droite du centre, loin du titre qui occupe la gauche de l’accueil. Aucune IA.

## Cycle de vie

- Le mouvement ne démarre que si la page d’accueil est affichée, une carte de reprise a le focus, l’image est présente, la fenêtre a le focus et aucun menu ni zapping ne couvre l’écran.
- Un nouveau focus annule le délai et le mouvement en cours ; une réponse d’image périmée est ignorée (génération, identité de la carte) ; l’image qui part continue de là où elle était, même au milieu d’un glissement.
- Le mouvement s’arrête, image en place, quand une porte se ferme (menu, zapping), quand la page est quittée ou rendue, et attend derrière une autre fenêtre (mise en veille, application externe) pour reprendre au retour.
- Hors carte (barre, applications favorites, autre onglet) l’image est remplacée par le fond neutre existant.
- Mouvement réduit (réglage NOVA ou Android) ou niveau d’effets Économique : le mouvement est suspendu, le choix du foyer reste enregistré.
- Fin de mouvement : plus aucune demande d’image. Le zoom et la dérive s’arrêtent à leur fin, le glissement à ses 220 ms.

## Tests hôte

Voir [TESTING.md](../TESTING.md). Ils vérifient la géométrie à chaque fraction du trajet pour sept formats d’image, la persistance du choix, l’absence de travail en mode statique, l’annulation, le focus rapide, l’inversion et le nettoyage.

## Mesures sur le TCL 65C89L

**Non faites.** Le téléviseur était utilisé pendant cette étape. Aucune valeur de temps d’image, de processeur ou de mémoire n’est donc annoncée, et la cible de moins de 5 % d’images lentes n’est pas vérifiée. À mesurer avec la procédure de [TCL_0120_VALIDATION.md](../TCL_0120_VALIDATION.md) pour chacun des quatre modes.

## Limites connues

- Pas d’aperçu intégré aux réglages.
- Les points de repère focaux n’existent pas : l’ancre ne s’adapte pas à l’image.
- Les mouvements ne sont pas pris en compte par le Quality Lab.
- Robolectric accélère les animations : seul le résultat final et les états sont testés sur l’hôte.

## Procédure d’acceptation sur le téléviseur (tout NON TESTÉ)

Distinguer la télécommande RC933B et les touches injectées par ADB.

| # | Point | État |
|---|---|---|
| 1–4 | Désactivée : fixe, aucune translation ni échelle, fondu seul | NON TESTÉ |
| 5–11 | Zoom : démarre après stabilisation, lent, sans bord noir, s’arrête, changement de série pendant le zoom | NON TESTÉ |
| 12–18 | Drift : zoom et déplacement, naturel, plusieurs illustrations, cadrage, bords, arrêt | NON TESTÉ |
| 19–27 | Directionnelle : droite, gauche, rapide, inversion, image finale juste, image fixe ensuite | NON TESTÉ |
| 28–40 | Régressions : barre, favoris, zapping, onglets, Netflix/Prime, redémarrage, persistance, CPU/mémoire/temps d’image des quatre modes, rognage du carrousel, rien ne bouge hors accueil | NON TESTÉ |
| — | Carrousel : le focus reste à la première place et les cartes glissent | NON TESTÉ |
