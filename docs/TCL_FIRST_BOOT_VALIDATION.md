# Première mise en service du TCL 65C89L

## Contrôle après mise à jour 0.7.0

La campagne terminée a confirmé le pavé, les destinations Molotov de 2 et 21, le guide par le catalogue, les mesures Full HD et la présence du message 123 dans Android System UI. Les validations de lecture et les touches nécessitant un choix personnel peuvent être reprises indépendamment. [Résultats de la campagne](TESTING.md)

1. Ouvrir **Réglages → Diagnostics → Affichage** et relever mode actif, fenêtre, racine, canevas et dimensions du dernier fond.
2. Dans **Télécommande → Tester les touches TV**, presser une fois 123 puis Guide. Relever code Android et scan si le test affiche un événement, ainsi que tout message constructeur. Tester Home depuis Molotov, Prime, Netflix, YouTube, TF1+ et M6+. Consigner le titulaire du rôle au moment de l’essai.
3. Depuis **TV → Pavé numérique**, composer 2, puis 21, puis un numéro à trois chiffres effectivement configuré. Attendre plusieurs secondes entre les chiffres et confirmer avec le bouton OK du pavé. Distinguer ouverture du diffuseur et bon direct. Tester CH± et le pavé externe en contexte autorisé.
4. Traverser Accueil → TV → NBA → Accueil, puis changer rapidement de direction. Sur la rangée, aller jusqu’au dernier média puis revenir. Vérifier cadre, focus et fond. Refaire en densité trois et six cartes.
5. Activer **Réglages → NBA Extra → Afficher en première position**. Comparer un direct réellement programmé et le catalogue en dehors de la diffusion. Noter la fiche atteinte, le replay proposé et la disponibilité effective de « depuis le début » dans CANAL+.
6. Reprendre le protocole A/B/A de Prime, les directs, le guide, le tuner avec antenne, l’entrée HDMI et la veille. Les contrôles de lecture et les touches physiques exigent le matériel et les droits du foyer.

Prévoir la télécommande, une clé USB contenant l’APK debug 0.6.0 et, si disponible, une antenne TNT. Une seconde personne peut noter les résultats. Tout le parcours principal se fait à la télécommande. Le panneau annoncé est 3 840 × 2 160. Relever séparément la résolution de sortie et celle de la fenêtre NOVA.

Pour chaque essai, noter sa lettre et son numéro, la date, la version de l’application et le résultat observé. Utiliser **réussi**, **échec**, **indisponible sur cet appareil**, **limité par l’éditeur** ou **non testé**. Une ouverture d’application et le démarrage du bon direct sont deux résultats différents.

## A · État d’origine, avant installation

1. Photographier ou recopier le modèle, la version Android, le correctif, le micrologiciel et le modèle inscrit sur la télécommande. Omettre identifiants de série, comptes et adresses réseau.
2. Depuis Google TV, tester Home, Back, YouTube, Netflix, autres raccourcis, volume, sourdine, alimentation et entrée HDMI. Repérer le pavé numérique virtuel.
3. Vérifier la connexion, la présence du menu de mise à jour et les modes vidéo proposés. Noter la fluidité de départ, un cycle veille/réveil et le comportement de la source HDMI.
4. Dans Play, relever la disponibilité de TF1+, M6+, Molotov, CANAL+, NBA, Prime, Netflix, Disney+ et YouTube.

## B · Installation et récupération

1. Installer l’APK debug signé. Lors d’une mise à jour, comparer avant/après les favoris, affectations de chaînes, source EPG et préférences cinéma. Lancer NOVA depuis Applications.
2. Choisir les données du téléviseur si le debug affiche « Démo ». Accorder l’accès TV voulu. Activer indépendamment les images éditeur, le guide France et ESPN selon les usages.
3. Ouvrir **Réglages → Télécommande → Bouton Home**. Noter l’accueil précédent, demander NOVA et confirmer dans Android. Tester une fois la restauration de l’accueil d’origine. Rechoisir NOVA si souhaité. Garder l’accès aux paramètres Android.
4. Dans **Réglages → Historique local des reprises**, lire la notice et activer si souhaité. Noter les compteurs avant/après.

## C · Télécommande

