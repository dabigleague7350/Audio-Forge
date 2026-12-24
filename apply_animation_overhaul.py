#!/usr/bin/env python3
"""Safely apply the Track Fusion animation overhaul to the expected repository baseline."""

from pathlib import Path
import argparse
import shutil
import sys

ROOT = Path.cwd()
UI = ROOT / "android/app/src/main/java/com/biasnil/audioforge/ui"
TOKEN_PATH = UI / "MotionTokens.kt"

MOTION_TOKENS = "package com.biasnil.audioforge.ui\n\nimport androidx.compose.animation.core.CubicBezierEasing\nimport androidx.compose.animation.core.FiniteAnimationSpec\nimport androidx.compose.animation.core.SpringSpec\nimport androidx.compose.animation.core.spring\nimport androidx.compose.animation.core.tween\nimport androidx.compose.ui.unit.Dp\nimport androidx.compose.ui.unit.IntOffset\nimport androidx.compose.ui.unit.dp\n\n/**\n * Track Fusion's shared motion language.\n *\n * Keep interaction, navigation, player, waveform and ambient motion on a small set\n * of named tiers. Real-time rhythm/game simulation is deliberately not retimed here:\n * its clocks are gameplay data, not decorative UI transitions.\n */\ninternal object MotionTokens {\n    // Short, responsive feedback.\n    const val microMs = 140\n    const val feedbackMs = 200\n    const val contentMs = 260\n\n    // Larger transitions.\n    const val pageMs = 280\n    const val stageMs = 320\n    const val sheetExitMs = 240\n    const val ambientMs = 420\n    const val ambientLongMs = 900\n    const val directionHoldMs = 900\n\n    // Visualizer and rhythm-result transitions.\n    const val waveformMorphMs = 520\n    const val skipPulseMs = 320\n    const val seekGlideMs = 240\n    const val resultRevealMs = 900\n\n    // Background loops remain intentionally slow and linear.\n    const val ambientLoopMs = 60_000\n    const val bubbleLoopMs = 240_000\n\n    val softLanding = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)\n    val crispExit = CubicBezierEasing(0.4f, 0f, 1f, 1f)\n\n    fun <T> quickTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = microMs, easing = softLanding)\n\n    fun <T> feedbackTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = feedbackMs, easing = softLanding)\n\n    fun <T> contentTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = contentMs, easing = softLanding)\n\n    fun <T> stageTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = stageMs, easing = softLanding)\n\n    fun <T> ambientTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = ambientMs, easing = softLanding)\n\n    fun <T> ambientLongTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = ambientLongMs, easing = softLanding)\n\n    fun <T> waveformMorphTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = waveformMorphMs, easing = softLanding)\n\n    fun <T> skipPulseTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = skipPulseMs, easing = softLanding)\n\n    fun <T> seekGlideTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = seekGlideMs, easing = softLanding)\n\n    fun <T> resultRevealTween(): FiniteAnimationSpec<T> =\n        tween(durationMillis = resultRevealMs, easing = softLanding)\n\n    fun mascotTween(durationMs: Int): FiniteAnimationSpec<Float> =\n        tween(durationMillis = durationMs.coerceAtLeast(1), easing = softLanding)\n\n    fun pageFloatTween(): FiniteAnimationSpec<Float> =\n        tween(durationMillis = pageMs, easing = softLanding)\n\n    fun pageOffset(): FiniteAnimationSpec<IntOffset> =\n        tween(durationMillis = pageMs, easing = softLanding)\n\n    fun sheetExitOffset(): FiniteAnimationSpec<IntOffset> =\n        tween(durationMillis = sheetExitMs, easing = crispExit)\n\n    /** A quick, controlled press response without the pronounced overshoot. */\n    fun <T> pressSpring(): SpringSpec<T> =\n        spring(dampingRatio = 0.86f, stiffness = 520f)\n\n    /** A damped spring for small transport-icon nudges. */\n    fun transportSpring(): SpringSpec<Dp> =\n        spring(dampingRatio = 0.82f, stiffness = 420f)\n\n    val coverPlayingRadius: Dp = 28.dp\n    val coverPausedRadius: Dp = 34.dp\n    const val coverPausedScale = 0.94f\n    val skipNudge: Dp = 3.dp\n}\n"

