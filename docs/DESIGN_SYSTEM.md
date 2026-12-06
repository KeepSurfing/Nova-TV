# Cinematic Obsidian

## Mouvement, verre et profondeur (0.12.0)

| Rôle | Plage | Valeur par défaut | Usage |
| --- | --- | --- | --- |
| FEEDBACK | 80–120 ms | 100 | fondu de texte de Zapping |
| EMPHASIS | 100–150 ms | 150 | focus d’une carte ou d’une pastille, lueur |
| TAB_SWIPE | 160–200 ms | 180 | glissement de page, fermeture de Zapping |
| GLASS | 180–220 ms | 200 | ouverture et fermeture des panneaux |
| SHARED | 220–300 ms | 260 | élément partagé, fond du héros |

Un test (`NovaMotionTest`) vérifie que chaque durée utilisée reste dans la plage de son rôle. Les valeurs sont celles d’avant, sauf la mise en valeur (160 → 150 ms) ; **elles ne sont pas réglées sur la dalle du TCL**.

**Verre.** Fumée bleu nuit : haut (32, 45, 66), bas (13, 19, 31), translucidité Light 0xB0, Standard 0xCC, Deep 0xEC. Un test vérifie que le texte perle garde un contraste d’au moins 4,5:1 sur un fond blanc. Essential : une couleur plate ; Balanced : dégradé et liseré ; Spatial : lumière du haut en plus. Pas de flou, pas de capture d’écran.

**Profondeur.** Essential : pas d’ombre portée, échelle appliquée sans animation. Balanced : comme avant (5 px). Spatial : 8 px et reflet doux sur la carte ciblée, fond neutre qui penche de 14 px au plus.

**Étagère.** Sur une application favorite, le héros montre le fournisseur et le type (REPRISE, ÉPISODE SUIVANT, NOUVEL ÉPISODE), le titre, le sous-titre, la provenance (« Publié par … » ou « Observé sur ce téléviseur ») et l’action. Sans contenu publié, l’accueil de bienvenue reste.

## Fond d’écran animé (0.11.1)

Les rubans des fonds Classique et Aurore ondulent lentement (quelques pixels par seconde) sur l’accueil seulement ; Horizon reste fixe. La toile part du fond fixe, ses bords glissent sans découvrir la fenêtre, et l’image d’un contenu n’est jamais déplacée. Le mouvement se fige pendant l’usage de la télécommande, sous une surcouche, et avec les animations réduites ou l’interrupteur « Fond d’écran animé ».

## Réglages en deux colonnes (0.11.0)

Catégories de 468 × 76 à gauche ; un repère ambre marque celle dont le panneau est affiché. Panneau de 1272 de large : titre, phrase d’explication, rangées de 1200 dont le texte explicatif tient sous le nom, ligne d’aide des touches en bas. Trois contrôles : interrupteur ambre, choix en segments (segment retenu clair), curseur à crans. Sur un curseur ou un choix, Gauche et Droite changent la valeur ; une touche maintenue depuis la catégorie ne la change pas. La durée et le nombre de reprises conservées ne s’appliquent qu’avec OK, car les réduire efface des titres. Les confirmations ne restent que pour ce qui efface ou ouvre l’Accessibilité.

## Aujourd’hui en 0.9.0

Fond bleu nuit dégradé, cartes `#172130` translucides aux coins de 20 à 22, sans bordure : seul le focus pose le contour clair. La carte « maintenant » domine (température en 118), la rangée « Heure par heure » montre huit heures entières et défile jusqu’à vingt-quatre ; le premier créneau du lendemain porte « DEMAIN » en ambre. Sept cartes de jour tiennent sur une ligne. Aucun graphique. Une mesure absente s’écrit « — ». La source, sa licence et l’heure de la mise à jour restent sur la ligne de la date. L’onglet « Aujourd’hui » prend place entre NBA et Applications ; la pastille d’état se resserre entre le menu et l’horloge.

## Résultats de la nuit en 0.9.0

Sous la météo, une rangée de cartes de 332 × 186 : état en ambre (rouge clair en direct), logos ou abréviations, surnoms, scores en 42, perdant en gris et fin liseré à la couleur du vainqueur. Une carte ciblée ouvre après 120 ms la vue partagée : la liste des résultats à gauche (un tiers), la feuille du match à droite, qui sort de derrière la liste vers la droite en 210 ms et se referme en 180 ms ; d’un match à l’autre seul le contenu se fond. Le panneau donne les scores par quart-temps et prolongation, deux sélecteurs d’équipe marqués de leur couleur, les vues « Essentiel », « Détail » et « Équipes » et le tri par MIN, PTS, REB ou AST, signalé par un triangle. Titulaires, remplaçants et joueurs restés sur le banc sont séparés ; une valeur absente s’écrit « — », jamais zéro. Droite ou OK entre dans le panneau, Gauche revient au même match, Haut sur le premier résultat rejoint la météo, Retour referme sans rouvrir.

