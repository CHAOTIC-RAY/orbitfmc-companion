# Orbit Studio 0.4.0 and Orbit 04

## Start with the phone

Install Orbit-Studio-0.4.0.apk on Android 12 or later. Studio uses a new application ID and signing key. It coexists with Orbit Companion and uses separate settings. Keep Nothing X paired. Close other FMC clients before transfers. Select the watch again and grant Nearby devices access.

**Watch faces → Create** opens Face Studio. Use a photo or gradient, select a colour and time position, name your design and choose Save ZIP or Send to watch. Open ZIP accepts a trusted compiled watch face (.wfc, .bin or .wfdl) inside one ZIP, up to 32 entries and 4 MiB expanded. Use Orbit-Lagoon.zip as an example. An archive of design assets or source files cannot be uploaded directly. ZIP imports are installed as compiled faces. Editing and preview apply to new designs. The clock in the editor shows 10:09. The watch supplies the live digits. Studio stops for a full watch. Free a custom slot yourself before retrying. No flash is needed for this editor.

## Experimental watch build

Flashing may permanently disable the watch. Recovery is uncertain. No physical OTA, Bluetooth transfer or recovery has been tested. Use only CMF Watch Pro 2, board jx402_01_3089c, base 1.0.0.73, FMC stub 54 with an installed compatible loader. Stub 54 alone cannot establish the base. Confirm it independently in About. Stop if uncertain. Back up your data, charge both devices fully and select a built-in watch face. Keep the phone close and avoid other watch transfers.

The image was built from the stock base with the Orbit patches included. Do not patch it again. To check the file locally, run python verify.py Orbit-04-Watch-Pro-2.bin. Studio checks the exact SHA-256, model and stub. After reading the connected watch, the installer is under Watch → Firmware → Other firmware → Orbit 04 → Choose Orbit .bin. Read the warning and confirm only if you accept the risk. Keep the app open during transfer. A firmware update from another channel can remove Orbit changes.

Open the launcher once with the crown after reboot. Home and Music are bundled and set up on that first open if the loader and free slots are available. No other app should be evicted. A known 03 Home package is backed up and replaced. Existing same-name packages may be retained. The standalone packages under watch/ can be installed from Apps if required. Select Grid View for the enlarged honeycomb. List View is still available.

## Home, Music and the crown

FMC supports one full-screen app page alongside the clock. Home claims it if available and leaves an existing app page in place. Long-press Orbit Home or Orbit Music in the launcher and select Page to switch. Swiping left from the clock opens that page. Selecting Music as the page gives the full player directly. Return to Home as the selected page to get the stack back. The regular FMC clock face stays separate.

On Home swipe vertically to cycle cards. From Weather swipe down to Music with the default stack. Arriving at Music by swipe on the Home page launches the full player. Edit stack changes the enabled cards. Weather reads the watch cache when available. Weather, Calendar, Activity and Battery link to system screens. Battery opens Power Saving Mode without enabling it. Music uses the active phone media session, including Spotify. No account browsing or independent music streaming.

For control without touching the screen choose Settings → Double press on the watch and choose Orbit Home, Orbit Music, Vela Nav or an offered system action. This shortcut uses the existing FMC picker. For Home opened as an app, turn the crown until Press appears. Press for the selected system card or play on the Music card. Press again without turning to exit Home. For Music opened as an app, turn for volume, press once for back or try two quick presses for play/pause. Two presses spaced 250 ms apart reached the media action in QEMU. Slower presses may exit. Physical playback remains unverified. Swipe pages keep the system's crown handling. Other apps need their own crown support.

## Vela Ride

Use the installed Vela Ride Android build with VELA/START/1 support. Close other Vela variants during testing. Keep the watch paired via Nothing X. Check that the FMC watch package named vela-nav is installed. Open Vela Ride → Settings → Nav device → CMF watch test, pick the watch, run the link test and enable Show navigation on the watch. Start actual navigation from the clock while stationary. A phone connection or firmware ping does not show whether the watch renderer is running. The demo button may require the renderer to be running already. Test it with Vela Nav open first. Ride should request launch on a real drive when idle. It leaves active apps and ongoing transfers alone.

If the original Android Vela works without manually opening anything, keep it installed as a control. Compare the exact Android versions and capture the link status on both from the same watch screen. Distinguish a notification from a live changing map. No phone pairing or active route was tested over real Bluetooth.

## Keeping up with FMC

Apps and watch faces come from FMC. The Android app loads published watch app pages on launch and checks compatible app versions. Reopen the app to refresh. Future apps can require newer loader or firmware features. Android client changes must be merged and signed separately. This fork disables upstream APK update prompts and Aptabase reporting. The iOS source is unchanged.

## Testing

Run the Gradle tasks below. Set the environment variable `ORBIT_TEST_IMAGE` to the absolute path of the original firmware for the optional full-image, corruption and extra-byte tests. Never commit firmware, signing keys or device logs.

---

# Upstream FMC Companion

Phone companion for the CMF Watch Pro 2 and the [FMC](https://fmc.tools) watch face store. MIT.

- `ios/`: Swift/SwiftUI app (`tools.fmc.companion`).
- `android/`: Kotlin/Compose app (`tools.fmc.companion`), same scope as iOS.

Both apps check their watch protocol against the same test vectors (`ios/WireKit/Tests/WireKitTests/vectors.json`,
from the Python host of cmf-watch-sdk). A change to a vector is a change for both apps.

## iOS

```bash
cd ios
swift test --package-path WireKit        # transport: frames, K session, install, App Loader INFO
xcodebuild -project FMCCompanion.xcodeproj -scheme FMCCompanion \
  -destination 'platform=iOS Simulator,name=iPhone 17e' build
```

`project.yml` generates the project (`xcodegen generate`); the generated `FMCCompanion.xcodeproj` is committed.

[TestFlight releases](docs/ios-releases.md) run manually or from `ios-*` tags through GitHub Actions.
The guide lists the signing secrets and external tester-group setup.

The watch connection uses the link Nothing X already holds and the channel key K
([cmf-watch-sdk docs/abi-1.4.md](https://github.com/cmf-tech-community/cmf-watch-sdk/blob/main/docs/abi-1.4.md),
"Writing a host"): no pairing popup, Nothing X keeps working. The app only reads the watch for now.

## Android

```bash
cd android
./gradlew testDebugUnitTest   # transport: frames, K session, install, App Loader INFO, watchface upload, links, miniapp RPC
./gradlew assembleDebug
```

JDK 17 and the Android SDK (`ANDROID_HOME`). The transport is a port of WireKit in
`app/src/main/java/tools/fmc/companion/wire`; its tests read `vectors.json` and `watchface-vectors.json` from
`ios/WireKit/Tests/WireKitTests` in place, so both apps always run the same vectors.

Android 12+. Debug builds take `adb shell am start -n mv.chaoticray.orbit.dev/tools.fmc.companion.MainActivity --ei tab 1 --ez check true`.
The watch connection is a second GATT client on the link Nothing X holds; on Android this is not yet tried on a real
watch. Watch faces need Nothing X closed first, as on iOS.