def read(path: Path) -> str:
    if not path.is_file():
        raise RuntimeError(f"Required source file is missing: {path.relative_to(ROOT)}")
    return path.read_text(encoding="utf-8")

def replace_once(source: str, old: str, new: str, label: str) -> str:
    count = source.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected exactly 1 matching source block, found {count}")
    return source.replace(old, new, 1)

def replace_all(source: str, old: str, new: str, label: str, minimum: int = 1) -> str:
    count = source.count(old)
    if count < minimum:
        raise RuntimeError(f"{label}: expected at least {minimum} matches, found {count}")
    return source.replace(old, new)

def transform() -> dict[Path, str]:
    changes = {}

    # App navigation: centralize motion timings while retaining the existing heavy-page
    # preparation/reveal delays, which protect frame pacing during expensive composition.
    p = UI / "AudioForgeApp.kt"
    s = read(p)
    s = replace_once(s, "internal const val PAGE_MS = 280",
                     "internal const val PAGE_MS = MotionTokens.pageMs",
                     "AudioForgeApp page duration")
    s = replace_once(s, "internal const val SHEET_EXIT_MS = 240",
                     "internal const val SHEET_EXIT_MS = MotionTokens.sheetExitMs",
                     "AudioForgeApp sheet duration")
    s = replace_once(s, "internal val SOFT_LANDING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)",
                     "internal val SOFT_LANDING = MotionTokens.softLanding",
                     "AudioForgeApp easing")
    s = replace_once(s,
                     "animationSpec = tween(durationMillis = PAGE_MS, easing = FastOutSlowInEasing),",
                     "animationSpec = MotionTokens.pageFloatTween(),",
                     "AudioForgeApp page dim")
    s = replace_once(s,
                     "val pageSlide = tween<IntOffset>(PAGE_MS, easing = FastOutSlowInEasing)",
                     "val pageSlide = MotionTokens.pageOffset()",
                     "AudioForgeApp page slide")
    s = replace_once(s,
                     "slideOutVertically(tween<IntOffset>(SHEET_EXIT_MS, easing = FastOutLinearInEasing)) { it }",
                     "slideOutVertically(MotionTokens.sheetExitOffset()) { it }",
                     "AudioForgeApp sheet exit")
    s = replace_once(s,
                     "fadeIn(tween<Float>(140)) togetherWith fadeOut(tween<Float>(90))",
                     "fadeIn(MotionTokens.quickTween()) togetherWith fadeOut(MotionTokens.quickTween())",
                     "AudioForgeApp replacement-page fade")
    changes[p] = s

    # Cover backdrop: keep the previous blur while a new image is being processed,
    # but clear it when a radio/no-art track arrives so stale art cannot remain onscreen.
    p = UI / "CoverBackdrop.kt"
    s = read(p)
    s = replace_once(s, "import androidx.compose.runtime.getValue\n",
                     "import androidx.compose.runtime.getValue\nimport androidx.compose.runtime.LaunchedEffect\nimport androidx.compose.runtime.mutableStateOf\n",
                     "CoverBackdrop runtime imports")
    s = replace_once(s, "import androidx.compose.runtime.produceState\n", "",
                     "CoverBackdrop produceState import")
    s = replace_once(s, "import kotlinx.coroutines.Dispatchers\n",
                     "import kotlinx.coroutines.Dispatchers\nimport kotlinx.coroutines.delay\n",
                     "CoverBackdrop delay import")
    old = """    // The previous cover stays until the next one has loaded, so nothing blanks between songs.
    val cover by rememberCoverArt(track, decodeSize = 96.dp)
    // The blur is worked out once per cover picture, off the main thread (a ~96 px copy: cheap).
    val blurred by produceState<ImageBitmap?>(null, cover) {
        val picture = cover ?: return@produceState
        value = withContext(Dispatchers.Default) { SoftBlur.fromCover(picture) }
    }"""
    new = """    // Keep the previous blur while a replacement is prepared off the main thread.
    // A track with no artwork explicitly clears it instead of showing the previous song's cover.
    val cover by rememberCoverArt(track, decodeSize = 96.dp)
    val blurred = remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(track.uri, cover) {
        val picture = cover
        if (picture == null) {
            // Allow a just-selected track a short artwork lookup window; clear only if it stays missing.
            delay(500L)
            if (cover == null) blurred.value = null
        } else {
            val next = withContext(Dispatchers.Default) { SoftBlur.fromCover(picture) }
            blurred.value = next
        }
    }"""
    s = replace_once(s, old, new, "CoverBackdrop blur lifecycle")
    s = replace_once(s,
                     "Crossfade(targetState = blurred, animationSpec = tween(350),",
                     "Crossfade(targetState = blurred.value, animationSpec = MotionTokens.ambientTween(),",
                     "CoverBackdrop crossfade")
    changes[p] = s

    # Mini-player: keep its controls, progress line and swipe behavior; add restrained
    # press feedback plus a track-content transition.
    p = UI / "MiniPlayerBar.kt"
    s = read(p)
    s = replace_once(s, "import androidx.compose.runtime.getValue\n",
                     "import androidx.compose.runtime.getValue\nimport androidx.compose.runtime.remember\n",
                     "MiniPlayerBar remember import")
    s = replace_once(s, "import androidx.compose.foundation.background\n",
                     "import androidx.compose.animation.AnimatedContent\nimport androidx.compose.animation.fadeIn\nimport androidx.compose.animation.fadeOut\nimport androidx.compose.animation.slideInVertically\nimport androidx.compose.animation.scaleIn\nimport androidx.compose.animation.scaleOut\nimport androidx.compose.animation.togetherWith\nimport androidx.compose.animation.core.animateFloatAsState\nimport androidx.compose.foundation.background\n",
                     "MiniPlayerBar animation imports")
    s = replace_once(s, "import androidx.compose.foundation.clickable\n",
                     "import androidx.compose.foundation.clickable\nimport androidx.compose.foundation.interaction.MutableInteractionSource\nimport androidx.compose.foundation.interaction.collectIsPressedAsState\n",
                     "MiniPlayerBar interaction imports")
    s = replace_once(s, "import androidx.compose.ui.graphics.Color\n",
                     "import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.graphicsLayer\n",
                     "MiniPlayerBar graphics import")
    s = replace_once(s,
                     "    val position by rememberPlaybackPositionMs()\n",
                     """    val position by rememberPlaybackPositionMs()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = MotionTokens.pressSpring(),
        label = "miniPlayerPress",
    )
""",
                     "MiniPlayerBar press state")
    s = replace_once(s,
                     """        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),""",
                     """        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .padding(horizontal = 14.dp, vertical = 4.dp),""",
                     "MiniPlayerBar press transform")
    s = replace_once(s,
                     ".clickable(onClick = onOpenNowPlaying)",
                     ".clickable(interactionSource = interaction, indication = null, onClick = onOpenNowPlaying)",
                     "MiniPlayerBar click interaction")
    old = """                CoverImage(track, decodeSize = 40.dp, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                val (title, subtitle) = nowPlayingText(track, state.liveTitle)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }"""
    new = """                AnimatedContent(
                    targetState = track,
                    contentKey = { it.uri },
                    transitionSpec = {
                        (fadeIn(MotionTokens.contentTween()) +
                            slideInVertically(MotionTokens.contentTween()) { it / 5 }) togetherWith
                            fadeOut(MotionTokens.quickTween())
                    },
                    modifier = Modifier.weight(1f),
                    label = "miniPlayerTrack",
                ) { shown ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(shown, decodeSize = 40.dp, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        val (title, subtitle) = nowPlayingText(shown, state.liveTitle)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }"""
    s = replace_once(s, old, new, "MiniPlayerBar track transition")
    old_icon = """                        IconButton(onClick = playback::togglePlayPause) {
                            Icon(
                                imageVector = if (state.isPlaying) AppIcons.Pause else AppIcons.Play,
                                contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                            )
                        }"""
    new_icon = """                        IconButton(onClick = playback::togglePlayPause) {
                            AnimatedContent(
                                targetState = state.isPlaying,
                                transitionSpec = {
                                    (scaleIn(MotionTokens.pressSpring(), initialScale = 0.82f) +
                                        fadeIn(MotionTokens.quickTween())) togetherWith
                                        (scaleOut(MotionTokens.quickTween(), targetScale = 0.90f) +
                                            fadeOut(MotionTokens.quickTween()))
                                },
                                label = "miniPlayerPlayPause",
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) AppIcons.Pause else AppIcons.Play,
                                    contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
                                )
                            }
                        }"""
    s = replace_once(s, old_icon, new_icon, "MiniPlayerBar play/pause glyph")
    changes[p] = s

    # Now Playing: make track-direction reset follow the actual track key (not a
    # stale timer keyed only by direction), then use the shared motion curves.
    p = UI / "NowPlayingScreen.kt"
    s = read(p)
    old = """        LaunchedEffect(slideDir) {
            if (slideDir != 1) {
                delay(900)
                slideDir = 1
            }
        }
        val songChange: AnimatedContentTransitionScope<Track>.() -> ContentTransform = {
            val dir = slideDir
            // Bubble bloom: the new song swells into place while the old one expands and dissolves.
            (fadeIn(tween(180, delayMillis = 50)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.85f) +
                slideInHorizontally(tween<IntOffset>(240, easing = FastOutSlowInEasing)) { it * dir / 6 }) togetherWith
                (fadeOut(tween(110)) + scaleOut(tween(160), targetScale = 1.08f))
        }"""
    new = """        LaunchedEffect(track.uri, slideDir) {
            if (slideDir != 1) {
                delay(MotionTokens.directionHoldMs.toLong())
                slideDir = 1
            }
        }
        val songChange: AnimatedContentTransitionScope<Track>.() -> ContentTransform = {
            val dir = slideDir.coerceIn(-1, 1)
            (fadeIn(MotionTokens.contentTween()) +
                scaleIn(MotionTokens.contentTween(), initialScale = 0.96f) +
                slideInHorizontally(MotionTokens.contentTween()) { it * dir / 10 }) togetherWith
                (fadeOut(MotionTokens.quickTween()) +
                    scaleOut(MotionTokens.contentTween(), targetScale = 0.985f))
        }"""
    s = replace_once(s, old, new, "NowPlaying song transition")
    s = replace_once(s, "animationSpec = tween(900),\n            label = \"pageAccent\",",
                     "animationSpec = MotionTokens.ambientLongTween(),\n            label = \"pageAccent\",",
                     "NowPlaying accent animation")
    s = replace_once(s, "Crossfade(targetState = soft, animationSpec = tween(350),",
                     "Crossfade(targetState = soft, animationSpec = MotionTokens.ambientTween(),",
                     "NowPlaying blurred backdrop")
    s = replace_once(s,
                     "animateDpAsState(if (original) minOf(fullW, fullH * ratio) else square, tween(220), label = \"frameW\")",
                     "animateDpAsState(if (original) minOf(fullW, fullH * ratio) else square, MotionTokens.contentTween(), label = \"frameW\")",
                     "NowPlaying frame width")
    s = replace_once(s,
                     "animateDpAsState(if (original) minOf(fullW / ratio, fullH) else square, tween(220), label = \"frameH\")",
                     "animateDpAsState(if (original) minOf(fullW / ratio, fullH) else square, MotionTokens.contentTween(), label = \"frameH\")",
                     "NowPlaying frame height")
    s = replace_once(s, "val frameShape = RoundedCornerShape(34.dp)",
                     """val playScale by animateFloatAsState(
                            targetValue = if (state.isPlaying) 1f else MotionTokens.coverPausedScale,
                            animationSpec = MotionTokens.pressSpring(),
                            label = "coverPlayScale",
                        )
                        val cornerRadius by animateDpAsState(
                            targetValue = if (state.isPlaying) MotionTokens.coverPlayingRadius else MotionTokens.coverPausedRadius,
                            animationSpec = MotionTokens.stageTween(),
                            label = "coverCornerRadius",
                        )
                        val frameShape = RoundedCornerShape(cornerRadius)""",
                     "NowPlaying animated cover geometry")
    s = replace_once(s,
                     "modifier = Modifier.size(boxW, boxH)\n                                .pointerInput(track.uri) {",
                     "modifier = Modifier.size(boxW, boxH)\n                                .graphicsLayer {\n                                    scaleX = playScale\n                                    scaleY = playScale\n                                }\n                                .pointerInput(track.uri) {",
                     "NowPlaying animated cover scale")
    s = replace_once(s, "coverSwipe.animateTo(if (forward) -width else width, tween(140))",
                     "coverSwipe.animateTo(if (forward) -width else width, MotionTokens.quickTween())",
                     "NowPlaying swipe exit")
    s = replace_once(s, "coverSwipe.animateTo(0f, tween(220, easing = FastOutSlowInEasing))",
                     "coverSwipe.animateTo(0f, MotionTokens.contentTween())",
                     "NowPlaying swipe settle")
    s = replace_once(s, "Crossfade(targetState = cover, animationSpec = tween(160),",
                     "Crossfade(targetState = cover, animationSpec = MotionTokens.quickTween(),",
                     "NowPlaying stage cover")
    s = replace_once(s,
                     "val press by animateFloatAsState(if (pressed) 0.87f else 1f, spring(dampingRatio = 0.45f, stiffness = 600f), label = \"transportPress\")",
                     "val press by animateFloatAsState(if (pressed) 0.92f else 1f, MotionTokens.pressSpring(), label = \"transportPress\")",
                     "NowPlaying transport press")
    s = replace_once(s,
                     "animationSpec = spring(dampingRatio = 0.5f, stiffness = 900f),",
                     "animationSpec = MotionTokens.transportSpring(),",
                     "NowPlaying transport nudge")
    s = replace_once(s, "spring(dampingRatio = 0.5f, stiffness = 700f), initialScale = 0.4f) + fadeIn(tween(120))) togetherWith\n                            (scaleOut(tween(90), targetScale = 0.5f) + fadeOut(tween(90)))",
                     "MotionTokens.pressSpring(), initialScale = 0.72f) + fadeIn(MotionTokens.quickTween())) togetherWith\n                            (scaleOut(MotionTokens.quickTween(), targetScale = 0.88f) + fadeOut(MotionTokens.quickTween()))",
                     "NowPlaying play-pause transition")
    # Remove frame-by-frame integer corner-radius snapping and the near-total alpha collapse
    # during swipes. The shared dp-based clip below remains the sole clip boundary.
    s = replace_once(s, "translationX = coverSwipe.value * 0.45f",
                     "translationX = coverSwipe.value * 0.82f",
                     "NowPlaying swipe translation")
    s = replace_once(s, "translationY = -p * size.height * 0.06f",
                     "translationY = -p * size.height * 0.025f",
                     "NowPlaying swipe lift")
    s = replace_once(s, "scaleX = 1f - p * 0.45f",
                     "scaleX = 1f - p * 0.08f",
                     "NowPlaying swipe scale")
    s = replace_once(s, "alpha = 1f - p * p",
                     "alpha = 1f - p * 0.18f",
                     "NowPlaying swipe opacity")
    snap_shape = """                                    if (p > 0.01f) {
                                        clip = true
                                        shape = RoundedCornerShape((p * 150f).toInt().coerceIn(11, 50))
                                    }
"""
    s = replace_once(s, snap_shape,
                     "                                    // The shared dp-based frame clip below avoids per-frame integer radius snapping.\n",
                     "NowPlaying swipe shape snapping")
    changes[p] = s

    # Small Home cards and the mascot use the same interaction/character spring tier.
    p = UI / "HomeScreen.kt"
    s = read(p)
    s = replace_once(s,
                     'val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(), label = "shortcutPress")',
                     'val scale by animateFloatAsState(if (pressed) 0.97f else 1f, MotionTokens.pressSpring(), label = "shortcutPress")',
                     "Home shortcut press")
    changes[p] = s

    p = UI / "AnimeMascot.kt"
    s = read(p)
    s = replace_once(s,
                     "beat.animateTo(1f, androidx.compose.animation.core.tween(ms))",
                     "beat.animateTo(1f, MotionTokens.mascotTween(ms))",
                     "Mascot beat rise")
    s = replace_once(s,
                     "beat.animateTo(0f, androidx.compose.animation.core.tween(ms))",
                     "beat.animateTo(0f, MotionTokens.mascotTween(ms))",
                     "Mascot beat settle")
    changes[p] = s

    # Waveform: unify the morph, skip pulse, seek glide and song-change fade without
    # altering playback-position sampling or the scrub/seek calculations.
    p = UI / "Waveform.kt"
    s = read(p)
    s = replace_once(s,
                     "morph.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))",
                     "morph.animateTo(1f, MotionTokens.waveformMorphTween())",
                     "Waveform bar morph")
    s = replace_once(s,
                     "skipMotion.animateTo(0f, tween(durationMillis = 320, easing = FastOutSlowInEasing))",
                     "skipMotion.animateTo(0f, MotionTokens.skipPulseTween())",
                     "Waveform skip pulse")
    s = replace_once(s,
                     "skipGlide.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))",
                     "skipGlide.animateTo(1f, MotionTokens.seekGlideTween())",
                     "Waveform seek glide")
    s = replace_once(s,
                     "songFade.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))",
                     "songFade.animateTo(1f, MotionTokens.ambientLongTween())",
                     "Waveform song fade")
    s = replace_once(s,
                     "animateFloatAsState(if (dragMs != null) 0.16f else 1f, tween(durationMillis = 200), label = \"transportFade\")",
                     "animateFloatAsState(if (dragMs != null) 0.16f else 1f, MotionTokens.feedbackTween(), label = \"transportFade\")",
                     "Waveform transport overlay")
    changes[p] = s

    # Keep ambient scenery's carefully slow linear cycles, but define their periods centrally.
    for name in ("Backdrops.kt", "FrutigerAero.kt"):
        p = UI / name
        s = read(p)
        s = replace_all(s, "tween(60_000, easing = LinearEasing)",
                        "tween(MotionTokens.ambientLoopMs, easing = LinearEasing)",
                        f"{name} ambient cycle")
        s = replace_all(s, "tween(240_000, easing = LinearEasing)",
                        "tween(MotionTokens.bubbleLoopMs, easing = LinearEasing)",
                        f"{name} bubble cycle")
        changes[p] = s

    # Result-card reveals in the two rhythm-game screens share one easing/duration.
    for name in ("BeatBubbles.kt", "BeatCascade.kt"):
        p = UI / name
        s = read(p)
        s = replace_once(s,
                         "reveal.animateTo(1f, tween(900))",
                         "reveal.animateTo(1f, MotionTokens.resultRevealTween())",
                         f"{name} result reveal")
        changes[p] = s

    if TOKEN_PATH.exists():
        existing = TOKEN_PATH.read_text(encoding="utf-8")
        if existing != MOTION_TOKENS:
            raise RuntimeError("MotionTokens.kt already exists with different contents; refusing to overwrite it.")
    else:
        changes[TOKEN_PATH] = MOTION_TOKENS

    # Postcondition: every MotionTokens reference in the patched Kotlin files must exist.
    import re
    combined = "\n".join(changes.values()) + "\n" + MOTION_TOKENS
    defined = set(re.findall(r"\bfun\s+(?:<[^>]+>\s*)?(\w+)\b", MOTION_TOKENS))
    defined.update(re.findall(r"\b(?:const val|val)\s+(\w+)\b", MOTION_TOKENS))
    referenced = set(re.findall(r"MotionTokens\.(\w+)", combined))
    missing_tokens = sorted(referenced - defined)
    if missing_tokens:
        raise RuntimeError("Undefined MotionTokens references: " + ", ".join(missing_tokens))

    return changes

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="verify all source anchors without writing")
    args = parser.parse_args()

    try:
        changes = transform()
    except Exception as exc:
        print(f"PRECHECK FAILED — no files changed: {exc}", file=sys.stderr)
        return 2

    if args.check:
        print(f"PRECHECK OK — {len(changes)} files ready; no files changed.")
        for path in sorted(changes):
            print(f"  {path.relative_to(ROOT)}")
        return 0

    backup_root = ROOT / ".animation-overhaul-backup"
    for path, content in changes.items():
        path.parent.mkdir(parents=True, exist_ok=True)
        if path.exists():
            backup = backup_root / path.relative_to(ROOT)
            backup.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, backup)
        path.write_text(content, encoding="utf-8")

    print(f"Applied animation overhaul to {len(changes)} files.")
    print(f"Original files were backed up under: {backup_root.relative_to(ROOT)}")
    print("Next: run the Android build and inspect the player, navigation, waveform, mascot and rhythm-game result screens.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
