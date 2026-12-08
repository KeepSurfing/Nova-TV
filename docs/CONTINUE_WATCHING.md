# Continuer à regarder

## 0.10.3 · les copies ne dépendent plus de l’affichage

Cause établie sur le TCL en 0.10.1 : une reprise Prime Video restée sans visuel n’avait ni adresse d’image ni copie. NOVA ne gardait les adresses que depuis la 0.9.0, et les copies de la 0.9.1 ne se faisaient qu’à l’affichage : un titre loin dans la rangée pouvait quitter les publications sans avoir été montré.

Après chaque lecture des publications, `NovaKeeper` demande désormais la carte et le fond de chaque titre publié que l’historique conserve et qui n’a pas encore de copie. Il attend 1,5 s, ne demande qu’une image à la fois, laisse passer toute image attendue par la page, ne garde rien de décodé en mémoire et s’arrête dès que NOVA quitte l’écran. Il ne fait rien sans l’accord des illustrations, sans historique ou sans réseau. Une image impossible à obtenir n’est redemandée qu’après 15 min, à la lecture suivante : aucune minuterie ni tâche de fond n’est ajoutée.

**Limites.** Une reprise déjà retirée des publications sans adresse ni copie ne peut pas être retrouvée : repasser par le profil du titre, puis ouvrir NOVA, suffit. Le plafond des copies reste de 48 Mio ; au-delà, les plus anciennes sont effacées. Un éditeur qui ne publie que le dernier profil utilisé ne laisse lire un titre que tant que ce profil est actif et que NOVA est revenu à l’écran.

## 0.9.1 · images d’une reprise d’un autre profil

Retour du propriétaire sur la 0.9.0 : un film commencé sur un autre profil Prime Video reste dans la rangée, sans image sur la carte ni en fond. Le fournisseur TV ne laisse lire ses lignes qu’aux applications autorisées : la forme des adresses publiées par Prime n’a pas pu être relevée depuis le PC, et la cause exacte n’est donc pas établie. Trois causes sont possibles : une adresse que l’historique n’archive pas (`content://`, paramètre, signature), une adresse devenue illisible, ou une reprise enregistrée avant la 0.9.0, qui ne gardait aucune image.

Quand l’historique est activé, NOVA garde désormais **une copie privée de l’image qu’elle a affichée** pour un titre conservé (carte et fond). La copie sert quand le titre n’est plus publié et qu’aucune adresse gardée ne répond. Les copies sont rangées sous des empreintes, hors du cache et hors des sauvegardes, limitées à 48 Mio, effacées avec le titre, avec l’historique ou avec l’accord des illustrations. Aucune adresse et aucun lien de lecture ne sont ajoutés à ce qui est archivé.

**Limite (levée en partie par la 0.10.3, ci-dessus).** Une image jamais affichée par NOVA 0.9.1 ne peut pas être retrouvée : repasser une fois par le profil du titre, puis ouvrir NOVA, suffit à créer la copie. **Diagnostics → Illustrations** compte les copies et indique « copie de NOVA » comme origine.

## 0.9.0 · pourquoi des reprises disparaissaient

Aucun relevé du téléviseur n’isole encore la cause du cas Prime signalé après un changement de profil. La lecture du code et des essais sur l’hôte ont établi six défauts qui font perdre une reprise, indépendamment de l’éditeur. Tous sont corrigés.

| Défaut de la 0.8.8 | Règle en 0.9.0 |
| --- | --- |
| Une seule chaîne de reprise illisible rendait la lecture « incomplète » : plus rien n’était archivé | Watch Next lu avec succès suffit à archiver ; la lecture est marquée partielle et ne sert pas à comparer deux publications |
| Le refus d’une chaîne d’aperçu effaçait tout l’historique | Seuls le refus de Watch Next et le mode privé effacent |
| Une horloge en retard (après une coupure de courant) faisait expirer et supprimer toutes les entrées | Une entrée datée « dans le futur » est récente ; la durée de conservation s’applique à partir de son échéance réelle |
| Une entrée « à voir plus tard » du même contenu, par exemple dans un autre profil, supprimait la reprise | La liste à voir reste hors de la rangée et ne supprime plus rien |
| Une proposition d’épisode suivant supprimait l’épisode encore publié en cours | Tant qu’un épisode de la série est en cours, la proposition reste en attente, comme à l’écran |
| Une ligne sans identifiant de contenu ni numéros d’épisode n’était jamais conservée | L’identifiant lu dans le lien Prime (`asin`, `contentId`, `gti`) ou Netflix (numéro de contenu) en tient lieu, sous forme d’empreinte |

