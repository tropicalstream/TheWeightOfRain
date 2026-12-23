#!/bin/bash
# Drives a debug build on the glasses.  glasses.sh install | go <am extras> | shot <file> | log
export ANDROID_SERIAL=${ANDROID_SERIAL:-$(adb devices | awk '$2=="device"{print $1; exit}')}
cd "$(dirname "$0")/.."
case $1 in
  install) adb install -r app/build/outputs/apk/debug/TheWeightOfRain-debug.apk 2>&1 | tail -1;;
  go) shift; adb shell am start -n com.rayneo.weightofrain/.MainActivity "$@" >/dev/null;;
  shot) adb exec-out screencap -p > "$2";;
  log) adb logcat -d | grep -E " Rain |AndroidRuntime|FATAL" | tail -${2:-30} | cut -c1-320;;
  tap) adb shell input tap 640 240;;
esac
