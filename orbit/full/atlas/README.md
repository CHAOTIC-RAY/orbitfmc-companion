# Orbit Atlas 2 · Maldives

This offline driving display works independently after installation. Use **Apps → Orbit apps → Orbit Atlas** on a Watch Pro 2 running a GPS-capable FMC loader such as Orbit 07. Return to the watch face before updating. You can also install Orbit-Atlas-2.wp2app from the Apps file picker. This is a watch app, not a firmware image.

## Use

- Launch Atlas. Its opening view is a Malé preview. The receiver starts only when you tap **Start GPS**.
- Wait outdoors for four or more satellites and an active fix. The first speed estimate needs two readings at least three seconds apart. At low speed the last heading is held. Turn the crown for three zoom levels.
- Starting GPS holds the display on. Tap **Hold on** to allow normal screen timeout. In that mode the app stops GPS after a minute without controls. If no fix arrives it stops searching after three minutes. Tap the status line above Hold (Driving, Finding GPS or No streets) or exit when done. The receiver and lit screen use additional power.
- The app does not request phone coordinates or transmit GPS fixes. The stock watch firmware can save track points approximately every five seconds while GPS has a fix. A separate stock workout can keep its own GPS active.
- The displayed speed is a GPS estimate. Accuracy varies with reception. This view provides road context only. It does not calculate routes or provide turn instructions. Use OrbitRide on the phone for those. Set controls before moving.

## Map

The country extract covers the Maldives. It retains primary, secondary, tertiary and minor road linework from zoom 14, simplified and quantized at approximately two metres. It excludes labels, buildings, paths, tracks, service roads and ferry routes. Coverage depends on the source. It may miss roads or show gaps. The packed dataset contains 15,590 segments. It travels with the app during installation and can be replaced by installing a later version.

Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) under the [Open Database License 1.0](https://opendatacommons.org/licenses/odbl/1-0/). © [OpenMapTiles](https://openmaptiles.org/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The abbreviated OSM / OMT credit on the watch refers to these sources. The derived database **mv9.dat** is distributed here under ODbL 1.0. Retain this attribution when redistributing. The conversion filters road classes, merges, simplifies and encodes road lines.

Source from [Vela's Maldives basemap](https://github.com/PimpinPumpkin/Vela/releases/download/basemap-tiles/basemap-maldives.pmtiles), manifest revision 20261228. The source URL may change in place. To reproduce, put the file in the current directory as maldives.pmtiles and run the following in a Python 3.12 environment.

```sh
echo 'c7108e3b4d91f817ff2a61e33ebd9252b6809ce90b7b4ca81b94216ddfbb2f66  maldives.pmtiles' | sha256sum -c -
python -m pip install pmtiles==3.8.2 mapbox-vector-tile==2.3.0 shapely==2.2.0
python convert.py
echo 'd73f07b3b6d4efef87ac90a097971569b56f47af381af72ac6f2d9ee89e386d0  mv9.dat' | sha256sum -c -
python pack.py mv9.dat roads.dat
```

For the source build follow [the integration instructions](../Studio11.md). Use the supplied data when the upstream source changes.
