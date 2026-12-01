#!/usr/bin/env bash
# Copies device-models/ into the app's external files dir (no root needed).
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
DST=/sdcard/Android/data/games.linn.translator/files/models
# WHY: on Android 11+ the app can only read Android/data/<pkg> if the app itself created that dir;
# a dir created first by adb's shell user stays unreadable for the app.
"$ADB" shell am start -W -n games.linn.translator/.MainActivity >/dev/null
"$ADB" shell mkdir -p "$DST"
"$ADB" push --sync device-models/. "$DST/"
