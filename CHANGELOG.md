# Changelog

Plume shows the section for its own version in **Plume settings → Updates** after an update.
After an update, a card on the home screen shows the first 6 entries. Put the 6 most interesting changes first. Put small fixes last, as plain lines.
The build stops if `versionName` has no section here.

Write every entry in ASD-STE100 Simplified Technical English:

- Write one idea in each sentence. Use 20 words or fewer in each sentence.
- Use the active voice and the present tense.
- Write instructions as commands: "Select **Updates**", not "**Updates** can be selected".
- Use one word for one thing. Use the names that Plume shows on the screen.
- Start each entry with "- ". Plume shows each entry as one item. It removes `**` marks.

Put changes that are not released under `## Unreleased`. Rename that heading to the version number when you release.

## Unreleased

- NOVA has a **Discover** tab. It shows Netflix and Prime Video series, in one row for each genre that you watch.
- The tab looks like Home. Press **Down** to see the next row. Press **Up** to see the previous row.
- The series come from TMDB. NOVA asks only after your agreement and with your key.
- To get genre rows, turn on **Textless backdrops**.
- All animated series are in one row, **Animation & anime**. They do not show in other rows.
- A series shows only once on the tab.
- Hold **OK** on a series to select **Already seen** or **Not interested**.
- A series that you mark as seen leaves the lists. Its genres count in your tastes.
- The TMDB and JustWatch credits are in **Settings**, under the TMDB choices.
- NOVA gives back the picture of the moving wall when you leave it from Home.
- In Diagnostics, **Inspect previews** counts the channels and previews of each app. It reads no title.
- The lines of Diagnostics stay below the buttons when you scroll the list.
- Optional: the Netflix, Prime Video and YouTube keys of the TCL remote open their app again while NOVA is your Home app.
- Select **TV → Remote → Netflix, Prime, YouTube keys**. Then turn on **NOVA app keys** in Accessibility.
- If **NOVA app keys** is already on in Accessibility, select **Enable**. Accessibility does not open again.
- The menu lists the three keys and their apps. Select a key to test it, change it or give it back to the system.
- While NBA Extra is on air, its card opens the CANAL+ grid of live channels. It no longer opens the list of past editions.

## 0.13.1

- The background has two choices now. Open **Settings**, **Appearance**, **Background animation**.
- Set **Picture movement** to **No animation**, **Drift** or **Zoom**. A preview plays your choice.
- Turn on **Directional transition**. It combines with **Drift** and with **Zoom**.
- **Drift** now starts from the picture as it appears. It no longer jumps.
- With the transition on, the picture stays until the next one is ready. The slide goes straight on.
- A larger version of a picture no longer cuts the transition short.
- If you chose **Directional transition** before, NOVA turns the switch on for you.

## 0.13.0

- Choose how the Home background moves. Open **Settings**, **Appearance**, **Background animation**. Four modes exist: **Off**, **Cinematic zoom**, **Cinematic Drift** and **Directional transition**.
- **Cinematic zoom** pushes slowly into the picture of the focused card. It stops at the end and keeps its place.
- **Cinematic Drift** adds a small travel to the zoom. The same picture always drifts the same way.
- **Directional transition** moves the new picture in from the side that the carousel moves toward.
- The mode is off by default. Reduced motion and the Economy level pause it. Your choice stays saved.
- In Continue Watching, the focus now stays on the first place. The cards slide under it, and the slide is animated.
- NOVA Discover has a screen. Open **Settings**, then **Home**, then **NOVA Discover**. It is off until you turn it on.
- Type two names. Give each person a Prime Video profile and a Netflix profile. Each person has a page with two columns.
- Each resume that Netflix or Prime Video publishes goes to **To assign**. A resume does not say who watches.
- Choose who a title is for, or mark it as watched together. NOVA never guesses.
- **Together** shows only what both people saw and what you marked as shared. The two histories stay apart.
- Erase one person, the pending titles or everything. The data stays in a file that no backup or transfer carries.

## 0.12.1

