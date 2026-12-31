# Orbit Studio 0.9.0 for CMF Watch Pro 2

Update the signed Studio APK in place on Android 12 or later. Keep the Bluetooth pairing. Use My Watch → Check watch and grant Nearby devices. In Apps → Orbit apps install Music 7, Rambler 4 and OrbitRide 6. Return to Watch and check again. Start the bridge, allow its notification and verify Bridge online. Allow background battery use for Studio if the phone stops it. No firmware change is included. Existing installations of Home and Health are left in place.

## Direct pairing without Nothing X

On a Watch Pro 2 running compatible FMC or Orbit firmware, keep the existing Android pairing. Close Nothing X and other watch bridges, including on other phones. If Nothing X keeps reconnecting, force-stop it. Keep the watch awake and nearby.

1. Open My Watch → Direct pairing → Pair watch. Allow Nearby devices. The list includes connected devices, existing Bluetooth bonds and nearby advertising Watch Pro 2 devices. Check the name and address suffix.
2. Choose the watch and press Pair with Orbit. Leave the additional Android pairing box off for an existing bond. If the phone has never paired with this watch, you can also request Android pairing. Approve prompts on the watch and phone. Studio can replace an earlier companion binding.
3. Allow the foreground notification. Wait for Bridge online, then tap Check watch. The bridge retries the saved watch directly. To test, briefly switch Bluetooth off and on without opening another companion. A changed watch address or refused binding requires selecting the device again.
4. If there is no watch in the list, ensure no other companion is occupying the connection, wake the watch, check Nearby devices access and scan again. Do not reset or flash the watch to troubleshoot discovery.

Pairing is separate from firmware installation. The direct connection supports Studio features on compatible patched watches. It does not implement Nothing X health history, native notification mirroring or contact sync. Watch-side pairing and Android bonding still need physical testing.

## Watch calls

In My Watch → Watch calls, open Android Bluetooth settings. Enable Phone calls on the matching CMF watch, pairing its separate call entry if Android shows one. A successful connection to the Studio bridge alone does not route voice audio. Studio reports a matching Android hands-free connection. Use the watch Phone app to dial. A different headset or your phone may be the active call route.

For the optional Orbit call screen, choose Set up watch display under Watch calls. Orbit 05 firmware can launch it when the loader is idle. This uses the same launch command as Ride. Check watch again and enable Incoming call screen in Watch calls. Grant notification access only if you trust the watch. Test from the clock with another phone. A supported incoming cellular call shows Ringing, Answer and Reject. A tap requests the corresponding dialer action. Check the phone if the action needs unlocking or confirmation.

This requires both English actions on a single active call notification from the default Android dialer. Some dialers, lock screens and Android versions restrict these actions. Incoming calls do not interrupt Ride or a different open watch app. If another app page is using the loader, remove it in Widgets to test. Third-party internet calling apps are excluded. No guaranteed ringing or audio routing. No real call or physical Bluetooth pairing has been tested.

## OrbitRide

One phone app is enough. Select Ride in the bottom bar. Tap Locate me and allow precise location, choose Drive, Cycle or Walk, then search for a destination. You can also enter latitude, longitude or hold a point on the map. Use Set stop before selecting your final destination to go via one stop. Tap Plan route and review it before starting. Start ride runs GPS guidance with voice prompts and a persistent notification. End ride stops GPS. If you go off route, end the ride and choose Change route, then plan again.

To send directions to the watch, return to the clock and tap Set up watch display in Ride, Watch calls or Orbit Music. This transfers the bundled package if needed. The watch may show its original name Vela Nav because Orbit 05 selects that package ID. Enable Auto-open on watch and use Test on watch while stationary. Auto-launch requires Orbit 05, a free app slot at install time, an idle loader at launch and the bridge online. Stub 54 alone does not establish Orbit 05 support. On ordinary FMC open the watch component manually. Check for other active full-screen app pages when launch fails.

The direct Ride connection needs no Android notification listener for guidance. External Google Maps or Vela notification mirroring is optional. The call and music features have their own permission switches.

