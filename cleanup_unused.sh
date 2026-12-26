#!/usr/bin/env sh
set -eu

ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
STAGE8="$ROOT/.trackfusion_stage8_installer.sh"
STAGE9="$ROOT/.trackfusion_stage9_reduced_motion.py"
APP="$ROOT/android/app/src/main/java/com/biasnil/audioforge/ui/AudioForgeApp.kt"
MOTION="$ROOT/android/app/src/main/java/com/biasnil/audioforge/ui/MotionTokens.kt"

# A completed combined patch may be invoked again by a manual rerun. Do not replay
# Stage 8's verifier after Stage 9 has intentionally extended MotionTokens.stageTween().
if [ -f "$APP" ] && [ -f "$MOTION" ] && \
   grep -Fq 'LocalSystemMotionEnabled provides systemAnimationsEnabled' "$APP" && \
   grep -Fq 'MotionTokens.stageTween(LocalSystemMotionEnabled.current)' "$APP" && \
   grep -Fq 'internal fun rememberSystemAnimationsEnabled(): Boolean' "$MOTION"; then
    echo "Track Fusion Stages 1–9 already installed; verification markers found."
    exit 0
fi

[ -f "$STAGE8" ] || { echo "Combined patch stopped: Stage 8 installer is missing." >&2; exit 1; }
[ -f "$STAGE9" ] || { echo "Combined patch stopped: Stage 9 installer is missing." >&2; exit 1; }

# Stage 8 applies Stages 3–8 in dependency order (Stage 3 is superseded by Stage 4).
sh "$STAGE8"
# Stage 9 runs only after the full theme pipeline is in place.
python3 "$STAGE9"

# Keep helper sources available on failure for safe retries; remove only after success.
rm -f "$STAGE8" "$STAGE9"
echo "Track Fusion combined Stages 1–9 installed successfully."