- A menu now grows out of the card, tile or channel that you chose. Press Back to send it back.
- Long-press an application on Home. The menu shows if it is a favorite and how many items it published.
- Choose **Details** on a Continue Watching card. The panel opens from that card.
- The channel details open from the channel tile or from its row in the guide.
- A short press on a Continue Watching card still resumes playback. Nothing replaces it.
- A development build has an **NOVA Discover preview** in **TV and diagnostics**. It uses sample data only.

## 0.12.0

- Open **NOVA Quality Lab** in **Settings**, **TV and diagnostics**. It shows what the display, the decoders and NOVA report.
- Each figure shows where it comes from. A figure that only ADB can read says so.
- The Lab draws 3840 × 2160 test patterns and plays a video file that you choose.
- NOVA Zapping, the number pad, the NBA statistics and the menus now use NOVA glass.
- The NBA statistics grow out of the result that you choose. Press Back to send them back.
- Choose **Visual effects quality** in **Appearance**: Automatic, Economy, Balanced or Immersive.
- A favorite application can show its own content on Home. The switch is in **Home and resume**. It is off by default.
- Card focus is 10 ms shorter.
- NOVA Discover is a foundation only. It has no screen and uses no account.

## 0.11.1

- The Classic and Aurora wallpapers now drift slowly on Home.
- The movement stops under a content picture, under NOVA Zapping and behind other windows.
- It also holds still while you use the remote.
- A switch in Appearance stops it. Reduced animations stop it too.

## 0.11.0

- **Settings** show categories on the left and their options on the right.
- Press **Right** or **OK** to enter a panel. Press **Back** to return to its category.
- Switches, sliders and choices replace most pop-up menus. Press **Left** or **Right** to change a value.
- Home can show TMDB backdrops without a painted title. Allow it and enter your own TMDB key.
- NOVA then sends TMDB the titles on Home. It never sends episodes, progress or accounts.
- If a TMDB picture is wrong, hold the card and select **Publisher picture**.
- To change the history retention, move the slider and then press **OK**.
- Explanations for each permission appear next to its switch.

## 0.10.3

- NOVA copies the pictures of each title that the history keeps. A title far along the row keeps its picture later.
- NOVA makes these copies only on its own screen, one picture at a time, after the visible pictures.
- NOVA makes these copies only when you permit publisher artwork and keep the history.
- If a picture fails, NOVA waits 15 minutes before it asks for it again.
- **NOVA Zapping** builds its row before you press **123**. The row opens with less delay.
- NOVA prepares NBA and **Today** data while it is on screen. It asks only for the sources that you permit.
- NOVA shows its current version in **Diagnostics** and gives it to each provider.

## 0.10.2

- The **NBA Extra** card shows the logo of the programme. Behind the card, NOVA shows its studio.
- NOVA gets these two pictures only when you permit publisher artwork. If it cannot, it shows its own visual.

## 0.10.1

- **NOVA Zapping** moves smoothly on the television. NOVA now keeps the screen behind the row as one image.
- The application name and the position of the channel are easier to read over a bright screen.

## 0.10.0

- Press **123** to open **NOVA Zapping**, a row of channels over the screen that you see.
- See the current programme, its progress and the next programme for the selected channel.
- Press **Left** or **Right** to move one channel. Hold the key to move faster.
- Press **Up** or **Down** to jump five channels back or forward.
- Press **OK** to watch the channel. Press **Back** to return to your screen.
- Press **123** again, or hold **OK**, to open the numeric keypad.
- Open **Settings → NOVA Zapping** to choose the first channel, fast scrolling, jumps, a circular row and the details.
- Select **Numeric keypad** in these settings to give **123** its previous action.
- Keep a custom action that you assigned to **123** before this version.
- Show the row over NOVA screens only. In other applications, press **Home**, then **123**.
- Browse the row without a download and without opening an application.

## 0.9.3

