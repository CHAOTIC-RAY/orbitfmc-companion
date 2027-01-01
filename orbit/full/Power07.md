# Orbit 07 · Studio 0.10.3 (16)

The Android update adds the [built-in page picker](NativePages.md) for Orbit 06 and 07. The timing changes run on the watch and require Orbit 07. Studio includes the image and recognizes a watch reporting the new power capability. There is no extra battery switch.

## Changes

- The loader requests 100 ms between callbacks when an app page is out of focus and paused. It requests 10 ms again at focus. Services and the startup guard still get time to run.
- Sleeping Orbit Music also uses 100 ms. Wake requests 10 ms immediately. The loader keeps its usual cadence for an ambient face or an energized vibration motor. Visible navigation, recording and stock health measurement behavior have no new timeouts.
- The legacy Home timer starts only for the matching app mailbox on focus or resume. It stops on suspend, loss of focus or deletion.
- No changes to radio power, pairing, wrist detection, charging, alarms or the original sleep schedule. Heart rate and Stress can start measurements on entry. Leave them off frequently browsed pages if conserving charge matters more.

## Verification

In the WP2 compatibility-ROM system emulator, the Music page sat between stock Weather and Calendar. We read the running LVGL timer period through its registered callback. The test produced 100 ms on Weather, 10 ms on Music, 100 ms after dispatching the view suspend message, 10 ms after resume and 100 ms on Calendar. These are timer periods, not a measured power saving. Hardware deep sleep may already stop timer processing. The test used simulated suspend and resume messages. It cannot measure radio, display or sensor current.

The software also checks the original stock image, board and recovery data. An emulator partition swap cannot verify an over-the-air transfer. See [compatibility and restore](Orbit06.md). Before restoring, remove full-screen pages and FMC tiles in Studio and select a built-in face. Let new pages finish loading before restarting.

## Rebuild

Complete the source setup in [NativePages.md](NativePages.md) including the Orbit 06 image and native page patch. Before assembling Android, run from the companion checkout with the same SDK toolchain and paths. The 07 step updates the generated SDK outputs, so finish the 06 Android preparation first.

```sh
bash orbit/full/build07.sh ../cmf-watch-sdk
python3 orbit/full/orbit07.py ../ride-work/orbitride ../cmf-watch-sdk/target/fw-wp2.bin
(cd ../ride-work/orbitride && bash gradlew :app:assembleRelease)
```

Firmware SHA-256 is `7d699483d51197ff12c7c9a4a8ed562bef28ea8d0cce49f8172637d00766eaea`.
