package com.biasnil.audioforge.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One compact, consistent score strip shared by all three rhythm games. */
@Composable
internal fun MinigameMetricStrip(
    score: Int,
    combo: Int,
    accuracy: Float,
    misses: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.widthIn(max = 560.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xE608111E),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        contentColor = Color.White,
        tonalElevation = 0.dp,
        shadowElevation = 5.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MetricCell("SCORE", "%,d".format(score), accent, Modifier.weight(1.35f))
            MetricCell("COMBO", "${combo}x", accent, Modifier.weight(0.9f))
            MetricCell("ACCURACY", "%.1f%%".format((accuracy * 100f).coerceIn(0f, 100f)), accent, Modifier.weight(1.0f))
            MetricCell("MISSES", misses.toString(), accent, Modifier.weight(0.7f))
            MetricCell("RANK", rankFor(accuracy, misses), accent, Modifier.weight(0.65f))
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, accent: Color, modifier: Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            label,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.96f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
