# Studio 0.13.1 (22) · OrbitRide 10

## One watch app

Install Studio and update OrbitRide · Watch to v10 from Apps with the watch on its clock. Keep the watch services bridge connected. No firmware change is required for Orbit 07 with a loader supporting files, GPS and app memory.

- For the country map, open **Ride → Watch settings → Save Maldives offline**.
- For a selected area, pan the Ride map, tap **Send area to watch**, select 500 m, 1 km, 2 km or 5 km and tap Download. Preview the streets and tap Send to watch. Ride tiles uses your saved basemap first and can request missing tiles from OpenFreeMap. OSM sends the area bounds to Overpass. Coverage and direction tags vary. More than 6,400 segments requires a smaller selection.
- Save either map or both. Leave the panel open until Studio confirms the save. If automatic launch fails, open OrbitRide on the watch and retry. Previously installed Local and Atlas have separate storage. Re-send their data to OrbitRide before removing them. Removing OrbitRide can erase both maps.
- Open OrbitRide. After six seconds without a live feed or an idle Studio heartbeat it uses watch GPS when a map is available. The idle phone can also be overridden by tapping Ride ready. Live directions take priority. The selected area takes precedence over the Maldives file where it has coverage.
- The crown zooms. Tap Hold on to allow screen timeout, then GPS stops after a minute without interaction in this mode. Tap Offline to exit. The receiver stops after three minutes without a fix. Stock firmware may record GPS track points. While offline you get roads, position, direction markings where available and estimated speed. Turn instructions, destination routing and rerouting require the phone. Follow road signs.

See [map source and attribution](atlas/README.md). The phone sends 120-byte pieces over the existing app channel. The watch acknowledges every 1,920 bytes and checks the CRC before writing a separate copy. It reads back the new file and commits the file index last. A power failure during an index write can still require sending the map again.

Orbit Music remains at v8. The Orbit 07 firmware and recovery image are unchanged. Recheck Apps after a flash.

## Weather

Choose **My Watch → Direct pairing**, then **My Watch → Weather**. Choose Malé or search for a city. Studio sends the city's current conditions, 24 hourly entries and seven daily entries to stock Weather while the direct bridge is connected to a Watch Pro 2. Open the stock app or swipe to its full-screen page. Use **Sync now** to retry. **Turn off** stops new requests. The watch may retain old readings until they expire.