- Open the NOVA keypad with the **123** key of the TCL remote, without any permission.
- Let the optional **123 key** service remove the message that TCL shows for this key.
- Record the **123** key in **Test TV keys**.
- Go from the **NBA** menu to the first game with **Down**. Go up to reach the filters, the days and the options.
- Open the match or its application with a short press on a game. Hold **OK** to see the details.
- Open **League Pass** for a game that has no identified broadcaster.

## 0.9.2

- Add an optional **123 key** service. The **123** key did not open the keypad in this version.
- Turn on **123 key** in **Remote control**, then allow it in the Android Accessibility settings.
- Keep every other key unchanged, and filter no key when NOVA is not on screen.
- Tell you when the selected **123 key** assistance is off.

## 0.9.1

- Show a small picture as the backdrop when the publisher offers no larger one.
- Keep a private copy of each picture shown for a title in the local history.
- Show that copy when the publisher withdraws the title, for example on another profile.
- Turn off the history or publisher artwork to erase the copies.
- Return a favorite app to its normal size when the focus leaves it.
- Show the **NBA** team logos when you come back to the games of the day.

## 0.9.0

- Add the **Aujourd’hui** tab with the weather of one city. Bordeaux is the default.
- Show the current weather, 24 hours and 7 days as cards. Night hours show a moon.
- Keep the weather off until you accept **Open-Meteo**. NOVA does not read the location of the TV.
- Change the city in the weather options. Keep the last forecast offline and show its time.
- Add the results of the last **NBA** night below the weather.
- Focus a result to open its box score beside the list. Press Back to close it.
- Ask for your approval before NOVA requests box scores from ESPN. They stay off until then.
- Sort players by minutes, points, rebounds or assists. Compare the two teams.
- Show **NBA** scores. This update turns spoiler protection off once. You can turn it on again.
- Show the current tab with a slate blue pill. The white outline around tabs is gone.
- Show a gear for **Settings** in the top menu.
- Change tabs faster.
- Soften the light behind the focused favorite application.
- Draw the three-point lines of the **NBA** court inside the court.
- Show a new NOVA visual for **NBA Extra**. It is not broadcaster artwork.
- Keep saved titles when one resume channel fails or the TV clock lags after a power cut.
- Keep a saved title that a publisher moves to a watch list or replaces with a pending next episode.
- Save Prime Video and Netflix titles without a content ID when their link names one.
- Keep unsigned picture addresses for saved titles. Count titles NOVA cannot save in **Diagnostics**.
- Show the neutral background instead of a small picture stretched over the screen.
- Report the source size, decoded size and quality of each background in **Diagnostics**.

## 0.8.8

- Show a welcome message on **Home** when no title has the focus. The greeting follows the time in France.
- Move to the first title when you press Down on **Home** or Up on a favorite application.
- Keep the first card whole when you go back to it.
- Remove the **Resume** and **More information** buttons. Press OK to resume. Hold OK for options.
- Remove the background option that kept the last title.

## 0.8.7

- Show a message when NOVA starts and the selected Home assistance is off.
- The message opens **Accessibility**. Turn the assistance off, then turn it on again.

## 0.8.6

- Open NOVA when the Google TV Home screen appears just after standby. NOVA no longer waits 10 seconds.

## 0.8.5

- Keep the title and the filters of **Applications** in place when the grid scrolls.
- Stop the **Applications** grid below the filters. A focused tile and its name stay whole.
- Stop the **Settings** lists below their title.

## 0.8.4

- Change tabs without a new build of the page. NOVA keeps the five section pages.
- Press **Down** on the menu to go back to the last item that you used on the page.
- NOVA builds a kept page again after a change of its settings or content.
- NOVA removes the **Applications** page 30 seconds after you leave it.
- NOVA removes hidden pages when it leaves the screen. It keeps the **Home** page.
- NOVA removes all pages when Android needs the memory.
- Show the whole card when you come back to a card near the end of the row.

## 0.8.3

- Keep the same header when you change tabs. NOVA builds the tabs and the clocks only once.

## 0.8.2

