#!/usr/bin/env python3
"""Stage 9: honor Android's system animator setting for theme transitions and ambient backdrops."""
from pathlib import Path

ROOT = Path.cwd()
UI = Path("android/app/src/main/java/com/biasnil/audioforge/ui")
MOTION = ROOT / UI / "MotionTokens.kt"
APP = ROOT / UI / "AudioForgeApp.kt"

IMPORTS = '''import android.animation.ValueAnimator
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
'''

HELPER = '''

/** True when Android's system animator scale allows decorative motion. */
internal val LocalSystemMotionEnabled = compositionLocalOf { true }

/** Re-check the system animation scale when the app resumes from Android Settings. */
@Composable
internal fun rememberSystemAnimationsEnabled(): Boolean {
    val owner = LocalLifecycleOwner.current
    var enabled by remember(owner) { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = ValueAnimator.areAnimatorsEnabled()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return enabled
}
'''

OLD_STAGE_TWEEN = '''    fun <T> stageTween(): FiniteAnimationSpec<T> =
        tween(durationMillis = stageMs, easing = softLanding)'''
NEW_STAGE_TWEEN = '''    fun <T> stageTween(animationsEnabled: Boolean = true): FiniteAnimationSpec<T> =
        if (animationsEnabled) tween(durationMillis = stageMs, easing = softLanding) else snap()'''

OLD_APP_BLOCK = '''    val inheritedMotionAllowed = LocalBackdropAnimated.current
    CompositionLocalProvider(
        LocalBackdropAnimated provides (
            inheritedMotionAllowed &&
                !BackdropPolicy.nowPlayingPage &&
                !BackdropPolicy.settingsPage
        )
    ) {'''
NEW_APP_BLOCK = '''    val inheritedMotionAllowed = LocalBackdropAnimated.current
    val systemAnimationsEnabled = rememberSystemAnimationsEnabled()
    CompositionLocalProvider(
        LocalSystemMotionEnabled provides systemAnimationsEnabled,
        LocalBackdropAnimated provides (
            inheritedMotionAllowed &&
                systemAnimationsEnabled &&
                !BackdropPolicy.nowPlayingPage &&
                !BackdropPolicy.settingsPage
        )
    ) {'''

OLD_APP_ANIMATION = 'animationSpec = MotionTokens.stageTween(),'
NEW_APP_ANIMATION = 'animationSpec = MotionTokens.stageTween(LocalSystemMotionEnabled.current),'


def replace_one(text: str, old: str, new: str, label: str) -> str:
    if new in text:
        return text
    count = text.count(old)
    if count != 1:
        raise SystemExit(f"Stage 9 stopped: {label}: expected one source match, found {count}.")
    return text.replace(old, new, 1)


def main() -> None:
    if not MOTION.is_file() or not APP.is_file():
        raise SystemExit("Stage 9 stopped: required Kotlin source file is missing.")

    motion = MOTION.read_text(encoding="utf-8")
    app = APP.read_text(encoding="utf-8")

    already = (
        "internal val LocalSystemMotionEnabled = compositionLocalOf { true }" in motion
        and "rememberSystemAnimationsEnabled()" in motion
        and NEW_APP_BLOCK in app
        and NEW_APP_ANIMATION in app
    )
    if already:
        print("Stage 9 already applied; verification passed.")
        return

    # Prepare every edit before writing either source file.
    if "internal val LocalSystemMotionEnabled = compositionLocalOf { true }" not in motion:
        marker = "package com.biasnil.audioforge.ui\n\n"
        if motion.count(marker) != 1:
            raise SystemExit("Stage 9 stopped: MotionTokens package header is not recognized.")
        motion = motion.replace(marker, marker + IMPORTS, 1)

    motion = replace_one(motion, OLD_STAGE_TWEEN, NEW_STAGE_TWEEN, "MotionTokens.stageTween")
    if "internal val LocalSystemMotionEnabled = compositionLocalOf { true }" not in motion:
        if motion.count("\n}") < 1:
            raise SystemExit("Stage 9 stopped: MotionTokens object ending was not found.")
        motion = motion.rstrip() + HELPER + "\n"
    elif "internal fun rememberSystemAnimationsEnabled(): Boolean" not in motion:
        raise SystemExit("Stage 9 stopped: partial system-motion helper detected; refusing to guess.")

    app = replace_one(app, OLD_APP_BLOCK, NEW_APP_BLOCK, "AppBackdrop motion provider")
    app = replace_one(app, OLD_APP_ANIMATION, NEW_APP_ANIMATION, "theme crossfade animation spec")

    # Postconditions guard against a partial or duplicate edit.
    required_motion = [
        "import android.animation.ValueAnimator",
        "import androidx.lifecycle.LifecycleEventObserver",
        "internal val LocalSystemMotionEnabled = compositionLocalOf { true }",
        "internal fun rememberSystemAnimationsEnabled(): Boolean",
        "ValueAnimator.areAnimatorsEnabled()",
        "else snap()",
    ]
    missing = [item for item in required_motion if item not in motion]
    if missing:
        raise SystemExit("Stage 9 verification failed in MotionTokens.kt: " + ", ".join(missing))
    if app.count("LocalSystemMotionEnabled provides systemAnimationsEnabled") != 1:
        raise SystemExit("Stage 9 verification failed: expected exactly one system-motion provider.")
    if app.count(NEW_APP_ANIMATION) != 1:
        raise SystemExit("Stage 9 verification failed: expected exactly one reduced-motion crossfade spec.")
    if app.count("systemAnimationsEnabled &&") != 1:
        raise SystemExit("Stage 9 verification failed: ambient motion is not gated exactly once.")

    MOTION.write_text(motion, encoding="utf-8")
    APP.write_text(app, encoding="utf-8")
    print("Stage 9 applied: Android system motion preference now gates wallpaper drift and theme crossfades.")


if __name__ == "__main__":
    main()
