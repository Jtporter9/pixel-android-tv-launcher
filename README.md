# Pixel Android TV Launcher

A tiny dot-matrix home screen for Android TV / Google TV boxes (NVIDIA Shield, onn. 4K box).
Plain Java, no dependencies, about 20 KB, no ads. Draws everything itself as LED-style dots:
greeting, clock, date, weather (Open-Meteo, location from IP), and a scrolling app list with dot-matrix logos.

## Build and install
Needs the Android SDK command-line tools (platform android-30, build-tools 34.0.0) and Java 17.

    ./build.sh
    adb connect <tv-ip>:5555
    adb install -r build/dothome.apk
    adb shell cmd package set-home-activity dev.tanner.dotlauncher/.MainActivity

Undo: `adb uninstall dev.tanner.dotlauncher` (and re-enable the stock launcher if you disabled it).

## Customize
Edit the top of `src/dev/tanner/dotlauncher/MainActivity.java`:
- `NAME` is the greeting name
- `FAVORITES` is the app list, matched by app label, in order
- `LOGOS` holds 12x12 dot-matrix logos keyed by app name; other apps get an auto-generated dot icon

## Controls
Up/Down scroll, Select launches, Right or Menu opens All Apps, Left or Back returns.

## Known issues
On Google TV (onn. box) the stock launcher and the setup wizard's recovery screen outrank custom
launchers for the Home key, so extra steps are needed there. See notes in the repo issues.
