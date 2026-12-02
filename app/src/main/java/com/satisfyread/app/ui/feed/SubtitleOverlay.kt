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
import com.satisfyread.app.domain.model.SubtitleSize

/**
 * 抖音风字幕：底层黑色粗描边 + 顶层白色粗体，两层文字完全重叠。
 * 三档字号的描边宽度与字号成比例（约 0.64 倍 sp→px）。
 */
@Composable
fun SubtitleOverlay(text: String, size: SubtitleSize, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    val (fontSize, lineHeight, stroke) = when (size) {
        SubtitleSize.SMALL -> Triple(18.sp, 26.sp, 11f)
        SubtitleSize.MEDIUM -> Triple(22.sp, 30.sp, 14f)
        SubtitleSize.LARGE -> Triple(26.sp, 34.sp, 17f)
    }
    val baseStyle = MaterialTheme.typography.headlineSmall.copy(
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = lineHeight,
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
                drawStyle = Stroke(width = stroke, join = StrokeJoin.Round, cap = StrokeCap.Round),
            ),
        )
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = baseStyle.copy(color = Color.White),
        )
    }
}