## Finitions en 0.9.0

**Fonds cinéma.** Le fond a sa propre exigence, distincte de la carte. NOVA lit les dimensions réelles du fichier reçu, jamais un nom ou une étiquette. Une source de 3 840 × 2 160 est dite UHD ; une source qui couvre la surface est retenue aussitôt ; une source HD (au moins 1 280 × 720, ou agrandie au plus 1,5 fois) s’affiche puis cède la place à une candidate plus grande s’il s’en trouve une ; en dessous, le fond neutre est préféré à une image agrandie et pixelisée. Une affiche verticale reste composée à droite si elle supporte cet agrandissement. Le décodage vise la taille de la surface : une source UHD sur une interface Full HD est décodée en 1 920 × 1 080. Seules les images publiées par les éditeurs sont utilisées, sous le consentement existant ; aucun fournisseur d’illustrations tiers n’est interrogé. **Diagnostics → Illustrations** donne la source, ses proportions, la taille décodée, la surface, le verdict, l’agrandissement, le cache et le motif de repli.

Le menu repose sur un fond bleu nuit `#101723`. La pastille de la section affichée est bleu ardoise `#4C6A9C` quand son onglet a le focus, avec un texte blanc et sans contour ; quand le focus est dans la page, elle s’assombrit en `#2A3750`. Les autres onglets sont en `#B3BCCB`. « Réglages » devient un engrenage vectoriel dessiné pour NOVA, qui garde son nom pour l’accessibilité. Cartes, bannières et boutons conservent leur contour clair. La pastille glisse en 150 ms et les pages en 180 ms ; une répétition de touche est acceptée toutes les 240 ms.

Derrière une favorite ciblée, une lueur diffuse part du bord visible de la bannière et s’éteint avant les limites de sa vue, à 24 % d’opacité au plus, 18 % pour un blanc ou un gris. La couleur de marque ou d’illustration est modérée en saturation et en luminosité ; un fond blanc ne l’emporte plus sur la couleur d’un logo. Toutes les lueurs sont placées sous toutes les bannières et disparaissent avec le focus en 150 ms. L’opacité reste à confirmer sur la dalle.

Le terrain décoratif de la page NBA garde sa place, sa teinte et son inclinaison. Chaque ligne à trois points est formée de deux segments droits depuis la ligne de fond et d’un arc autour du panier, dans les proportions réelles, et le dessin est découpé aux limites du terrain.

Depuis la 0.10.2, avec l’accord des illustrations, la carte NBA Extra montre le logo officiel de l’émission et son fond le plateau. Le logo est carré : NOVA le montre un peu plus haut que la carte, sans son pied qui répète « beIN SPORTS », et prolonge le mur de chaque côté avec la teinte de chaque ligne. Sans accord ou sans réseau, les deux compositions de NOVA (ballon, lignes de terrain et titre « NBA Extra ») prennent le relais ; ce ne sont pas des visuels de beIN SPORTS. Aucune image de la chaîne n’est livrée dans l’application.

## Interaction de salon en 0.8.0

La capsule indique la section et le contour indique le focus. Un déplacement horizontal dans le menu ouvre la section, OK garde l’onglet sélectionné et Bas entre dans sa page. Les deux pages et leurs fonds glissent en sens opposés à travers la fenêtre pendant 250 ms, sous le même en-tête. Une nouvelle direction interrompt la transition. Le réglage de mouvement réduit applique directement la destination.

Sur une reprise, toute la rangée grandit de 18 %, le menu sort du cadre et un chevron signale le retour vers le haut. Les dimensions de défilement tiennent compte de cet agrandissement jusqu’à la dernière carte. Une favorite conserve son contour et sa bannière. Le halo utilise un dégradé radial local et une transition de 135 ms. Les marques connues disposent de leur couleur, les autres bannières et les images personnalisées fournissent un échantillon de pixels. [Galerie](visual-qa/0.8.0/README.md)

## Navigation, rangée et pavé en 0.7.0

Le fond de la barre de navigation détache les cinq destinations du fond cinéma. Une capsule intérieure suit la section affichée. Un contour clair indépendant suit le focus de la télécommande. Le mot-symbole, l’horloge et la date gardent leur place pendant les changements de section.