1. Essayer Home depuis NOVA, Molotov, Prime, Netflix et YouTube, et noter l’écran obtenu. Back dans Molotov peut remonter à son propre accueil. Tester volume, sourdine et veille en lecture.
2. Tester YouTube depuis l’accueil d’origine puis NOVA. Si le bouton natif fonctionne, le conserver. Sinon essayer l’apprentissage d’une touche programmable dans **Télécommande → Bouton YouTube**, tester un appui puis un maintien, et supprimer l’association.
3. Ouvrir **Télécommande → Tester les touches TV**. Tester le pavé physique et virtuel, CH±, les flèches et OK. Noter les événements reçus. Une touche réservée par le système peut ne produire aucune ligne. Terminer l’essai avant de saisir un code privé.
4. Composer 2 puis 21 dans NOVA. Essayer CH± dans le lecteur externe pour identifier le comportement propre du téléviseur. Revenir avec Home et refaire après veille.

## D · Télévision et guide

1. Installer les applications officielles choisies depuis Play. Pour chaque chaîne nécessaire au foyer, utiliser **Réglages → Télévision → Diagnostic télévision → Tester une destination**. Noter paquet/version, candidat, résolution Android, accueil ou fiche, puis chaîne effectivement en direct. Ne confirmer et sauvegarder que le direct vérifié. [Matrice par chaîne](CHANNEL_PROVIDER_INTEGRATION.md)
2. Vérifier TF1 et les autres chaînes du groupe, M6 et celles du groupe M6, puis les chaînes Molotov. Refaire L’Équipe par 21. Les cinq confirmations RED sont des points de comparaison.
3. Au retour, rouvrir TV. Vérifier page 1 et première chaîne active, puis CH+ à partir de la dernière demande. Essayer le retour interne du guide sur une autre page.
4. Activer EPGShare France. Contrôler maintenant, ensuite, horaires, progression et lendemain. Ouvrir la chaîne d’une émission en cours. Après redémarrage, essayer le guide en cache y compris momentanément hors ligne.

## E · Streaming et historique

1. Dans Prime A, interrompre deux contenus distincts puis revenir et actualiser. Relever publiés, conservés, heure et différences. Passer en B et répéter avec deux autres contenus. Parcourir la rangée au-delà des premières cartes. [Parcours A/B/A](CONTINUE_WATCHING.md)
2. Redémarrer NOVA puis le téléviseur. Vérifier la présence des titres A et B et leurs libellés. Retirer un ancien titre, actualiser deux fois et repasser en A. Un épisode republié redevient courant. Vérifier sa réintégration à l’historique après une nouvelle progression.
3. Tester un lien Prime à froid puis à chaud, noter fiche, sélecteur et reprise réelle. Comparer les traces de **Diagnostics → Lecture**. Vérifier les illustrations et un épisode suivant publiés.
4. Noter version Netflix, autorisation, Watch Next brut, chaînes de Netflix, aperçus et reprises, puis comparer avec l’accueil Google TV. Tester un lien seulement s’il est publié. Essayer Disney+ de la même façon si disponible.

## F · NBA

1. Essayer un match Prime inclus, une diffusion beIN avec CANAL+ installé et le repli League Pass. Comparer fiche, bonne chaîne et lecture effective avec l’abonnement du foyer.
2. Vérifier appui court, maintien, retour et protection des résultats. Pendant un vrai match en cours, vérifier score, quart-temps et horloge avec une seconde source datée.

## G · Affichage et endurance

1. Ouvrir **Réglages → Téléviseur et compatibilité**. Noter modes disponibles et actif, densité, écran logique, fenêtre, racine, fond et taille décodée après sélection d’une série. Une sortie UHD peut accompagner une fenêtre Full HD.
2. Comparer Classique, Naturel, Cinéma et Intense sur deux illustrations contrastées. Vérifier l’image derrière les cartes, les contours, les ombres, la lisibilité à distance, le retour au fond neutre et la netteté du texte.
3. Vérifier les délais au premier focus, au suivant, après redémarrage et après 30 minutes. Noter PSS, cache et mesure de trames au début et à la fin, avec la même navigation. Consigner séparément les mesures CPU/GPU si un outil externe autorisé les rend disponibles.
4. Redémarrer, parcourir rapidement une longue rangée, changer d’application, laisser la TV en veille et la réveiller. Observer sélection, retour et réactivité. Refaire sur démarrage à froid. [Mesures facultatives par ADB](HARDWARE_DIAGNOSTICS.md)

## H · Tuner facultatif

Avec une antenne, vérifier d’abord la TNT depuis l’application TV d’origine. Dans NOVA, lancer la lecture des entrées tuner et des chaînes exposées, puis tester une chaîne appariée. Noter si une destination s’ouvre et si la chaîne reçue correspond. Conserver la configuration du tuner.

## I · Décision après réception

Reporter les observations dans la matrice du foyer. Décider du remplacement du décodeur à partir des directs réellement disponibles, des abonnements, du retour Home, du guide, de la stabilité et des usages HDMI/veille. Garder la configuration TCL d’origine pendant toute cette campagne.
