# Diagnostic du téléviseur

**Réglages → Téléviseur et compatibilité** ouvre aussi la rubrique Téléviseur du diagnostic. Les lignes sont sélectionnables à la télécommande pour lire le détail. Le modèle, le build et le correctif servent à rendre un résultat reproductible. Le rapport affiche le mode de sortie Android, ses alternatives, la taille logique, la densité, la fenêtre et la racine mesurées. Après une illustration effectivement affichée, il donne la dernière vue de fond et son image décodée. Le volet Affichage détaille le cadrage. Le délai entre focus et premier dessin complète la durée de chargement du fond. Le compteur tuner reprend la dernière lecture effectuée dans TV. Les informations disponibles dépendent du micrologiciel.

Le volet Téléviseur indique également l’accueil résolu, le rôle proposé, les consentements, la présence des éditeurs et la résolution de leur activité de lancement. La PSS est celle du processus NOVA. « Mesurer 5 secondes » compte les trames de la fenêtre et celles dépassant le budget du taux de rafraîchissement rapporté. Utiliser les flèches pendant l’essai. Une fenêtre immobile peut ne produire aucune trame. Le délai de création couvre la première mise en page de cette activité. Le diagnostic Illustrations détaille chargement, décodage et provenance du cache. Les durées sur hôte ne mesurent pas la dalle du TCL.

## Collecte Windows facultative

Le parcours à la télécommande suffit pour la réception. Si le propriétaire a déjà activé ADB et accepté cet ordinateur sur le TCL, il peut lancer depuis le dépôt :

```powershell
python tools/nova_tv_diagnostics.py --authorized-tv
```

Si plusieurs appareils sont autorisés, ajouter `--serial IDENTIFIANT_ADB`. Si ADB est hors du PATH, ajouter `--adb "C:/Android/platform-tools/adb.exe"`. Le script vérifie la présence d’Android TV avant la collecte et affiche un rapport JSON à l’écran. Chaque commande a un délai maximum de 15 secondes. Il extrait des champs précis de getprop, wm, display, window, meminfo, gfxinfo, activity, tv_input et des paquets connus. Les valeurs vides signalent les informations non lues ou les formats non reconnus. Le compteur tuner dénombre les mentions de type visibles dans le rapport système.

Le rapport omet numéros de série, adresses réseau, titres de fenêtres, identifiants de compte, journaux bruts et historique de lecture. Les diagnostics locaux de NOVA sont disponibles sur l’écran du téléviseur. Le script ne réalise ni installation ni changement de paramètre. Sa validation sur la RED protégée et le TCL n’a pas été effectuée. [Référence Android Debug Bridge](https://developer.android.com/tools/adb)
