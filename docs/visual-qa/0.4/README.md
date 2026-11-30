# NOVA TV 0.4.0 · galerie de validation

![De la source au lanceur](comparaison.webp)

Sur la source originale, le haut de la parabole, le soleil et le sol sont visibles. En 0.3, la parabole sort par le haut, et le terrain disparaît sous la rangée. Sur le rendu brut 0.4, on retrouve tous ces repères. Avec le réglage équilibré, la texture du sol reste visible derrière le dock. La planche est une vue réduite pour comparaison. Les liens donnent les images aux dimensions de chaque rendu.

| Étape | Image |
| --- | --- |
| Source de démonstration Méridien, 1 599 × 900 | [Original WebP](../../../app/src/debug/res/drawable-nodpi/nova_meridian.webp) |
| Illustration réellement dessinée dans la carte, 570 × 320 | [Carte](v4-card-art.webp) |
| Accueil 0.3, 1 920 × 1 080 | [Version précédente](../0.3/home.webp) |
| Fenêtre 0.4, illustration seule | [Sans dégradés ni interface](v4-raw-layer.webp) |
| Illustration avec les deux dégradés | [Fond équilibré](v4-composited-layer.webp) |
| Composition finale de l’accueil | [Équilibré](v4-balanced.webp) · [Rendu natif 3 840 × 2 160](home-3840x2160.webp) |

## Focus, lisibilité et géométrie

| Cas | Rendus |
| --- | --- |
| Réglages | [Thème et Apparence](settings.webp) |
| Intensité sur le même paysage | [Léger](v4-light.webp) · [Équilibré](v4-balanced.webp) · [Prononcé](v4-strong.webp) |
| Sélection et absence d’illustration | [Carte sombre sélectionnée](focus-2.webp) · [Affiche portrait](v4-portrait-home.webp) · [Image absente](missing.webp) |
| Retour au paysage neutre | [Dock](dock-0.webp) · [Navigation](v4-nav-neutral.webp) |
| Mire 16:9, coins, axes et centre | [Source](v4-calibration-source.webp) · [Carte](v4-calibration-card.webp) |
| Mires dessinées directement aux dimensions indiquées | [1 280 × 720](v4-calibration-1280x720.webp) · [1 920 × 1 080](v4-calibration-1920x1080.webp) · [2 560 × 1 440](v4-calibration-2560x1440.webp) · [3 840 × 2 160](v4-calibration-3840x2160.webp) |

Les images de l’accueil, les publications de streaming et le portrait sont des données de test locales. Les résolutions proviennent de surfaces Android créées à la taille demandée. Le dessin de la source Méridien diffère d’un pixel de largeur du format 1 600 × 900. La mire possède exactement les proportions 16:9 et teste la conservation intégrale du cadre.

## NBA et diagnostics

| Cas | Rendus et origine |
| --- | --- |
| beIN SPORTS 1 via CANAL+ | [Match](nba-automatic.webp) · [Fiche](nba-automatic-details.webp), calendrier public TV Sports et réponse ESPN enregistrés |
| Prime inclus, match de Paris du 14 janvier | [Calendrier](v4-prime.webp) · [Fiche](v4-prime-details.webp), attribution nationale dans la réponse ESPN et règle du lot mondial |
| Diffuseur non identifié, abonnement League Pass requis | [Fiche](nba-unknown.webp), événement ESPN et règle France |
| Deux services disponibles, avant-match | [Choix](nba-broadcasters.webp) · [Détails à venir](nba-details.webp), simulations contrôlées |
| Diagnostics sur les Views Android | [Lecture](v4-diag-play.webp) · [Sources](diag-watch.webp) · [Cadrage](v4-geometry.webp) · [NBA sur réponses enregistrées](v4-diag-nba.webp) |

Les captures décrivent le comportement de l’application sur l’hôte. Les destinations des diffuseurs, le choix de profil et le rendu sur dalle font partie du protocole physique RED et TCL.