- Move between tabs with a smoother slide. The new page appears before the slide starts.
- Return to Home without a new fade of the background.
- See new progress on Continue Watching cards without a reload of the page.
- Keep the TV tab steady when the minute changes.
- Give more memory to the app that plays video. NOVA releases its pages and images in the background.
- Return to NOVA faster when no app was installed, updated or removed.

## 0.8.1

- Navigate between tabs with a held direction key. TV and NBA wait for the tab to settle before loading.
- Keep recent hidden items and restore pending content updates when returning to NOVA.
- Enter channel numbers again after dismissing a dialog.

## 0.8.0

- Move left or right across the top menu to open a section.
- Focus a Continue Watching card to expand the row. Press Up to restore the Home tab.
- See the color of a favorite app around its focused banner.
- Open the channel keypad over the current page. Press Back to return to the previous selection.
- Check the Home role and the actual Home destination separately in remote settings.

## 0.7.0

- Open the channel keypad with a supported number-entry key.
- Confirm a channel when you finish entering its number on the screen.
- Assign supported remote shortcuts in Settings.
- Browse the media row one card at a time.
- Select NBA Extra in Home settings to open its official programme page.
- Compare the drawing canvas and window in Display diagnostics.

## 0.6.0
- Keep previous viewing entries on this TV with your permission.
- Choose the Home app and test your remote.
- Preview cinematic effects and inspect the TV display.

## 0.5.2
- Open the TV tab on its first enabled channel and keep the last requested channel for CH±.
- Compare successive TV Provider publications and optionally keep previously observed titles on this device.

## 0.5.1
- Activate a daily French programme guide directly from Television settings.
- Test a channel destination and record what the official application actually opened.
- Identify channels by their logos, and find the focused tile on light or dark artwork.
- Prepare cinematic artwork ahead of selection and open an upcoming NBA broadcaster with a short press.

## 0.5.0
- Open **TV** to browse and manage French television channels.
- Enter up to three digits or use the number pad.
- Press the channel keys to move between configured destinations.
- Import a programme guide and read available tuner schedules.
- Test the remote control in Settings.

## 0.4.0

- See full-screen artwork while you select a movie or an episode.
- Choose the backdrop behavior and dimming level.
- See which link Android opened for your last playback attempt.
- Open a live game's preferred broadcaster with one press.
- Find Prime broadcasts and an NBA League Pass alternative.

## 0.3.0

- Inspect provider rows and artwork failures from your television.
- Browse more viewing entries and choose the number of visible cards.
- Follow French NBA broadcasts through an automatically refreshed TV calendar.
- Choose a larger clock and a localized date.

## 0.2.0

- Open official applications from their TV banners.
- Browse NBA games by date and choose which scores to show.
- Continue a series when its publisher identifies the next episode.

## 0.1.0

- NOVA TV adds a cinematic home with three publication-backed playback cards.
- Debug builds include a labeled offline demo.
- Install NOVA updates manually.

## 1.8

### New
- **Meet Cue.** A live glass tile at the top of your home screen. See your music, timers, alerts, rain and live scores at a glance. Pin a game, or follow your teams.
- **Alerts over any app.** Calls, doorbells and finished timers show over your movie. Press Up to open one. Select **Cue → Alerts over apps**.
- **Recent apps.** Press Home two times to see your open apps. Press Left or Right to jump between them.
- **Icon packs.** Give every app a new look with an icon pack that you install. Select **Apps row → Icon pack**.
- **Wallpaper gallery.** Browse every wallpaper source in one place. Preview a slideshow of your own photos before you apply it.
- **Silky scrolling.** Hold a direction button and the rows glide. Soft sounds follow your every move.
- **Your app, your picture.** Hold **OK** on an app and select **Change picture**. Upload a new icon or banner from your phone.
- **Settings backup.** Save your home screen setup. Restore it on another TV in seconds.
- **Edit the top bar in place.** Hold **OK** on an icon, then move, add or remove icons right on the bar.
- **Hola.** Plume now speaks Spanish.

