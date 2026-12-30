package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberMicrotonal
import com.example.ui.theme.NougatBarDark
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Flat zero-gradient Material 2 vertical Pitch-Bend (PB) and Modulation (MOD) touch strips.
 * - PB spring-returns smoothly to center (0) on release.
 * - MOD latches at its dragged position (0..100%) modulating vibrato depth + filter cutoff.
 */
@Composable
fun ExpressionStrips(
    pitchBendRange: Float,
    modValue: Float,
    onPitchBendChange: (Float) -> Unit,
    onModChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(72.dp)
            .background(NougatBarDark)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        PitchBendStrip(
            rangeSemitones = pitchBendRange.roundToInt(),
            onChange = onPitchBendChange,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("pitch_bend_strip")
        )
        ModStrip(
            value = modValue,
            onChange = onModChange,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("mod_wheel_strip")
        )
    }
}

@Composable
private fun PitchBendStrip(
    rangeSemitones: Int,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val currentOnChange by rememberUpdatedState(onChange)
    var bend by remember { mutableFloatStateOf(0f) }
    val springAnim = remember { Animatable(0f) }

    Column(
        modifier = modifier
            .background(Color(0xFF232323))
            .semantics { contentDescription = "Pitch bend strip, ±$rangeSemitones semitones" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "PB",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (abs(bend) > 0.02f) TealAccent else TextSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = "±$rangeSemitones",
            fontSize = 8.sp,
            fontFamily = SystemMonoFamily,
            color = TextMuted,
            modifier = Modifier.padding(bottom = 2.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var activeId: Long? = null
                        while (true) {
                            val event = awaitPointerEvent()
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            for (change in event.changes) {
                                val id = change.id.value
                                when (event.type) {
                                    PointerEventType.Press -> {
                                        if (activeId == null && change.pressed) {
                                            activeId = id
                                            val norm = (1f - 2f * (change.position.y / h)).coerceIn(-1f, 1f)
                                            bend = norm
                                            scope.launch { springAnim.snapTo(norm) }
                                            currentOnChange(norm)
                                            change.consume()
                                        }
                                    }
                                    PointerEventType.Move -> {
                                        if (activeId == id && change.pressed) {
                                            val norm = (1f - 2f * (change.position.y / h)).coerceIn(-1f, 1f)
                                            bend = norm
                                            scope.launch { springAnim.snapTo(norm) }
                                            currentOnChange(norm)
                                            change.consume()
                                        }
                                    }
                                    PointerEventType.Release, PointerEventType.Exit -> {
                                        if (activeId == id && !change.pressed) {
                                            activeId = null
                                            val startVal = bend
                                            scope.launch {
                                                springAnim.snapTo(startVal)
                                                springAnim.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = tween(durationMillis = 120)
                                                ) {
                                                    bend = value
                                                    currentOnChange(value)
                                                }
                                            }
                                            change.consume()
                                        }
                                    }
                                    else -> {
                                        if (activeId == id && !change.pressed) {
                                            activeId = null
                                            bend = 0f
                                            currentOnChange(0f)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val centerY = h * 0.5f

                // Track background
                drawRect(color = Color(0xFF1A1A1A), size = size)

                // Subtle tick marks
                for (i in 1..3) {
                    val ty = h * (i / 4f)
                    drawLine(
                        color = if (i == 2) Color(0x99FFFFFF) else NougatDivider,
                        start = Offset(4.dp.toPx(), ty),
                        end = Offset(w - 4.dp.toPx(), ty),
                        strokeWidth = if (i == 2) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Active flat bend bar from center
                val barY = centerY - bend * (h * 0.46f)
                val top = minOf(centerY, barY)
                val barH = abs(barY - centerY)
                if (barH > 1f) {
                    drawRect(
                        color = TealAccent.copy(alpha = 0.45f),
                        topLeft = Offset(3.dp.toPx(), top),
                        size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), barH)
                    )
                }

                // Handle line
                drawRect(
                    color = if (abs(bend) > 0.02f) TealAccent else Color(0xFFBDBDBD),
                    topLeft = Offset(2.dp.toPx(), (barY - 2.5.dp.toPx()).coerceIn(0f, h - 5.dp.toPx())),
                    size = Size((w - 4.dp.toPx()).coerceAtLeast(1f), 5.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun ModStrip(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnChange by rememberUpdatedState(onChange)

    Column(
        modifier = modifier
            .background(Color(0xFF232323))
            .semantics { contentDescription = "Modulation strip, ${(value * 100).roundToInt()} percent" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "MOD",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (value > 0.02f) AmberMicrotonal else TextSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            text = "${(value * 100).roundToInt()}%",
            fontSize = 8.sp,
            fontFamily = SystemMonoFamily,
            color = TextMuted,
            modifier = Modifier.padding(bottom = 2.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var activeId: Long? = null
                        while (true) {
                            val event = awaitPointerEvent()
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            for (change in event.changes) {
                                val id = change.id.value
                                when (event.type) {
                                    PointerEventType.Press -> {
                                        if (activeId == null && change.pressed) {
                                            activeId = id
                                            val norm = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                                            currentOnChange(norm)
                                            change.consume()
                                        }
                                    }
                                    PointerEventType.Move -> {
                                        if (activeId == id && change.pressed) {
                                            val norm = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                                            currentOnChange(norm)
                                            change.consume()
                                        }
                                    }
                                    PointerEventType.Release, PointerEventType.Exit -> {
                                        if (activeId == id && !change.pressed) {
                                            activeId = null
                                            change.consume()
                                        }
                                    }
                                    else -> {
                                        if (activeId == id && !change.pressed) {
                                            activeId = null
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(color = Color(0xFF1A1A1A), size = size)

                for (i in 1..3) {
                    val ty = h * (i / 4f)
                    drawLine(
                        color = NougatDivider,
                        start = Offset(4.dp.toPx(), ty),
                        end = Offset(w - 4.dp.toPx(), ty),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val fillH = (h * value.coerceIn(0f, 1f))
                val topY = h - fillH
                if (fillH > 1f) {
                    drawRect(
                        color = AmberMicrotonal.copy(alpha = 0.42f),
                        topLeft = Offset(3.dp.toPx(), topY),
                        size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), fillH)
                    )
                }

                drawRect(
                    color = if (value > 0.02f) AmberMicrotonal else Color(0xFF9E9E9E),
                    topLeft = Offset(2.dp.toPx(), (topY - 2.5.dp.toPx()).coerceIn(0f, h - 5.dp.toPx())),
                    size = Size((w - 4.dp.toPx()).coerceAtLeast(1f), 5.dp.toPx())
                )
            }
        }
    }
}
