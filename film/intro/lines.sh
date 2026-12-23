#!/bin/bash
# Places each approved voice line where it falls in its shot, for the video model to move the lips to.
set -e; cd "$(dirname "$0")/../.."; V=app/src/main/assets/voice; L=film/intro/lines; mkdir -p $L
# name, delay in ms, length of the shot in s, voice file
cut(){ ffmpeg -v error -y -i "$V/$4.ogg" -af "aresample=44100,aformat=channel_layouts=mono,adelay=$2:all=1,apad=whole_dur=$3" -t "$3" -c:a pcm_s16le "$L/$1.wav"; }
cut studio-dana 2900 14 ab09e9d87d28
cut studio-cole 300 8 8e29e35e2dfc
cut roof-pia 200 11 3ad1eba7faa3
cut phone-pia 4100 17 82661e05dab1
cut alone-pia 200 5 166de40cb7d9
