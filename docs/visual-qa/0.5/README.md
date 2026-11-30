# Galerie NOVA Live · 0.5.0

Rendus du véritable écran Android et de ses Views avec Robolectric API 34 et le moteur graphique natif. Les captures Full HD font 1 920 × 1 080 et les deux scènes UHD utilisent une fenêtre de 3 840 × 2 160. Chaque image WebP garde les dimensions originales. Les programmes, la chaîne 110 et les favoris sont des données d’essai. La scène de repli utilise une application simulée qui accepte seulement son ouverture générique. La mesure des délais et de la lisibilité à distance sur le téléviseur reste à faire.

![Catalogue national et progression de l’émission](tv-home.webp)

| Vue | Ce qu’on peut contrôler |
| --- | --- |
| [Catalogue initial et programme en cours](tv-home.webp) | Numéro et progression du bandeau, contour du focus, douze cartes et favoris. |
| [Deuxième page](tv-all.webp) · [Dernière page](tv-all-final.webp) | Focus synchronisé sur LCI, accès aux numéros 25, 26 et 110. |
| [Favoris](favorites.webp) · [Fiche LCI](details.webp) | Filtre local, horaires et deux destinations. |
| [Gestion](manage.webp) | Ajout, sauvegarde et restauration par télécommande. |
| [Numéro 1](number-1.webp) · [15](number-15.webp) · [110](number-110.webp) | Préfixe en attente puis sélections confirmées. Le rendu isole le panneau appartenant à NOVA. |
| [Pavé numérique](pad.webp) | Chiffres, effacement, OK et annulation. |
| [Guide](guide.webp) · [Guide vide](guide-empty.webp) | Blocs proportionnels, heure courante et chaînes toujours accessibles sans horaires. |
| [Application manquante](missing.webp) · [Ouverture générique constatée](fallback.webp) | Proposition de changer de destination et distinction demande / ouverture / confirmation. |
| [Réglages de la télécommande](remote-settings.webp) · [Diagnostic actif](remote-test.webp) | Délai, CH± et six événements locaux affichés. |
| [Catalogue UHD](tv-3840x2160.webp) · [Guide UHD](guide-3840x2160.webp) | Rendu à la taille native, focus sur la dernière carte et guide en deux heures. |

La galerie a été relue pour le contraste, les accents, l’espacement, la dernière rangée et les légendes du pavé. Le widget Android TextClock de l’environnement de test possède sa propre horloge simulée. Sa date dans ces images peut différer de celle du jeu d’horaires. La hauteur de boîte et le voile des deux dialogues sont composés à partir de la fenêtre Dialog mesurée. Ces images constituent des preuves de rendu sur hôte. [Essais et résultats](../../TESTING.md)
