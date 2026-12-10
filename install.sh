#!/bin/bash
# Installs Treadmill FTMS on a NordicTrack 1750 (2019) over Wi-Fi ADB.
# Usage: bash install.sh <treadmill-ip>
cd "$(dirname "$0")" || exit 1
IP="$1"; [ -n "$IP" ] || { echo "Usage: bash install.sh <treadmill-ip>"; exit 1; }
ADB="$(command -v adb || true)"; [ -n "$ADB" ] || { [ -x ./adb ] && ADB=./adb; }
[ -n "$ADB" ] || { echo "adb not found. Install Android platform-tools first."; exit 1; }
S="$IP:5555"; PKG=local.treadftms
"$ADB" connect "$S"
for i in $(seq 1 30); do [ "$("$ADB" -s "$S" get-state 2>/dev/null)" = "device" ] && break; sleep 2; done
[ "$("$ADB" -s "$S" get-state 2>/dev/null)" = "device" ] || { echo "Not connected. Check the IP, USB debugging, and any prompt on the treadmill."; exit 1; }
"$ADB" -s "$S" install -r TreadmillFTMS.apk || { echo "Install failed."; exit 1; }
"$ADB" -s "$S" shell pm grant $PKG android.permission.READ_EXTERNAL_STORAGE
"$ADB" -s "$S" shell pm grant $PKG android.permission.WRITE_EXTERNAL_STORAGE
"$ADB" -s "$S" shell am force-stop $PKG
"$ADB" -s "$S" shell am start -n $PKG/.Main
echo "Done. The treadmill screen should show 'OK: advertising as ...'."
