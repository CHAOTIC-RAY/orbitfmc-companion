#!/usr/bin/env bash
# Run from the repository root with the integrated Studio checkout prepared.
set -euo pipefail
work=$(realpath "${1:?Pass the prepared OrbitRide project directory}")
test -f "$work/studio/src/main/assets/Orbit-apps.txt"
(cd "$work" && bash gradlew :app:assembleRelease)
apk="$work/app/build/outputs/apk/release/app-release.apk"
name=$(aapt dump badging "$apk" | sed -n "s/^package: name='mv.chaoticray.orbit.studio' versionCode='\([0-9]*\)' versionName='\([0-9.]*\)'.*/Orbit-Studio-\2-\1.apk/p")
test -n "$name"
mkdir -p dist
cp "$apk" "dist/$name"
python3 orbit/release_studio.py publish "dist/$name"
