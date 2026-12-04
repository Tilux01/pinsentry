#!/usr/bin/env bash
set -e
DEV="${1:-192.168.0.167:5555}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export JAVA_HOME="$HOME/Android/jdk17"
"$HOME/Android/gradle-8.9/bin/gradle" -p "$ROOT" :demo:assembleDebug -q
APK="$ROOT/demo/build/outputs/apk/debug/demo-debug.apk"
if ! adb -s "$DEV" install -r "$APK" >/dev/null 2>&1; then
  SIZE=$(stat -c%s "$APK")
  adb -s "$DEV" push "$APK" /data/local/tmp/pinsentry.apk >/dev/null
  SESSION=$(adb -s "$DEV" shell pm install-create -r -t -S "$SIZE" | grep -o '[0-9][0-9]*')
  adb -s "$DEV" shell pm install-write -S "$SIZE" "$SESSION" base /data/local/tmp/pinsentry.apk >/dev/null
  adb -s "$DEV" shell pm install-commit "$SESSION" >/dev/null
fi
adb -s "$DEV" shell rm -f /sdcard/Android/data/com.pinsentry.demo/files/pinsentry_bench.txt
adb -s "$DEV" shell am force-stop com.pinsentry.demo
adb -s "$DEV" shell am start -n com.pinsentry.demo/.LoginActivity --ez bench true >/dev/null
F=/sdcard/Android/data/com.pinsentry.demo/files/pinsentry_bench.txt
for i in $(seq 1 90); do
  sleep 2
  if adb -s "$DEV" shell "test -f $F && echo READY" 2>/dev/null | grep -q READY; then break; fi
done
adb -s "$DEV" pull /sdcard/Android/data/com.pinsentry.demo/files/pinsentry_bench.txt "$ROOT/evidence/pinsentry_bench.txt"
cat "$ROOT/evidence/pinsentry_bench.txt"
