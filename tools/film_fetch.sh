#!/bin/zsh
# Copies finished takes off the glasses into film/takes until the shoot wraps, then clears them from the glasses.
cd "$(dirname $0)/.."; D=/sdcard/Android/data/com.rayneo.weightofrain/files/film; O=film/takes
while true; do
  L=$(adb logcat -d -s Rain AndroidRuntime); for t in $(adb shell ls $D 2>/dev/null | tr -d '\r' | grep '\.mp4$' | sed 's/\.mp4//'); do
    adb pull $D/$t.mp4 $O/$t.mp4 >/dev/null && adb pull $D/$t.txt $O/ >/dev/null && adb pull $D/$t.voice.pcm $O/ >/dev/null && adb pull $D/$t.fx.pcm $O/ >/dev/null && adb shell rm $D/$t.mp4 $D/$t.txt $D/$t.voice.pcm $D/$t.fx.pcm && echo "$(date +%T) $t"; done
  echo $L | grep -q "WRAPPED\|FATAL" && { echo $L | grep "WRAPPED\|FATAL" -A6 | tail -8; [[ -z $(adb shell ls $D | grep '\.mp4$') ]] && break; }; sleep 6
done
