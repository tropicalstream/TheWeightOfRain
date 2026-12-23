#!/bin/zsh
# Films the takes named in film/shots.txt on the glasses.  film_shoot.sh all | name,name,...
cd "$(dirname $0)/.."; P=com.rayneo.weightofrain; D=/sdcard/Android/data/$P/files/film
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/shots.txt'" < film/shots.txt; adb logcat -c; adb shell am start -n $P/.MainActivity --es film "$1" >/dev/null 2>&1
