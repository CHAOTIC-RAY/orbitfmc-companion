# Orbit Studio 0.10.2 (15) · Built-in apps

This is a phone update for Watch Pro 2 on Orbit 06. The firmware checksum stays the same. If Orbit 06 is already installed, leave it in place.

## Set up

1. Connect the watch. In Apps, check the watch so Studio can read the Orbit 06 capability.
2. Go to Watch → Widgets and read the layout. In **Built-in apps**, tap a name to append that screen. The plus menu offers the same choices, alongside installed app pages and widgets.
3. Drag screens into order and choose **Save to the watch**. Return to the watch face and swipe left. Allow loading to finish before restarting. The seven positions are shared. If full, long-press a screen and delete it to make room.
4. Before going back to stock, remove all full-screen app pages and FMC tiles and save. This release checks for them before restoring.

The picker links to the original watch screens. It adds no forecast feed, sensor service or music connection. Weather can show its connection prompt until the watch receives weather data. Heart rate and Stress can begin measuring on entry. Stock music and Orbit Music are separate pages. Long-pressing a stock app in the watch launcher is unchanged. Use Studio to manage these pages.

## Scope and tests

- Weather, Calendar, Alarm, Timer, Calculator, Activity, Workouts, Active score, Heart rate, Blood oxygen, Stress, Stand, Exercise, Sleep, Stopwatch, Breathing and Stock music.
- The WP2 system emulator used the packaged Orbit 06 application partition. A seven-page run went from the dial through Weather, Calendar, Orbit Music, Activity, Stopwatch, Alarm and Sleep, then returned through the same pages in reverse. Other stacks covered the remaining stock views. The offline screens showed no live paired data.
- A test stack with Reminders, Phone and other communication views rebooted. Those pages are excluded. Forcing a reset immediately after changing the list could cause the installed app to fail to preload on the next boot. A normal save and a delayed reboot both allowed Weather followed directly by Orbit Music. The startup crash guard is unchanged.
- NativeCheck exercises the compiled wire codec for all 17 choices at each position with 24 app slots and both wrap flags. It also checks the stock restore guard. PickerCheck exercises WidgetsModel including duplicate prevention, reorder, deletion, undo and capacity. These JVM checks do not drive the Android UI or a real Bluetooth link.

## Build

Follow [Orbit 06](Orbit06.md) through the orbit06.py step. From the companion checkout apply the changes to the generated Android project before assembling it.

```sh
git -C ../ride-work/orbitride apply --check "$PWD/orbit/full/native-pages.patch"
git -C ../ride-work/orbitride apply "$PWD/orbit/full/native-pages.patch"
(cd ../ride-work/orbitride && bash gradlew :app:assembleRelease)
```

For the tests use Java 21 with Studio's release classes, Android SDK 37 android.jar and Kotlin stdlib. PickerCheck also requires the Compose runtime dependencies, AndroidX collections and Kotlin coroutines. Run the source files under orbit/full/firmware06 on that classpath.
