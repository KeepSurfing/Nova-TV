# NOVA Zapping (0.10.1)

La touche **123** ouvre une rangée de chaînes par-dessus l’écran NOVA affiché. Cette page décrit le fonctionnement réel, ses limites et ce qui reste à constater sur le téléviseur. [Recette TCL](TCL_0100_VALIDATION.md) · [Captures](visual-qa/0.10.0/README.md)

## Mémo télécommande

| Commande | Effet |
| --- | --- |
| **123** | Ouvre NOVA Zapping sur l’écran affiché. |
| **‹ ›** | Chaîne précédente ou suivante. |
| **‹ ›** maintenu | Défilement qui accélère, arrêt au relâchement. |
| **↑ ↓** | Saut de cinq chaînes en arrière ou en avant. |
| **OK** | Ouvre la chaîne sélectionnée. |
| **123** une seconde fois, ou **OK** maintenu | Pavé numérique. **Retour** ramène à la rangée. |
| **Retour** | Ferme sans rien ouvrir. L’écran d’avant revient avec son focus. |
| **CH+ CH−**, chiffres, touches programmées | La rangée se ferme, la touche garde son effet habituel. |
| **Volume**, alimentation, Home | Inchangés : ils restent au téléviseur. |

Sans la touche 123 : **Réglages → NOVA Zapping → Ouvrir NOVA Zapping**, ou une autre touche affectée à **NOVA Zapping** dans **Télécommande → Raccourcis**.

## Où la touche agit

| Contexte | Comportement |
| --- | --- |
| Accueil, reprises, NBA, Aujourd’hui, Applications, guide TV, réglages NOVA | La rangée s’ouvre au-dessus de la page, qui reste visible. |
| Pavé numérique de NOVA | La touche ferme le pavé ; la rangée s’ouvre, ou revient si le pavé venait d’elle. |
| Boîte de dialogue ouverte, apprentissage ou test d’une touche | La rangée ne s’ouvre pas. |
| Autre application (Molotov, TF1+, M6+, CANAL+, Netflix, etc.), application TV du TCL, HDMI | **NOVA n’agit pas.** TCL garde son comportement. Revenir par **Home**, puis **123**. |

## Autres applications : étude et limite

La demande vise aussi une rangée au-dessus d’un direct. NOVA 0.10.0 ne le fait pas.

- Hors de NOVA, la touche n’arrive pas à NOVA. Le service facultatif **Touche 123 NOVA** ne demande le filtrage que lorsque NOVA est devant ; c’est une règle du projet (`AGENTS.md`).
- Une rangée au-dessus d’une autre application exigerait de filtrer les touches partout et d’ajouter une fenêtre d’accessibilité par-dessus des écrans que NOVA ne sait pas distinguer d’une saisie de code ou de mot de passe. Cela change la portée de l’autorisation : la décision appartient au propriétaire.
- Ouvrir une activité NOVA translucide depuis l’arrière-plan se heurte aux restrictions d’Android, et l’application du dessous serait mise en pause. Aucune continuité de lecture n’a été observée ni n’est promise.
- NOVA ne capture aucun écran, n’utilise pas MediaProjection et ne contourne aucune protection.

| Application | Appui physique relevé | Rangée NOVA par-dessus | Lecture derrière |
| --- | --- | --- | --- |
| Molotov | 0.8.0 : signal reçu au niveau Linux, résultat visuel indéterminé | non | non observée |
| YouTube | 0.8.0 : même relevé | non | non observée |
| Application TV du TCL | 0.8.0 : pavé TCL affiché | non | non observée |
| Google TV | 0.8.0 : message de refus TCL | non | sans objet |
| TF1+, M6+, CANAL+ | non relevé | non | non observée |

## Rangée de chaînes

