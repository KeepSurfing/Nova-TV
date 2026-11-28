# Privacy

The default launcher performs no Internet requests. It needs no account or backend. Android's TV Provider and package manager supply local listings, launch intents, optional progress and artwork. Android may restrict listings or publishers may publish nothing. The clock and local network-state indicator work without connecting to a service.

Settings → Online publisher artwork grants consent to fetch an image URL supplied by an app. A request discloses the device IP and the requested image to its host, which may identify the program. Requests use HTTPS, short timeouts, a 6 MiB encoded limit and no redirects. Local publisher-owned content URIs can load without this option. Image data and complete URLs remain in memory. NOVA never submits title searches or sends a list of viewing history.

Android does not consistently expose streaming profile identity. The launcher shows the records made visible to the current Android user and cannot establish which Netflix profile owns a record. Hide viewing history skips the query and clears artwork. Locally hidden records use bounded SHA-256 keys. Restore hidden programs clears that set. Local hidden IDs are not anonymous to someone who already knows possible titles. The app maintains no per-title playback activity log and opts out of Android cloud backup.

Default system launcher selection remains under Android control. This milestone declares no accessibility service, notification listener, installer permission, overlay or secure-settings permission. The only optional network path is publisher artwork. Score notifications, geolocation, updates, enrichment, wallpaper downloads and LAN uploads have no registered runtime entry.