**Diagnostics → Continuer à regarder** affiche par application les titres **sans identité stable, non conservables**. Un nombre non nul pour Prime Video désigne les titres que NOVA ne peut pas garder.

L’historique conserve aussi le titre d’épisode, la date de première observation, le type de reprise et les adresses d’images HTTPS sans paramètre, signature ni jeton, pour que la carte d’une ancienne reprise garde son illustration (sous le consentement habituel). Depuis la 0.9.1, la copie privée prend le relais d’une adresse expirée. Aucun lien de lecture n’est archivé. La durée, la capacité, l’effacement et l’exclusion des transferts ne changent pas.

À vérifier sur le TCL : historique activé et compteurs avant, la séquence A/B/A ci-dessous avec deux profils Prime, puis le nombre de titres sans identité.

## Publications mesurées sur le TCL en 0.7.0

L’autorisation de lecture des programmes était accordée et l’historique local déjà activé sur l’installation du propriétaire. Netflix 13.2.4 build 28901 publiait deux lignes Watch Next accessibles à NOVA, toutes deux de type CONTINUE. Le relevé n’a trouvé aucune chaîne Netflix accessible ni programme de prévisualisation accessible. Aucun titre ni identifiant personnel n’a été consigné. Le test de persistance entre profils est couvert par le banc de tests. Une reprise réelle après sélection manuelle de profils Prime reste à vérifier sur le TCL.

## Rangée et raccourci NBA Extra en 0.7.0

L’index de défilement et l’identité sélectionnée survivent à la reconstruction de la rangée. Quand un titre disparaît, NOVA cherche une publication de même identité ou de la même série puis la position disponible la plus proche. La dernière carte peut être affichée jusqu’à son bord droit. La sélection pilote immédiatement le texte et la demande de fond. Les réponses d’illustrations périmées sont écartées.

L’activation de NBA Extra est indépendante de l’historique privé. La carte porte un identifiant de raccourci et occupe la première position sans consommer le quota de publications. Une publication CANAL+ intitulée NBA Extra est masquée dans cette présentation pendant que le raccourci est actif. Les règles de collecte, de suppression locale et de durée des observations restent celles de la 0.6.0.

## 0.6.0 · historique local des reprises

Sur la 0.5.2, le réglage de production était désactivé et enfoui sous trois menus. Le dépôt privé survivait au redémarrage, mais recevait uniquement le résultat déjà limité pour l’accueil. Les titres disparus ne pouvaient utiliser que les places encore libres. L’absence d’identifiant de contenu pouvait aussi empêcher la conservation. Le relevé RED ne permet pas de savoir lequel de ces facteurs concernait chaque série Prime.

**Réglages → Accueil → Continuer à regarder → Historique local des reprises** et la première ligne des Réglages ouvrent le même écran. Si le debug affiche Démo, l’activation bascule vers les données du téléviseur. Activer déclenche immédiatement une nouvelle lecture des publications accessibles. L’écran donne les nombres publiés et conservés, la durée (7, 14, 30 ou 90 jours), la capacité (24, 48 ou 96) et l’effacement. Une première activation propose 30 jours et 48 titres. Le consentement et le délai des utilisateurs de la 0.5.2 sont respectés.

Le dépôt existant reçoit les candidats admissibles avant la limite de la rangée. L’identité combine l’éditeur et son identifiant de contenu. À défaut, une série identifiée avec saison et numéro d’épisode fournit une autre identité stable. Un titre seul ne suffit pas. Relecture identique et changement de numéro de ligne ne font pas remonter artificiellement un ancien épisode. L’horodatage d’engagement publié est prioritaire. À défaut, NOVA utilise la première observation ou un changement de progression.