Le contenu arrive du côté de la nouvelle destination, sur 8 % de la largeur et 250 ms. Le contenu sortant parcourt 4 % en 230 ms. La dernière destination demandée remplace la transition en cours. Les mouvements réduits et la désactivation système des animations donnent un changement immédiat. La rangée conserve les proportions 16:9 des cartes et réserve environ 22 % de carte supplémentaire lorsque la collection déborde. L’effet cinéma et l’assombrissement continuent d’agir séparément.

## Fond cinématographique en 0.6.0

Dans **Réglages → Apparence → Fond cinématographique**, le choix Classique reproduit le traitement livré sur RED. Naturel, Léger, Cinéma et Intense ajustent une vignette douce autour du point de lumière et une teinte directionnelle. L’assombrissement dispose d’une commande indépendante. Le logiciel compose des dégradés natifs après le placement du bitmap. L’aperçu utilise l’image encore en mémoire ou le fond local, sans nouveau transfert. Le bouton de restauration rétablit Classique et l’assombrissement équilibré.

**Apparence → Fonds d’écran** présente le fond classique, Horizon et Aurore. Le focus prévisualise, OK conserve le choix. Ces compositions vectorielles originales sont livrées hors ligne. La sélection du premier fond restaure le choix d’origine. Le fond média continue de s’afficher à la sélection d’un titre. L’import de fond personnel de l’ancien Plume n’est pas actif dans NOVA.


## Focus et identité des chaînes en 0.5.1

Dans le dock, la bibliothèque et le catalogue TV, une bordure sombre de 9 unités de conception encadre un second trait clair de 4 unités. La tuile active atteint 108 % et passe devant les voisines. Le mode mouvements réduits applique immédiatement la taille finale. Le ratio du logo reste intact. La luminance des pixels visibles détermine une plaque claire ou sombre et l’utilisateur peut la choisir dans la fiche. Les tuiles, favoris, diagnostic, fiches, clavier numérique et guide emploient la même identité de chaîne. [Sources des marques](CHANNEL_ARTWORK.md) · [Rendus](visual-qa/0.5.1/README.md)


## Écrans de télévision

Le catalogue est composé dans une scène de référence 1 920 × 1 080. Un bandeau lié au focus porte le numéro en chiffres tabulaires, l’éditeur, l’émission et une ligne de progression. Les cartes de chaîne utilisent quatre colonnes et trois rangées, des noms lisibles et un contour de focus. Une illustration choisie ou un logo lisible du tuner peut compléter le nom. Le guide montre six lignes et deux heures. Les largeurs correspondent aux durées, la ligne verticale suit l’heure locale. Le pavé 3 × 4 reste utilisable sans touche numérique. Le panneau de saisie reste dans la fenêtre NOVA et se ferme après validation. [Rendus des Views](visual-qa/0.5/README.md)


## Fond cinéma de la version 0.4

En 0.3, à 1 920 × 1 080, la vue d’illustration mesurait 1 920 × 645. Android centrait un paysage 16:9 dans cette bande en CENTER_CROP. Pour une source 1 920 × 1 080, le haut et le bas perdaient chacun 217,5 pixels. Le masque devenait opaque dans la zone de transition puis le fond obsidienne restait visible sous la vue. La taille imposée et le recadrage expliquent à la fois la composition remontée et le bas noir. Le parcours actif utilisait des Views NOVA. Aucune translation animée du fond, parallaxe de Plume, couche de flou ou mise à l’échelle liée au focus ne participait à ce calcul.

La nouvelle vue mesure la fenêtre réelle. Son fond vectoriel neutre couvre toute la surface. NOVA dessine le bitmap échantillonné par matrice, en pixels physiques, puis les deux dégradés séparés et enfin les contrôles. À proportions égales, l’origine est (0, 0) et le rectangle visible couvre toute la source. Un paysage ultralarge se recadre au centre, un carré conserve son centre. Une affiche verticale se place entière à droite sur le paysage neutre pour laisser le texte lisible. Les contrôles gardent leur canevas 16:9 centré et leurs marges sur les autres formats.

La carte choisit d’abord une miniature paysage ou une affiche adaptée. Le fond essaie en premier l’image de fond de l’éditeur puis les autres candidats. Deux images publiées peuvent donc avoir des compositions différentes. Sur la mire de 1 280 × 720, la carte de 576 × 324 applique une échelle de 0,45 et le fond Full HD une échelle de 1,5. Le rectangle source reste (0, 0, 1280, 720) et les deux translations valent zéro. Les surfaces 720p, 1440p et UHD appliquent respectivement les facteurs 1, 2 et 3. **Diagnostics → Illustrations** indique le champ réellement choisi, ses dimensions originales puis décodées. **Diagnostics → Affichage** indique le dernier cadrage média, la géométrie de la vue, la translation, l’échelle, les rectangles et la couverture. Sur le debug, **Inspecter le fond brut** retire provisoirement les dégradés. Le choix est réversible et reste en mémoire.

