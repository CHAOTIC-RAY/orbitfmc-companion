# Orbit Companion · Android
## Orbit 03 watch interface

The launcher replaces the layout in Grid View. It keeps the system view host, the original watch face, List View and the remaining system pages. Orbit Home is a separate app page. You can try it first on a compatible patched watch without flashing the grid firmware.

1. In Apps, install the local `Orbit-Home-03.wp2app` package. On the watch long-press Orbit Home in Apps and select **Page**. This replaces any other app page. Leave your FMC watch face selected.
2. Swipe left from the face. Swipe up or down through the enabled cards. Tap **Edit stack**, then a row to add and select a widget or its minus button to remove one. Use **More** for Battery and Music. Swipe right to return to the face.
3. Weather shows sample data. Calendar shows the date, Activity reads steps and Battery reads watch charge. Music uses the phone's media controls. App shortcuts require matching installed packages and page mode.
4. The colored grid requires the separate Orbit 03 firmware and Grid View. Both Orbit 02 and 03 can report the same About string. Check the image digest before transfer. This installer accepts only 03.

No physical OTA, recovery, Bluetooth playback or long-term stability tests have been completed. The Android app and firmware are independent builds.

Independent Android fork of [FMC Companion](https://github.com/fmctools/companion) for the CMF Watch Pro 2. The Android release ID is `mv.chaoticray.orbit`. The original FMC app can stay installed. Pairing state and permissions are separate. Run only one watch client during a firmware update.

## Installing Orbit 03

**Experimental firmware can permanently disable a watch. There is no guaranteed recovery.** The watch firmware has only been exercised in QEMU. The Android installation flow has not been validated on a physical device.

1. Confirm Watch Pro 2, base 1.0.0.73 and FMC stub 54. Back up data, switch to a built-in face, and fully charge the phone and watch.
2. Save the original `Orbit-03-Watch-Pro-2.bin` to Downloads. The APK does not contain firmware.
3. Open Orbit Companion, allow Nearby devices, and check your watch. Close the other watch clients before transferring firmware.
4. Open **Watch → Firmware → Choose Orbit .bin**. The file is checked locally. Picking it never starts a transfer.
5. Review the checklist and risks. Only tap Install if you accept them. Keep the app visible and devices nearby until the watch reboots.
6. Verify **Settings → About → 1.0.0.73-orbit** on the watch. Select **Settings → App view → Grid View**. Both standard FMC and Orbit can report stub 54, so a reconnect alone cannot identify the installed firmware.

The local path requires the exact 57,153,096-byte Orbit 03 SHA-256 `9b3964adb7b2b3ba7248d79b257a33c328196490429ff911dadfeaa6818633af`, the normal FMC image checks, a compatible loader response and the same watch at transfer. The user must confirm the base version. A changed file, missing permission or different watch stops the transfer. Other firmware remains available from FMC's catalog. Installing another firmware may remove Orbit.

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