Toutes les chaînes actives, triées par numéro ; les chaînes masquées n’y sont pas. Les numéros personnalisés et ceux au-delà de 100 sont conservés. Environ six cartes 16:9 sont visibles. La carte sélectionnée grandit de 12 %, reçoit un double contour et une lueur à la teinte du logo. Un point ambre signale une chaîne dont aucune destination configurée ne peut s’ouvrir sur ce téléviseur. Sans logo, le nom s’affiche.

La première et la dernière carte restent entières. Au bout de la rangée, la carte donne une courte secousse et « Première chaîne » ou « Dernière chaîne » s’affiche. Le mode circulaire est facultatif : avec neuf chaînes ou plus la rangée tourne sans fin ; en dessous, la sélection saute à l’autre bout.

## Déplacements

Un appui court déplace d’une chaîne. Les déplacements d’une touche maintenue ne viennent que des répétitions envoyées par Android : aucune minuterie propre ne peut continuer après un relâchement perdu.

| Durée de maintien | Cadence maximale |
| --- | --- |
| moins de 300 ms | aucune répétition |
| 300 à 700 ms | 5 chaînes par seconde |
| 700 ms à 1,5 s | accélération progressive |
| au-delà | 10 chaînes par seconde |

Une répétition restée plus de 400 ms en file d’attente est ignorée. L’inversion du sens agit immédiatement. **Haut** et **Bas** sautent cinq places dans la liste, même si les numéros ne se suivent pas ; le maintien ne les répète pas.

## Sélection à l’ouverture

Dans cet ordre : la chaîne actuellement lue si elle était connue de façon fiable, la dernière chaîne ouverte par NOVA, la dernière sélection de la rangée, puis la première chaîne. Une chaîne supprimée ou masquée est passée. **NOVA ne sait pas ce qu’une autre application diffuse** : le premier critère n’est donc jamais rempli aujourd’hui, et « dernière chaîne ouverte » désigne une demande d’ouverture, pas une lecture constatée. Le réglage **Première chaîne** ignore l’historique.

## Programmes

La rangée lit le guide que NOVA possède déjà (XMLTV en cache, tuner, démonstration en version de test). L’ouverture lit au besoin le cache local et ne déclenche aucun téléchargement ; la navigation ne lance aucune requête réseau. Les règles de rafraîchissement du guide ne changent pas.

- **EN COURS** : titre, horaires, barre d’avancement, temps restant, description en mode complet.
- **À SUIVRE** : titre, horaires, délai quand il reste au plus trois heures.
- Information absente : « Programme en cours indisponible » ou « Programme suivant indisponible ». Aucune valeur n’est inventée.
- Un programme terminé n’est jamais montré comme en cours ; des horaires inversés ou de plus de 24 heures sont écartés.
- Guide de plus d’un jour : « Guide TV non actualisé ».

L’affichage est actualisé au changement de minute et quand le cache ou le tuner répond.

## Ouvrir une chaîne

**OK** passe par la même résolution que le reste de NOVA : destination choisie pour la chaîne, application épinglée, repli visible vers l’application du diffuseur. Rien n’est ouvert ni préchargé pendant la navigation. La rangée se ferme avant le lancement ; un second **OK** dans la seconde qui suit est ignoré. En cas d’échec, le message habituel propose en plus **Revenir au Zapping**. Une application ouverte ne prouve pas que la chaîne est lue.

## Architecture

| Fichier | Rôle |
| --- | --- |
| `NovaZapModel.kt` | Règles sans vue : ordre, sélection initiale, bornes et boucle, cadence du maintien, programmes en cours et suivant. |
| `NovaZapView.kt` | Voile dégradé, panneau des programmes, rangée virtualisée, animations. |
| `NovaZapping.kt` | États, touches, ouverture, fermeture, lancement, pavé. |

États : fermé, ouverture, ouvert, défilement rapide, pavé numérique, lancement, fermeture.

