# NOVA Live · 0.5.0

## NOVA Zapping en 0.10.0

La touche 123 et **Réglages → NOVA Zapping** ouvrent une rangée des chaînes actives avec le programme en cours et le suivant, par-dessus la page affichée. Elle partage le catalogue, le guide, les logos, les destinations et le pavé décrits ci-dessous. [NOVA Zapping](NOVA_ZAPPING.md)

## Pavé de la 0.7.0

Ouvrir **TV → Pavé numérique**, choisir les chiffres avec les flèches, puis valider le bouton **OK** du pavé. Les chiffres restent affichés le temps de chercher la touche suivante. Le panneau montre le logo, le diffuseur et, si le guide le permet, le programme en cours. La touche ⌫ corrige. Annuler revient à la page d’origine. Un numéro validé, une tuile et CH± utilisent la même destination configurée. Les chiffres du clavier physique conservent leur délai habituel.

## Retour du lecteur et première page

Le direct L’Équipe par 21 a été vérifié sur RED en 0.5.2. Back remonte à l’accueil Molotov. Home demande l’accueil système. Une nouvelle entrée dans TV conserve la première page et la première chaîne active, y compris si CH± mémorise 21. Le retour interne du guide conserve sa sélection. [Configurer ou restaurer Home](REMOTE_CONTROL.md)


## Ouvrir le catalogue en 0.5.2

L’entrée par l’onglet TV, y compris un nouvel appui sur cet onglet, montre la première page et donne le focus à la première chaîne active du filtre courant. Après le lancement réussi d’un diffuseur depuis le catalogue, le retour à ce catalogue applique la même règle. Avec le catalogue d’origine, TF1 est sélectionnée. Si TF1 est désactivée, ou si le filtre des favoris est actif, NOVA choisit la première chaîne admissible. Un filtre vide laisse les commandes accessibles.

En 0.5.1, l’ouverture recalculait le numéro de page à partir de la chaîne sélectionnée. Celle-ci pouvait venir d’une demande numérique ou de la dernière demande enregistrée au démarrage. La 0.5.2 conserve séparément la dernière demande pour CH± et le raccourci de dernière chaîne, la dernière destination ouverte, et la page du catalogue. Exemple : après 21 puis retour à TV, la grille s’ouvre sur la page 1 et CH+ continue depuis 21. Les rafraîchissements du guide, de l’horloge et des images laissent la page en cours. Le retour interne du guide restaure la page et la chaîne du catalogue. Le curseur temporel du guide reste indépendant.

## Utiliser le guide et vérifier un direct en 0.5.1

1. Dans le debug, choisir les données du téléviseur. Ouvrir **TV → Guide TV → Source du guide**, activer **EPGShare France**, puis autoriser. La grille et la progression se remplissent pour les chaînes couvertes. Le nom de la chaîne reste sélectionnable en l’absence de programme.
2. Pour France 2, ouvrir **Réglages → Diagnostics → Télévision → Tester une destination** et choisir France 2 puis Molotov. Essayer le candidat historique, appuyer sur Home pour revenir et consigner le résultat. Essayer ensuite la page officielle si nécessaire.
3. Après avoir reconnu le direct ou la bonne fiche, choisir **Utiliser cette destination** et confirmer. La préférence s’applique aux numéros, favoris, programmes en cours, tuiles et CH±. Après mise à jour de l’application du diffuseur, refaire la vérification.
4. Un appui long sur une chaîne donne accès à son logo personnel et à sa présentation. Les programmes, le numéro de la chaîne et le nom de l’application sont indépendants. [Mode d’emploi du guide](EPG_INTEGRATION.md) · [Crédits des logos](CHANNEL_ARTWORK.md)


Ouvrir **TV** dans la barre supérieure. La chaîne sélectionnée donne son numéro, sa destination et, quand un guide fournit des horaires, le programme en cours, sa progression et le suivant. Les flèches parcourent douze chaînes par page. OK ouvre la destination préférée. Un appui long ouvre la fiche, les autres destinations et le favori. Les deux chevrons donnent accès au reste du catalogue.

**Sur l’APK debug**, le témoin « Démo » indique des émissions fictives et des ouvertures simulées. Pour essayer TF1+, M6+, Molotov ou la TNT, passer par **Réglages → Télévision → Utiliser les données du téléviseur**. La production utilise les données réelles. NOVA laisse la connexion au compte, le profil, les éventuelles publicités et la lecture au diffuseur.

- **Mes favoris** limite le catalogue aux favoris. Choisir **Toutes les chaînes** pour revenir. **Dernière chaîne** rappelle la dernière demande réelle.
- **Pavé numérique** permet la saisie à la télécommande avec quatre flèches, OK, effacement et annulation. Les mêmes numéros fonctionnent depuis l’accueil avec une télécommande qui transmet les chiffres à Android.
- **Gérer les chaînes** permet de changer le numéro, le nom, l’identifiant XMLTV, le logo local, la destination, les favoris et la visibilité. Un numéro doit être libre parmi les chaînes actives. Les chaînes personnelles peuvent être supprimées. Un bouton avec confirmation restitue le catalogue national.
- **Guide TV** affiche deux heures et six chaînes à la fois. Choisir un programme en cours pour ouvrir sa chaîne, un programme à venir pour sa fiche, ou un nom à gauche pour consulter les horaires actuels et suivants. Les commandes parcourent les chaînes et les dates.
- **Réglages → Télévision → Sauvegarde des chaînes** enregistre un fichier JSON choisi avec le sélecteur Android. L’import validé demande confirmation avant de remplacer le catalogue. Le fichier transporte les numéros, noms, routes, favoris, identifiants de guide et options de télécommande. Les logos choisis par fichier doivent être sélectionnés à nouveau sur le téléviseur de destination.
- **Réglages → Diagnostics → Télévision** permet de comparer la page connue, la résolution locale, la dernière destination ouverte et la confirmation manuelle. Après avoir vu la chaîne dans le lecteur officiel, revenir, ouvrir sa fiche et choisir **J’ai vu cette chaîne**.

[Chaînes et numéros](CHANNEL_CATALOGUE.md) · [Compatibilité par chaîne](CHANNEL_PROVIDER_INTEGRATION.md) · [Télécommande](REMOTE_CONTROL.md) · [Guide et tuner](EPG_INTEGRATION.md) · [Essai sur RED et TCL](DECODER_REPLACEMENT_CHECKLIST.md)
