# Installation and recovery

## Rétablir Google TV sur le TCL 65C89L

Ouvrir **NOVA → Réglages → Télécommande → Bouton Home → Rétablir l’accueil d’origine**. La redirection est immédiatement désarmée. Choisir ensuite Google TV dans les réglages des applications par défaut si le téléviseur le propose. Pour révoquer également l’autorisation Android, désactiver **Assistance Accueil NOVA** dans Accessibilité.

Si NOVA est inaccessible, ouvrir les réglages Android depuis la télécommande. Avec un PC déjà associé, remplacer SERIAL par le téléviseur indiqué par `adb devices -l`. La première commande ouvre Accessibilité pour désactiver l’assistance à l’écran. Les trois suivantes choisissent Google TV pour l’utilisateur 0 et vérifient la destination et le rôle.

```sh
adb -s SERIAL shell am start -a android.settings.ACCESSIBILITY_SETTINGS
adb -s SERIAL shell cmd package set-home-activity --user 0 com.google.android.apps.tv.launcherx/.home.HomeActivity
adb -s SERIAL shell cmd package resolve-activity --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME
adb -s SERIAL shell cmd role get-role-holders --user 0 android.app.role.HOME
```

Avant l’essai sur cet appareil, le rôle appartenait déjà à `dev.novatv.launcher` et la destination effective était `com.google.android.apps.tv.launcherx/.home.HomeActivity`. Pour reproduire cette sélection de rôle, utiliser `adb -s SERIAL shell cmd package set-home-activity --user 0 dev.novatv.launcher/dev.plume.NovaHomeActivity`, puis refaire les deux lectures. Le lanceur Google TV reste installé et accessible. Sur ce micrologiciel, vérifier la ligne de connexion dans NOVA après tout redémarrage complet. Android peut avoir conservé l’autorisation malgré le refus de lancement du service par TCL. Si la ligne reste déconnectée après avoir ouvert NOVA, ouvrir **Accessibilité → Assistance Accueil NOVA** et basculer l’autorisation sur Désactivé puis Activé pour demander une nouvelle liaison à Android. [Résultats matériels](TCL_080_VALIDATION.md)

Install alongside the television's launcher and open NOVA from Applications first. Only select NOVA as the Home app if the system offers the choice. Some Google TV builds reserve that choice. A separate installation does not require changing the Home default.

To return, open NOVA → Réglages → Ouvrir un autre écran d’accueil and choose the TV launcher. For a persistent change, use Choisir l’accueil par défaut or the television's Apps → Default apps → Home app. Record the previous selection before making a change. The normal TV Settings entry remains accessible.

If NOVA fails to start, use the remote's system Settings shortcut or an already authorized ADB connection. The following commands target the serial you select from `adb devices -l`.

```sh
adb -s SERIAL shell am start -a android.settings.HOME_SETTINGS
adb -s SERIAL shell am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:dev.novatv.launcher
```

Choose the previous home, clear NOVA's defaults where offered and revoke TV listings in its permissions page. Turn off online artwork in NOVA or clear NOVA's data via that app's system page. To remove its app and settings deliberately, run `adb -s SERIAL uninstall dev.novatv.launcher`. This deletes NOVA's local preferences and hidden-item list.

NOVA 0.1 exposes no accessibility service to enable or disable. If a separate installation of Plume was configured, its service can be turned off manually in TV Settings → Accessibility → Plume. NOVA does not edit that service. It never disables the stock launcher or changes system packages, firmware, Google Play, HDMI or update services.