Les titres actuellement publiés passent en tête. Les anciens restent accessibles en défilant, même si les premières cartes sont toutes occupées. **Dernière reprise connue** signale une reprise disparue et **Dernier épisode proposé** identifie une offre d’épisode réellement publiée. Aucune barre ancienne n’est présentée comme synchronisée. Les épisodes terminés, explicitement masqués ou remplacés par un suivant numéroté de la même série sont écartés. Un échec de lecture conserve l’historique disponible. Le refus d’autorisation ou le mode privé l’efface. Les titres d’une application désinstallée sont purgés au premier plan.

OK utilise le lien actuel s’il existe. Pour une observation ancienne contenant une référence de catalogue publique reconnue (Netflix ou Prime), NOVA reconstruit sa page officielle et vérifie que le paquet éditeur l’accepte. Sinon, il ouvre l’application. Les adresses signées ne sont jamais archivées. Le diffuseur choisit le profil, les droits et la position réelle.

**Appui long → Retirer de l’historique NOVA** efface le titre et garde temporairement une empreinte de suppression. Une republication courante reste affichable. Elle peut être conservée à nouveau après une nouvelle date d’engagement ou une progression différente. Effacer l’historique ou désactiver la fonction efface également ces empreintes. L’effacement ne change rien aux publications des applications.

### Essai A/B/A sans ordinateur

1. Activer l’historique avec les données du téléviseur. Interrompre deux contenus sous le profil A. Revenir, actualiser et noter les deux compteurs dans les réglages ainsi que l’heure du relevé réussi.
2. Sous B, interrompre deux contenus distincts. Revenir et actualiser. Comparer ajouts, retraits et modifications dans **Diagnostics → Continuer à regarder**. Parcourir toute la rangée et vérifier les libellés historiques.
3. Relancer NOVA puis redémarrer le téléviseur. Comparer les compteurs. Retirer un ancien titre puis actualiser deux fois.
4. Repasser en A et noter les contenus republiés, l’absence de doublons et l’effet d’une progression supplémentaire. Un changement seul ne donne pas sa cause. Netflix et Disney+ suivent le même circuit pour les données que ces applications publient effectivement.

À froid comme à chaud, le lien actuel reconstruit est un ACTION_VIEW ciblé. NOVA ne lui ajoute aucun des drapeaux NEW_TASK, CLEAR_TASK, CLEAR_TOP, MULTIPLE_TASK ou SINGLE_TOP. Le repli utilise l’intention du lanceur Android et en affiche les drapeaux effectifs. Sur la RED, Prime présente son sélecteur puis reprend le bon contenu. La cause interne et le comportement du TCL restent à vérifier.


## 0.5.2 · comparer deux publications Prime

