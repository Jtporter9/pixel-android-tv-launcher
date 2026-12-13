#!/bin/bash
# Install the launcher on an Android TV box over the network and make it the Home app.
#   ./install.sh <ip[:port]> [--disable-stock]
# --disable-stock also disables the box's stock launcher (needed on Google TV boxes such as the
# onn. 4K, whose launcher outranks every other Home app). Everything is reversible: ./restore.sh <ip>
set -uo pipefail
cd "$(dirname "$0")"
TARGET="${1:-}"; [ -n "$TARGET" ] || { echo "Usage: $0 <ip[:port]> [--disable-stock]"; exit 1; }
case "$TARGET" in *:*) ;; *) TARGET="$TARGET:5555";; esac
DISABLE=false; [ "${2:-}" = "--disable-stock" ] && DISABLE=true
APK=build/dothome.apk; PKG=dev.tanner.dotlauncher
[ -f "$APK" ] || ./build.sh || exit 1
command -v adb >/dev/null || { echo "adb not found. Install Android platform-tools first."; exit 1; }

adb connect "$TARGET" | tail -1
A() { adb -s "$TARGET" "$@"; }
STATE=$(A get-state 2>&1)
[ "$STATE" = device ] || { echo "Device not ready ($STATE). If it says unauthorized, accept the 'Allow USB debugging?' popup on the TV."; exit 1; }
echo "Device: $(A shell getprop ro.product.manufacturer | tr -d '\r') $(A shell getprop ro.product.model | tr -d '\r'), Android $(A shell getprop ro.build.version.release | tr -d '\r')"

PREV=$(A shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN | tail -1 | tr -d '\r')
echo "Current Home app: $PREV   (write this down to undo later)"
A install -r "$APK" || exit 1
A shell cmd package set-home-activity "$PKG/.MainActivity" | tail -1
A shell cmd role add-role-holder --user 0 android.app.role.HOME "$PKG" 0 2>/dev/null | tail -1

if $DISABLE; then
  for p in com.google.android.tvlauncher com.google.android.apps.tv.launcherx; do
    if A shell pm list packages "$p" | grep -q "package:$p\$"; then
      echo "Disabling stock launcher $p"; A shell pm disable-user --user 0 "$p" | tail -1
      [ "$p" = com.google.android.apps.tv.launcherx ] && { echo "Google TV: also disabling its setup-wizard recovery home screen"; A shell pm disable-user --user 0 com.google.android.tungsten.setupwraith | tail -1; }
    fi
  done
fi
A shell input keyevent KEYCODE_HOME
TOP=$(A shell dumpsys activity activities | grep topResumedActivity | head -1)
echo "$TOP"
echo "$TOP" | grep -q "$PKG" && echo "OK: the dot-matrix launcher is now your Home screen." \
  || echo "Installed, but the stock home is still winning. Re-run with --disable-stock (see README, 'Google TV boxes')."