### More to like
- Plume has a new app icon and TV launcher banner.
- **App window previews.** Recent apps show the last screen of each app, on Android 11 and later.
- **Timers.** Start a timer or a stopwatch from the top bar. Your last 4 lengths are one press away.
- **Your clock, your format.** Pick a date and time format in **Clock & weather**, or type your own.
- **More remote buttons.** Assign **Mute**, **Plume All apps** or **Plume recent apps** to any button.
- **Screensaver control.** Select **Start after** to choose when it starts, or **Never**. Preview every screensaver in Plume.
- **Sharper show art.** **Your shows** uses pictures that fill the screen, in 4K on supported TVs. Add a TMDB key from your phone for even better art.
- **A cleaner home.** **All apps** hides the mobile apps that came with your TV. Press Right on the last app to go back to the first.
- A fresh **Bing picture of the day** greets you on a new install.
- **Shows row sources.** Select **Plume settings → Shows row → Rows**, then **Mixed**, **By title** or **Per channel**.
- The Shows row slides in the direction that you press, with dots that show where you are.
- Plume settings shows more on each screen, and the home screen rows sit closer together.
- On some TVs, the **Apps** button on your remote opens **All apps**.
- Press **OK** one time to apply a photo that you uploaded from your phone.

### Fixes
- **Faster Home on Fire TV.** Plume opens sooner after you press Home.
- HDMI plays inside Plume on Fire TVs with DroidLogic inputs.
- Plume shows a message when the TV blocks an app, and no longer closes.
- Plus 10 more fixes for Fire TV, Shield, Google TV, Xiaomi, CVTE, Hisense and Philips TVs.

## 1.7.1

- **Photo of the day fix.** Plume no longer closes when you select **Photo of the day** before the photo downloads.

## 1.7

- **A new Plume settings.** Clear sections with new icons. Select **Plume settings → Style → Theme → Wallpaper**, and Plume takes its colours from your wallpaper.
- **Clear glass.** See more of your wallpaper through tiles and menus. Select **Plume settings → Style → Glass → Clear**. The edges catch the light when you select a tile.
- **Aerial Views.** Apple, NASA and Amazon scenes play as your wallpaper or your screensaver. Select **Plume settings → Wallpaper → Live wallpapers**. You can also upload your own MP4.
- **Bigger apps.** Select **Plume settings → Apps row → Size**, then **Large** or **Largest**. Banners and icon tiles both grow.
- **New clock.** Date and weather show on one line, with a weather icon. Select **Plume settings → Clock & weather → Clock style** or **Clock size**.
- **New 4K wallpapers.** Select **Plume settings → Wallpaper → Built-in → More photos** to download ten 4K photos. New photos appear without an app update.
- **Aerial Views screensaver.** Select **Plume settings → Screensaver → Screensaver → Aerial Views**. It uses the scenes that you downloaded for the wallpaper, so each scene downloads only once.
- **Shows wallpaper.** The pictures of the shows in your apps become your wallpaper. Select **Plume settings → Wallpaper → Shows from** to choose the apps. Plume fetches nothing until you select it.
- **Edit the top bar.** Hold **OK** on an icon at the top of the home screen. Select **Move**, **Hide** or **Add icon**. **Plume settings** stays on the bar.
- **Power menu icon.** Hold **OK** on a top-bar icon and select **Add icon**, then **Power menu**. The icon opens the Android power menu.
- **More apps.** Plume shows installed apps that do not have a TV launcher entry. Some apps need touch or a mouse.
- **Italian.** Plume is now available in Italian.
- **The selected tile rises.** The selected tile or card moves up out of its row, so you can find it from across the room.
- **Wallpapers show as they are.** Plume no longer adds dark fades over a picture or a video. The text and the glass change to suit the picture.
- **Home returns to your app.** Press Home in an app that you opened from a tile or a card. That tile or card is selected.
- **Open from tile.** An app opens out of the tile that you press, and the row settles when you come back. Select **Plume settings → Style → Open from tile** to turn it off.
- **Remote keys.** Plume can tell apart two buttons that send the same key. To separate them, remove the old key and learn the button again.
- The top icons, the text and the progress bars change colour to match the wallpaper.
- The Glass setting changes tiles, cards and the settings panel without a restart.
- A tile is selected when Home first opens.
- A video wallpaper shows its own first frame while it starts.
- With **Large** or **Largest** apps, the apps row no longer covers the Continue watching title.
- Glass rows no longer show a grey edge after the last tile.
- Continue watching shows the show you watched last first in apps such as Nuvio.
- On Fire TV, Plume comes back when you press Home on the Plume home screen or in the Plume settings.
- On Google TV, a notice or a sign-in screen no longer brings Plume to the front.
- On some CVTE TVs, the Home button returns to Plume from HDMI or Live TV.
- On Xiaomi TVs, **Plume settings → Updates → Install** opens the TV's installer. Before, Plume closed.
- On debloated Google TVs, the **Finish setup** card does not come back after a restart. Folder wallpapers load after a restart.
- Plume no longer closes when the theme changes while a picture loads, or when the screensaver ends.
- Old wallpapers no longer ship in the app. An old selection shows a plain colour until you select another wallpaper.
- Plume is now available in Brazilian Portuguese.
- Continue watching no longer shows a season or an episode that is not a number.

