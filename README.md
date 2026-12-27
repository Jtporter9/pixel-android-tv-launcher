# Pixel Android TV Launcher

A tiny, fast, ad-free **dot-matrix home screen** for Android TV and Google TV boxes. It replaces a
bloated stock home screen with a clean LED-style display: a greeting, the clock, the date, the
weather, and a short list of your favorite apps, each with a little dot-matrix logo.

![Screenshot](docs/screenshot.png)

<details open>
<summary>More screenshots</summary>

| Home | Selected app (custom logo) | Emulators |
|---|---|---|
| ![Home](docs/screenshots/home.jpg) | ![Disney+](docs/screenshots/disney-selected.jpg) | ![Emulators](docs/screenshots/emulators.jpg) |

</details>

- **About 20 KB**, plain Java, no libraries, no Gradle, no ads, no analytics, no accounts.
- **Light on RAM.** It draws everything itself instead of loading rows of artwork and recommendations.
- **Reversible.** Nothing is flashed and no root is needed. One script puts your old home screen back.
- **Configurable without code.** Change your name, apps, accent color, units and location in a text file.

Tested on the NVIDIA Shield TV (2017) and the Walmart onn. 4K Streaming Box (Google TV, Android 14).
See [Compatibility](#compatibility).

---

## Contents
1. [How it works](#how-it-works)
2. [Compatibility](#compatibility)
3. [Before you start](#before-you-start)
4. [Step 1: Turn on debugging on the TV](#step-1-turn-on-debugging-on-the-tv)
5. [Step 2: Get adb and the build tools](#step-2-get-adb-and-the-build-tools)
6. [Step 3: Customize](#step-3-customize-optional)
7. [Step 4: Build](#step-4-build)
8. [Step 5: Install](#step-5-install)
9. [Google TV boxes](#google-tv-boxes-onn-chromecast-with-google-tv-etc)
10. [Controls](#controls)
11. [Add or change logos](#add-or-change-logos)
12. [Undo everything](#undo-everything)
13. [Troubleshooting](#troubleshooting)
14. [Privacy](#privacy)
15. [Project layout](#project-layout)
16. [License](#license)

---

## How it works
The app is a normal Android app that declares itself a **Home** (launcher) app. You install it with
`adb` over your network, then tell Android to use it as the Home app. Your original launcher stays
installed, so you can always switch back. On some boxes (Google TV) the stock launcher refuses to
share the Home button, so the install script can optionally *disable* it. Disabling is reversible.

Everything on screen is drawn with a 5x7 dot font. App logos are 12x12 dot bitmaps. Apps without a
hand-drawn logo get an automatic dot version of their own icon.

## Compatibility
| Device | Result |
|---|---|
| NVIDIA Shield TV (2017), Android 11 | Works with a plain install. Stock launcher can optionally be disabled. |
| onn. 4K Streaming Box, Google TV, Android 14 | Works, but needs `--disable-stock` (see [Google TV boxes](#google-tv-boxes-onn-chromecast-with-google-tv-etc)). |
| Other Android TV / Google TV boxes (Chromecast with Google TV, Xiaomi Mi Box, TCL, Sony, Philips...) | Should work the same way, **untested**. Treat them like the Google TV case if Home still opens the stock screen. |
| Amazon Fire TV | **Untested and probably not workable.** Fire OS locks the Home app. |

Requirements on the TV: Android 8.0 (API 26) or newer, a remote with a D-pad, and a network connection.
Requirements on your computer: macOS, Linux or Windows (WSL), Java 11 or newer, and `adb`.

## Before you start
- Your TV box and computer must be on the **same network**.
- You do **not** need to unlock a bootloader, root, or flash anything.
- You will turn on *developer options* on the TV. You can turn them off again afterwards.
- The scripts only touch the packages listed in [Undo everything](#undo-everything).
  Still, you are changing system settings on your own device. Read what a command does before running it.

## Step 1: Turn on debugging on the TV
1. **Enable Developer options.** Settings > System (or Device Preferences) > About > press **Build**
   (or *Android TV OS build*) **7 times** until it says you are a developer.
2. **Turn on debugging.** Settings > System (or Device Preferences) > Developer options.
   - **NVIDIA Shield, older Android TV:** turn on **USB debugging** and **Network debugging**. The port is 5555.
   - **Google TV / Android 11 and newer:** turn on **Wireless debugging**. This uses a random port and
     needs a one-time pairing: open *Wireless debugging > Pair device with pairing code* and note the
     IP, the **pairing port** and the 6-digit code. Then on your computer:

         adb pair <ip>:<pairing-port>        # enter the 6-digit code when asked

     After pairing, the main screen of *Wireless debugging* shows the **connection port**. Use that
     (not 5555) in the install step, for example `./install.sh 192.168.1.50:41234`.
3. **Find the TV's IP address.** Settings > Network > your connection, or the *Wireless debugging* screen.
   Giving the box a fixed IP in your router's settings saves trouble later.

## Step 2: Get adb and the build tools
Get the code first:

    git clone https://github.com/Jtporter9/pixel-android-tv-launcher.git
    cd pixel-android-tv-launcher

**adb** (Android platform-tools):

    # macOS
    brew install android-platform-tools
    # Debian/Ubuntu
    sudo apt install adb
    # Windows: download "platform-tools" from developer.android.com and add it to PATH (use WSL for the scripts)

**Java 11+** (`java -version` should work), then the **Android SDK command-line tools**:

    # macOS
    brew install --cask android-commandlinetools
    # Linux: download "command line tools only" from developer.android.com/studio and unzip it

Install the two SDK pieces the build needs:

    export ANDROID_HOME="$HOME/Library/Android/sdk"     # macOS default. On Linux use $HOME/Android/Sdk
    mkdir -p "$ANDROID_HOME"
    yes | sdkmanager --sdk_root="$ANDROID_HOME" --licenses
    sdkmanager --sdk_root="$ANDROID_HOME" "platforms;android-30" "build-tools;34.0.0"

`build.sh` looks for the SDK in `$ANDROID_HOME`, `$ANDROID_SDK_ROOT`, `~/Library/Android/sdk`, then
`~/Android/Sdk`. This downloads roughly 100 MB.

## Step 3: Customize (optional)
Copy the defaults to a local file. Your local file is git-ignored and overrides the defaults:

    cp config.properties config.local.properties

Then edit `config.local.properties`:

| Setting | What it does | Example |
|---|---|---|
| `name` | Shown after "HELLO" | `name=ALEX` |
| `favorites` | Apps on the main list, in order, comma separated. Matched against the app's label: exact match first, then "starts with", then "contains". Apps that are not installed are skipped. | `favorites=Netflix,YouTube,Plex,Settings` |
| `auto_add_new_apps` | `true` (default): every app you install later (not system apps) is added to the end of the list automatically, newest first. `false`: only `favorites` and All Apps. | `auto_add_new_apps=false` |
| `auto_add_exclude` | Apps never to auto-add, comma separated, matched by label (contains). Useful for other launchers or helper apps. | `auto_add_exclude=Sideload,Projectivy` |
| `accent` | Highlight color, hex RRGGBB | `accent=2DD4BF` |
| `weather` | `true` or `false` | `weather=false` |
| `units` | `fahrenheit` or `celsius` | `units=celsius` |
| `latitude`, `longitude` | Fixed location. Set both, or leave both blank to guess from your IP address. | `latitude=51.5`, `longitude=-0.12` |

**New apps:** with `auto_add_new_apps=true` (the default), an app you install from the Play Store appears on the list as soon as you return Home. It goes right after your favorites, newest first. The list wraps, so press **Up** from the first item to reach the end. To pin it into your main order, add its label to `favorites` and rebuild.

Tip: to see exact app labels, run `adb shell pm list packages -3` for user apps, or open the
**All Apps** list on the launcher (press Right).

## Step 4: Build

    ./build.sh

This produces `build/dothome.apk`. On first run it creates a throwaway signing key `debug.keystore`
in the project folder (git-ignored, never committed). The key is only used to sign the APK so Android
will install it. It is not a secret that protects anything, but keep it out of version control anyway.

## Step 5: Install
Make sure the TV is awake, then:

    ./install.sh 192.168.1.50            # use your TV's IP, or ip:port for Wireless debugging

The first time, the TV shows **"Allow USB debugging?"**. Tick **Always allow from this computer**
and choose **Allow**, then run the script again if it stopped.

The script connects, installs the APK, makes it the Home app, presses Home and tells you whether it
worked. It also prints your **previous Home app** so you know what you are replacing.

If the stock home screen still shows up, go to the next section.

## Google TV boxes (onn., Chromecast with Google TV, etc.)
Google TV's launcher (`com.google.android.apps.tv.launcherx`) and the setup wizard's recovery screen
(`com.google.android.tungsten.setupwraith`) both rank above every other Home app, so Android keeps
choosing them. The fix is to disable them. This is what the script does with `--disable-stock`:

    ./install.sh 192.168.1.50 --disable-stock

What you lose while they are disabled: the Google TV home screen (Gemini tab, "Your apps" row,
recommendations and sponsored tiles), and the setup wizard's recovery screen. A **factory reset**
re-enables the setup wizard on its own. To bring everything back, see [Undo everything](#undo-everything).

> Android does not let `adb` disable just the recovery *screen*, only the whole setup-wizard package.
> Do this on a box you can reach with `adb` again if something goes wrong.

## Controls
| Button | Action |
|---|---|
| Up / Down | Move through the list (it wraps around) |
| Select (center) | Launch the highlighted app |
| Right or Menu | Open **All Apps** (every installed app, A to Z) |
| Left or Back | Return from All Apps to your favorites |

The small dotted diamond at the right of the screen is the hint for All Apps.

## Add or change logos
Logos live in the `LOGOS` table near the top of the `DotView` class in
`src/dev/tanner/dotlauncher/MainActivity.java`. Each entry is a name fragment and a 12x12 grid of
`0`/`1` rows separated by `/`:

    {"netflix", "110000000011/111000000011/.../110000000011"},

The first entry whose name fragment is contained in the app's label (case-insensitive) is used. Apps
without an entry get an automatic dot version of their own icon, which looks fine for simple icons and
blobby for detailed ones. Built-in logos: Netflix, YouTube, Crunchyroll, Plex, Disney+, Prime Video, Apple TV, Settings,
Moonlight, Red Bull TV, VPN apps, and a gamepad for RetroArch, Dolphin, PPSSPP, DraStic and M64Plus. After editing, run `./build.sh` and `./install.sh <ip>` again.

## Undo everything

    ./restore.sh 192.168.1.50

This re-enables the stock launcher(s) that `--disable-stock` disabled, removes the launcher role and
uninstalls the app. If you disabled things by hand, these are the commands:

    adb shell pm enable com.google.android.apps.tv.launcherx
    adb shell pm enable com.google.android.tungsten.setupwraith
    adb shell pm enable com.google.android.tvlauncher
    adb uninstall dev.tanner.dotlauncher

**If the TV shows a blank screen or no Home**, connect with `adb` and run the three `pm enable` lines
above. If you cannot reach `adb`, a factory reset always restores the original software.

## Troubleshooting
| Problem | Fix |
|---|---|
| `failed to connect ... No route to host` (macOS) | Run `adb kill-server`, then `adb connect <ip>:5555` again. Make sure the TV is awake. If it persists, allow your terminal under System Settings > Privacy & Security > Local Network. |
| `unauthorized` | Accept the **Allow USB debugging?** popup on the TV. If no popup shows, Developer options > **Revoke USB debugging authorizations**, then reconnect. |
| `device offline` | Wake the TV, wait 20 seconds, `adb disconnect` then `adb connect` again. |
| `Connection refused` | Network/Wireless debugging is off, or the port is wrong. Wireless debugging uses a random port shown on that screen. |
| Home still shows the stock screen | Use `--disable-stock` (Google TV and some others). |
| `INSTALL_FAILED_...` | Free some storage (about 1 MB is needed), or uninstall an older copy: `adb uninstall dev.tanner.dotlauncher`. |
| Weather shows nothing | Needs internet. Set `latitude` and `longitude`, or check that `ipwho.is` and `api.open-meteo.com` are reachable. |
| An app is missing from the list | Its label did not match. Open All Apps to see the exact label and put that in `favorites`. |
| `build.sh` says a file is missing | Re-run the `sdkmanager` line in Step 2 and check `ANDROID_HOME`. |

## Privacy
- No analytics, no ads, no accounts, no tracking.
- The only network use is the weather: it asks `ipwho.is` for an approximate location from your IP
  address (skipped if you set `latitude`/`longitude`) and then asks `open-meteo.com` for the temperature.
  Set `weather=false` to turn all of it off.
- The app holds the `QUERY_ALL_PACKAGES` permission only to list your installed apps for the list.

## Project layout

    src/dev/tanner/dotlauncher/MainActivity.java   the whole app (drawing, font, logos, input)
    AndroidManifest.xml                            declares the Home/launcher intent filters
    config.properties                              defaults (copy to config.local.properties)
    build.sh                                       builds build/dothome.apk with plain SDK tools
    install.sh / restore.sh                        install and undo over adb
    docs/screenshot.png, docs/screenshots/         images for this README

The package id is `dev.tanner.dotlauncher`. It is kept as is so existing installs update in place.

## License
MIT. See [LICENSE](LICENSE). App names and logos belong to their owners; the dot logos here are
simple pixel sketches for personal home-screen use.
