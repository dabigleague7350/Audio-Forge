package com.biasnil.audioforge.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What stays on screen in Clean screen (Home -> the square button): every other button, the lists
 * and the tab bar have slid away (see [UiReveal]), so these two small pills are all there is -- the
 * bubble counters at the top (bubbles popped and the golden ones) and "Show buttons" at the bottom.
 * They only take touches where they are drawn, so every other tap pops bubbles.
 */
@Composable
fun CleanScreenOverlay() {
    val on = UiReveal.cleanScreen
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = on,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp),
            enter = fadeIn(tween(300, delayMillis = 200)) + slideInVertically(tween(420, delayMillis = 200)) { -it * 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(240)) { -it * 2 },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.34f),
                    contentColor = Color.White,
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Popped ${AeroBubbles.total}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(14.dp))
                        Text("\u2605 ${AeroBubbles.goldenCount} golden", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE27A))
                    }
                }
                // Beat Bubbles' score: shown once the first bubble of the run has been hit or missed.
                if (BeatBubbles.sessionActive && BeatBubbles.showHud && BeatBubbles.judged > 0) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF0B2A44).copy(alpha = 0.55f),
                        contentColor = Color.White,
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("%,d".format(BeatBubbles.score), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(12.dp))
                            Text("${BeatBubbles.combo}x", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6BE4FF))
                            Spacer(Modifier.width(12.dp))
                            Text("%.1f%%".format(BeatBubbles.accuracy * 100f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = on,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
            enter = fadeIn(tween(300, delayMillis = 300)) + slideInVertically(tween(420, delayMillis = 300)) { it * 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(240)) { it * 2 },
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.26f),
                contentColor = Color.White,
                modifier = Modifier.clickable {
                    AeroSounds.play(AeroSounds.Kind.PageClose)
                    UiReveal.cleanScreen = false
                },
            ) {
                Text(
                    "Show buttons",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
                )
            }
        }
    }
}