Le focus réel décide du décor. Depuis la 0.8.8, seule une carte de reprise affiche son contenu ; la navigation et le dock rétablissent le paysage et le message de bienvenue (« Bonjour. » de 5 h à 12 h, « Bon après-midi. » jusqu’à 18 h, puis « Bonsoir. », heure de Paris). Les options d’apparence permettent de garder le fond neutre. L’intensité équilibrée est initiale, avec un aperçu sur l’accueil après chaque choix. Les mouvements réduits désactivent les transitions et deux images dépassant ensemble 32 Mio changent directement. [Comparaison avant/après et mires](TESTING.md)

The composition fits a measured 1920 × 1080 reference window. Its 76-unit side margins, 28-unit card gaps and three 16:9 frames leave clearance for the 1.035 focus scale. It uses the system sans-serif family with a light 82-unit hero, 34-unit section headings, 25–27-unit labels and 20–23-unit metadata. The conversion uses the smaller of the two window scale factors and respects font scaling within the TV composition.

The base is obsidian with pearl text, cool secondary text and an amber editorial accent. The neutral wallpaper is a bundled original vector landscape. The alternate glass treatment adds translucent slate surfaces and a thin highlight. The hero uses a window-sized backdrop with independent contrast overlays. Cards position platform, title and reliable progress directly on the image. An empty feed brings the dock up into the first half of the screen.

Focus uses a bright outline, scale and interruptible 160 ms easing. Hero transitions run for 280 ms, guarded by a selection generation. Both obey the reduced-motion toggle and Android's animation setting. Explicit directional links connect navigation, actions, cards and favorites. Native Views supply accessibility labels and remote clicks.

## Original artwork

Built-in ImageGen generated the following three stills for this project. All live under `app/src/debug/res/drawable-nodpi`. They ship as compressed local WebP images. The release uses the original vector neutral wallpaper.

| File | Generation brief |
| --- | --- |
| nova_meridian.webp | Photoreal cinematic landscape still from an original fictional science-fiction film Meridian. 16:9 wide. A monumental ribbed copper parabolic radio telescope in profile, open concave bowl facing left, in a windswept burnt sienna desert at sunset with layers of distant hazy mountains. Dish occupies right third, glows with burnt orange highlights and dramatic black silhouette, tiny listening station beneath it. Sky soft peach, ochre and dusty lilac, analog 35mm grain, evocative yet architecturally plausible. Left half open atmospheric negative space for a TV interface. No typography, frame, people close-up, logos or watermark. |
| nova_sounding.webp | Photorealistic 16:9 widescreen still from a fictional Nordic noir drama The Sounding. Vast arctic fjord and a solitary small red research trawler on the right, midnight cobalt and pewter fog, bright ridges of glacial mountains, dark blue water and black crystalline shore. Luxurious film lighting with visible tonal detail. Naturally composed open left side. No words, watermark or logo. |
| nova_glasshouse.webp | Cinematic landscape film still for fictional period drama Les Heures de verre. 16:9 landscape composition inside an art nouveau greenhouse in 1920s France, a woman in dark coat seen from behind toward right looking out through luminous green-gold panes, patinated metal arches, glass and natural dappled highlights, olive and amber 35mm photographic palette. Rich shadows and distinct glowing details, open left half behind text. No text or logos. |

## Phase 2 surfaces

The compact dock uses centered 16:9 application artwork. The library shares its banner, padded logo, icon and typographic fallback treatments. Long OK opens application actions. Focus scales the artwork by 1.045 over 160 ms. Library captions can follow focus or remain visible underneath. Cinema, Balanced and Compact show four, five or six library columns. For the home row, automatic density shows 3, 4 or 5 cards respectively.

The NBA page uses an original half-court line drawing, a date strip and two-column match sections. Team names flank a stable score or tipoff. The bottom line holds French viewing options. Abbreviations occupy the team artwork position until a supplied image is available. Amber marks selection, while a static red direct indicator marks current live data. The debug gallery uses synthetic scoreboards and neutral name tiles for absent streaming packages.

## Adaptive home

An explicit setting overrides density with 3–6 equal 16:9 cards. During horizontal browsing the selected title, actions and hero follow the same content ID. Portrait hero art fits against the neutral wall at the right edge. A failed card image keeps the title, source and available progress over the neutral landscape. At reference size the clock uses 38, 53 or 65 units and the date uses 25. Native TextClock follows the device language, timezone and hour cycle even when the interface language differs. Its own date View can be disabled.
