package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.KeyLabelMode
import com.example.audio.PitchMath
import com.example.audio.ScaleConfig
import com.example.ui.PlayMode
import com.example.ui.theme.AmberMicrotonal
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextPrimary
import kotlin.math.abs
import kotlin.math.hypot

private data class ActiveTouch(
    val normalizedX: Float,
    val normalizedY: Float,
    val keyIndex: Int,
    val flatNoteLabel: String,
    val cents: Float
)

/**
 * Flat, zero-gradient Android 7 / Material 2 playing surface supporting:
 * - [PlayMode.KEYS]: Flat chromatic keys with scale highlights (strictly flat notation: Db, Eb, Gb, Ab, Bb).
 *   Keys in the active scale are crisp & highlighted; non-scale keys are visibly muted; microtonal steps use amber.
 * - [PlayMode.SLIDE]: Continuous unquantized pitch sliding (microtonal!) on a solid flat surface.
 * - Full key labels configurable via [KeyLabelMode] (default: Note + Octave + Scale Degree).
 * - Two-finger pinch-to-zoom smoothly resizing key widths between 0.75 and 4.0 octaves.
 */
@Composable
fun GradientPitchRibbon(
    playMode: PlayMode,
    scaleConfig: ScaleConfig,
    keyLabelMode: KeyLabelMode,
    magneticPull: Float,
    onNoteDown: (pointerId: Int, midi: Float, normalizedY: Float, ribbonIndex: Int) -> Unit,
    onNoteSlide: (pointerId: Int, midi: Float, normalizedY: Float) -> Unit,
    onNoteUp: (pointerId: Int) -> Unit,
    onPinchZoom: (scaleFactor: Float, anchorNormalizedX: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (scaleConfig.dualRibbon) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SinglePlayingStrip(
                ribbonIndex = 1,
                playMode = playMode,
                minMidi = scaleConfig.minMidi + 12f,
                scaleConfig = scaleConfig,
                keyLabelMode = keyLabelMode,
                magneticPull = magneticPull,
                onNoteDown = onNoteDown,
                onNoteSlide = onNoteSlide,
                onNoteUp = onNoteUp,
                onPinchZoom = onPinchZoom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("pitch_ribbon_upper")
            )
            SinglePlayingStrip(
                ribbonIndex = 0,
                playMode = playMode,
                minMidi = scaleConfig.minMidi,
                scaleConfig = scaleConfig,
                keyLabelMode = keyLabelMode,
                magneticPull = magneticPull,
                onNoteDown = onNoteDown,
                onNoteSlide = onNoteSlide,
                onNoteUp = onNoteUp,
                onPinchZoom = onPinchZoom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("pitch_ribbon_lower")
            )
        }
    } else {
        SinglePlayingStrip(
            ribbonIndex = 0,
            playMode = playMode,
            minMidi = scaleConfig.minMidi,
            scaleConfig = scaleConfig,
            keyLabelMode = keyLabelMode,
            magneticPull = magneticPull,
            onNoteDown = onNoteDown,
            onNoteSlide = onNoteSlide,
            onNoteUp = onNoteUp,
            onPinchZoom = onPinchZoom,
            modifier = modifier
                .fillMaxSize()
                .testTag("pitch_ribbon_main")
        )
    }
}

