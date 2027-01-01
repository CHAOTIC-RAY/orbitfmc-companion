# Orbit 06 and Studio 0.10.1 (14)

Development build for CMF Watch Pro 2 JX402 on 1.0.0.73 with FMC stub 54 and an existing App Loader. No other watch or firmware base is targeted. A successful emulator run cannot establish physical OTA reliability. Do not install on a watch you cannot afford to recover. Back up data, note the current screen order, select a built-in watch face and verify the original base first. Keep the watch and phone charged and together during transfer.

## Pages

1. Read the watch in Studio after updating. Install the desired watch apps from Apps. Music is seeded into a free slot on first boot if missing. Existing packages are preserved. Orbit Home is no longer seeded. A previously installed copy stays installed.
2. Open Watch → Widgets. Read the layout and scroll to the plus sign. Choose **Full page** for an installed app. Repeat for each page. Drag screens into position and save. If the plus sign is missing, remove an unwanted screen first. The display has seven positions shared by widgets and full-screen apps. The face is separate.
3. On the watch, long-press an installed app in the launcher, then choose **Add page**. New pages on the watch start next to the clock. Long-press again for **Move earlier**, **Move later** and **Remove page**. Scroll the sheet if needed. Return to the clock to refresh the pager. Read the layout again in Studio after editing on the watch.
4. Health opens the stock health group in list or grid mode. Tap the folder again to return. The group and its built-in activities are not installed packages and cannot be assigned as full app pages in this version.

Apps share a loader. They can restart as focus changes. Some apps may consume horizontal gestures or need a phone connection. Swipe testing does not certify third-party app compatibility. The built-in loader takes precedence over the NAND copy while Orbit 06 is running. Updating the standalone loader does not replace it. Studio uses a read-only capability probe before allowing multiple app pages.

## Restore

Use a built-in dial, remove all app pages and FMC tiles, save and read back the layout. The in-app original 1.0.0.73 restore requires a working Bluetooth link and a booting watch. It cannot rescue a watch that no longer connects. Restore disables custom apps. No physical flash or rollback was performed in development.

## Source build

Use a clean checkout of [cmf-watch-sdk](https://github.com/fmctools/cmf-watch-sdk/tree/993f4cd8e26f2e9d7567f2757618b8261425c74c) at the pinned revision. Configure the SDK's WP2 build prerequisites, stock image and CMF_WATCH_UTILS per its instructions. Use Rust 1.101.0 with thumbv7em-none-eabi and llvm-objcopy on PATH. The script applies the launcher changes in that checkout. The image hash is pinned and neither stock nor custom firmware is committed here.

Run from the companion root with the pinned previous Studio APK required by prepare.py. See [the integration notes](README.md) for Vela dependencies and signing.

```sh
bash orbit/full/firmware06/build.sh ../cmf-watch-sdk
python3 orbit/full/prepare.py ../ride-work /path/to/Orbit-Studio-0.9.0-12.apk
python3 orbit/full/orbit06.py ../ride-work/orbitride ../cmf-watch-sdk/target/fw-wp2.bin
(cd ../ride-work/orbitride && bash gradlew :app:assembleRelease)
(cd ../cmf-watch-sdk/fw && cargo test --release -p wp2-core --target x86_64-unknown-linux-gnu cards::)
```

Run PageCheck.java with the release Studio classes and Kotlin stdlib on the classpath. RecoveryCheck.java also takes the Studio assets directory and a verified 1.0.0.73 stock file as arguments. Keep private keys outside the checkout.

## Verification of firmware 563db225

The WP2 emulator booted with a staged app directory, then switched to the candidate application partition and reset. Testing used the emulator's compatibility ROM. This does not exercise the Bluetooth transfer.

- With Music, OrbitRide, Loom, Rambler, Pulse, LiveType and NanoProbe staged in the app directory, set seven app pages, save settings and reset. Both 98-byte lists matched. Successive swipes focused views 250, 254, 249, 253, 252, 248 and 251.
- With four default widgets, add Music and OrbitRide via long press, move Music earlier and reboot. The saved order matched, with Music before OrbitRide and the original widgets after them.
- The first candidate lost position five on reset. A write trace identified boot initialization clearing the fifth card type and its view or widget count. The final build preserves the saved fields only on the verified WP2 base when ORBIT06_PAGES is set. The SDK's default build stays unchanged.
- The firmware test suite passed all 12 focused card tests. Studio checks cover 1,104 ordered pairs including wrap mode, the stock restore guard and exact image reconstruction. Hardware, third-party gesture handling and live phone services remain unverified.