## 1.6

### Design
- **Glass.** A frosted-glass blur behind the tiles and menus. Plume blurs the wallpaper behind the tiles, menus, cards and the settings panel. Glass is on after the update. To turn it off, select **Plume settings → Appearance → Glass**.
- **A new Plume settings.** Each section has an icon and a live preview. Under its name, each section shows its settings. While you change a setting, the part of the home screen it changes stays bright.
- **Banner icons.** Each app shows its own picture, as on Apple TV. An app with no banner gets its own colour behind a white mark. Select **Plume settings → Apps row → Icon style**.
- **Hide the Shows row.** Show only your apps and wallpaper, and press Down for your shows. Press Up to hide the row again. Select **Plume settings → Shows row → Show row**.
- **Auto follows the sun.** With **Theme** set to **Auto**, Plume changes to dark at sunset and to light at sunrise.
- **Text that fits the wallpaper.** The clock, the weather and the Continue watching text change to white or dark to match your photo.
- **Set how strong the fades are.** Select **Plume settings → Appearance → Top fade** or **Bottom fade**. Choose from 0% to 100%.
- **Colour icons on the Shows row.** Each card can show the app's logo in its own colour. Select **Plume settings → Shows row → Icons**.
- **Monochrome banner.** A fourth icon style. The pictures are grey until you select one.

### New
- **Sources.** A new icon in the top bar lists your TV inputs. A device such as a PS5 shows with its logo.
- **Remote keys.** Choose what a button on your remote does when you press it or hold it. Select **Plume settings → Remote & Home button → Remote keys**.
- **Uninstall an app.** Hold **OK** on an app in the row and select **Uninstall**.

### Easier to use
- **Setup fits your TV.** The Home button setup starts with the step that works on your TV.
- **Settings in home screen order.** The sections follow the home screen from top to bottom. Your settings do not change.
- A long app name scrolls slowly while the app is selected. It no longer runs past its tile.
- Plume shows in the app list on Xiaomi TVs.

### Fixes
- **Less memory.** Plume no longer runs twice after an update. It also keeps each picture only once.
- On a Fire TV, an HDMI tile switches to its input. Before, it opened Live TV.

## 1.5

### New
- **Pick your bottom row.** Show any channel from your apps, such as a Stremio library. Select **Plume settings → Bottom row → Channels**. The row takes the channel's name, or a name you set in **Row name**.
- **Bing wallpaper.** Use the Bing picture of the day as your wallpaper. Select **Plume settings → Appearance → Light mode wallpaper** or **Dark mode wallpaper**, then select **Bing picture of the day**.
- **New languages.** Plume is now available in English, French, Turkish and Arabic. It uses the language of your TV.
- **PIN for Wi-Fi and Android settings.** If you set a PIN, Plume asks for it before it opens Wi-Fi or Android settings from the top bar.

