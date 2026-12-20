#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
for RES_DIR in drawable drawable-nodpi; do
  for NAME in anime_akari.webp anime_aoi.webp anime_hikari.webp anime_hoshi.webp anime_mizuki.webp anime_rin.webp anime_yuki.webp track_fusion_mascot.webp; do
    FILE="$ROOT/android/app/src/main/res/$RES_DIR/$NAME"
    if [ -f "$FILE" ]; then
      rm -f "$FILE"
      printf 'Removed %s\n' "$FILE"
    fi
  done
done
printf 'Legacy mascot cleanup complete.\n'
