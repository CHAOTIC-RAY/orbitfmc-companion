# OrbitRide 10 · Maldives road data

Use [Studio](../Studio11.md) to send the country file to OrbitRide. The earlier separate Atlas app is no longer needed.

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

## Malé replay

With the original maldives.pmtiles and dependencies above, run `python nav13.py` here. It produces nav13.json (message hex and optional capture name) and pkt13 (length and 128 padded bytes per record). The trace follows Majeedhee Magu east, turns left onto Sosun Magu and ends at the ADK Hospital access road. The three recorded positions are simulated approach fixes. The route is hand-selected from the street geometry. Speed and duration are test values. The replay is for display testing only.

Set ORBIT_PACKETS to the absolute path to pkt13 and run `cargo test --target x86_64-unknown-linux-gnu -p vela-nav replay_male` in the patched watch source with VelaNav/target created. The watch emulator takes the same JSON messages in sequence via the app channel. For the saved-area test, transfer a Malé area first, omit G/H/J and renumber the sequence byte. PacketCheck.java checks the fixture using Studio's compiled encoders. Run it with assertions enabled and pkt13 as the first argument.

For a centered test area run `python area13.py` after the trace generator. This encodes the same selected street segments in a 2 km watch area, using the local map format. It is a partial test fixture. Use Studio to download full areas. For the final turn, advance to x 522, y -32 with course 1940, progress 2, maneuver 13 and distance 31 m, then to x 528, y -2 with the arrived flag and zero remaining distance. The watch receives the street name for this test. No destination name is required.
