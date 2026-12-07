# « Living Scene » : faisabilité

**Rien de cette fonction n’est construit.** Cette note dit ce qu’il faudrait savoir avant. Au 7 décembre 2026, aucune
mesure n’existe sur la télévision : la faisabilité n’est **ni établie ni écartée**.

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
| 1. Banc synthétique stable | pas de plantage, résultats vérifiés, mémoire rendue | NOT TESTED |
| 2. Un moteur utile | plus rapide que le CPU optimisé, ou CPU seul acceptable pour un calcul unique | NOT TESTED |
| 3. Modèle réel (avec accord) | licence compatible GPLv3 et redistribution, taille compatible avec un APK ou un import | non commencé |
| 4. Mémoire | moins de 150 Mio ajoutés au maximum, au moins 450 Mio disponibles pendant le calcul | NOT TESTED |
| 5. Temps | quelques secondes par image au plus, annulable | NOT TESTED |
| 6. Qualité | bords propres à distance de salon sur des affiches variées | NOT TESTED |
| 7. Interface | aucune image perdue en plus pendant la navigation | NOT TESTED |

Les seuils sont des propositions à confirmer, pas des mesures.

## Modèles

Aucun modèle n’est inclus ni téléchargé. Tout téléchargement demande un accord explicite avec fichier, source, taille
et licence. Les familles habituelles (petits modèles de profondeur monoculaire, segmentation de type MobileNet) devront
être vérifiées au moment voulu : licence des poids, opérateurs pris par le moteur retenu, quantification disponible, et
le moteur d’exécution qu’elles imposent. Un moteur d’inférence tiers pèserait sur la règle « peu de dépendances » :
à décider avec les chiffres en main.

## Suites possibles

Dans l’ordre : mesurer le banc ; décider selon la porte 2 ; essayer un seul modèle de profondeur en laboratoire ;
n’ouvrir la fonction qu’après les portes 3 à 7. Un effet de parallaxe simple sur les calques existants reste possible
sans aucun modèle.
