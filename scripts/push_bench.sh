#!/usr/bin/env bash
# Pushes device-bench/ (all MT variants, FLORES/FLEURS samples) for DeviceBenchmark.
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
"$ADB" shell am start -W -n games.linn.translator/.MainActivity >/dev/null
"$ADB" shell mkdir -p /sdcard/Android/data/games.linn.translator/files/bench
"$ADB" push --sync device-bench/. /sdcard/Android/data/games.linn.translator/files/bench/
