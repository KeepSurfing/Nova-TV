# « Living Scene » : faisabilité

**Le fond plein écran n’a pas de relief.** À la demande du propriétaire, un premier effet a été construit le
8 décembre 2026 sur la seule [carte sélectionnée](NOVA_CARD_DEPTH.md) ; sur la télévision, sa porte 7 (aucune image
perdue en plus) est passée sur un parcours ; les portes 4 et 6 restent partielles. Cette note, écrite avant, dit ce qu’il faudrait savoir. Le 8 décembre 2026, un
modèle de profondeur réel a été [mesuré sur la télévision](../benchmarks/TCL_65C89L_NEURAL_BENCHMARK.md) : **calculer la
carte sur la TV est faisable** (0,4 à 0,8 s par image). La qualité sur des affiches variées et l’effet dans
l’interface restent à établir.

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
| 3. Modèle réel (avec accord) | licence compatible GPLv3 et redistribution, taille compatible avec un APK ou un import | PASS : MiDaS small INT8, MIT, 17,8 Mo en import, exécuté sur la TV |
| 4. Mémoire | moins de 150 Mio ajoutés au maximum, au moins 450 Mio disponibles pendant le calcul | `:accel` à 102 Mio de PSS après calcul, 570 Mio disponibles ; crête non mesurée |
| 5. Temps | quelques secondes par image au plus, annulable | PASS : 0,4 s (Neuron, plus 3 s de compilation) ou 0,84 s (CPU) ; annulation non essayée |
| 6. Qualité | bords propres à distance de salon sur des affiches variées | une seule illustration : sujet bien détaché, détails fins lissés |
| 7. Interface | aucune image perdue en plus pendant la navigation | NOT TESTED |

Les seuils sont des propositions à confirmer, pas des mesures.

## Modèles

Le [relief des cartes](NOVA_CARD_DEPTH.md) embarque MiDaS small INT8. Avec l’accord du propriétaire, MiDaS v2.1 small INT8 et TensorFlow Lite ont été
téléchargés le 7 décembre 2026 pour la [variante labo](NOVA_NEURAL_ACCELERATION.md). Tout autre téléchargement demande un accord explicite avec fichier, source, taille
et licence. Les familles habituelles (petits modèles de profondeur monoculaire, segmentation de type MobileNet) devront
être vérifiées au moment voulu : licence des poids, opérateurs pris par le moteur retenu, quantification disponible, et
le moteur d’exécution qu’elles imposent. Un moteur d’inférence tiers pèserait sur la règle « peu de dépendances » :
à décider avec les chiffres en main.

## Suites possibles

Dans l’ordre : juger les cartes de MiDaS small sur des images variées, puis maquetter l’effet en laboratoire ;
n’ouvrir la fonction qu’après les portes 3 à 7. Un effet de parallaxe simple sur les calques existants reste possible
sans aucun modèle.
