# Contrôle visuel 0.12.0

Rendus hors écran (Robolectric, données fictives), pas des captures du téléviseur : aucune capture de la 0.12.0 n’a été prise sur le TCL.

- `nba-reveal-sequence.webp` : les résultats NBA puis cinq instants de l’ouverture des statistiques, qui sortent de la ligne choisie (de gauche à droite et de haut en bas : aperçu, quatre instants de la transition, état final). Les instants sont choisis par l’opacité du panneau dans le test `NovaVisualQaTest` ; `reveal.txt` donne le décalage et l’opacité de chacun. Ce n’est pas une mesure de durée.
- `1080p-08-match.webp` : panneaux NBA en verre Standard.
- `topshelf-focused-favorite.webp` : étagère sur le favori Netflix de démonstration, 200 ms après le focus.
- `1080p-12-settings.webp` : réglages, avec le nouvel interrupteur du contenu contextuel.
- `lab-*.webp` : les huit onglets de NOVA Quality Lab dans l’émulation Robolectric (aucun décodeur ni Widevine n’y existe : « aucun décodeur » et « indisponible » sont attendus ici, pas sur le téléviseur).
- `1080p-05-home-favorite.webp` : l’accueil, focus sur un favori, étagère désactivée.
