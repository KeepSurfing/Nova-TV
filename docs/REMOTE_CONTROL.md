# Télécommande de NOVA Live

## RC933B et Home en 0.8.0

Un appui physique sur 123 a été suivi dans cinq applications. Dans NOVA la fenêtre n’a reçu aucun événement exploitable. Le TCL réserve son pavé à certains écrans, dont son application TV. **TV → Pavé numérique** reste le chemin utilisable dans NOVA. Le service Home facultatif écoute uniquement l’apparition de l’accueil Google TV. [Mesures par application et effets du debloat](TCL_080_VALIDATION.md) · [Récupération](RECOVERY.md)

## Résultats matériels avec la 0.7.0 installée

Avec la page de test NOVA ouverte, un deuxième appui réel sur **123** a reproduit le message « la télécommande virtuelle n’est pas disponible pour cette page ». Le périphérique Bluetooth `BT_RC933B_B1 Consumer Control` a émis l’usage HID `0x000c0052`, suivi de `EV_KEY 240` à l’appui et au relâchement. Aucun mappage de cet usage ou de 240 ne figure dans le fichier de touches examiné. Le journal de fenêtre de cette pression n’était plus disponible lors de la reconnexion. La traduction française exacte et sa variante anglaise « This page does not support virtual remote » figurent dans les ressources installées de l’interface système `com.android.systemui`. Aucune trace d’exécution conservée ne permet de nommer la classe qui l’a affichée ou d’attribuer un code Android à NOVA pour cet appui.

Sur la même installation, la commande Android `KEYCODE_TV_NUMBER_ENTRY` (234) injectée a ouvert le pavé. Pour l’utiliser avec cette télécommande, sélectionner **TV → Pavé numérique** puis composer le numéro et choisir **OK**. Pour les programmes, sélectionner **TV → Guide TV**. La fenêtre NOVA traite GUIDE lorsqu’elle le reçoit, tandis que la commande Guide injectée dans le système a fait perdre le focus à l’application.

## RC933B et raccourcis en 0.7.0

Sur la RC933B Bluetooth du propriétaire, une pression sur **123** a produit un appui puis un relâchement Linux EV_KEY 240. Le propriétaire a lu « la télécommande virtuelle n’est pas disponible pour cette page ». La table livrée par le TCL est Vendor_0417_Product_0304.kl. Elle attribue GUIDE au code matériel 362 et ne contient pas de ligne « key 240 ». Android peut aussi utiliser des codes d’usage HID. Le code 240 est ici un événement Linux. Le rapprochement avec le texte affiché et les ressources système est décrit ci-dessus.

Quand le constructeur livre KEYCODE_TV_NUMBER_ENTRY (234) à la fenêtre, NOVA ouvre le pavé et KEYCODE_GUIDE ouvre le guide. **Réglages → Télécommande → Raccourcis → Apprendre une touche** permet de choisir une commande programmable reçue, puis Pavé numérique, Guide TV, NOVA Live ou une application installée. Une association peut être testée, désactivée ou restaurée. Les touches couleur, fonction, vidéo et macro compatibles sont admissibles. Les associations utilisent le code matériel s’il existe. La sélection native de Netflix, Prime, volume, alimentation, HDMI et Retour appartient au téléviseur.

**Bouton Home → Choisir NOVA comme accueil** ouvre le choix Android. La récupération se fait par **Rétablir l’accueil d’origine**. Pour vérifier 123 à la télécommande réelle, ouvrir **Tester les touches TV** et comparer le journal local aux essais par injection. Dans les autres applications, le pavé et CH± ne sont pas interceptés. [Protocole TCL](TCL_FIRST_BOOT_VALIDATION.md)

## Home et YouTube en 0.6.0

**Réglages → Télécommande → Bouton Home → Choisir NOVA comme accueil** ouvre la demande de rôle HOME sur Android 10 ou ultérieur lorsque ce rôle est disponible. Sinon NOVA ouvre les réglages de l’accueil, des applications par défaut ou du système. La décision appartient à l’utilisateur et au micrologiciel. « Tester la destination Home » lance l’intention HOME du système. Essayer aussi le bouton physique depuis Molotov, Prime, Netflix et YouTube. Le premier essai ne prouve pas que le constructeur transmet ce bouton. L’activité unique de NOVA retrouve Accueil sur une nouvelle intention HOME. [Rôles Android](https://developer.android.com/reference/android/app/role/RoleManager)

**Récupération.** Choisir **Bouton Home → Rétablir l’accueil d’origine** puis Google TV ou l’accueil précédent dans Android. **Réglages → Ouvrir un autre écran d’accueil** permet aussi de l’ouvrir ponctuellement. Si NOVA est inaccessible, utiliser les paramètres du téléviseur, Applications puis Applications par défaut. Un appareil opérateur peut masquer le choix. Dans ce cas ouvrir NOVA depuis Applications. Le service HomeOverride de Plume, sa surveillance de fenêtres, les captures et le remappage global sont absents du manifeste NOVA. Aucun service NOVA ne demande de révocation. Un ancien gestionnaire distinct peut être désactivé dans les services d’accessibilité d’Android. [Amont Plume](https://github.com/aradhyas8/Plume_Launcher) · [Services Android](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)

**Réglages → Télécommande → Bouton YouTube** permet de vérifier l’application TV officielle, apprendre une touche programmable arrivée dans NOVA, confirmer son affectation, tester et supprimer l’association. Essayer d’abord la touche native. Le code de touche et le code matériel, lorsqu’il existe, distinguent les pressions. Les touches couleur, F1–F12 et vidéo programmables sont admissibles. L’action intervient une fois au relâchement. Le diagnostic prioritaire laisse l’utilisateur tester une touche déjà associée. La saisie dans un champ, les autres applications et les dialogues conservent leurs touches. Une touche que le micrologiciel intercepte peut ne produire aucun événement. [KeyEvent](https://developer.android.com/reference/android/view/KeyEvent)

Le routage distingue le choix d’accueil système, le raccourci local explicite, la saisie TV, puis les actions de la vue (y compris les appuis NBA). Les répétitions ne relancent pas l’application. La sortie de la fenêtre annule l’apprentissage et les pressions en cours. Aucun traitement global des chiffres, de Retour, du volume, de l’alimentation ou d’un écran de saisie tiers. Retour depuis L’Équipe peut afficher l’accueil Molotov. Home utilise le choix du système.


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