**Superposition.** La rangée est une vue ajoutée dans la fenêtre de NOVA, au-dessus de la page. La page garde sa vue et son focus Android ; elle est retirée de l’accessibilité tant que la rangée est ouverte. Une reconstruction demandée pendant ce temps est reportée à la fermeture. Aucune capture de l’écran, aucun flou. Pour la fluidité, la page de NOVA est gardée comme une couche graphique le temps de la rangée, puis libérée : c’est le rendu de ses propres vues, jamais l’image d’une autre application. Le voile est un dégradé vertical, complété de deux taches sombres diffuses, derrière le nom de la chaîne et derrière l’application et la position.

**Voile.** Opacité de 20 % en haut, 23, 31 et 46 % aux trois dixièmes suivants, puis 72 % à 40 % de la hauteur, 88 à 94 % de la moitié aux sept dixièmes, 98 % en bas. La partie basse est plus sombre que les 65 à 80 % proposés par le cahier des charges : à ces valeurs, les affiches de l’accueil concurrençaient le texte sur les rendus. À ajuster sur la dalle.

**Navigation.** La sélection est dessinée par la rangée ; le focus Android de la page ne bouge pas. Les cartes proches de la fenêtre sont les seules construites, avec une réserve de 24 cartes réutilisées. Un seul animateur de glissement, redirigé à chaque déplacement.

**Construction à l’avance (0.10.3).** Après 1,5 s sans touche, NOVA construit la rangée de la prochaine ouverture hors de la fenêtre ; l’appui ne fait plus que l’afficher. Elle est reconstruite après un changement de réglage, de chaînes, d’applications, de tuner ou de taille, et abandonnée dès que NOVA quitte l’écran. Si l’appui arrive avant, la rangée est construite comme auparavant.

**Fermeture, interruptions.** Un changement de page, un menu, la mise en pause de NOVA, une recréation ou un changement de taille retirent la rangée immédiatement et arrêtent sa minuterie.

## Réglages

**Réglages → NOVA Zapping**

| Réglage | Par défaut |
| --- | --- |
| Comportement de la touche 123 | Zapping cinématographique (ou Pavé numérique) |
| Chaîne sélectionnée à l’ouverture | Dernière chaîne connue (ou Première chaîne) |
| Défilement accéléré | activé |
| Navigation rapide (Haut/Bas : saut de 5) | activée |
| Carrousel circulaire | désactivé |
| Informations des programmes | complètes (ou compactes) |

Les animations suivent le réglage de réduction des animations de NOVA et celui d’Android.

## Passage depuis la 0.9.3

La touche 123 ouvre désormais la rangée. Pour retrouver le pavé direct : **Réglages → NOVA Zapping → Comportement de la touche 123 → Pavé numérique**. Une action que vous aviez affectée à cette touche dans les raccourcis est conservée. Aucun autre réglage n’est modifié. L’assistance **Touche 123 NOVA** reste facultative et ne sert qu’à éviter le message de TCL.

Les réglages `zap_*` restent sur l’appareil : ils ne font pas partie de la sauvegarde de configuration, dont le format versionné ne change pas.

## Confidentialité

La dernière sélection (`zap_selected`) est un identifiant de chaîne gardé localement, effacé avec l’historique des chaînes, jamais exporté ni transmis. Aucun nouveau domaine réseau, aucune permission ajoutée, aucun service permanent. [Confidentialité](PRIVACY.md)

## Limites connues

- Pas de rangée au-dessus des autres applications ni de l’entrée HDMI (voir plus haut).
- Aucune chaîne « en cours de lecture » n’est connue.
- La validation immédiate d’un numéro non ambigu depuis la rangée (option du cahier des charges) n’est pas faite : la saisie par le pavé garde sa confirmation.
- Les animations n’ont pas été jugées en mouvement : les rendus hors écran ne le permettent pas.
- L’ouverture et la fermeture comptent encore environ 9 % de trames tardives sur le TCL ([mesures](PERFORMANCE.md)).
- Touche 123 physique, maintien d’une direction et lisibilité à distance : à constater sur le TCL ([recette](TCL_0100_VALIDATION.md)).
