# Télécommande de NOVA Live

## Télécommande et retour en 0.5.1

Les touches numériques restent traitées dans la fenêtre NOVA. La même résolution s’applique au pavé, aux favoris, aux tuiles, à CH± et à l’émission en cours. Les pressions simples et les numéros supérieurs à 9 ont fonctionné sur la RED en 0.5.0. Hors de NOVA, le diffuseur décide du traitement de Back. Home appelle l’accueil choisi par le système et permet de revenir consigner un résultat de destination. [Protocole sans ADB](RED_CONNECT_TV_COMPATIBILITY.md)


Dans **Réglages → Télécommande**, choisir « NOVA uniquement » ou désactiver les touches TV. Le clavier numérique virtuel reste utilisable depuis **TV → Pavé numérique**. Un délai de 900 ms par défaut peut être réglé à 600, 900, 1 200 ou 1 500 ms. Le compteur utilise l’horloge monotone. Un préfixe ambigu attend, un numéro unique s’ouvre immédiatement. OK confirme une saisie physique et Retour l’annule. Sur le pavé, OK presse la touche à l’écran qui a le focus.

| Action à essayer | Résultat attendu |
| --- | --- |
| 1 puis attendre, ou 1 puis OK | TF1 |
| 10, 15, 21 rapidement | TMC, LCI, L’Équipe |
| Ajouter une chaîne 110, puis saisir 110 | La chaîne personnelle, en une seule ouverture |
| 001, 000 | TF1 pour 001, indication de numéro inconnu pour 000 |
| Maintenir une touche, puis la relâcher | Une seule saisie. Le relâchement et les répétitions n’ajoutent aucun chiffre. |
| Changer d’appareil de saisie, quitter NOVA ou annuler | La séquence en attente est abandonnée. |
| CH+ et CH− dans NOVA | Parcours par numéro depuis la dernière demande. Masquées exclues, favoris, saut des destinations absentes et boucle configurables. |

**Photographier les événements.** Ouvrir **Réglages → Diagnostics → Télécommande → Tester les touches TV**. Presser 0–9, CH+ et CH− sur les télécommandes physique et virtuelle séparément. Photographier nom et numéro Android, DOWN/UP, source, répétition, temps et prise en charge. ✓ indique une capacité effectivement observée dans ce test. Dix événements au maximum restent en mémoire, six sont affichés. Sortir de l’écran ou mettre NOVA en pause efface la liste. L’outil n’enregistre aucun texte et ne journalise aucune touche durant la lecture chez un diffuseur.

**Portée hors NOVA.** Le service historique Plume HomeOverride combine d’autres fonctions, notamment des actions HOME et des remappages. Une application TV peut afficher son clavier de connexion ou son code parental avec le même nom de paquet que son lecteur. Aucune preuve disponible ne permet de distinguer ces écrans de manière fiable sur les versions RED/TCL. Le manifeste 0.5 ne déclare aucun service d’accessibilité. Aucun diffuseur n’est donc éligible à une interception globale. L’utilisateur garde les commandes du fabricant. Pour changer de diffuseur, revenir dans NOVA par Accueil ou Applications, puis composer le numéro. Un changement fait dans le lecteur tiers ne met pas à jour l’état de NOVA.

Sur Android, le filtrage nécessite une capacité déclarée, une activation explicite dans les réglages d’accessibilité puis l’attribution effective des événements au service. Le filtrage et l’autorisation de lancer une activité en arrière-plan sont indépendants. Une touche traitée par le micrologiciel peut rester invisible à Android. Aucun service NOVA n’est à révoquer dans cette version. Pour gérer un autre remappage déjà installé, utiliser **Réglages Android → Accessibilité → Services installés** et les commandes du téléviseur. [AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService) · [Capacités de filtrage](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo) · [Lancements en arrière-plan](https://developer.android.com/guide/components/activities/background-starts)
