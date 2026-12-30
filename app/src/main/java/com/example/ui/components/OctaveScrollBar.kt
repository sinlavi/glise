package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.ScaleConfig
import com.example.ui.SynthViewModel
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBarDark
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

/**
 * Pure Material 2 horizontal octave scroll track spanning octaves 1..7.
 */
@Composable
fun OctaveScrollBar(
    scaleConfig: ScaleConfig,
    onScrollOctave: (Float) -> Unit,
    onShiftOctave: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val minOct = SynthViewModel.MIN_OCTAVE
    val maxOctTop = SynthViewModel.MAX_OCTAVE_TOP
    val totalRange = maxOctTop - minOct
    val span = scaleConfig.spanOctaves
    val maxStart = (maxOctTop - span).coerceAtLeast(minOct)

    val currentSpan by rememberUpdatedState(span)
    val currentOnScroll by rememberUpdatedState(onScrollOctave)

    val tickPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TextMuted.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val activeTickPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.Black.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(NougatAppBar),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .width(44.dp)
                .fillMaxHeight()
                .clickable { onShiftOctave(-1) }
                .testTag("octave_down_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.cd_octave_down),
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(NougatBarDark)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val tappedCenter = minOct + (offset.x / w) * totalRange
                        val targetStart = (tappedCenter - currentSpan / 2f).coerceIn(minOct, maxStart)
                        currentOnScroll(targetStart)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val draggedCenter = minOct + (change.position.x / w) * totalRange
                        val targetStart = (draggedCenter - currentSpan / 2f).coerceIn(minOct, maxStart)
                        currentOnScroll(targetStart)
                    }
                }
                .testTag("octave_scroll_track")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val thumbX = ((scaleConfig.scrollOctave - minOct) / totalRange) * w
                val thumbW = (span / totalRange) * w

                tickPaint.textSize = 10.sp.toPx()
                activeTickPaint.textSize = 10.sp.toPx()

                for (oct in minOct.toInt() + 1 until maxOctTop.toInt()) {
                    val x = ((oct - minOct) / totalRange) * w
                    drawLine(
                        color = NougatDivider,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Classic flat M2 Teal thumb
                drawRoundRect(
                    color = TealAccent,
                    topLeft = Offset(thumbX, 3.dp.toPx()),
                    size = Size(thumbW, h - 6.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )

                val rootName = scaleConfig.rootFlatName
                for (oct in minOct.toInt() until maxOctTop.toInt()) {
                    val centerX = (((oct + 0.5f) - minOct) / totalRange) * w
                    val insideThumb = centerX in thumbX..(thumbX + thumbW)
                    drawContext.canvas.nativeCanvas.drawText(
                        "$rootName$oct",
                        centerX,
                        h * 0.65f,
                        if (insideThumb) activeTickPaint else tickPaint
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .width(44.dp)
                .fillMaxHeight()
                .clickable { onShiftOctave(1) }
                .testTag("octave_up_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_octave_up),
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
    Divider(color = NougatDivider, thickness = 1.dp)
}
