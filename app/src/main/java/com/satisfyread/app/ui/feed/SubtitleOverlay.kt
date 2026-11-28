package com.satisfyread.app.ui.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 抖音风字幕：底层黑色粗描边 + 顶层白色粗体，两层文字完全重叠。
 */
@Composable
fun SubtitleOverlay(text: String, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    val baseStyle = MaterialTheme.typography.headlineSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        textAlign = TextAlign.Center,
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = baseStyle.copy(
                color = Color.Black,
                drawStyle = Stroke(width = 14f, join = StrokeJoin.Round, cap = StrokeCap.Round),
            ),
        )
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = baseStyle.copy(color = Color.White),
        )
    }
}
