# Télécommande de NOVA Live

## NOVA Zapping en 0.10.0

Quand NOVA est à l’écran, **123** ouvre désormais la rangée de chaînes. **‹ ›** : une chaîne, plus vite en maintenant. **↑ ↓** : cinq chaînes. **OK** : ouvrir. **123** une seconde fois ou **OK** maintenu : pavé numérique, **Retour** ramenant à la rangée. **Retour** : fermer. **Réglages → NOVA Zapping** rend le pavé direct à la touche ; une action déjà affectée dans les raccourcis est conservée. Ces directions ne changent de sens que tant que la rangée est ouverte. Hors de NOVA, rien ne change. [Mémo complet et limites](NOVA_ZAPPING.md)

Les sections qui suivent décrivent la touche avant la 0.10.0 : là où elles disent que la touche ouvre le pavé, lire « NOVA Zapping, ou le pavé si le réglage le demande ».

## Touches Netflix, Prime Video et YouTube (relevé du 9 décembre 2026)

Quand NOVA est l’accueil, ces trois touches de la RC933B ne lancent plus rien. Journal du TCL : la touche arrive (Netflix 4062, Prime Video 4099, YouTube `KEYCODE_BUTTON_3`, scan 240), `TclShortCutKeyManager` la passe au lanceur Google TV (`GlobalButtonLaunch`), puis `ActivityTaskManager` refuse le démarrage (« Background activity launch blocked », code 102). Le paquet `com.tcl.ttvs`, désactivé par le propriétaire, reçoit seulement un message à chaque appui : le réactiver ne change rien.

**Télécommande → Touches Netflix, Prime, YouTube → Activer et ouvrir Accessibilité**, puis activer **Touches applications NOVA** dans l’écran d’Android. Ce service est distinct de **Touche 123 NOVA** et de l’assistance Accueil. Il ne demande le filtre de touches que lorsque NOVA est devant, ne retient que ces trois touches de la RC933B et ne lit aucune fenêtre. Un raccourci appris dans **Raccourcis** pour la même touche (`k4062s240`, `k4099s240`, `k190s240`) remplace l’application ; « commande native » rend la touche au système. Si le service est déjà actif dans Accessibilité, le menu propose seulement « Activer » ; il liste ensuite les trois touches et l’application de chacune. Hors de NOVA, rien n’est intercepté et les touches gardent le comportement du système. Après une installation ou un redémarrage, TCL peut couper le service : NOVA le signale ; le désactiver puis le réactiver.

## Touche 123 dans NOVA (0.9.3)

La touche **123** ouvre le pavé de NOVA quand NOVA est à l’écran, sans aucune autorisation. TCL affiche en plus son message de refus au relâchement. L’assistance facultative sert à éviter ce message : **Télécommande → Message TCL sur 123 → Activer et ouvrir Accessibilité**, puis activer **Touche 123 NOVA** dans l’écran d’Android. Dans les autres applications, TCL garde son comportement (son pavé dans l’application TV, son message ailleurs). **Réglages → Télécommande → Raccourcis** permet de donner à la touche une autre action ou de la rendre au système. Après une installation ou un redémarrage, TCL peut couper l’assistance : NOVA le signale ; la désactiver puis la réactiver.

**Relevé du 5 décembre (journal de la TV, appuis réels).** La table de TCL (`TclKeyLayoutMap`) donne à la touche (code matériel 240, usage `0x000c0052`) le code **4056**, absent de la liste d’Android. La fenêtre de NOVA reçoit l’appui et le relâchement, avec ou sans l’assistance. Au relâchement, le gestionnaire de raccourcis de TCL démarre le service de pavé de l’interface système, qui affiche le message.

**Rectification.** La 0.8.0 concluait que NOVA ne recevait aucun événement exploitable et la 0.9.2 que TCL traitait la touche avant la fenêtre. Les deux étaient faux : la 0.9.2 n’acceptait que la touche sans code Android, et la page **Tester les touches TV** n’enregistrait pas le code 4056.

**Message de TCL.** Le filtre de touches d’Android passe avant le gestionnaire de raccourcis de TCL (`TclPhoneWindowManagerEx.handleKeyBeforeDispatching`) : une touche que NOVA y garde ne doit plus l’atteindre. Le journal confirme que le filtre voit la touche ; la disparition du message reste à constater. Un projet tiers décrit le même ordre sur un autre appareil TCL ([tcl-tv-launcher](https://github.com/quakeanil/tcl-tv-launcher/blob/main/docs/remote-app-buttons.md)).

**Limites.** Le service ne demande le filtrage que lorsque NOVA est au premier plan ; il ne retient que le code matériel 240 de la RC933B (fabricant `0417`, produit `0304`). Il ne demande ni événement ni contenu de fenêtre. Pendant que NOVA est à l’écran, chaque touche passe par ce filtre avant de suivre son chemin. Par la lecture du code de la TV, le volume est traité avant le filtre ; à confirmer à l’usage. La commande `adb shell input keyevent` ne passe pas par les filtres de touches : l’essai exige la télécommande réelle.

## Touche 123 : choix du pavé par TCL, relevé du 5 décembre 2026

Lecture seule de `SystemUI.apk` (désassemblé avec `dexdump`, rien d’exécuté ni modifié). `com.tcl.keyhelp.virtualkey.KeysService` reçoit `com.tcl.virtualkey.SHOW_WINDOW`, puis `SceneManager.getScene` choisit une « scène » d’après l’application et l’écran au premier plan, comparés à des listes écrites dans le code (lecteur TV TCL, guide, Netflix, Prime Video, YouTube, Spotify, centre multimédia, etc.), et d’après des propriétés système (entrée HDMI, vidéo en plein écran). Un écran absent de ces listes reçoit la scène `DEFAULT`, pour laquelle `VirtualKey.initAndShow` affiche seulement le message de refus. NOVA n’y figure pas.

Aucun nom des 20 paquets désactivés n’intervient dans ce choix : les seules mentions de deux d’entre eux (`com.tcl.guard`, `com.tcl.esticker`) dans l’interface système concernent une tuile de clé USB et la barre de son. Les listes ne sont pas lues dans un autre paquet. Réactiver un paquet n’ajouterait donc pas NOVA aux listes, et aucun n’a été réactivé. Le chemin de la touche jusqu’à ce service est décrit ci-dessus.

## RC933B et Home en 0.8.0

Un appui physique sur 123 a été suivi dans cinq applications. Dans NOVA la fenêtre n’a reçu aucun événement exploitable. Le TCL réserve son pavé à certains écrans, dont son application TV. **TV → Pavé numérique** reste le chemin utilisable dans NOVA (rectifié en 0.9.3, voir plus haut). Le service Home facultatif écoute uniquement l’apparition de l’accueil Google TV. [Mesures par application et effets du debloat](TCL_080_VALIDATION.md) · [Récupération](RECOVERY.md)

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
