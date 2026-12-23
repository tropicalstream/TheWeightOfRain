#!/bin/bash
# Steady frame rate of each scene on the glasses:  perf.sh scene[:shot[:at]] ...
cd "$(dirname "$0")/.."
for q in "$@"; do IFS=: read -r s h a <<< "$q"; x=(--es scene "$s" --ef at "${a:-1.0}"); [ -n "$h" ] && x+=(--es shot "$h"); adb logcat -c; tools/glasses.sh go "${x[@]}" 2>/dev/null; sleep ${WAIT:-5.6}; adb logcat -d | grep " Rain " | grep fps | tail -1 | sed 's/.*: //'; done
adb shell dumpsys battery | grep -E "temperature|level"
