# Product and milestone scope

## 0.7.0 · accueil TCL

Les cinq onglets partagent une barre arrondie. La rangée de reprises avance carte par carte avec trois à six cartes principales et un aperçu de la suivante lorsqu’elle existe. NBA Extra est un raccourci facultatif vers le catalogue officiel. L’historique continue d’agréger les publications accessibles au téléviseur et reste indépendant du raccourci. Il n’existe pas de profil NOVA.

## Télévision · 0.5.0

Une destination TV rassemble les chaînes nationales, les numéros personnels et les favoris. Un appui bref tente la destination configurée, un appui long ouvre les autres choix et les horaires. Le guide et le lecteur ont des sources indépendantes. L’accueil cinéma, la bibliothèque, la reprise et la NBA restent accessibles par la même barre de navigation. [Parcours complet](NOVA_LIVE.md)


NOVA TV 0.3 is the local-first launcher for a French-speaking TCL 65C89L owner. The main action resumes a published movie or episode when a usable intent exists. An unavailable link opens the publisher's app with an explanation. Demo playback opens a clearly identified fictional program sheet.

Home contains navigation, clock, a selected title with optional metadata, a horizontal row with three to six visible landscape cards and a favorites dock. Empty history, limited access and an unavailable provider show different explanations. Private mode hides history and skips its query. Long OK exposes local hiding, details and opening the publisher. Settings can restore hidden programs. The app library prefers installed Leanback activities. It offers local search, video/game categories, hidden and recent apps, library and favorite order and custom art.

French and English, two surface treatments, reduced motion, clock visibility and publisher artwork consent are implemented. NBA offers date browsing, night grouping, favorite teams, service filters and optional foreground ESPN data. Live scores are visible by default. Final scores are hidden by default. Full spoiler protection covers scores, overtime information and accessibility descriptions.

The release build reads real TV data. Netflix, Prime Video and CANAL+ integration on the TCL must be verified with the official apps installed. The milestone accepts fewer than three real items whenever the device publishes fewer than three.

Continue watching retains 12 eligible items by default. Settings allow 6 or 24. A genuine unfinished episode wins within a known series. Publisher-identified NEXT and NEW episodes can follow a completed item, including a change of season. Their cards omit playback progress. NEW follows recent ongoing content. Missing episode numbers, publisher intent and duration stay unknown. On an unresolved published destination the hero offers the official app. Android permissions and each publisher determine the records available. [Framework contract](https://developer.android.com/reference/android/media/tv/TvContract.WatchNextPrograms) · [AndroidX contract](https://developer.android.com/reference/androidx/tvprovider/media/tv/TvContractCompat.WatchNextPrograms)

A single local configuration aggregates the publications available to the Android user. The clock has three sizes and an optional localized date. Automatic row density selects 3, 4 or 5 cards. The French NBA guide matches the two teams and tipoff from a published event. Diagnostics expose each data source separately. [Continue Watching](CONTINUE_WATCHING.md) · [Broadcasters](BROADCASTER_INTEGRATION.md)
