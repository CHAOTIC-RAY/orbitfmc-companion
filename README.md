# Orbit Studio 0.6.0 and Orbit 05

## Start with the phone

Install Orbit-Studio-0.6.0-5.apk on Android 12 or later. This updates Orbit Studio 0.4.0 or 0.5.0 in place. It coexists with Orbit Companion and uses separate settings. Keep Nothing X paired. Close other FMC clients before transfers. Select the watch again and grant Nearby devices access.

**Watch faces → Create** opens Face Studio. Use a photo or gradient, select a colour and time position, name your design and choose Save ZIP or Send to watch. Open ZIP accepts a trusted compiled watch face (.wfc, .bin or .wfdl) inside one ZIP, up to 32 entries and 4 MiB expanded. Use Orbit-Lagoon.zip as an example. An archive of design assets or source files cannot be uploaded directly. ZIP imports are installed as compiled faces. Editing and preview apply to new designs. The clock in the editor shows 10:09. The watch supplies the live digits. Studio stops for a full watch. Free a custom slot yourself before retrying. No flash is needed for this editor.

## Studio and watch app updates

Open Watch → Settings → Check for updates. Allow notification permission for alerts. Android schedules a network check roughly every 12 hours while alerts are enabled. Choose Update to download the new APK and approve it in the Android installer. If prompted, allow installs from Orbit Studio and tap Update again. Studio checks the package ID, version and signing certificate. Updating Studio does not flash the watch.