This is a native Studio navigation implementation. It supports local bookmarks, sharing links and reopening the last route. New routes and uncached maps need internet. Offline map packs, transit, Android Auto, automatic rerouting, camera alerts, recorded trip logs and the full Vela settings suite are not included. Available map and route coverage varies. No physical drive has been tested.

## Music and pages

Enable Orbit Music in My Watch. Grant notification access, which allows Android notification contents and media sessions to be read. Start Spotify playback on this phone. Use the watch slider or crown to adjust phone media volume. Cover art from Android is sent as a dim 32 × 32 background. Turn on Live lyrics for automatic timed text from LRCLIB. The phone needs internet. A matching timed entry may be unavailable. A manual timed lyrics import takes precedence for that track. Only the last import is retained. The watch font supports printable ASCII. Remote speakers may use a different volume control.

For automatic opening, install OrbitRide 6 alongside Music 7, check the watch again, then turn on Open Now Playing. Start playback from the watch face with the loader idle. This uses the Orbit 05 Ride launch command and a dedicated screen inside Vela Nav. Navigation and supported incoming calls take priority. Pausing for about 15 seconds closes the automatic screen. Standard FMC users can open Music 7 manually.

By default a single press exits Music and double press toggles playback. Enable Double press to exit Music to require two presses to close the standalone player. The launcher determines the return screen. Swipe back remains available. Under Widgets use + to add or replace one compatible app page. Move it with the screen menu and save. The watch owns button handling on a page.

## Rambler

Record locally and tap Sync to phone. Use the local sync button, not the separate FMC cloud option. Keep the app open through confirmation. The watch removes the oldest recording on successful sync. Open Watch → Rambler to play, retry transcription, copy, share or delete. Studio stores the WAV in private app storage and uses Android on-device speech on Android 13+ with an installed language. Export before uninstalling. No word training is required.

## Personalization and reminders

Watch faces → Create → Open ZIP accepts a compiled face or an FMC2 Watch Pro 2 project with a photo at assets/background_photo.png, up to 4 MiB unpacked. Review the converted preview before sending. Project import uses replacement live numerals and the photo. It omits animation, extra layers and AOD styling.

My Watch → Reminders & quiet hours sets a daily Android reminder. Allow Nothing X to mirror Studio notifications. Android can delay delivery. Quiet hours pause automatic weather pushes and Ride auto-open. Watch power and wrist wake are unchanged. Keep Nothing X for automatic health sync. Studio has no Health dashboard or Health Connect permissions.

## Return to stock from Orbit 05

Only use the offline option on a CMF Watch Pro 2 running Orbit 05 on the 1.0.0.73 base with stub 54. Confirm this under Settings → About on the watch. Studio can check the board, stub and watch identity. It cannot reliably distinguish all forks running the same stub.

1. Sync important data and back up custom faces. Select a built-in face and remove incompatible Watch 3 Pro faces. In Studio → Watch → Widgets, remove all app pages and app tiles including Orbit Home and save the layout to the watch. Stock has no handler for them.
2. Charge both devices, close Nothing X, keep Bluetooth on and keep the phone close. Keep the devices paired.
3. Open Watch → Check watch → Firmware → Restore stock. Review the warnings before pressing Install. Keep Studio open and wait for the restart and reconnect. Do not disconnect during transfer.
4. Check Settings → About for 1.0.0.73 and verify the stock app list. The custom launcher and FMC apps will no longer run. This does not erase all app files or guarantee that settings survive. Reopen Nothing X after the transfer.

The offline path verifies a 56,903,752-byte stock image with SHA-256 30903fc8ce6db4f8860bb554366635db3d2bcbb2d43827b3b50fbbac22b59353. It requires a functioning watch that still boots and connects. It cannot recover a dead bootloader or guarantee against power loss.

## Rebuild

Use the signed Studio 0.7.1 APK as the source of both assets. Extract assets/orbit-wp2.bin and assets/wp2-restore.bin to android/app/src/main/assets/ before building. Both are excluded from git. The release workflow verifies the exact stock reconstruction and needs an initial signed Studio 0.7.1 release.
