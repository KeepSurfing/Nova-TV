# Remplacement du décodeur RED

## Réception avant décision

Suivre les phases A à I sur la configuration TCL d’origine et tester chaque chaîne indispensable au foyer depuis la télécommande. Reporter séparément les droits de l’abonnement, le direct réellement reçu, les limites du constructeur et le retour à NOVA après veille. [Procédure TCL 0.6.0](TCL_FIRST_BOOT_VALIDATION.md)


## État après la RED 0.5.1

Le foyer a confirmé les directs Molotov de France 2, ARTE, BFMTV et Franceinfo, le zapping possible avec sa télécommande et le guide EPGShare après redémarrage. Les autres chaînes du foyer, les droits du compte, TF1+, M6+, la réception antenne et les commandes hors de NOVA doivent être vérifiés sur le TCL avant la décision de remplacement. [Tableau par chaîne](CHANNEL_PROVIDER_INTEGRATION.md) · [Campagne TCL](TCL_COMPATIBILITY.md)

## Décision pour le foyer · 0.5.1

La RED a confirmé le pavé physique et l’ouverture de Molotov. Le direct exact reste à vérifier chaîne par chaîne avec le compte du foyer. Sur le TCL, confirmer les applications réellement proposées, leurs droits de lecture, la disponibilité en direct des chaînes indispensables, le tuner, les retours Home, la veille et les entrées HDMI. L’EPG apporte des horaires indépendamment du droit à regarder une émission. Garder la décision de résiliation ouverte jusqu’à ces essais. [Résultats et cases à renseigner](CHANNEL_PROVIDER_INTEGRATION.md)


**Décision au 30 novembre 2026 — conserver le décodeur et le service actuel.** La liste des chaînes indispensables du foyer, les droits OTT, les lecteurs des trois applications et la télécommande TCL n’ont pas encore été validés ensemble.

| Essai essentiel | Comment rendre le résultat vérifiable | État |
| --- | --- | --- |
| Toutes les chaînes réellement regardées | Cocher les lignes utiles de la matrice, ajouter les locales et noter si Paris Première est nécessaire. | À renseigner par le foyer |
| Coût et comptes | Pour chaque chaîne, noter accès gratuit réel, connexion, profil, restriction territoriale et offre nécessaire. | À vérifier sur TCL |
| Direct et qualité | Voir le bon direct avec son et image. Noter la qualité affichée par le lecteur, les sous-titres requis, la stabilité et une éventuelle interruption. | À vérifier |
| Choix d’une chaîne | Depuis NOVA, essayer à froid, après un retour d’application et après la veille. Noter chaîne précise, rubrique, application seule, écran de compte ou échec. | À vérifier |
| Télécommande et latence | Essayer 1, 6, 10, 15, 21, 25, puis un canal 110. Tester les deux pavés, CH± et les changements entre groupes. Chronométrer de la dernière touche à la première image correcte. | Logique locale testée, matériel à mesurer |
| Guide | Comparer maintenant/suivant de trois chaînes à l’émission réellement diffusée. Refaire sans connexion avec un cache valide. | Import vérifié sur hôte, guide réel à fournir |
| Antenne et secours | Si une antenne est présente, comparer le tuner TCL, l’application TV d’origine, le retour HDMI et la reprise après veille. | À vérifier |
| Retour à l’état initial | Ouvrir le lanceur d’origine, l’entrée HDMI du décodeur et les réglages. Garder la télécommande et les branchements disponibles. | À confirmer sur appareil |

**Facultatif selon les usages du foyer** — logos locaux, favoris, logos du tuner, lecture du guide sur sept jours, rendu UHD de la fenêtre et zapping sans retour par NOVA. Si le zapping à l’intérieur d’un diffuseur est indispensable au foyer, il devient un critère bloquant. La version 0.5 traite les touches lorsque NOVA est visible.

Pour chaque essai consigner modèle, version Android, version de NOVA, version de l’application, canal demandé, action observée et délai. Éviter comptes, identifiants et photos montrant un code de connexion. Prendre une décision pour chaque chaîne indispensable après une période d’utilisation ordinaire sur le TCL. [Matrice des chaînes](CHANNEL_PROVIDER_INTEGRATION.md) · [RED](RED_CONNECT_TV_COMPATIBILITY.md) · [TCL](TCL_COMPATIBILITY.md) · [Récupération](RECOVERY.md)
