package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.ArpControlBar
import com.example.ui.components.ExpressionStrips
import com.example.ui.components.GradientPitchRibbon
import com.example.ui.components.OctaveScrollBar
import com.example.ui.theme.AmberMicrotonal
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.NougatBarDark
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.NougatSurface
import com.example.ui.theme.RedError
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private fun formatRecTimer(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}

@Composable
fun SynthScreen(viewModel: SynthViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (state.screen) {
        AppScreen.KEYBOARD -> FullscreenKeyboardScreen(state = state, viewModel = viewModel)
        AppScreen.SOUNDS -> SoundBankScreen(state = state, viewModel = viewModel)
        AppScreen.SCALES -> ScaleBankScreen(state = state, viewModel = viewModel)
        AppScreen.RECORDINGS -> RecordingsScreen(state = state, viewModel = viewModel)
        AppScreen.SETTINGS -> SettingsScreen(state = state, viewModel = viewModel)
    }
}

@Composable
private fun FullscreenKeyboardScreen(
    state: SynthUiState,
    viewModel: SynthViewModel
) {
    val lead = state.activeVoices.lastOrNull()
    val cfg = state.scaleConfig
    val metro = state.metronomeConfig
    var showBpmMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NougatBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Hideable Native Material 2 / Android 7 AppBar
            AnimatedVisibility(
                visible = state.topBarVisible,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top)
            ) {
                Surface(
                    color = NougatAppBar,
                    elevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // Sound & Pad browser button
                        TextButton(
                            onClick = viewModel::openSounds,
                            modifier = Modifier.testTag("open_sounds_button")
                        ) {
                            Text(
                                text = state.patch.name,
                                style = MaterialTheme.typography.subtitle1.copy(fontSize = 12.5.sp),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Scale browser button
                        TextButton(
                            onClick = viewModel::openScales,
                            modifier = Modifier.testTag("open_scales_button")
                        ) {
                            Text(
                                text = "${cfg.rootFlatName} ${cfg.scale.shortName}",
                                style = MaterialTheme.typography.button.copy(fontSize = 11.5.sp),
                                color = TealAccent,
                                maxLines = 1
                            )
                        }

                        // Unified BPM button with popover (steppers, slider, TAP, time signature, click volume)
                        Box {
                            TextButton(
                                onClick = { showBpmMenu = true },
                                modifier = Modifier.testTag("bpm_menu_button")
                            ) {
                                Text(
                                    text = "${state.arpConfig.bpm}",
                                    style = MaterialTheme.typography.button.copy(
                                        fontFamily = SystemMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = if (metro.enabled || state.arpConfig.enabled) TealAccent else TextPrimary
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "BPM",
                                    style = MaterialTheme.typography.caption.copy(fontSize = 9.sp),
                                    color = TextMuted
                                )
                            }

                            BpmPopoverMenu(
                                expanded = showBpmMenu,
                                onDismiss = { showBpmMenu = false },
                                bpm = state.arpConfig.bpm,
                                metroEnabled = metro.enabled,
                                beatsPerBar = metro.beatsPerBar,
                                metroVolume = metro.volume,
                                currentBeat = state.currentBeat,
                                onSetBpm = viewModel::setBpm,
                                onTapTempo = viewModel::tapTempo,
                                onToggleMetronome = viewModel::toggleMetronome,
                                onSetBeatsPerBar = viewModel::setBeatsPerBar,
                                onSetMetroVolume = viewModel::setMetronomeVolume
                            )
                        }

                        // 1-tap Metronome toggle with live beat indicator dot
                        TextButton(
                            onClick = viewModel::toggleMetronome,
                            modifier = Modifier.testTag("metronome_toggle_button")
                        ) {
                            val dotColor = when {
                                !metro.enabled -> TextMuted
                                state.currentBeat == 0 -> AmberMicrotonal
                                state.currentBeat > 0 -> TealAccent
                                else -> TealAccent
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (metro.enabled && state.currentBeat == 0) 9.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.button.copy(fontSize = 11.sp),
                                color = if (metro.enabled) TealAccent else TextSecondary
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (lead != null) {
                            val sign = if (lead.centsOffset >= 0f) "+" else ""
                            Text(
                                text = "${lead.flatNoteLabel} ${sign}${lead.centsOffset.toInt()}¢",
                                style = MaterialTheme.typography.caption.copy(
                                    fontFamily = SystemMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                ),
                                color = TextPrimary,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }

                        // Arpeggiator toggle
                        TextButton(
                            onClick = viewModel::toggleArp,
                            modifier = Modifier.testTag("arp_toggle_button")
                        ) {
                            Text(
                                text = "ARP",
                                style = MaterialTheme.typography.button.copy(fontSize = 11.sp),
                                color = if (state.arpConfig.enabled) TealAccent else TextSecondary
                            )
                        }

                        // WAV Recorder toggle
                        TextButton(
                            onClick = viewModel::toggleRecording,
                            modifier = Modifier.testTag("record_toggle_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (state.isRecording) RedError else TextSecondary)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (state.isRecording) formatRecTimer(state.recordingElapsedMs) else "REC",
                                style = MaterialTheme.typography.button.copy(
                                    fontFamily = if (state.isRecording) SystemMonoFamily else MaterialTheme.typography.button.fontFamily,
                                    fontSize = 11.sp
                                ),
                                color = if (state.isRecording) RedError else TextSecondary
                            )
                        }

                        // Recordings library button
                        IconButton(
                            onClick = viewModel::openRecordings,
                            modifier = Modifier.testTag("open_recordings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = "Open recordings",
                                tint = if (state.recordings.isNotEmpty()) TextPrimary else TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // 1-tap KEYS <-> SLIDE native TextButton
                        TextButton(
                            onClick = viewModel::togglePlayMode,
                            modifier = Modifier.testTag("play_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (state.playMode == PlayMode.KEYS) Icons.Rounded.Piano else Icons.Rounded.LinearScale,
                                contentDescription = "Switch keyboard or slide mode",
                                tint = TealAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = state.playMode.label,
                                style = MaterialTheme.typography.button.copy(fontSize = 11.sp),
                                color = TealAccent
                            )
                        }

                        IconButton(
                            onClick = viewModel::toggleHold,
                            modifier = Modifier.testTag("hold_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (state.holdMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = stringResource(R.string.cd_hold),
                                tint = if (state.holdMode) TealAccent else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = viewModel::panic,
                            modifier = Modifier.testTag("panic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.cd_panic),
                                tint = if (state.activeVoices.isNotEmpty()) RedError else TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = viewModel::openSettings,
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Open settings",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Hide top navbar button
                        IconButton(
                            onClick = viewModel::toggleTopBar,
                            modifier = Modifier.testTag("hide_topbar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Hide top bar",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Octave scroll bar with integrated two-finger pinch-to-zoom!
            OctaveScrollBar(
                scaleConfig = cfg,
                onScrollOctave = viewModel::setScrollOctave,
                onShiftOctave = viewModel::shiftOctave,
                onPinchZoom = viewModel::zoomByFactor
            )

            // Slim ARP control bar shown only when ARP is active (mode/div/oct/gate)
            if (state.arpConfig.enabled) {
                ArpControlBar(
                    config = state.arpConfig,
                    onUpdate = viewModel::updateArp
                )
            }

            // Fullscreen collapsible PB/MOD strips + pure multi-touch keyboard
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (state.showExprStrips) {
                    ExpressionStrips(
                        pitchBendRange = state.pitchBendRange,
                        modValue = state.modWheelValue,
                        onPitchBendChange = viewModel::setPitchBend,
                        onModChange = viewModel::setModWheel
                    )
                    // Slim collapse tab right beside PB/MOD
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(18.dp)
                            .background(NougatBarDark)
                            .clickable { viewModel.setShowExprStrips(false) }
                            .testTag("hide_expr_strips_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Hide PB and Mod strips",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    // Slim expand handle on the left edge to restore PB/MOD in 1 tap
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(20.dp)
                            .background(NougatBarDark)
                            .clickable { viewModel.setShowExprStrips(true) }
                            .testTag("show_expr_strips_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Show PB and Mod strips",
                            tint = TealAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    GradientPitchRibbon(
                        playMode = state.playMode,
                        scaleConfig = cfg,
                        keyLabelMode = state.keyLabelMode,
                        magneticPull = state.patch.magneticPull,
                        onNoteDown = viewModel::onNoteDown,
                        onNoteSlide = viewModel::onNoteSlide,
                        onNoteUp = viewModel::onNoteUp
                    )
                }
            }
        }

        // Discreet floating restore handle when top navbar is hidden
        if (!state.topBarVisible) {
            Surface(
                color = NougatAppBar.copy(alpha = 0.92f),
                shape = RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp),
                elevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 48.dp)
                    .minimumInteractiveComponentSize()
                    .clickable { viewModel.toggleTopBar() }
                    .testTag("show_topbar_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (metro.enabled) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (state.currentBeat == 0) AmberMicrotonal else TealAccent)
                        )
                    }
                    if (state.isRecording) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(RedError)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Show top bar",
                        tint = TealAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BpmPopoverMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    bpm: Int,
    metroEnabled: Boolean,
    beatsPerBar: Int,
    metroVolume: Float,
    currentBeat: Int,
    onSetBpm: (Int) -> Unit,
    onTapTempo: () -> Unit,
    onToggleMetronome: () -> Unit,
    onSetBeatsPerBar: (Int) -> Unit,
    onSetMetroVolume: (Float) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .width(276.dp)
            .background(NougatSurface)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TEMPO & METRONOME",
                    style = MaterialTheme.typography.caption.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    ),
                    color = TealAccent
                )
                Text(
                    text = "$bpm BPM",
                    style = MaterialTheme.typography.subtitle1.copy(
                        fontFamily = SystemMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = TextPrimary
                )
            }

            // Live beat dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (b in 0 until beatsPerBar) {
                    val active = metroEnabled && currentBeat == b
                    Box(
                        modifier = Modifier
                            .size(if (b == 0) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active && b == 0 -> AmberMicrotonal
                                    active -> TealAccent
                                    else -> Color(0x55FFFFFF)
                                }
                            )
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = onToggleMetronome,
                    modifier = Modifier.testTag("popover_metro_toggle")
                ) {
                    Text(
                        text = if (metroEnabled) "STOP CLICK" else "START CLICK",
                        style = MaterialTheme.typography.button.copy(fontSize = 11.sp),
                        color = if (metroEnabled) AmberMicrotonal else TealAccent
                    )
                }
            }

            // Fine/coarse BPM steppers + TAP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onSetBpm(bpm - 5) }) { Text("-5", color = TextPrimary) }
                TextButton(onClick = { onSetBpm(bpm - 1) }) { Text("-1", color = TextSecondary) }
                OutlinedButton(
                    onClick = onTapTempo,
                    modifier = Modifier.testTag("tap_tempo_button")
                ) {
                    Text("TAP", color = TealAccent, fontSize = 11.5.sp)
                }
                TextButton(onClick = { onSetBpm(bpm + 1) }) { Text("+1", color = TextSecondary) }
                TextButton(onClick = { onSetBpm(bpm + 5) }) { Text("+5", color = TextPrimary) }
            }

            Slider(
                value = ((bpm - 40f) / 200f).coerceIn(0f, 1f),
                onValueChange = { onSetBpm((40f + it * 200f).roundToInt()) },
                colors = SliderDefaults.colors(
                    thumbColor = TealAccent,
                    activeTrackColor = TealAccent,
                    inactiveTrackColor = Color(0x52FFFFFF)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Time signature selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Meter", style = MaterialTheme.typography.caption, color = TextSecondary)
                listOf(2 to "2/4", 3 to "3/4", 4 to "4/4", 6 to "6/8").forEach { (beats, label) ->
                    TextButton(
                        onClick = { onSetBeatsPerBar(beats) },
                        modifier = Modifier.testTag("meter_${beats}_button")
                    ) {
                        Text(
                            text = label,
                            color = if (beatsPerBar == beats) TealAccent else TextMuted,
                            fontWeight = if (beatsPerBar == beats) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            // Metronome click volume
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Click vol", style = MaterialTheme.typography.caption, color = TextSecondary)
                Text(
                    text = "${(metroVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.caption.copy(fontFamily = SystemMonoFamily),
                    color = TealAccent
                )
            }
            Slider(
                value = metroVolume.coerceIn(0f, 1f),
                onValueChange = onSetMetroVolume,
                colors = SliderDefaults.colors(
                    thumbColor = TealAccent,
                    activeTrackColor = TealAccent,
                    inactiveTrackColor = Color(0x52FFFFFF)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
