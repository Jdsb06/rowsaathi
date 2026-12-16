#!/usr/bin/env bash
# For phones that confirm every USB install (Xiaomi/HyperOS): install both APKs once, then run
# the instrumentation directly so nothing is uninstalled between runs.
# Usage: bench/run_bench_device.sh <dev|test> <serial> <out.csv> [--install]
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb -s $2"
if [ "${4:-}" = "--install" ]; then
  $ADB install -r app/build/outputs/apk/debug/app-debug.apk
  $ADB install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
fi
$ADB logcat -c; $ADB logcat -G 4M || true
$ADB shell am instrument -w -e class org.rowsaathi.ReplayBench -e set "$1" org.rowsaathi.test/androidx.test.runner.AndroidJUnitRunner | tail -3
# The CSV file on the device is authoritative (logcat can drop lines on small ring buffers).
$ADB pull "/sdcard/Android/data/org.rowsaathi/files/bench-$1.csv" "$3" >/dev/null
$ADB logcat -d -s RowSaathiBench:I -v raw | grep DONE || true
python3 bench/summarize.py "$3"
