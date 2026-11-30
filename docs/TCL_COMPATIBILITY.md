# TCL 65C89L validation

## Essais 0.4 à la livraison

Le TCL 65C89L reste à tester. Photographier le mode de sortie, la taille de la fenêtre et le cadrage brut sur la même image 16:9. Vérifier la composition des coins et du centre, la restauration du paysage depuis le dock, les différents niveaux de contraste, la fluidité lors de pressions rapides et le retour de veille. Refaire les essais de publication Netflix, de sélection de profil Prime et de destination beIN / Prime / NBA. La suite hôte a un rendu natif 3 840 × 2 160. La résolution réellement accordée par le firmware à la fenêtre NOVA se mesure sur le téléviseur.

Hardware is pending delivery. Record the firmware, Android version, reported UI surface size/density, available RAM and remote model before testing. The expected Android 14 version is unconfirmed.

- [ ] Open NOVA from Apps, optionally choose it through the system Home picker and return to the original home. Test recovery before changing the default.
- [ ] Check Watch Next visibility with permissions granted, denied and absent. Record each provider's actual publishing package, accessible fields and profile behavior without logging personal history.
- [ ] With a deliberately unfinished test movie and episode, test Netflix and Prime direct resume, expired links, app fallback, returning Home and removal of a publisher.
- [ ] Verify CANAL+ installation identity and opening its official application. Record actual live/replay behavior and broadcaster availability separately.
- [ ] Navigate Home, cards, apps, settings and dialogs with the stock D-pad, rapid repeats, long OK, Back and Home. Observe standby, wake, reboot and post-update recovery.
- [ ] Verify HDMI switching, CEC, eARC, HDR, Dolby Vision, Wi-Fi, Bluetooth, DRM playback, Google Play and OTA remain functional through the TV's own interfaces.
- [ ] Measure cold start, warm return, frame times, idle CPU and PSS with static wallpaper. Repeat under several display scaling modes.
- [ ] Open the debug display diagnostics on the 65C89L. Record output mode, window and root dimensions independently, including the observed PSS at each graphics preset.
- [ ] Complete a test episode across a season boundary and record which publisher supplies NEXT or NEW. Verify both Score options and focus during a live-to-final transition.
- [ ] Inspect app-banner edges, translucent team marks, French hero text and backdrop detail at viewing distance. Check live refresh, disabled networking, stale-cache labels, sports-section fallback, official event launch and the stock system settings.
- [ ] Compare the RED results against this television using the same APK and game. Record whether a verified event URI lands on an event, channel, login or application home.

- [ ] Photograph Diagnostics → Continue watching and Artwork after returning from Netflix and Prime. Record raw counts, accepted counts, image scheme and card/hero results. Select 6 visible items and 12 retained, move past the first screen, then verify focus after standby. Check the optional full date and XL clock against the effective window at viewing distance.
