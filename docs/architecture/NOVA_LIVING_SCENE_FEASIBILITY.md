# « Living Scene » : faisabilité

**Rien de cette fonction n’est construit.** Cette note dit ce qu’il faudrait savoir avant. Au 7 décembre 2026, seul le
banc synthétique a été [mesuré sur la télévision](../benchmarks/TCL_65C89L_NEURAL_BENCHMARK.md) : la faisabilité n’est
**ni établie ni écartée**, faute de modèle réel.

## Idée

Donner un peu de relief au fond de l’Accueil : séparer le sujet de l’arrière-plan (segmentation) ou estimer une carte
de profondeur, puis décaler les plans de quelques pixels avec le mouvement existant.

## Architecture recommandée : la TV d’abord, hors ligne

1. **Calcul une seule fois par image**, quand NOVA est au premier plan et au repos. Jamais pendant une application de
   lecture, jamais en tâche de fond, jamais sur une vidéo.
2. **Carte mise en cache** à côté de l’image, avec une clé liée au contenu et à la version du modèle, un budget propre
   et l’effacement avec les caches d’images. Une carte 256 × 256 sur 8 bits pèse 64 Kio.
3. **Rendu par le GPU** avec les moyens actuels (maillage déjà utilisé par le fond animé), sans inférence pendant la
   navigation.
4. **Repli** : sans carte, le fond actuel, sans différence de comportement.
5. Le calcul dans un processus à part, arrêté ensuite, comme le labo.
6. **TrueNAS jamais obligatoire.** Un serveur local pourrait un jour préparer des cartes, en option distincte avec son
   consentement ; la fonction doit être complète sans lui.

## Portes à franchir, dans l’ordre

| Porte | Critère proposé | État |
| --- | --- | --- |
| 1. Banc synthétique stable | pas de plantage, résultats vérifiés, mémoire rendue | PASS (une campagne) |
| 2. Un moteur utile | plus rapide que le CPU optimisé, ou CPU seul acceptable pour un calcul unique | PASS sur le synthétique : MDLA INT8 ×2,5 à 256 |
| 3. Modèle réel (avec accord) | licence compatible GPLv3 et redistribution, taille compatible avec un APK ou un import | choisi et branché au labo (MiDaS small INT8, MIT, 17,8 Mo en import) ; pas encore exécuté sur la TV |
| 4. Mémoire | moins de 150 Mio ajoutés au maximum, au moins 450 Mio disponibles pendant le calcul | NOT TESTED |
| 5. Temps | quelques secondes par image au plus, annulable | NOT TESTED |
| 6. Qualité | bords propres à distance de salon sur des affiches variées | NOT TESTED |
| 7. Interface | aucune image perdue en plus pendant la navigation | NOT TESTED |

Les seuils sont des propositions à confirmer, pas des mesures.

## Modèles

Aucun modèle n’est inclus dans NOVA. Avec l’accord du propriétaire, MiDaS v2.1 small INT8 et TensorFlow Lite ont été
téléchargés le 7 décembre 2026 pour la [variante labo](NOVA_NEURAL_ACCELERATION.md). Tout autre téléchargement demande un accord explicite avec fichier, source, taille
et licence. Les familles habituelles (petits modèles de profondeur monoculaire, segmentation de type MobileNet) devront
être vérifiées au moment voulu : licence des poids, opérateurs pris par le moteur retenu, quantification disponible, et
le moteur d’exécution qu’elles imposent. Un moteur d’inférence tiers pèserait sur la règle « peu de dépendances » :
à décider avec les chiffres en main.

## Suites possibles

Dans l’ordre : exécuter MiDaS small dans le labo sur la TV (temps, délégation, mémoire, carte sur une photo) ;
n’ouvrir la fonction qu’après les portes 3 à 7. Un effet de parallaxe simple sur les calques existants reste possible
sans aucun modèle.
