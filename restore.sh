#!/bin/bash
# Undo ./install.sh: re-enable the stock launchers and remove this launcher.
#   ./restore.sh <ip[:port]>
set -uo pipefail
TARGET="${1:-}"; [ -n "$TARGET" ] || { echo "Usage: $0 <ip[:port]>"; exit 1; }
case "$TARGET" in *:*) ;; *) TARGET="$TARGET:5555";; esac
adb connect "$TARGET" | tail -1
A() { adb -s "$TARGET" "$@"; }
for p in com.google.android.apps.tv.launcherx com.google.android.tungsten.setupwraith com.google.android.tvlauncher; do
  A shell pm list packages -d "$p" | grep -q "package:$p\$" && { echo "Re-enabling $p"; A shell pm enable "$p" | tail -1; }
done
A shell cmd role remove-role-holder --user 0 android.app.role.HOME dev.tanner.dotlauncher 0 2>/dev/null | tail -1
A uninstall dev.tanner.dotlauncher | tail -1
A shell input keyevent KEYCODE_HOME
echo "Done. Your original home screen is back."
