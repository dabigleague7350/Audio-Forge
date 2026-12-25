#!/bin/sh
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
RES_DIR="$ROOT/android/app/src/main/res/drawable-nodpi"
RAW_DIR="$ROOT/android/app/src/main/res/raw"
KEEP_IDS=':12770434:12773064:12773510:12780707:12780738:12783119:12783266:12784083:12784160:12785454:12785683:12786154:12789561:12792341:12794326:12796015:12796429:12796773:12798288:12798694:'
REMOVED=0

rm_file() {
  if [ -f "$1" ]; then
    rm -f -- "$1"
    REMOVED=$((REMOVED + 1))
  fi
}

rm_dir() {
  if [ -d "$1" ]; then
    COUNT=$(find "$1" -type f | wc -l)
    rm -rf -- "$1"
    REMOVED=$((REMOVED + COUNT))
  fi
}

# 1. Obsolete mascot assets and false quadrant slices
for NAME in \
  anime_akari.webp anime_aoi.webp anime_hikari.webp anime_hoshi.webp \
  anime_mizuki.webp anime_rin.webp anime_yuki.webp \
  track_fusion_mascot.webp vocaloid_gumi.webp vocaloid_neru.webp \
  ic_launcher_trackfusion.png; do
  rm_file "$RES_DIR/$NAME"
done

# 2. Superseded vocaloid_art_*.webp files (preserves all 20 curated gallery images)
if [ -d "$RES_DIR" ]; then
  for FILE in "$RES_DIR"/vocaloid_art_*.webp; do
    [ -f "$FILE" ] || continue
    BASE=${FILE##*/}
    ID=${BASE#vocaloid_art_}
    ID=${ID%.webp}
    case "$KEEP_IDS" in
      *":$ID:"*) ;;
      *) rm -f -- "$FILE"; REMOVED=$((REMOVED + 1)) ;;
    esac
  done

  # 3. Unreferenced w7_* icons
  for FILE in "$RES_DIR"/w7_*.png; do
    [ -f "$FILE" ] || continue
    rm -f -- "$FILE"
    REMOVED=$((REMOVED + 1))
  done

  # 4. Unreferenced 8x8 placeholder theme_*.jpg stubs
  for FILE in "$RES_DIR"/theme_*.jpg; do
    [ -f "$FILE" ] || continue
    rm -f -- "$FILE"
    REMOVED=$((REMOVED + 1))
  done
fi

# 5. Unreferenced raw sound files (keeps all in-app license/privacy .txt files & used audio)
for NAME in bubble_pop_1.mp3 bubble_pop_2.mp3 bubble_pop_3.mp3 bubble_rare_fast.ogg; do
  rm_file "$RAW_DIR/$NAME"
done

# 6. Obsolete root patch docs, instruction notes, duplicate MotionTokens.kt & patch scripts
for NAME in \
  FIRST_RUN_AND_GALLERY_DESIGN.md \
  MERGED_PATCH_MANIFEST.md \
  PATCH_INSTRUCTIONS.md \
  PATCH_MANIFEST.md \
  TRACK_FUSION_PATCH_NOTES.md \
  VALIDATION_REPORT.md \
  VOCALOID_MASCOT_ASSETS.md \
  VOCALOID_PATCH_APPLY.md \
  MotionTokens.kt \
  apply_animation_overhaul.py \
  cleanup_legacy_mascots.sh \
  cleanup_legacy_mascots.ps1 \
  CMakeLists.txt; do
  rm_file "$ROOT/$NAME"
done

rm_file "$ROOT/android/CHANGELOG.md"

# 7. Stale duplicate snapshot & non-Android folders (zero cross-refs from android/)
for DIR in \
  Audio-Forge-main \
  design \
  android/fastlane \
  ios \
  qt_player \
  resources \
  vendor \
  common \
  installer \
  scripts; do
  rm_dir "$ROOT/$DIR"
done

echo "Track Fusion deep cleanup complete: removed $REMOVED files."
