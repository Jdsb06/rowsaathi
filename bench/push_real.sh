#!/usr/bin/env bash
# Copy real-board photos + truth.csv into the debug app's private files dir and run RealPhotoBench.
# usage: bench/push_real.sh <dir-with-images-and-truth.csv> <adb-serial> <out.csv>
set -euo pipefail
SRC=$1; SER=$2; OUT=$3; FW=${4:-1280}; FH=${5:-720}; PRE=${6:-none}; BLUR=${7:-1}
A="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb -s $SER"
$A shell rm -rf /data/local/tmp/real; $A shell mkdir -p /data/local/tmp/real
for f in "$SRC"/*_crop.jpg "$SRC"/truth.csv; do $A push "$f" /data/local/tmp/real/ >/dev/null; done
$A shell chmod -R a+r /data/local/tmp/real
$A shell "run-as org.rowsaathi sh -c 'cd /data/data/org.rowsaathi && rm -rf files/real && mkdir -p files/real && cp /data/local/tmp/real/* files/real/'"
$A shell am instrument -w -e class org.rowsaathi.RealPhotoBench -e fw $FW -e fh $FH -e pre $PRE -e blur $BLUR org.rowsaathi.test/androidx.test.runner.AndroidJUnitRunner | tail -2
$A shell run-as org.rowsaathi cat /data/data/org.rowsaathi/files/real/real-results.csv > "$OUT"
cat "$OUT"
