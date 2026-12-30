package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.input.pointer.PointerEventType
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
import kotlin.math.abs

/**
 * Pure Material 2 horizontal octave scroll track spanning octaves 1..7.
 * - Single-finger tap or drag: smoothly scroll the visible octave range.
 * - Two-finger pinch horizontally: zoom visible octave span (0.75..4.0 octaves).
 */
@Composable
fun OctaveScrollBar(
    scaleConfig: ScaleConfig,
    onScrollOctave: (Float) -> Unit,
    onShiftOctave: (Int) -> Unit,
    onPinchZoom: (scaleFactor: Float, anchorNormalizedX: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val minOct = SynthViewModel.MIN_OCTAVE
    val maxOctTop = SynthViewModel.MAX_OCTAVE_TOP
    val totalRange = maxOctTop - minOct
    val span = scaleConfig.spanOctaves

    val currentSpan by rememberUpdatedState(span)
    val currentOnScroll by rememberUpdatedState(onScrollOctave)
    val currentOnPinchZoom by rememberUpdatedState(onPinchZoom)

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
            .height(36.dp)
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
                    awaitPointerEventScope {
                        var prevPinchSpan = -1f
                        var wasPinching = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val pressed = event.changes.filter { it.pressed }

                            if (pressed.size >= 2) {
                                val x0 = pressed[0].position.x
                                val x1 = pressed[1].position.x
                                val horizSpan = abs(x1 - x0).coerceAtLeast(1f)
                                val anchorNorm = (((x0 + x1) * 0.5f) / w).coerceIn(0f, 1f)

                                if (!wasPinching || prevPinchSpan < 1f) {
                                    wasPinching = true
                                    prevPinchSpan = horizSpan
                                } else {
                                    val factor = (horizSpan / prevPinchSpan).coerceIn(0.8f, 1.25f)
                                    if (abs(factor - 1f) > 0.004f) {
                                        currentOnPinchZoom(factor, anchorNorm)
                                    }
                                    prevPinchSpan = horizSpan
                                }
                                for (c in pressed) c.consume()
                            } else if (pressed.size == 1) {
                                if (wasPinching) {
                                    // Wait until all fingers lift before resuming single-finger scroll
                                    pressed[0].consume()
                                } else {
                                    val change = pressed[0]
                                    if (event.type == PointerEventType.Press || event.type == PointerEventType.Move) {
                                        val normX = (change.position.x / w).coerceIn(0f, 1f)
                                        val targetCenter = minOct + normX * totalRange
                                        val maxStart = (maxOctTop - currentSpan).coerceAtLeast(minOct)
                                        val targetStart = (targetCenter - currentSpan / 2f).coerceIn(minOct, maxStart)
                                        currentOnScroll(targetStart)
                                        change.consume()
                                    }
                                }
                            } else {
                                wasPinching = false
                                prevPinchSpan = -1f
                            }
                        }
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
                        h * 0.64f,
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
