# Studio 0.11.2 (19) · Orbit 07

## Offline driving display

Atlas 2 and Local 2 use the Vela watch app's street shading, line drawing, car, Noto Sans digits and speed layout. Atlas retains the Maldives data with a packed 4-byte header per line. Local keeps optional direction markers. Tap Start GPS, turn the crown to zoom and tap the status line above Hold to stop. Re-send an existing area once from this Studio version to get the new display. Phone-guided navigation continues to use VelaNav 8.

## Selected offline roads

In Ride → Ride ▾ → Send area to watch, pan the crosshair to your area, tap Use map center, choose 500 m, 1 km, 2 km or 5 km and tap Download. Ride tiles reads your downloaded basemap first and can fetch missing tiles from OpenFreeMap. OSM sends the selected bounds to Overpass and needs internet. Provider availability and direction tags vary. Green lines in the preview show one-way roads, blue shows explicit two-way roads and gray means unknown. A dense area over 6,400 segments needs a smaller selection.

Return the watch to its clock, then tap Send to watch. The Bluetooth installer replaces the single Orbit Local area. Open Orbit Local and tap Start GPS outdoors. The watch shows arrows on sufficiently long segments and uses its own GPS. Stop GPS after use. This is an orientation aid. It cannot resolve turn restrictions, closures or conditional access. Follow posted signs. Local and Atlas store their maps separately. See [map credits](atlas/README.md).

For watch-only GPS, see [Orbit Atlas for the Maldives](atlas/README.md).

Install the signed APK over Studio and open **Apps → Orbit apps**. Update **OrbitRide · Watch** and **Orbit Music** to version 8 while the watch is on the clock. The bundled Orbit 07 firmware and recovery image are unchanged. Flashing the older bundle again may restore its original app versions. Recheck Apps after a flash.

## Weather

Choose **My Watch → Direct pairing**, then **My Watch → Weather**. Choose Malé or search for a city. Studio sends the city's current conditions, 24 hourly entries and seven daily entries to stock Weather while the direct bridge is connected to a Watch Pro 2. Open the stock app or swipe to its full-screen page. Use **Sync now** to retry. **Turn off** stops new requests. The watch may retain old readings until they expire.

City names typed for search and selected city coordinates rounded to two decimals go to [Open-Meteo](https://open-meteo.com/). No background GPS permission is needed for Weather. The forecast uses phone time. Pick a nearby city. The code maps weather categories approximately. If air quality is unavailable, the stock screen can display zero. Check Studio for the missing AQI warning. Sent means the Bluetooth write completed. The watch has no receipt for this command.

## Ride

Ride hosts Vela's map in the Studio activity. Complete the map welcome screen and grant location access. From **Ride ▾ → Watch & Bluetooth**, check or install the watch display and enable auto-open. Nearby geometry is visible to a recipient of the app channel. Only enable sharing with your own trusted watch.

Use **Ride ▾ → Driving mode** to follow current location and show GPS speed while this tab is active. A destination is optional. For directions use the normal route planner. Phone and watch display holds are separate session settings. They prevent timeout during active driving and leave the permanent system always-on display setting alone. A forced-on screen uses extra power. Set these controls while parked.

For areas without internet, download the basemap for your area using the map settings before leaving coverage. Streets for the watch come from the local PMTiles basemap first, with the map provider's network fallback when available. The phone sends simplified roads near you (about 800 m radius, refreshed after about 250 m), speed and position over the existing Bluetooth link. The phone must stay connected. Streaming mode does not save streets to the watch. Use Local or Atlas for phone-free display. Empty coverage can leave only speed and the position marker. Download routing data too for offline directions.

## Music

Allow notification access and enable Orbit Music. Start playback on the phone. When Android provides album art, a blurred copy rotates behind the controls while playing. The crown adjusts phone media volume. Use the circular track for touch control. The full Music app supports dragging. The automatic Now Playing display in OrbitRide supports taps. Available volume steps and remote speaker control depend on Android.

## Rebuild

Complete [Orbit 07 preparation](Power07.md) through orbit07.py with the original firmware app versions. Keep the 07 firmware inputs unchanged. For a clean build, prepare 07 at commit ee4e65a305bfe55bdb1ad367d828926ca55926ff in a separate checkout and then use this branch to apply the Android update.

Run from the companion repository with a prepared 07 Android tree.

```sh
work=../ride-work/orbitride
git -C "$work" apply --check "$PWD/orbit/full/studio11.patch"
git -C "$work" apply "$PWD/orbit/full/studio11.patch"
cp orbit/full/atlas/local-template.bin "$work/studio/src/main/assets/"
cp orbit/apps/Orbit-{Atlas-2.wp2app,Music-8.wp2app,VelaNav-8.wp2app,apps.txt} "$work/studio/src/main/assets/"
(cd "$work" && bash gradlew :app:assembleRelease)
```

The checked-in catalog binds exact package hashes to the existing Studio verification key. To reproduce the watch builds, extract orbit/Watch-0.10.0-source.zip into a new directory, apply watch8.patch from there with git apply and use the toolchain in its README. Run python3 orbit/full/atlas/pack.py orbit/full/atlas/mv9.dat /path/to/Atlas/roads.dat from the repository root. Copy VelaNav/icon.png to both Atlas/icon.png and Local/icon.png. Run python3 build.py orbit-player vela-nav orbit-atlas orbit-local. Local.wp2app supplies the empty local-template.bin. Use the supplied signed packages unless you have configured your own signing pipeline.

Weather9.java and Free9.java are standalone JVM checks. Run with assertions enabled, the release classes, Kotlin stdlib, Android API 37 stubs and org.json. The former writes a sample payload for the stock weather parser. The latter emits a synthetic grid and speed using the watch protocol without any destination.