City names typed for search and selected city coordinates rounded to two decimals go to [Open-Meteo](https://open-meteo.com/). No background GPS permission is needed for Weather. The forecast uses phone time. Pick a nearby city. The code maps weather categories approximately. If air quality is unavailable, the stock screen can display zero. Check Studio for the missing AQI warning. Sent means the Bluetooth write completed. The watch has no receipt for this command.

## Ride

For a full map, plan a route in **Ride** and start guidance. The watch draws a tilted road network with a blue route, a red destination marker, the next street when provided, speed when available, arrival time and remaining distance. Turn the crown to zoom. Direction arrows depend on one-way tags. Routes mirrored from third-party notifications have only the instruction and distance. While connected, Studio sends coordinates to align any saved area or country map under the streamed roads. A disconnected watch cannot compute new directions.

Ride starts with a local Maldives street preview. Pinch to zoom or pan to select an area. **Just drive** follows your position without a destination. **Plan route** opens search and turn guidance. Both require precise location. **Full map** opens the optional Vela renderer and its additional tools. Return with **Lite**. The preview does not use the full map renderer.

Open **Watch settings** to enable auto-open. Share only with a trusted watch. With services enabled, opening Studio resumes the connection to the saved watch. Use **Reconnect** if needed. Changing watches is a separate pairing action.

For areas without internet, download the basemap for your area using the map settings before leaving coverage. Streets for the watch come from the local PMTiles basemap first, with the map provider's network fallback when available. The phone sends simplified roads near you (about 800 m radius, refreshed after about 250 m), speed and position over the existing Bluetooth link. The phone must stay connected. Streaming mode does not save streets to the watch. Save the offline files in OrbitRide before leaving coverage. Empty coverage can leave only speed and the position marker. Download routing data too for offline directions.

## Music

Allow notification access and enable Orbit Music. Start playback on the phone. When Android provides album art, a blurred copy rotates behind the controls while playing. The crown adjusts phone media volume. Use the circular track for touch control. The full Music app supports dragging. The automatic Now Playing display in OrbitRide supports taps. Available volume steps and remote speaker control depend on Android.

## Rebuild

Complete [Orbit 07 preparation](Power07.md) through orbit07.py with the original firmware app versions. Keep the 07 firmware inputs unchanged. For a clean build, prepare 07 at commit ee4e65a305bfe55bdb1ad367d828926ca55926ff in a separate checkout and then use this branch to apply the Android update.

Run from the companion repository with a prepared 07 Android tree.

```sh
work=../ride-work/orbitride
git -C "$work" apply --check "$PWD/orbit/full/studio11.patch"
git -C "$work" apply "$PWD/orbit/full/studio11.patch"
python3 orbit/full/atlas/pack.py orbit/full/atlas/mv9.dat "$work/studio/src/main/assets/maldives.roads"
cp orbit/apps/Orbit-{Music-8.wp2app,VelaNav-10.wp2app,apps.txt} "$work/studio/src/main/assets/"
(cd "$work" && bash gradlew :app:assembleRelease)
```

The checked-in catalog binds exact package hashes to the existing Studio verification key. To reproduce the watch builds, extract orbit/Watch-0.10.0-source.zip into a new directory, apply watch8.patch from there with git apply and use the toolchain in its README. Run python3 build.py orbit-player vela-nav. The former standalone map targets remain for historical builds. Use the supplied signed packages unless you have configured your own signing pipeline.

Weather9.java and Free9.java are standalone JVM checks. Run with assertions enabled, the release classes, Kotlin stdlib, Android API 37 stubs and org.json. The former writes a sample payload for the stock weather parser. The latter emits a synthetic grid and speed using the watch protocol without any destination.

## Publish integrated builds

From the repository root, use `bash orbit/build_release.sh "$work"` for release builds. Configure signing in the prepared project, authenticate gh with release write access, and put aapt and apksigner on PATH. Commit the matching source and signed watch catalog first. Increment the version code and version name in both modules. The wrapper runs assembleRelease, checks the signing certificate, package, version and watch assets, and publishes on success. Regular development builds stay local.

For builds signed outside GitHub, run `python3 orbit/release_studio.py stage dist/Orbit-Studio-VERSION-CODE.apk` and push orbit/studio/release.json alongside the matching orbit/apps files to main or orbit11-offline-areas. The release action verifies and publishes the staged build. Staging blobs are temporary, so publish promptly and restage if GitHub has collected them. The release keeps the full APK. No keystore belongs in the repository.

Studio discovers the versioned APK in public, stable releases. The permanent user download is [Orbit-Studio.apk](https://github.com/CHAOTIC-RAY/orbitfmc-companion/releases/latest/download/Orbit-Studio.apk). Reusing a version code with different bytes fails the check.

### Lite map regression check

Run after compilation with the Kotlin standard library on the classpath. The test checks the Malé and Hulhumalé viewports, the empty ocean case, segment limits and rejection of truncated input.

```sh
classes="$work/app/build/intermediates/built_in_kotlinc/release/compileReleaseKotlin/classes"
java -ea -cp "$classes:$KOTLIN_STDLIB" orbit/full/RoadTest14.java "$work/studio/src/main/assets/maldives.roads"
```

On a paired phone, reopen Studio with watch services enabled. Verify that it reconnects without showing the pairing flow. Switch between My Watch and Ride several times with location denied. The preview should remain usable. Grant precise location for Just drive, end the drive, and try Plan route. Test the optional Full map separately. Record phone model, Android version and crash trace if either path exits.
