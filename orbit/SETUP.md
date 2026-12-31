# Orbit Studio 0.7 for CMF Watch Pro 2

Use the signed APK on Android 12 or later. Keep the watch paired. An existing compatible FMC loader and patched firmware are required. No firmware flash is needed for this update. Studio includes the unchanged Orbit 05 firmware for the separate installer. That image stages Music 4 on a fresh install, so use Apps for Music 5.

## First run

1. Open Watch → My devices → Check watch. Grant Nearby devices. Start bridge and allow the foreground notification. The status should change to Bridge online.
2. In Apps, update Orbit Music to 5 and install Orbit Health 1. If the loader lists orbit-health, that is the same package.
3. In My devices, enable Orbit Music. Open Notification access and select Orbit Studio. Android gives this listener access to notification contents as well as media sessions. Skip this permission if you do not want to share that access.
4. Start a song in Spotify with this phone as the playback device. Headphones connected to this phone are fine. The card should show com.spotify.music and a track. Test pause and resume there before opening Music on the watch. The watch should show Studio and the track. Turn the crown for media volume.

If the card is empty, start actual playback and check access. If another player appears, pause it and resume Spotify. If only the watch fails, check bridge status, version 5 and the media grant. The watch falls back to the stock media link after roughly six seconds without Studio responses. Spotify Connect control of remote speakers depends on Android exposing a controllable session.

## Health

In Watch → Health, enable Allow watch sync for this watch. Open Orbit Health on the watch. Optionally tap Measure pulse and wait for a reading. Tap Sync with Studio. Only Synced means the phone confirmed storage. The latest sync replaces the previous local snapshot. Clear reading removes it. Disable sync to reject further submissions.

Health Connect is a separate optional read-only source on Android 14+. It needs another app to populate it. Phone records do not confirm watch sync. Sleep shows session duration. The alarm shortcut opens the phone clock.

Keep Nothing X for initial setup, native notification mirroring, sports configuration, automatic health history, and any stock watch features missing here. This build does not import Nothing X history or implement standalone pairing.

## Return to stock from Orbit 05

Only use the offline option on a CMF Watch Pro 2 running Orbit 05 on the 1.0.0.73 base with stub 54. Confirm this under Settings → About on the watch. Studio can check the board, stub and watch identity. It cannot reliably distinguish all forks running the same stub.

1. Sync important data and back up custom faces. Select a built-in face and remove incompatible Watch 3 Pro faces. In Studio → Watch → Widgets, remove all app pages and app tiles including Orbit Home and save the layout to the watch. Stock has no handler for them.
2. Charge both devices, close Nothing X, keep Bluetooth on and keep the phone close. Keep the devices paired.
3. Open Watch → Check watch → Firmware → Restore stock. Review the warnings before pressing Install. Keep Studio open and wait for the restart and reconnect. Do not disconnect during transfer.
4. Check Settings → About for 1.0.0.73 and verify the stock app list. The custom launcher and FMC apps will no longer run. This does not erase all app files or guarantee that settings survive. Reopen Nothing X after the transfer.

The offline path verifies a 56,903,752-byte stock image with SHA-256 30903fc8ce6db4f8860bb554366635db3d2bcbb2d43827b3b50fbbac22b59353. It requires a functioning watch that still boots and connects. It cannot recover a dead bootloader or guarantee against power loss.

## Rebuild

Use the signed Studio 0.7.1 APK as the source of both assets. Extract assets/orbit-wp2.bin and assets/wp2-restore.bin to android/app/src/main/assets/ before building. Both are excluded from git. The release workflow verifies the exact stock reconstruction and needs an initial signed Studio 0.7.1 release.
