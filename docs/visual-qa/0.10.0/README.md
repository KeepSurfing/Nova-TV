# Galerie et contrôle visuel NOVA TV 0.10.0

Toutes les images sont des **rendus hors écran** des Views Android sur l’hôte (Robolectric, graphismes natifs), avec des données de démonstration fictives. **Aucune ne vient du téléviseur.** Un rendu en 3 840 × 2 160 montre que la mise en page suit la taille de la fenêtre ; il ne prouve pas que le TCL affiche une interface UHD native. L’heure de l’en-tête et les horaires sont ceux de l’horloge de test. Elles sont produites par `NovaZapVisualTest` (`app/build/reports/nova-zap`) ; celles de cette page sont en 1080p.

| Parcours | Images |
| --- | --- |
| Avant, pendant, après (accueil en mode cinéma) | [Avant](00-home-before.webp) · [Rangée, première chaîne](01-over-home-first.webp) · [Focus rendu](06-restored.webp) |
| Position dans la rangée | [Milieu](02-middle.webp) · [Après un saut de cinq](03-after-jump.webp) · [Dernière](04-last.webp) · [Butée](05-boundary.webp) |
| Par-dessus les autres pages | [NBA](07-over-nba.webp) · [Aujourd’hui](08-over-today.webp) |
| Programmes | [Sans information](09-no-listings.webp) · [Affichage compact](10-compact.webp) |
| Logos | [Blanc sur fond sombre (M6)](16-white-logo.webp) · [Lettrage sur plaque sombre (Paris Première)](17-dark-logo.webp) |
| Touche maintenue | [0,6 s](18-held-1.webp) · [1,4 s](18-held-2.webp) · [2,4 s](18-held-3.webp) · [Relâchée](18-held-released.webp) |
| Mode circulaire | [Première chaîne](11-circular-first.webp) · [Après un tour vers la gauche](12-circular-turned.webp) |
| Pavé et réglages | [Pavé ouvert depuis la rangée](13-keypad.webp) · [Retour à la rangée](14-back-from-keypad.webp) · [Réglages](15-settings.webp) |
| Quatre tailles (720p, 1080p, 1440p, 2160p) | [Première carte](sizes-first.webp) · [Dernière carte](sizes-last.webp) · [Aujourd’hui](sizes-today.webp) · [Focus rendu](sizes-restored.webp) |

## Examen

Les images ont été produites aux quatre tailles et une sélection de chaque taille relue. Constats : une seule rangée, environ six cartes, première et dernière cartes entières, carte ciblée agrandie avec contour et lueur, panneau stable d’une chaîne à l’autre, mention nette des informations absentes, page d’origine visible dans la moitié haute et retrouvée à l’identique après **Retour** (mode cinéma et focus compris).

### Défauts trouvés par ces captures et corrigés

1. Voile trop faible : les affiches de l’accueil concurrençaient le texte des programmes. Dégradé renforcé.
2. En 2160p, lueur rectangulaire à bords nets derrière la carte ciblée : une taille en pixels était passée en unités de référence.
3. Sur l’accueil sans reprise ciblée, le titre « Continuer à regarder » se superposait au nom de la chaîne. Tache sombre diffuse ajoutée derrière cette ligne.

### Constaté ensuite sur le TCL (0.10.1)

L’application et la position de la chaîne, à droite, tombaient sur le bandeau blanc « Nouvelle saison » d’une affiche de l’accueil. La 0.10.1 ajoute une tache sombre diffuse à cet endroit. Les images de cette page sont celles de la 0.10.0 ; les rendus de la 0.10.1 ont été relus et n’en diffèrent que par cette tache.

### Réserves

- Les textes de la page restent faiblement perceptibles derrière le panneau, surtout sur Aujourd’hui et NBA. La lisibilité à distance se juge sur la dalle.
- Les lettrages sombres de certains logos (L’Équipe « la chaîne », Paris Première) restent peu contrastés. C’est le fond de logo de NOVA, réglable par chaîne (**Fond du logo**).
- Le canevas logiciel de l’hôte n’applique pas le découpage par contour : certains coins paraissent carrés.
- **Les animations ne sont pas validées.** Les images intermédiaires de l’ouverture et de la fermeture produites par l’hôte ne montrent pas les états transitoires ; la série « touche maintenue » montre des positions successives, pas la fluidité.
- Aucune image par-dessus un direct ou une autre application : NOVA ne le fait pas.
