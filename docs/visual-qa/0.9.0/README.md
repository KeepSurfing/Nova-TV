# Galerie NOVA TV 0.9.0

Toutes les images sont des **rendus hors écran** des Views Android sur l’hôte (Robolectric, graphismes natifs), avec des données de démonstration fictives ou des réponses fabriquées pour les tests. Aucune ne vient du téléviseur. Un rendu en 3 840 × 2 160 montre que la mise en page suit la taille de la fenêtre ; il ne prouve pas que le TCL affiche une interface UHD native. L’heure « 01:00 » de l’en-tête est celle de l’horloge de test.

| Parcours | Images |
| --- | --- |
| Accueil neutre | [Matin](welcome-morning.webp) · [Après-midi](welcome-afternoon.webp) · [Soir](welcome-evening.webp) · [Rangée visible](01-home-welcome.webp) |
| Reprises | [Mode cinéma](02-home-cinema.webp) · [Dernière carte](03-home-last-card.webp) · [Retour à la première, entière](04-home-first-card-again.webp) |
| Favoris et menu | [Favorite ciblée](05-home-favorite.webp) · [Lueur](glow.webp) · [Engrenage](header-gear.webp) · [Réglages](12-settings.webp) |
| NBA | [Terrain corrigé](06-nba.webp) · [Visuel NBA Extra](nba-extra-card.webp) |
| Aujourd’hui | [Vue d’ensemble](07-today.webp) · [Météo désactivée](today-off.webp) · [Données anciennes](today-stale.webp) |
| Match | [Vue partagée](08-match.webp) · [Seconde équipe](09-match-second-team.webp) · [Détail](10-match-extended.webp) · [Équipes](11-match-teams.webp) · [Fin de banc](night-bench.webp) · [En direct](night-live.webp) |
| Ouverture du panneau | [Six instants](reveal.webp) : décalage −362, −173, −53 puis 0 px |
| États | [Accord demandé](night-consent.webp) · [Chargement](night-loading.webp) · [Source indisponible](night-failed.webp) · [Nuit sans match](night-empty.webp) |
| Quatre tailles (720p, 1080p, 1440p, 2160p) | [Accueil](sizes-home.webp) · [Aujourd’hui](sizes-today.webp) · [Match](sizes-match.webp) |

## Examen

Les douze écrans de `NovaVisualQaTest` ont été produits aux quatre tailles et examinés en planches. Alignements, découpes, contraste et contour de focus sont cohérents d’une taille à l’autre. La neuvième heure et la sixième carte de résultat dépassent volontairement à droite pour signaler le défilement ; elles sont entières une fois ciblées.

**Défaut trouvé par ces captures et corrigé.** Pendant son glissement, le panneau des statistiques se dessinait par-dessus la liste des résultats. Il sort désormais de derrière la liste ; un test au pixel le vérifie.

**Limites.** Le canevas logiciel de l’hôte n’applique pas le découpage par contour : certains coins paraissent carrés. La lisibilité à distance, la lueur sur la dalle, les logos réels et les animations en mouvement restent à juger sur le téléviseur.
