#!/bin/bash
# encode-music.sh <in> <out.opus>: even loudness for every track, so that no game is louder than
# another. Needs ffmpeg. Two passes: measure, then correct by one fixed gain, which keeps dynamics.
set -euo pipefail
target=-16
level=$(ffmpeg -nostdin -hide_banner -i "$1" -af loudnorm=I=$target:TP=-1.5:LRA=11:print_format=json -f null - 2>&1 |
  sed -n '/^{/,/^}/p')
get() { echo "$level" | sed -n "s/.*\"$1\" : \"\(.*\)\".*/\1/p"; }
ffmpeg -nostdin -y -loglevel error -i "$1" -map 0:a:0 -map_metadata -1 \
  -af "loudnorm=I=$target:TP=-1.5:LRA=11:measured_I=$(get input_i):measured_TP=$(get input_tp):measured_LRA=$(get input_lra):measured_thresh=$(get input_thresh):offset=$(get target_offset):linear=true" \
  -ar 48000 -ac 2 -c:a libopus -b:a 112k "$2"