@Composable
private fun SinglePlayingStrip(
    ribbonIndex: Int,
    playMode: PlayMode,
    minMidi: Float,
    scaleConfig: ScaleConfig,
    keyLabelMode: KeyLabelMode,
    magneticPull: Float,
    onNoteDown: (pointerId: Int, midi: Float, normalizedY: Float, ribbonIndex: Int) -> Unit,
    onNoteSlide: (pointerId: Int, midi: Float, normalizedY: Float) -> Unit,
    onNoteUp: (pointerId: Int) -> Unit,
    onPinchZoom: (scaleFactor: Float, anchorNormalizedX: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeScale = scaleConfig.scale
    val spanOctaves = scaleConfig.spanOctaves
    val spanSemitones = spanOctaves * 12f
    val ribbonDesc = stringResource(R.string.cd_pitch_ribbon)

    val slideDegrees = remember(minMidi, spanOctaves, scaleConfig.rootPitchClass, activeScale.id) {
        PitchMath.mapScaleToRibbon(minMidi, spanOctaves, scaleConfig.rootPitchClass, activeScale)
    }
    val chromaticKeys = remember(minMidi, spanOctaves, scaleConfig.rootPitchClass, activeScale.id) {
        PitchMath.mapChromaticWithScaleHighlights(minMidi, spanOctaves, scaleConfig.rootPitchClass, activeScale)
    }

    val currentMode by rememberUpdatedState(playMode)
    val currentKeys by rememberUpdatedState(chromaticKeys)
    val currentMinMidi by rememberUpdatedState(minMidi)
    val currentSpanSemi by rememberUpdatedState(spanSemitones)
    val currentRootPc by rememberUpdatedState(scaleConfig.rootPitchClass)
    val currentScale by rememberUpdatedState(activeScale)
    val currentPull by rememberUpdatedState(magneticPull)
    val currentOnDown by rememberUpdatedState(onNoteDown)
    val currentOnSlide by rememberUpdatedState(onNoteSlide)
    val currentOnUp by rememberUpdatedState(onNoteUp)
    val currentOnPinchZoom by rememberUpdatedState(onPinchZoom)

    val touches = remember { mutableStateMapOf<Long, ActiveTouch>() }

    DisposableEffect(ribbonIndex, playMode) {
        onDispose {
            val activeIds = touches.keys.toList()
            for (id in activeIds) {
                val audioId = ((ribbonIndex shl 20) xor (id.toInt() and 0xFFFFF))
                currentOnUp(audioId)
            }
            touches.clear()
        }
    }

    val darkKeyTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF212121).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val mutedDarkTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFFCBCBCB).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val rootKeyDarkTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF102027).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
    }
    val lightKeyTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFFEEEEEE).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val mutedLightTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF707070).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val microKeyTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AmberMicrotonal.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val degreeDarkPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF00695C).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
    }
    val degreeLightPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TealAccent.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
    }
    val degreeMutedPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0x99AAAAAA).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val pressedKeyTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.Black.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
    }
    val slideRootPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TextPrimary.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
    }
    val slideLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xCCFFFFFF).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }
    val badgeTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.Black.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .semantics { contentDescription = ribbonDesc }
            .background(NougatBackground)
            .pointerInput(ribbonIndex) {
                awaitPointerEventScope {
                    val activePointers = mutableSetOf<Long>()
                    var prevPinchSpan = -1f
                    var initialPinchSpan = -1f
                    var isPinching = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val keyList = currentKeys

                        // Detect two-finger pinch-to-zoom without breaking stationary 2-note chords
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.size == 2) {
                            val p0 = pressedChanges[0].position
                            val p1 = pressedChanges[1].position
                            val span = hypot(p1.x - p0.x, p1.y - p0.y)
                            val anchorX = (((p0.x + p1.x) * 0.5f) / w).coerceIn(0f, 1f)

                            if (initialPinchSpan < 0f) {
                                initialPinchSpan = span
                                prevPinchSpan = span
                            } else {
                                if (!isPinching && abs(span - initialPinchSpan) > 28.dp.toPx()) {
                                    isPinching = true
                                    for (pid in activePointers.toList()) {
                                        val audioId = ((ribbonIndex shl 20) xor (pid.toInt() and 0xFFFFF))
                                        currentOnUp(audioId)
                                        touches.remove(pid)
                                    }
                                    prevPinchSpan = span
                                }
                                if (isPinching && prevPinchSpan > 1f) {
                                    val factor = (span / prevPinchSpan).coerceIn(0.8f, 1.25f)
                                    if (abs(factor - 1f) > 0.004f) {
                                        currentOnPinchZoom(factor, anchorX)
                                    }
                                    prevPinchSpan = span
                                    for (c in pressedChanges) c.consume()
                                    continue
                                }
                            }
                        } else {
                            initialPinchSpan = -1f
                            prevPinchSpan = -1f
                            if (isPinching && pressedChanges.isEmpty()) {
                                isPinching = false
                            }
                        }

                        if (isPinching) {
                            for (c in event.changes) c.consume()
                            continue
                        }

                        for (change in event.changes) {
                            val id = change.id.value
                            val audioId = ((ribbonIndex shl 20) xor (id.toInt() and 0xFFFFF))
                            val nx = (change.position.x / w).coerceIn(0f, 1f)
                            val ny = (1f - (change.position.y / h)).coerceIn(0f, 1f)

                            val keyIdx: Int
                            val midi: Float
                            val label: String
                            val cents: Float

                            if (currentMode == PlayMode.KEYS && keyList.isNotEmpty()) {
                                keyIdx = (nx * keyList.size).toInt().coerceIn(0, keyList.lastIndex)
                                val key = keyList[keyIdx]
                                midi = key.midi
                                label = "${key.flatLabel}${key.octave}"
                                cents = 0f
                            } else {
                                keyIdx = -1
                                val rawMidi = currentMinMidi + nx * currentSpanSemi
                                midi = PitchMath.applyContinuousMagnet(
                                    rawMidi = rawMidi,
                                    rootPitchClass = currentRootPc,
                                    scale = currentScale,
                                    pull = currentPull
                                )
                                val pair = PitchMath.formatFlatNote(midi, includeOctave = true)
                                label = pair.first
                                cents = pair.second
                            }

                            when (event.type) {
                                PointerEventType.Press -> {
                                    if (change.pressed && !activePointers.contains(id)) {
                                        activePointers.add(id)
                                        touches[id] = ActiveTouch(nx, ny, keyIdx, label, cents)
                                        currentOnDown(audioId, midi, ny, ribbonIndex)
                                        change.consume()
                                    }
                                }
                                PointerEventType.Move -> {
                                    if (change.pressed && activePointers.contains(id)) {
                                        touches[id] = ActiveTouch(nx, ny, keyIdx, label, cents)
                                        currentOnSlide(audioId, midi, ny)
                                        change.consume()
                                    } else if (change.pressed && !activePointers.contains(id)) {
                                        activePointers.add(id)
                                        touches[id] = ActiveTouch(nx, ny, keyIdx, label, cents)
                                        currentOnDown(audioId, midi, ny, ribbonIndex)
                                        change.consume()
                                    }
                                }
                                PointerEventType.Release, PointerEventType.Exit -> {
                                    if (!change.pressed && activePointers.remove(id)) {
                                        touches.remove(id)
                                        currentOnUp(audioId)
                                        change.consume()
                                    }
                                }
                                else -> {
                                    if (!change.pressed && activePointers.remove(id)) {
                                        touches.remove(id)
                                        currentOnUp(audioId)
                                        change.consume()
                                    }
                                }
                            }
                        }

                        val pressedIds = event.changes.filter { it.pressed }.map { it.id.value }.toSet()
                        val dropped = activePointers.filter { it !in pressedIds }
                        for (deadId in dropped) {
                            activePointers.remove(deadId)
                            touches.remove(deadId)
                            val audioId = ((ribbonIndex shl 20) xor (deadId.toInt() and 0xFFFFF))
                            currentOnUp(audioId)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (playMode == PlayMode.KEYS && chromaticKeys.isNotEmpty()) {
                val count = chromaticKeys.size
                val keyW = w / count.toFloat()
                val pressedIndices = touches.values.map { it.keyIndex }.toSet()
                val veryCompact = keyW < 22.dp.toPx()
                val compact = keyW < 34.dp.toPx()

                val noteSizePx = when {
                    veryCompact -> 8.5.sp.toPx()
                    compact -> 10.sp.toPx()
                    else -> 12.sp.toPx()
                }
                val degreeSizePx = when {
                    veryCompact -> 7.5.sp.toPx()
                    compact -> 8.5.sp.toPx()
                    else -> 10.sp.toPx()
                }

                darkKeyTextPaint.textSize = noteSizePx
                mutedDarkTextPaint.textSize = noteSizePx
                rootKeyDarkTextPaint.textSize = noteSizePx
                lightKeyTextPaint.textSize = noteSizePx
                mutedLightTextPaint.textSize = noteSizePx
                microKeyTextPaint.textSize = noteSizePx
                pressedKeyTextPaint.textSize = noteSizePx
                degreeDarkPaint.textSize = degreeSizePx
                degreeLightPaint.textSize = degreeSizePx
                degreeMutedPaint.textSize = degreeSizePx

                drawRect(color = Color(0xFF161616), size = size)

                val gap = if (veryCompact) 1.dp.toPx() else 1.5.dp.toPx()
                for (i in 0 until count) {
                    val key = chromaticKeys[i]
                    val x = i * keyW
                    val isPressed = i in pressedIndices

                    val fillColor = when {
                        isPressed -> TealAccent
                        key.isMicrotonal -> Color(0xFF3E3824)
                        key.isRoot -> Color(0xFFCFD8DC)
                        key.inScale && !key.isFlatAccidental -> Color(0xFFECECEC)
                        key.inScale && key.isFlatAccidental -> Color(0xFF2E2E2E)
                        !key.inScale && !key.isFlatAccidental -> Color(0xFF616161)
                        else -> Color(0xFF1E1E1E)
                    }

                    val kW = (keyW - gap).coerceAtLeast(1f)
                    drawRect(
                        color = fillColor,
                        topLeft = Offset(x + gap / 2f, 0f),
                        size = Size(kW, h)
                    )

                    // Flat crisp top highlight bars for active scale structure
                    if (!isPressed) {
                        when {
                            key.isRoot -> drawRect(
                                color = Color(0xFF009688),
                                topLeft = Offset(x + gap / 2f, 0f),
                                size = Size(kW, 5.dp.toPx())
                            )
                            key.isMicrotonal -> drawRect(
                                color = AmberMicrotonal,
                                topLeft = Offset(x + gap / 2f, 0f),
                                size = Size(kW, 4.dp.toPx())
                            )
                            key.inScale && key.isFlatAccidental -> drawRect(
                                color = TealAccent,
                                topLeft = Offset(x + gap / 2f, 0f),
                                size = Size(kW, 3.dp.toPx())
                            )
                            key.inScale -> drawRect(
                                color = Color(0x44009688),
                                topLeft = Offset(x + gap / 2f, 0f),
                                size = Size(kW, 3.dp.toPx())
                            )
                        }
                    }

                    val labelPaint = when {
                        isPressed -> pressedKeyTextPaint
                        key.isMicrotonal -> microKeyTextPaint
                        key.isRoot -> rootKeyDarkTextPaint
                        key.inScale && !key.isFlatAccidental -> darkKeyTextPaint
                        key.inScale && key.isFlatAccidental -> lightKeyTextPaint
                        !key.inScale && !key.isFlatAccidental -> mutedDarkTextPaint
                        else -> mutedLightTextPaint
                    }
                    val degreePaint = when {
                        isPressed -> pressedKeyTextPaint
                        key.isMicrotonal -> microKeyTextPaint
                        key.isRoot -> degreeDarkPaint
                        key.inScale && !key.isFlatAccidental -> degreeDarkPaint
                        key.inScale && key.isFlatAccidental -> degreeLightPaint
                        else -> degreeMutedPaint
                    }

                    val cx = x + keyW / 2f
                    val canDrawText = keyW >= 14.dp.toPx() || key.isRoot
                    if (canDrawText) {
                        when (keyLabelMode) {
                            KeyLabelMode.FULL -> {
                                val noteText = if (veryCompact && !key.isRoot) {
                                    key.flatLabel
                                } else {
                                    "${key.flatLabel}${key.octave}"
                                }
                                // Draw interval degree above note+octave near bottom of key
                                drawContext.canvas.nativeCanvas.drawText(
                                    key.degreeIntervalLabel,
                                    cx,
                                    h - 28.dp.toPx(),
                                    degreePaint
                                )
                                drawContext.canvas.nativeCanvas.drawText(
                                    noteText,
                                    cx,
                                    h - 12.dp.toPx(),
                                    labelPaint
                                )
                            }
                            KeyLabelMode.NOTE_OCT -> {
                                val noteText = if (veryCompact && !key.isRoot) key.flatLabel else "${key.flatLabel}${key.octave}"
                                drawContext.canvas.nativeCanvas.drawText(
                                    noteText,
                                    cx,
                                    h - 14.dp.toPx(),
                                    labelPaint
                                )
                            }
                            KeyLabelMode.DEGREE -> {
                                drawContext.canvas.nativeCanvas.drawText(
                                    key.degreeIntervalLabel,
                                    cx,
                                    h - 14.dp.toPx(),
                                    degreePaint
                                )
                            }
                            KeyLabelMode.ROOT_ONLY -> {
                                if (key.isRoot) {
                                    drawContext.canvas.nativeCanvas.drawText(
                                        "${key.flatLabel}${key.octave}",
                                        cx,
                                        h - 14.dp.toPx(),
                                        labelPaint
                                    )
                                }
                            }
                        }
                    }
                }

                for (t in touches.values) {
                    val cx = t.normalizedX * w
                    val cy = (1f - t.normalizedY) * h
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.28f),
                        radius = 12.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.Black,
                        radius = 4.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
            } else {
                val showDegreeRow = keyLabelMode == KeyLabelMode.FULL || keyLabelMode == KeyLabelMode.DEGREE
                val railHeight = if (showDegreeRow) 40.dp.toPx() else 28.dp.toPx()
                val labelRailY = h - railHeight
                drawRect(color = Color(0xFF262626), size = size)

                for (deg in slideDegrees) {
                    val x = deg.normalizedX * w
                    val lineColor = when {
                        deg.isRoot -> TealAccent
                        deg.isMicrotonal -> AmberMicrotonal
                        else -> Color(0x55FFFFFF)
                    }
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 0f),
                        end = Offset(x, labelRailY),
                        strokeWidth = if (deg.isRoot) 2.dp.toPx() else 1.dp.toPx()
                    )
                }

                drawRect(
                    color = Color(0xFF1F1F1F),
                    topLeft = Offset(0f, labelRailY),
                    size = Size(w, h - labelRailY)
                )
                drawLine(
                    color = NougatDivider,
                    start = Offset(0f, labelRailY),
                    end = Offset(w, labelRailY),
                    strokeWidth = 1.dp.toPx()
                )

                val compact = slideDegrees.size > 18
                slideRootPaint.textSize = if (compact) 11.sp.toPx() else 12.5.sp.toPx()
                slideLabelPaint.textSize = if (compact) 9.5.sp.toPx() else 11.5.sp.toPx()
                microKeyTextPaint.textSize = if (compact) 9.sp.toPx() else 10.5.sp.toPx()
                degreeLightPaint.textSize = if (compact) 8.5.sp.toPx() else 9.5.sp.toPx()

                var lastX = -1000f
                val minGap = 26.dp.toPx()
                for (deg in slideDegrees) {
                    val x = deg.normalizedX * w
                    if (x < 12.dp.toPx() || x > w - 12.dp.toPx()) continue
                    if (!deg.isRoot && x - lastX < minGap) continue
                    val paint = when {
                        deg.isRoot -> slideRootPaint
                        deg.isMicrotonal -> microKeyTextPaint
                        else -> slideLabelPaint
                    }
                    val noteText = if (deg.isRoot) "${deg.flatLabel}${deg.octave}" else deg.flatLabel
                    val degText = PitchMath.formatScaleDegreeInterval(deg.midi, scaleConfig.rootPitchClass)

                    when (keyLabelMode) {
                        KeyLabelMode.FULL -> {
                            drawContext.canvas.nativeCanvas.drawText(
                                degText,
                                x,
                                h - 23.dp.toPx(),
                                if (deg.isMicrotonal) microKeyTextPaint else degreeLightPaint
                            )
                            drawContext.canvas.nativeCanvas.drawText(noteText, x, h - 8.dp.toPx(), paint)
                        }
                        KeyLabelMode.NOTE_OCT -> {
                            drawContext.canvas.nativeCanvas.drawText(noteText, x, h - 9.dp.toPx(), paint)
                        }
                        KeyLabelMode.DEGREE -> {
                            drawContext.canvas.nativeCanvas.drawText(
                                degText,
                                x,
                                h - 14.dp.toPx(),
                                if (deg.isMicrotonal) microKeyTextPaint else degreeLightPaint
                            )
                        }
                        KeyLabelMode.ROOT_ONLY -> {
                            if (deg.isRoot) {
                                drawContext.canvas.nativeCanvas.drawText(noteText, x, h - 9.dp.toPx(), paint)
                            }
                        }
                    }
                    lastX = x
                }

                badgeTextPaint.textSize = 11.sp.toPx()
                for (t in touches.values) {
                    val cx = t.normalizedX * w
                    val cy = (1f - t.normalizedY) * h
                    val accent = if (abs(t.cents) < 7f) TealAccent else AmberMicrotonal

                    drawLine(
                        color = accent,
                        start = Offset(cx, 0f),
                        end = Offset(cx, labelRailY),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    drawCircle(
                        color = accent,
                        radius = 12.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.5.dp.toPx(),
                        center = Offset(cx, cy)
                    )

                    val sign = if (t.cents >= 0f) "+" else ""
                    val badge = "${t.flatNoteLabel} ${sign}${t.cents.toInt()}¢"
                    val pillW = 70.dp.toPx()
                    val pillH = 21.dp.toPx()
                    val pillX = (cx - pillW / 2f).coerceIn(6.dp.toPx(), w - pillW - 6.dp.toPx())
                    val pillY = (cy - 40.dp.toPx()).coerceIn(6.dp.toPx(), labelRailY - pillH - 4.dp.toPx())

                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(pillX, pillY),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        badge,
                        pillX + pillW / 2f,
                        pillY + 14.5.dp.toPx(),
                        badgeTextPaint
                    )
                }
            }
        }
    }
}
