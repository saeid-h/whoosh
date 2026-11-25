#!/bin/bash
# import-voice.sh: turns recordings in local-assets/voice/{en,fa} into what the app packs, in
# local-assets/voice-pack. Nothing of it is in git. Needs ffmpeg. See docs/voice-script.md.
set -euo pipefail
root=$(git -C "$(dirname "$0")" rev-parse --show-toplevel)
known=$(sed -n 's/^| `\([a-z_0-9]*\)` |.*/\1/p' "$root/docs/voice-script.md")
for language in en fa; do
  from="$root/local-assets/voice/$language"
  to="$root/local-assets/voice-pack/voice/$language"
  [ -d "$from" ] || continue
  mkdir -p "$to"
  for file in "$from"/*; do
    [ -f "$file" ] || continue
    name=$(basename "${file%.*}" | tr 'A-Z' 'a-z')
    if ! grep -qx "$name" <<<"$known"; then
      echo "$language: no line called '$name', skipped"
      continue
    fi
    ffmpeg -nostdin -y -loglevel error -i "$file" -map 0:a:0 -map_metadata -1 -ac 1 -ar 48000 -af \
      "highpass=f=80,silenceremove=start_periods=1:start_threshold=-42dB,areverse,silenceremove=start_periods=1:start_threshold=-42dB,areverse,loudnorm=I=-16:TP=-1.5:LRA=7" \
      -c:a libopus -b:a 48k -f ogg "$to/$name.ogg"
  done
  missing=$(comm -23 <(sort <<<"$known") <(ls "$to" | sed 's/\.ogg$//' | sort) | tr '\n' ' ')
  echo "$language: $(ls "$to" | wc -l | tr -d ' ') lines ready. Missing: ${missing:-none}"
done
