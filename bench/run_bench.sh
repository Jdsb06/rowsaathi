#!/usr/bin/env bash
# Usage: bench/run_bench.sh <dev|test> <device-serial> <out.csv>
set -euo pipefail
cd "$(dirname "$0")/.."
export ANDROID_SERIAL="$2" GRADLE_OPTS="${GRADLE_OPTS:--Djava.net.preferIPv4Stack=true}"
ADB="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
"$ADB" logcat -c
./gradlew -q connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=org.rowsaathi.ReplayBench \
  -Pandroid.testInstrumentationRunnerArguments.set="$1"
{ echo "case,category,target,truth,pipeline,answer,outcome,ocr_calls,ocr_ms,note"
  "$ADB" logcat -d -s RowSaathiCSV:I -v raw | grep -v '^-' ; } > "$3"
"$ADB" logcat -d -s RowSaathiBench:I -v raw | grep DONE || true
python3 bench/summarize.py "$3"
