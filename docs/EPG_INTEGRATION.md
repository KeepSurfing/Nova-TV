# Guide des programmes et tuner

## Rejeu et contrôle de réception en 0.6.0

L’échantillon France du 30 novembre et le cache hors ligne servent de référence reproductible. Les diagnostics de Télévision indiquent source, heure, associations et compteurs. Sur TCL essayer l’activation, le guide du lendemain, un lancement et le redémarrage hors ligne. Vérifier LCI sur le fichier alors en vigueur avant de conclure à un défaut de correspondance. [Phase D](TCL_FIRST_BOOT_VALIDATION.md)


## Validation physique sur RED

Le contrôle 0.5.1 confirme l’activation d’EPGShare France, l’émission en cours et la suivante, la progression, les horaires, le lendemain, la navigation et la sélection d’une chaîne depuis une émission en cours. Le guide est resté disponible après redémarrage. L’absence de programme pour LCI concernait le fichier du 30 novembre. Le fournisseur, ses associations et son cache sont conservés en 0.5.2. [Mesures de la source](#mesure-du-30-novembre-2026)

## Source française en 0.5.1

La 0.5.0 proposait une importation locale et une adresse HTTPS manuelle. Une installation vierge sans grille tuner n’avait donc aucun programme. **TV → Guide TV → Source du guide** permet désormais d’autoriser EPGShare France en une fois. Le service fournit sa grille gratuitement pour un usage légal. Chaque appareil télécharge le fichier France compressé directement auprès du service. L’APK et les sources sont distribués sans copie de la grille. [Conditions de l’éditeur](https://epgshare01.online/) · [Fichier France](https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz)

Le guide s’actualise au premier plan quand sa dernière réussite a 24 h. Une erreur espace les tentatives automatiques d’une heure. Quand le serveur fournit une date de modification, une requête conditionnelle évite de retransférer le corps inchangé. Le dernier guide valide reste utilisable pendant 48 h. Le cache de la source française est indépendant de l’import manuel. Les deux acceptent jusqu’à 6 Mio comprimés. La limite décomprimée est de 48 Mio pour la source prédéfinie et 12 Mio pour l’import manuel. Le diagnostic donne l’état HTTP du dernier essai réseau de la session, la taille, la compression, les dates, le fuseau et la couverture. Les programmes sont associés par identifiant explicite, y compris les accents et l’ancien identifiant `Chérie.25.fr` pour RMC Life.

### Mesure du 30 novembre 2026

Le client HTTPS compilé de NOVA, exécuté avec le JDK sur le poste, a reçu HTTP 200 en 881 ms, puis HTTP 304 sans corps pour la requête conditionnelle. Le XML décomprimé correspond exactement à celui rejoué dans les Views Android (SHA-256 `a8477175357934c6ceccb89cddcb01cd2ca9d7d7a0c7d90fccffe32a74f0a115`). L’échantillon est un gzip de 3 186 576 octets, 29 505 386 octets décomprimés, 574 chaînes déclarées et 48 918 programmes. Toutes chaînes confondues, le guide va du 29 novembre à 01 h 00 au 4 décembre à 04 h 58, heure de Paris. Les 26 identifiants du catalogue sont présents. Les 3 310 lignes brutes associées vont jusqu’au 3 décembre à 23 h 35. À 16 h 14 et à 20 h 00 le 30 novembre, 25 chaînes avaient une émission en cours et une suivante. LCI était déclarée sans émission.

Comparaison des deux fichiers indépendamment téléchargés à 20 h 00, heure de Paris. [Guide TNT XML TV Fr](https://www.xmltvfr.fr/xmltv.php) · [Grille du 30 novembre publiée par ARTE](https://www.arte.tv/fr/guide/20261130/)

| Chaîne | Émission commune aux deux grilles | Horaire |
| --- | --- | --- |
| TF1 | Journal de 20 h | 20 h 00 – 20 h 45 |
| France 2 | Journal de 20 h | 20 h 00 – 21 h 00 |
| M6 | Le 19.45 | 19 h 45 – 20 h 40 |
| ARTE | ARTE Journal | 19 h 45 – 20 h 05 |
| Gulli | Un dîner presque parfait | 20 h 00 – 21 h 05 |
| RMC Life | Le défilé de Noël | 19 h 30 – 21 h 10 |

L’archive TNT réelle de XML TV Fr contenait 30 chaînes et 8 009 émissions, 817 089 octets compressés et une déclaration de type de document. Ce format déclenche le rejet prévu du lecteur. La grille française d’EPG.PW a aussi répondu en HTTPS. Les émissions affichées à 20 h y divergeaient sur cinq chaînes contrôlées. NOVA utilise EPGShare pour la source prédéfinie. [XML TV Fr](https://www.xmltvfr.fr/xmltv.php) · [Catalogue EPG.PW](https://epg.pw/xmltv.html?lang=en)


| Source | Mise en service | Portée |
| --- | --- | --- |
| Tuner et TV Provider Android | Ouvrir TV en mode réel, ou Diagnostics → Télévision → Actualiser la TNT | Lecture au premier plan des entrées tuner système et des chaînes lisibles. Le nom doit correspondre sans ambiguïté, le numéro officiel peut départager plusieurs résultats. Le constructeur décide de l’accès. |
| XMLTV local | Réglages → Télévision → Importer un guide XMLTV | Fichier UTF-8 ou gzip autorisé par l’utilisateur. Dans Gérer les chaînes, renseigner l’identifiant XMLTV exact pour chaque chaîne concernée. |
| XMLTV HTTPS | Réglages → Télévision → Guide HTTPS autorisé | Adresse publique de son choix, sans paramètres, identifiants ni redirection. Consentement distinct. Un téléchargement initial à la confirmation puis uniquement sur demande. |
| Démonstration debug | Témoin Démo visible | Émissions fictives hors ligne. La production ne les compile pas. |

L’identifiant `channel` d’un élément XMLTV `programme` correspond au champ « Identifiant XMLTV » de la chaîne. Les valeurs initiales figurent au catalogue. Les heures XMLTV à quatorze chiffres acceptent un décalage numérique ou Z. Une heure sans suffixe est interprétée en UTC. L’affichage utilise le fuseau du téléviseur. Les limites de l’émission déterminent le programme actuel, sa progression et la suivante, y compris à minuit ou lors d’un changement d’heure. Les informations absentes laissent la chaîne accessible.

Le parseur valide la racine, ignore les identifiants étrangers et les émissions sans titre ou horaires valides, puis limite profondeur, nombre de nœuds, plages de dates et résultats. Les DTD et entités externes sont rejetées. Plafonds de 6 Mio en entrée, 12 Mio après décompression et 16 000 programmes retenus. La résolution et la connexion HTTPS vérifient les adresses publiques, avec délais de connexion et de lecture. L’original accepté est conservé dans le cache privé Android pour remapper un identifiant hors ligne. Il expire après 48 h, puis est retiré à la prochaine lecture. Une importation invalide laisse le cache valide disponible. **Effacer le guide enregistré** le supprime. **Déconnecter le guide HTTPS** retire l’adresse et son autorisation. Un programme XMLTV prioritaire et une entrée tuner du même canal et de même début sont fusionnés.

Aucune grille commerciale n’est préchargée. Une page d’horaires accessible au public ou un agrégateur librement téléchargeable n’établit pas à lui seul un droit de redistribution. L’application laisse le choix d’une source autorisée à son utilisateur. Les horaires du hub NBA et leurs consentements restent indépendants.

Le tuner exige une entrée système de type TUNER et des colonnes accessibles au lanceur. NOVA construit l’URI Android de la chaîne reconnue et demande une activité système exportée. Le diagnostic distingue une entrée absente, un refus, un guide manquant et des chaînes visibles. La réception par antenne, l’accord réel, les logos fournis par l’appareil et la coexistence avec la TV TCL restent à valider sur place. [Android TV Input Framework](https://developer.android.com/training/tv/tif) · [Contrat des chaînes et programmes](https://developer.android.com/reference/android/media/tv/TvContract) · [Format XMLTV](https://github.com/XMLTV/xmltv/blob/master/xmltv.dtd)
