# Orbit Studio 0.10.0 · OrbitRide integration build

Open **Ride → Open map**. This starts the original Vela map activity in the same Android package. Android Auto and the map share the same navigation session. The phone works without a watch. Allow location when prompted and configure Vela’s own map and guidance settings in the map screen. Some features require connectivity, downloaded data or provider configuration.

To send turns, connect the watch in Studio, return to the watch face, then use **Ride → Set up watch display** if prompted. Enable **Auto-open on watch** and try **Test on watch**. The bundled OrbitRide 6 watch display uses the existing vela-nav identifier. Automatic launch requires Orbit 05 firmware and the bridge running. A phone APK update does not flash the watch. Notification access is optional for built-in routes. It is used for other navigation apps and additional watch services.

## Build from source

This integration uses [Vela at 52fb056](https://github.com/arunk140/esp32-vela/tree/52fb056a6d373bc62c88383f36a35f07c8013d5d) as the Android app module. The Studio library comes from this branch. The existing android folder alone builds the previous standalone version. Use a fresh directory outside the checkout with Git, Python 3, tar, JDK 21, Android SDK platform 37.0 and build tools 36 and 37.

```sh
python3 orbit/full/prepare.py ../ride-work /path/to/Orbit-Studio-0.9.0-12.apk
cd ../ride-work/orbitride
bash gradlew :app:assembleRelease
```

The script verifies the previous signed APK by its exact SHA-256 and extracts just the two unchanged firmware assets. It verifies the six upstream binaries before assembly. If the release hosts are offline, supply those files in ride-work/vela at the paths in dependencies.sha256. For local signing set VELA_KEYSTORE_PATH, VELA_KEYSTORE_PASSWORD, VELA_KEY_ALIAS and optionally ORBIT_KEY_PASSWORD in the environment. The fallback development signature cannot update a production install. Keep credentials outside Git.

## Scope

Studio owns the launcher, updates, watch pairing and BLE connection. OrbitGuidance observes NavSession and hands Vela’s text and state frames to Studio’s existing watch sender. This version uses the compact turn display. The separate Vela watch pairing service, watch road geometry and watch shortcut requests are excluded. The phone retains Vela’s own map interface. WatchFrames.java generates three sample cues from the compiled Vela classes for firmware emulator testing.

The combined Android code is distributed under GPLv3 with Vela’s notices. Studio retains its MIT notice in STUDIO-LICENSE. Upstream libraries and firmware retain their own terms. No signing credentials are included.