### Design
- **See-through tiles.** The wallpaper shows through the tiles. Menus and dialogs stay solid.
- **Smooth gradients.** The dark tiles and the wallpaper fade no longer show bands.
- **Smoother scrolling.** The app row moves more smoothly.

### Easier to use
- **Continue Watching order.** What you are watching comes before the next-episode suggestions. Plume also reads the time correctly from apps that give it in seconds.
- **App names.** When you move quickly along the app row, Plume shows an app's name only when you reach that app.

### Fixes
- Plume opens on Android 8.0 and 8.1. Before, it closed immediately after it opened.
- If your wallpaper is too big for the memory of your TV, Plume shows the default wallpaper. Before, Plume closed.
- In **All apps**, the tile in the first or last column is no longer cut off when you select it.

## 1.4

### Smaller
- **12% smaller.** Plume is now 365 KB, down from 413 KB.

### New
- **Consoles on your home screen.** Your PS5, Xbox or Nintendo Switch gets a tile with its logo. Select it to switch to that input.
- **More Continue Watching.** The limit of 3 shows for each app is gone. Each app keeps 3 places at the front.
- **Every HDMI input as a tile.** Other HDMI devices get a tile while they are on. All of them are in **All apps**.
- **What's new card.** After an update, a card shows the highlights. Select **See all changes** to read everything.

### Design
- **New dark mode.** True black, with lit edges on the selected item.
- **Plume settings, organised.** Settings are in sections. Each section shows its current settings.
- **App row position.** Put a short app row on the left, in the centre or on the right. Select **Plume settings → App row → App row position**.

### Easier to use
- **Faster settings.** Push Left or Right to change a value. Settings opens where you left it. At the top of a list, push Up to go to the bottom.
- **Weather location.** Set it by hand in **Plume settings → Weather → Weather location**.
- **Home button setup.** A guided setup makes the Home button open Plume. Select **Plume settings → Home button → Set up Home button**. **Home button** is now an on/off switch.
- **Update dot.** A red dot on the Plume settings icon tells you about an update. **Plume settings → Updates** shows what is new.

### Fixes
- After the TV starts, the first app is selected, not the network icon.
- The hold OK menu is only as wide as its items.

## 1.3

- You can use a folder of photos as your wallpaper. The folder can be on the TV or on a USB drive. Select **Plume settings → Folder photo changes** to set how often the photo changes.
- **Photo fade** removes the dark area at the bottom of your photos.
- You can use your photos as the screensaver. Select **Plume settings → Screensaver → Your photos**.
- **Lock layout** keeps the home screen safe from changes. Set a 4-digit PIN in **Plume settings → Lock layout**. Apps still open without the PIN.
- Hold OK on an app to show **Move**, **Remove from row** and **App info**.
- Hold OK on a Continue Watching card to show **Remove** and **Open app**.
- Continue Watching shows a maximum of three shows from each app.
- **Launcher settings** is now **Plume settings**. Back goes up one page.
- **Remove a photo…** deletes wallpapers that you uploaded.
- The Home button switch opens the correct settings screen on more TVs.

## 1.2.1

- Fix: with **Icon style → Colour**, some app icons stayed grey until Plume started again.

## 1.2

- Plume updates itself. It looks for a new version one time each day. Select **Plume settings → Updates** to install it.
- You can hide apps from the home row. Select **Plume settings → Apps in row**. Hidden apps stay in All apps.
- **App names** shows app names below the tiles: on focus, always or never.
- **Icon style → Colour** shows each logo in the colour of its brand.
- You can add wallpapers from your phone. Select **Add from phone…** in a wallpaper list, then scan the QR code.
- Fix: green areas no longer show in the sky of wallpapers.

## 1.1

- The APK is now 0.4 MB. It was 5.1 MB.
- The Gallery screensaver paintings are now a 4.7 MB download. Select **Plume settings → Screensaver → Gallery** to get them.
- Plume deletes the paintings when you select a different screensaver.
- Fix: Plume did not always find its Home button service.

## 1.0

- First release.
