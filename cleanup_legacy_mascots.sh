#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
RES_DIR="$ROOT/android/app/src/main/res/drawable-nodpi"
KEEP_IDS=':12770434:12773064:12773510:12780707:12780738:12783119:12784083:12784160:12785454:12785683:12786154:12789561:12792341:12794326:12796015:12796429:12796773:12798288:12798694:12783266:'

# Remove the old generic character assets and the false four-quadrant mascot slices.
for NAME in anime_akari.webp anime_aoi.webp anime_hikari.webp anime_hoshi.webp anime_mizuki.webp anime_rin.webp anime_yuki.webp track_fusion_mascot.webp vocaloid_gumi.webp vocaloid_neru.webp; do
  FILE="$RES_DIR/$NAME"
  if [ -f "$FILE" ]; then
    rm -f -- "$FILE"
    printf 'Removed obsolete mascot %s\n' "$NAME"
  fi
done

# Previous iterations bundled around 100 vocaloid_art_*.webp images. Keep only the 20 curated,
# full-frame images in this patch; never remove unrelated Android resources.
if [ -d "$RES_DIR" ]; then
  for FILE in "$RES_DIR"/vocaloid_art_*.webp; do
    [ -f "$FILE" ] || continue
    BASE=${FILE##*/}
    ID=${BASE#vocaloid_art_}
    ID=${ID%.webp}
    case "$KEEP_IDS" in
      *":$ID:"*) ;;
      *) rm -f -- "$FILE"; printf 'Removed superseded gallery art %s\n' "$BASE" ;;
    esac
  done
fi
printf 'Mascot cleanup complete. Kept 20 curated gallery assets and three original mascot compositions.\n'