Under Apps → Orbit apps → Show apps, connect to the Watch Pro 2 and choose Install or Update next to one app. Refresh checks [GitHub Releases](https://github.com/CHAOTIC-RAY/orbitfmc-companion/releases) and the signed catalog under orbit/apps. The APK includes the eight initial packages for offline use. Release packages can update Home, Music, Vela Nav, Pulse, Loom, Rambler, LiveType or NanoProbe independently. Some are experimental or require their own phone companion. Do not replace an existing app of the same name if you want to keep that version.

### Publishing

The initial release needs a signed APK in dist/ named Orbit-Studio-0.6.0-5.apk. Run python3 orbit/publish.py --verify and then python3 orbit/publish.py --publish in the checked-out repository with authenticated gh and Android build-tools on PATH. The publisher attaches the APK, every listed watch package, the signed catalog and SHA256SUMS.

Enable GitHub Actions for the fork. On a matching main push the Orbit releases workflow takes the previous signed APK as the firmware source. With the original signing credentials configured as ANDROID_KEYSTORE_B64, ANDROID_STORE_PASSWORD, ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD, it builds a new APK with an increasing version code. Without them, it carries forward the last signed APK so independent watch app releases can still ship. Never commit signing keys. For a watch update, increment the internal package version, replace its asset and regenerate the signed catalog. Use the existing Orbit signing key to sign the ASCII catalog lines excluding the final newline and signature, using SHA256withRSA. Append a Base64 signature on its own line.

## Experimental watch build

Flashing may permanently disable the watch. Recovery is uncertain. No physical OTA, Bluetooth transfer or recovery has been tested. Use only CMF Watch Pro 2, board jx402_01_3089c, base 1.0.0.73, FMC stub 54 with an installed compatible loader. Stub 54 alone cannot establish the base. Confirm it independently in About. Stop if uncertain. Back up your data, charge both devices fully and select a built-in watch face. Keep the phone close and avoid other watch transfers.

In Studio, read the watch and open **Watch → Firmware → Get latest Orbit**. The app checks the signed record at orbit/wp2.txt in this fork. The verified 05 image is inside the APK. A newer signed release downloads automatically when you use this button. An offline copy is labelled as such when GitHub cannot be reached. You still confirm the flash. Keep the phone nearby, keep Studio open and avoid other transfers until the watch finishes rebooting.

The Orbit launcher is in the firmware. Orbit Home and Orbit Music are installed from the image when the clock first loads after the update. This uses the existing FMC App Loader. The phone checks that it is present and that enough app slots are available. The watch also needs writable storage. If setup is interrupted, the launcher retries incomplete setup. A known 03 Home is backed up and replaced. Existing apps with matching names are retained otherwise. Apps deleted after setup stay deleted. Orbit does not replace the FMC watch face, overwrite another app page or install unrelated projects. Select Grid View for the enlarged honeycomb. If needed, long-press Home and select Page.

## Building and publishing updates

The public repo excludes the binary firmware and private keys. To rebuild this version, extract assets/orbit-wp2.bin from the distributed APK into android/app/src/main/assets/orbit-wp2.bin. Its SHA-256 must match OrbitImage.SHA. Use Android 12+ and run the tests below. The Android signing key and the firmware feed signing key are separate.

For a later compatible build, verify the OTA and test it before release. Publish the tested image as a release asset named Orbit-N-Watch-Pro-2.bin under tag orbit-N where N is a strictly increasing decimal integer without leading zeroes. Sign exactly the ASCII first line of orbit/wp2.txt without the newline using SHA256withRSA with the private release key. The fields are WP2, base, stub, revision, length in bytes and lowercase SHA-256, separated by one space each. The second line is the Base64 signature. Publish that record only after the asset is available. Studio checks the signature, rejects rollback and verifies the exact image, board and connected device before flashing. A new model, changed base, changed stub or signing key requires a new app build.

## Home, Music and the crown

FMC supports one full-screen app page alongside the clock. Home claims it if available and leaves an existing app page in place. Long-press Orbit Home or Orbit Music in the launcher and select Page to switch. Swiping left from the clock opens that page. Selecting Music as the page gives the full player directly. Return to Home as the selected page to get the stack back. The regular FMC clock face stays separate.

On Home swipe vertically to cycle cards. From Weather swipe down to Music with the default stack. Arriving at Music by swipe on the Home page launches the full player. Edit stack changes the enabled cards. Weather reads the watch cache when available. Weather, Calendar, Activity and Battery link to system screens. Battery opens Power Saving Mode without enabling it. Music uses the active phone media session, including Spotify. No account browsing or independent music streaming.

For control without touching the screen choose Settings → Double press on the watch and choose Orbit Home, Orbit Music, Vela Nav or an offered system action. This shortcut uses the existing FMC picker. For Home opened as an app, turn the crown until Press appears. Press for the selected system card or play on the Music card. Press again without turning to exit Home. For Music opened as an app, turn for volume, press once for back or try two quick presses for play/pause. Two presses spaced 250 ms apart reached the media action in QEMU. Slower presses may exit. Physical playback remains unverified. Swipe pages keep the system's crown handling. Other apps need their own crown support.

## Vela Ride

Use the installed Vela Ride Android build with VELA/START/1 support. Close other Vela variants during testing. Keep the watch paired via Nothing X. Check that the FMC watch package named vela-nav is installed. Open Vela Ride → Settings → Nav device → CMF watch test, pick the watch, run the link test and enable Show navigation on the watch. Start actual navigation from the clock while stationary. A phone connection or firmware ping does not show whether the watch renderer is running. The demo button may require the renderer to be running already. Test it with Vela Nav open first. Ride should request launch on a real drive when idle. It leaves active apps and ongoing transfers alone.

If the original Android Vela works without manually opening anything, keep it installed as a control. Compare the exact Android versions and capture the link status on both from the same watch screen. Distinguish a notification from a live changing map. No phone pairing or active route was tested over real Bluetooth.

## Keeping up with FMC

Apps and watch faces come from FMC. The Android app loads published watch app pages on launch and checks compatible app versions. Reopen the app to refresh. Future apps can require newer loader or firmware features. Android client changes must be merged and signed separately. This fork checks its own GitHub releases and disables Aptabase reporting. The iOS source is unchanged.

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
