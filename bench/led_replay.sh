#!/usr/bin/env bash
# Real LED board photos through the whole LED path (ADR-020).
#   record: photos in a folder → recogniser words + frames, on a device or emulator with the debug app installed
#   replay: those recordings through LedBoard on the JVM, in seconds
# usage: bench/led_replay.sh record <photo-dir> <adb-serial> <out-dir> [seed] [frames]
#        bench/led_replay.sh replay <truth.csv> <out-dir>[:<out-dir>…]
set -euo pipefail
cd "$(dirname "$0")/.."
case "$1" in
record)
  SRC=$2; A="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb -s $3"; OUT=$4; mkdir -p "$OUT"
  $A shell "rm -rf /data/local/tmp/led && mkdir -p /data/local/tmp/led"
  for f in "$SRC"/r*.jpg; do $A push "$f" /data/local/tmp/led/ >/dev/null; done
  $A shell chmod -R a+r /data/local/tmp/led
  $A shell "run-as org.rowsaathi sh -c 'cd /data/data/org.rowsaathi && rm -rf files/real && mkdir -p files/real && cp /data/local/tmp/led/* files/real/'"
  $A shell am instrument -w -e class org.rowsaathi.OcrDump -e seed "${5:-1}" -e n "${6:-6}" org.rowsaathi.test/androidx.test.runner.AndroidJUnitRunner | tail -3
  $A exec-out run-as org.rowsaathi tar cf - -C /data/data/org.rowsaathi/files/real . | tar xf - -C "$OUT"
  python3 - "$OUT" <<'P'
import sys, glob, numpy as np
from PIL import Image
for f in glob.glob(sys.argv[1] + '/f*.jpg'): np.asarray(Image.open(f).convert('RGB')).max(2).tofile(f[:-3] + 'gray')
P
  wc -l "$OUT/dump.txt" ;;
replay)
  LED_TRUTH=$(realpath "$2") LED_REPLAY=$3 ./gradlew :app:testDebugUnitTest --rerun --tests '*LedReplay*' -i | grep -E "WRONG|^ *==|frame right|BUILD|FAILED" ;;
*) sed -n 2,7p "$0"; exit 2 ;;
esac
