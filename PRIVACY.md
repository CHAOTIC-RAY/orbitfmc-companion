The optional Orbit call screen checks active default-dialer call notifications and uses their Answer or Reject actions only on a matching watch tap. Android notification access is broad. The call screen transmits a temporary call identifier to the watch and does not send caller names or numbers. No call log, microphone or contacts permission is needed for this feature. The separate Bluetooth call audio path is managed by Android.

Direct pairing in Studio 0.8.1 scans nearby Bluetooth devices when requested. Studio stores the selected Bluetooth address and watch credentials encrypted on this phone for reconnects. The display name and a hashed watch identifier are held in private preferences. Device selection does not upload scan results.

Studio 0.8 adds optional notification-based navigation. Active route text, playback metadata, low-resolution art and locally imported timed text can be shared over Bluetooth with the watch. Android grants broad notification access. Revoke it in Android settings to disable those features. Rambler local sync stores audio and transcripts on this phone until deleted. On-device speech processing needs an installed provider. Sharing exports data to the destination you choose. Daily reminder notifications may be visible on the lock screen or mirrored by another app. Health Connect access was removed.

**Orbit Android fork** — Aptabase reporting is disabled. Studio checks public GitHub releases and the Orbit app catalog during app use and periodically for requested update alerts. GitHub receives standard network request metadata. No watch data or account token is sent with those requests. Orbit firmware selection and checksum verification happen on the phone. The selected image is sent to the watch over Bluetooth only after approval. The original FMC policy follows for reference.

# FMC Companion privacy policy

Last updated: December 28, 2026

FMC Companion (iOS and Android) installs watch faces, firmware and apps on the CMF Watch Pro 2 and passes data
between the phone and the apps on the watch. It has no ads and no tracking, and it doesn't sell or share your data.
It counts anonymous usage events (see below).

## What stays on your phone and watch

- **Bluetooth.** The app talks to your watch over Bluetooth. The watch's keys and the list of faces on it are kept
  on the phone.
- **Permissions you grant to watch apps.** Your answers are stored only on the phone. Deleting an app from the watch
  with FMC Companion forgets them.
- **Notifications from watch apps.** A watch app you allow can show a notification on the phone with its own text.
  It's posted locally and not sent anywhere.
- **Background refresh for watch apps.** A watch app can ask the phone to repeat one of its requests on a schedule
  (a web request to a host you allowed, the weather, your calendar) so its widget is fresh. The list is on the app's
  page with a switch each; Reset permissions or deleting the app removes them. The web requests leave the phone as
  described below.
- **Data watch apps keep on the phone.** A watch app can store up to 64 KiB of its own data on the phone. It stays
  in the app's files on the phone, isn't backed up, and goes when you delete the app from the watch with FMC
  Companion.
- **Headers and cookies for watch apps' web requests.** Headers you type for an app and a host (an API key, for
  example) are kept encrypted on the phone (iOS Keychain, Android Keystore) and never sent to the watch. Cookies a
  host sets are kept in memory per app and host. Reset permissions or deleting the app forgets both.
- **Calendar.** When you allow a watch app to use your calendars, upcoming events are read on the phone and sent to
  the watch over Bluetooth. They are not sent anywhere else.
- **Reminders (iPhone).** When you allow a watch app to use your reminders, the incomplete ones are read on the
  phone and sent to the watch, titles only if you turn on "Show text on the watch". The app can mark one done.
- **What plays (Android).** When you allow a watch app to use media, the title, artist and player of what plays on
  the phone go to the watch, and the watch can play, pause and skip.
- **Notifications (Android).** When you allow a watch app to use notifications, their text is sent only to the watch.
- **Voice transcription (on-device default).** By default, FMC Companion transcribes watch-recorded speech using your phone's built-in speech recognizer (Android `SpeechRecognizer` / Apple `SFSpeechRecognizer`). Recorded audio is processed in memory (or a short-lived temporary file on iOS deleted immediately after recognition), is not retained by Companion, and is never logged. The resulting transcript is sent to the watch over Bluetooth.
- **Documents folder.** When you allow a watch app to use a documents folder and choose a folder on your phone, that app can list, read, create, edit, and delete existing and new supported text files (`.md`, `.markdown`, `.txt`) in that folder. Files and transcripts saved there remain in your folder until you or the app deletes them.

## What leaves the phone

- **fmc.tools.** The catalog of watch faces, apps and firmware comes from fmc.tools. If you sign in, your fmc.tools
  account (email, name, avatar, whether nightly builds are on) and your likes are handled by fmc.tools under its own
  terms.
- **Weather and town.** When you allow a watch app to use location or weather, the phone's location is used to get
  the weather and the town's name. On iOS this goes through Apple's WeatherKit and geocoder; on Android, through
  Open-Meteo (location rounded to about 1 km) and the system's geocoder. The watch gets only the town and the
  weather, with the location rounded to about 10 km.
- **Web requests by watch apps.** A watch app can read from and send data to an `https://` address only on a host
  you allowed for it (GET, POST, PUT, PATCH, DELETE). The request carries what the watch app put in it, the headers
  you set for that app and host, and the cookies that host set earlier. The host's answer goes to the watch.
- **Updates (Android).** The app checks GitHub for a newer release.
- **Optional hosted speech.** Only apps with upload permission and a configured provider can send recordings to your chosen service. Depending on your settings, this can happen when offline speech fails. Companion sends the recording and token to the configured HTTPS endpoint. The provider’s retention policy applies. Settings are encrypted on the phone and the token never goes to the watch.

## Anonymous usage statistics

The app sends anonymous usage events to Aptabase, which we host ourselves, so we can see which features get used.
The events are: the app started, a watch was connected (with stock or patched firmware), a watch face was installed
(its fmc.tools id), a watch app was installed or deleted (its name), and the App Loader or the firmware was updated.
An event carries the app version, the operating system, the language and the country worked out from the IP
address. The IP address itself isn't stored, and there is no device id, account or cookie, so events can't be tied
to you. They never carry your location, calendar, notifications or anything you type.

Bluetooth traffic to the watch is not encrypted end to end: anyone nearby with a Bluetooth scanner could read what
goes to the watch.

## Contact

Questions: open an issue at https://github.com/fmctools/companion/issues.

## Orbit Music

With media access enabled, Studio can send track details, low-resolution art and timed text to your watch over Bluetooth. Live lyrics is off by default. Enabling it sends the track title, artist, album when available and duration to LRCLIB over HTTPS to look up timed text. This needs no Spotify credentials. Automatic results stay in memory. A manually imported track is stored locally.

## OrbitRide

The optional Ride tab uses Android geocoding for place searches. Map requests send visible tile coordinates to tile.openstreetmap.org. Routes send origin, destination, an optional stop and travel mode to routing.openstreetmap.de. The services may see your IP address. Route planning uses GPS. Starting guidance requests foreground location updates until the ride ends. Active guidance uses location locally and can send turn text and distances to your connected watch. Bookmarks and the latest planned route are kept on the phone. Use Unsave and Clear route history in Ride to remove them. Cached map images remain in the Android app cache. No GPS track log is recorded.
