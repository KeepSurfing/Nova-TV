# NOVA TV

## NOVA TV 0.8.0

Sur l’accueil, Gauche et Droite ouvrent l’onglet ciblé. Bas entre dans sa page. Le focus sur une reprise agrandit la rangée entière et masque le menu. Haut retrouve l’onglet Accueil. Sur le TCL 65C89L, **Réglages → Télécommande → Bouton Home** permet de vérifier où Android envoie Home et de choisir l’assistance facultative. Pour saisir une chaîne, ouvrir **TV → Pavé numérique**. [Réception sur le TCL](docs/TCL_080_VALIDATION.md) · [Galerie](docs/visual-qa/0.8.0/README.md)

## NOVA TV 0.7.0

Le pavé de **TV → Pavé numérique** garde les chiffres pendant la navigation. OK confirme la chaîne. **Réglages → Télécommande → Raccourcis** associe une touche reçue par NOVA au guide, au pavé, à NOVA Live ou à une application installée. **Réglages → NBA Extra → Afficher en première position** place le magazine avant les reprises. La lecture du catalogue CANAL+ dispose de son propre consentement. [Validation physique](docs/TCL_COMPATIBILITY.md) · [Galerie 0.7.0](docs/visual-qa/0.7.0/README.md)

## NOVA TV 0.6.0

La première ligne de **Réglages** ouvre l’historique local des reprises. L’activation conserve les titres que les applications publient sur ce téléviseur. **Télécommande → Bouton Home** ouvre le choix d’accueil du système. **Apparence** donne accès à l’effet cinéma et aux fonds locaux. [Installer et vérifier la version](docs/TESTING.md) · [Première mise en service TCL](docs/TCL_FIRST_BOOT_VALIDATION.md) · [Historique et effacement](docs/CONTINUE_WATCHING.md)


**NOVA TV 0.5.2** ouvre le catalogue TV sur sa première chaîne et conserve la dernière demande pour CH±. L’option **Réglages → Accueil → Continuer à regarder → Reprises précédemment détectées** permet de conserver localement des titres disparus des publications courantes. [Guide TV](docs/NOVA_LIVE.md) · [Conservation et limites](docs/CONTINUE_WATCHING.md) · [Validation](docs/TESTING.md)

**NOVA TV 0.5.1** se met à jour sur la 0.5.0 avec l’APK debug de même signature. En mode réel, ouvrir **TV → Guide TV → Source du guide → Activer EPGShare France** pour afficher les horaires. Pour vérifier France 2 sur la RED, ouvrir **Réglages → Diagnostics → Télévision → Tester une destination**. Au retour de Molotov, consigner l’écran obtenu. La lecture exacte dépend de la version de son application. [Résultats et galerie](docs/TESTING.md) · [Compatibilité par chaîne](docs/CHANNEL_PROVIDER_INTEGRATION.md)


NOVA TV is a French-first, open-source Android TV home screen derived from Plume Launcher. Focus a movie or episode to see its artwork, remaining time and available actions. Open official streaming apps from the favorites dock.

![NOVA TV home rendered from Android 14 Views with local demo content](docs/visual-qa/0.4/v4-balanced.webp)

**NOVA Live 0.5.0** adds the **TV** tab, 26 editable national channels, numeric selection, favorites, provider routing and a local-first programme guide. Install `artifacts/NOVA-TV-0.5.0-debug.apk` over the existing debug installation. In demo mode, open **Réglages → Télévision → Utiliser les données du téléviseur** before testing real broadcasts. [French user guide](docs/NOVA_LIVE.md) · [Channel-by-channel evidence](docs/CHANNEL_PROVIDER_INTEGRATION.md) · [Full HD and UHD gallery](docs/visual-qa/0.5/README.md)

Version 0.2 adds a date-based NBA scoreboard, official app banners and publisher-supplied next episodes. Open **NBA → Activer ESPN** to fetch schedules. In demo mode the consent panel also switches the launcher to TV data. The network opt-in is independent of publisher artwork. See the [NBA source record](docs/NBA_DATA_PROVIDERS.md) and the [RED Connect TV test procedure](docs/RED_CONNECT_TV_COMPATIBILITY.md).

The signed debug build includes a clearly marked offline cinema demo with three original fictional titles. Use **Réglages → Démonstration → Utiliser les données du téléviseur** to switch the debug build to published TV data. Release always uses real sources. An empty or restricted TV Provider displays an explanation.

The local 0.4.0 update is `artifacts/NOVA-TV-0.4.0-debug.apk`. It adds full-window artwork, focus-aware wallpaper, direct NBA viewing actions and playback diagnostics. The [test record and before/after gallery](docs/TESTING.md) document the clean build, test matrix and physical checks still pending.

## Build and run

Use the Gradle wrapper with JDK 17 or 21, Android Platform 36 and Build Tools 36.0.0. On Windows substitute `gradlew.bat` for `./gradlew`.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
python tools/nova-install.py --serial emulator-5554 --dry-run app/build/outputs/apk/debug/app-debug.apk
python tools/nova-install.py --serial emulator-5554 app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n dev.novatv.launcher/dev.plume.NovaHomeActivity
```

The installer checks the APK identity and target device. It leaves the stock TV launcher installed. Home selection remains a system setting. Updates are manual and require the same signing key. No release is published by CI.

## Project guide

- [Development, emulator and commands](docs/DEVELOPMENT.md)
- [Tests and screenshots](docs/TESTING.md)
- [Installation and recovery](docs/RECOVERY.md)
- [Product](docs/PRODUCT_SPEC.md), [design](docs/DESIGN_SYSTEM.md) and [architecture](docs/ARCHITECTURE.md)
- [Privacy](docs/PRIVACY.md), [upstream audit](docs/UPSTREAM_AUDIT.md) and [performance](docs/PERFORMANCE.md)
- [Milestones](docs/ROADMAP.md) and [physical TCL checklist](docs/TCL_COMPATIBILITY.md)

NOVA uses native Android framework Views. JUnit and Robolectric are test dependencies. The launcher works without an account and includes no advertising or telemetry. The TV and third-party apps decide what playback metadata they expose. Physical TCL and official streaming-app behavior are pending validation.

Licensed under [GPLv3](LICENSE). Original Plume authorship, Git history and notices are retained. [Upstream Plume Launcher](https://github.com/aradhyas8/Plume_Launcher)

NOVA 0.3 supports 3–6 visible cards, horizontal navigation, a larger clock with the full date, and separate choices for publisher artwork, ESPN and the French TV guide. For a physical update, use the [five-minute RED check](docs/RED_CONNECT_TV_COMPATIBILITY.md).