Une lecture réussie de la 0.5.1 remplaçait la collection affichée. NOVA lisait tous les éditeurs visibles, puis filtrait les contenus admissibles, dédoublonnait par éditeur et identité et appliquait la limite d’affichage. Des épisodes avec des identifiants de contenu distincts restent distincts. En l’absence d’identifiant de contenu publié, le numéro de ligne appartient à la publication courante. Il ne suffit pas pour archiver un épisode. Les données observées sur RED ne précisent pas si Prime remplace les lignes, réutilise leurs numéros ou cesse de les publier après un changement de profil. Android prévoit aussi la mise à jour ou le retrait lorsque le contenu est terminé ou qu’un épisode suivant devient disponible. [Contrat Watch Next](https://developer.android.com/reference/android/media/tv/TvContract.WatchNextPrograms) · [Consignes aux éditeurs](https://developer.android.com/training/tv/discovery/guidelines-app-developers)

Le diagnostic **Réglages → Diagnostics → Continuer à regarder** compare deux lectures complètes réussies du fournisseur TV. Il compte par application les lignes normalisées, les ajouts, les retraits et les modifications de métadonnées. Le numéro de ligne, isolé par paquet et source, sert à comparer deux publications. Un remplacement de ligne peut donc apparaître comme un retrait et un ajout. L’heure de la dernière lecture complète et le dernier changement restent lisibles après une nouvelle lecture identique, y compris si aucune ligne ne subsiste. Un échec temporaire ne constitue pas un relevé vide. Les comparaisons restent en mémoire.

1. Dans Prime avec le profil A, interrompre un épisode identifiable. Revenir avec Home, actualiser le diagnostic, relever les compteurs Prime et l’heure de réussite.
2. Choisir le profil B dans Prime, interrompre un épisode différent, puis refaire le même relevé. Noter les ajouts, retraits et mises à jour.
3. Revenir au profil A et répéter. Comparer les compteurs aux épisodes que le foyer reconnaît visuellement sur l’accueil. Les captures du diagnostic peuvent omettre tout écran de profil ou de contenu.

### Reprises précédemment détectées

**Réglages → Accueil → Continuer à regarder → Reprises précédemment détectées** permet d’activer la conservation locale. Elle est désactivée à l’installation. Une seule configuration couvre tous les services et profils visibles. Le délai initial est de 14 jours, réglable à 7, 14 ou 30 jours. Le stockage privé garde au plus 48 titres admissibles possédant un identifiant de contenu éditeur. Les publications actuelles occupent d’abord les places de la rangée configurée. Les places restantes peuvent présenter une **Dernière reprise connue**.

Un titre historique conserve le nom, l’application, la saison et l’épisode disponibles, des empreintes d’identité et la date de dernière observation. La carte ne réaffiche ni barre ni position anciennes. Les images et liens de lecture ne sont pas archivés. Une publication actuelle correspondante prend la priorité. Sinon, OK ouvre l’application officielle. Une disparition seule reste de cause inconnue. Une fin attestée, un retrait explicite, une entrée de liste à voir ou un épisode suivant numéroté de la même série écartent l’historique concerné. Sans preuve d’ordre, NOVA conserve le libellé historique.

Un appui long retire un ancien titre. Le réglage permet d’effacer les titres conservés ou de désactiver et effacer. Si la conservation reste active, de futures lectures réussies peuvent de nouveau enregistrer les contenus effectivement publiés. Le mode privé, le refus d’accès et la désinstallation donnent lieu à un nettoyage. [Règles de confidentialité](PRIVACY.md)

### Dernière vérification du lancement Prime

À froid comme à chaud, le chemin du code est identique. NOVA reconstruit ACTION_VIEW à partir du lien publié, cible le paquet Prime et conserve uniquement les identifiants de contenu autorisés. Le lien reconstruit ne demande ni effacement ni recréation de la tâche. Si le lien manque, est refusé ou échoue, NOVA utilise l’activité de lancement fournie par Android, avec ses propres drapeaux effectifs. Le diagnostic distingue ces chemins. La RED reprend le contenu après le choix du profil. Le sélecteur présenté à chaud reste une limite observée de l’interaction avec Prime ; sa cause interne et sa présence sur TCL restent inconnues. Le rapport 0.5.1 confirme le retour à NOVA depuis les applications. Netflix conserve ses compteurs nuls sur la RED ; l’essai sur TCL reste ouvert.

## Prime et Netflix sur la RED · 0.5.1

Le lien de reprise Prime publié est reconstruit en ACTION_VIEW et ciblé sur le paquet de Prime. Seuls les identifiants de contenu compatibles sont repris. Le diagnostic affiche les drapeaux effectifs et distingue l’ouverture du contenu de celle de l’application. La RED a repris à froid après choix du profil. À chaud, Prime a de nouveau présenté le sélecteur. Refaire le même titre et la même session en photographiant les deux traces de NOVA. Le choix du profil et de la tâche à reprendre appartient à Prime.

Netflix 13.2.3 sur cette RED a fourni zéro entrée de reprise accessible. NOVA continue de lire les publications compatibles de tous les éditeurs et conserve une liste vide quand le fournisseur est vide. Back suit la pile propre à Netflix et peut rester dans Netflix. Home demande au système son accueil configuré. Le rôle d’accueil de NOVA et les règles de la box déterminent la destination. [Contrat Watch Next](https://developer.android.com/training/tv/discovery/watch-next-add-programs)


**Relevé RED Connect TV V3, Android 12, 29 novembre 2026 à 20 h 56.** La lecture a réussi avec l’autorisation TV. Deux entrées Watch Next CONTINUE de Prime Video ont franchi chaque étape, de la normalisation à l’affichage. Netflix a fourni zéro ligne Watch Next accessible. Sur 272 chaînes, la recherche ciblée a trouvé zéro programme de reprise. Aucun rejet, doublon ou épisode différé. Le propriétaire confirme que les illustrations Prime s’affichent désormais sur sa TV Full HD.

## Contrôle sur téléviseur en 0.4

La 0.3 reconstruisait un VIEW lié au paquet, conservait l’URI, supprimait les extras et pouvait ouvrir simplement l’application. La photo du sélecteur de profils ne révèle pas le chemin emprunté. La 0.4 résout le lien de l’éditeur directement avec Android. Elle préserve les paramètres de l’URI et, pour Prime, les identifiants texte bornés `asin` et `contentId` s’ils sont fournis. Leur nécessité sur RED reste inconnue. La reconstruction écarte les composants imposés, sélecteurs, autres extras et drapeaux du fournisseur. Un lien d’éditeur peut aboutir au lecteur, à une fiche ou à la série selon la décision de Prime.

1. Lors du premier lancement Prime après un démarrage normal de la box, ouvrir une carte A. Si Prime demande un profil, le choisir et noter où il arrive. Revenir avec Accueil et photographier **Réglages → Diagnostics → Lecture**.
2. Prime étant encore en mémoire, essayer A, puis une autre carte B et, si l’éditeur en publie un, un épisode suivant. Pour chaque essai, relever le lien utilisé, le repli, le résultat Android et la destination réellement observée après le choix de profil.
3. Sur la même carte, maintenir OK puis choisir l’ouverture de l’application source. Comparer la destination à celle du premier appui court. Le choix du profil appartient à Prime et aucun écran NOVA ne peut observer la lecture qui suit.
4. Pour Netflix, interrompre un épisode identifiable, revenir normalement à l’accueil, puis ouvrir l’accueil d’origine via les paramètres système. Relever séparément la reprise **dans Netflix**, sur l’accueil d’origine et dans NOVA. Vérifier les réglages système disponibles de la chaîne « À suivre », revenir dans NOVA, puis ouvrir **Diagnostics → Continuer à regarder → Inspecter les aperçus**. Comparer version, accès, compteurs et chaînes. Photographier seulement le diagnostic anonymisé.

La requête d’inspection ne charge que le propriétaire des aperçus et les compte. Une chaîne de recommandations reste exclue. Une permission refusée, un fournisseur indisponible et une lecture réussie avec zéro résultat ont des états distincts. La version Netflix, la certification et le lanceur opérateur pourraient influer sur la publication. Aucun relevé disponible ne permet de leur attribuer la cause. Plume lit également les données TV publiées. Un accueil partenaire peut intégrer ses propres sources. La consultation des sessions actives générales nécessite une permission système ou un accès aux notifications accordé à un service. NOVA ne dispose d’aucun de ces accès et une session active ne représente pas un historique persistant. [Watch Next pour Android TV](https://developer.android.com/training/tv/discovery/watch-next-add-programs) · [Accès aux sessions multimédias Android](https://developer.android.com/reference/android/media/session/MediaSessionManager#getActiveSessions(android.content.ComponentName))

## Lecture et classement

NOVA interroge Watch Next sous sa propre identité Android. Il lit aussi les programmes des chaînes dont le nom désigne explicitement une reprise, si l’éditeur de la ligne correspond à la chaîne et publie une position positive. Les projections demandent les champs facultatifs par leur nom. Après un rejet de colonne, NOVA identifie le sous-ensemble pris en charge et le réutilise. Les lectures ont lieu au premier plan au démarrage, au retour, après changement des programmes ou des applications, après autorisation et sur demande. Une seconde lecture à 2,8 secondes laisse à l’éditeur le temps de publier.

CONTINUE accepte une durée, une position ou un lien absents. NEXT et NEW demandent un indice d’épisode. Un horodatage absent ou invalide laisse l’entrée admissible avec une priorité temporelle plus faible. WATCHLIST, les lignes masquées, les contenus terminés et les suggestions sans preuve de reprise sont écartés. L’identifiant de contenu est associé au paquet éditeur. La reprise d’un épisode peut différer la proposition suivante de la même série. Plusieurs épisodes interrompus avec des identifiants distincts peuvent rester visibles. Le nombre retenu vaut 12 par défaut, réglable à 6 ou 24. La sélection suit l’identifiant pendant un rafraîchissement.

Les identités Netflix et Prime connues servent de choix initiaux du dock et de références de diagnostic. Chaque paquet peut publier des lignes. Les activités TV et les activités d’application compatibles sont découvertes auprès du système. Une nouvelle activité exportée peut ainsi rejoindre la bibliothèque, puis les favoris. En cas de lien inutilisable, NOVA propose l’application de l’éditeur. La lecture et le profil actif dépendent de celle-ci. Tous les profils accessibles de l’utilisateur Android partagent le même accueil NOVA.

## Ce que le diagnostic permet de conclure

Dans **Réglages → Diagnostics → Continuer à regarder**, relever l’état de lecture, le paquet, ses lignes Watch Next et aperçu, ses entrées admissibles, ses entrées retenues et les motifs de rejet. Le compteur brut précède la normalisation. Un zéro après lecture réussie indique qu’aucune ligne de cette source n’a été livrée à NOVA dans cette requête. Un point d’interrogation indique une lecture non établie. Comparer les instantanés après retour d’une application et après Actualiser. L’historique conservé temporairement en mémoire porte une indication en cas d’indisponibilité.

Plume au commit b911f064 utilise une projection commune, la permission TV et des intégrations de métadonnées supplémentaires. En 0.2, NOVA pouvait perdre une requête à cause d’une colonne facultative, éliminer un épisode sur un seuil de progression ou sous un identifiant de série partagé, et couper la liste à trois titres. L’absence d’une illustration ou d’un lien de lecture n’exige aucune de ces exclusions. Ces défauts pouvaient toucher Netflix comme tout autre éditeur. Aucun relevé de la RED n’établit encore lequel intervient sur cet appareil. [Source de Plume](https://github.com/aradhyas8/Plume_Launcher/tree/b911f064) · [Contrat Android](https://developer.android.com/reference/android/media/tv/TvContract.WatchNextPrograms)

CleanYourTV décrit des résultats différents suivant le téléviseur et le micrologiciel, dont deux entrées Netflix rapportées sur un TCL C6K sous Google TV 14. Dans le fork UI, WatchNext.java lit WatchNextPrograms et les chaînes de reprise, demande miniature et affiche, ignore WATCHLIST et intercepte les refus de lecture. Ces chemins reposent également sur les publications accessibles au lanceur. Les sessions média actives ont une durée de vie courte et leur accès complet nécessite un privilège ou une autorisation de listener. NOVA utilise les publications de reprise disponibles sans enregistrer de service permanent. [Observations CleanYourTV](https://github.com/Gathin23/cleanyourtv/blob/main/docs/watch-next.md) · [Implémentation WatchNext du fork UI](https://github.com/matheus-caldeira/cleanyourtv-ui/blob/main/launcher-ui/app/src/io/cleanyourtv/ui/WatchNext.java) · [MediaSessionManager](https://developer.android.com/reference/android/media/session/MediaSessionManager)

## Illustrations

La 0.2 choisissait une seule adresse de média. Un échec sur celle-ci empêchait d’essayer l’autre image publiée. Les téléchargements étaient désactivés par défaut et le refus des redirections pouvait également laisser une carte vide. La 0.3 conserve miniature, affiche, proportions, logo et éventuel fond d’éditeur. Le logo reste séparé. Une carte privilégie un paysage. Le fond privilégie une illustration de fond et compose une affiche verticale avec le décor neutre. Le décodeur essaye l’image suivante si la précédente échoue.

Dans **Réglages → Diagnostics → Illustrations**, regarder les champs présents, le protocole, le résultat de la carte et du fond, les dimensions et la catégorie du dernier échec. Autoriser les images HTTPS directement depuis l’accueil lorsqu’une entrée le demande. Le même choix se trouve dans **Réglages → Confidentialité → Illustrations des films et séries**. Le réglage fonctionne indépendamment de la NBA. Une adresse signée expirée ou une réponse 403 exige une nouvelle publication ou une permission de l’éditeur. Le rapport local omet les URL et les titres. [Protocole RED](RED_CONNECT_TV_COMPATIBILITY.md)

Le code historique de recherche TMDB existe dans Plume. L’accueil NOVA ne l’appelle pas. L’accès nécessite une clé et des obligations d’attribution. Une recherche de titre communiquerait aussi ce titre à un tiers et pourrait sélectionner une œuvre homonyme. La version livrée se limite aux illustrations déjà publiées. [Conditions et FAQ TMDB](https://developer.themoviedb.org/docs/faq)
