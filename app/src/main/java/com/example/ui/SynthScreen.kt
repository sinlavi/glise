package com.example.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.RedError
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NougatBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Native Material 2 / Android 7 AppBar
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
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                // Sound & Pad browser button
                TextButton(
                    onClick = viewModel::openSounds,
                    modifier = Modifier.testTag("open_sounds_button")
                ) {
                    Text(
                        text = state.patch.name,
                        style = MaterialTheme.typography.subtitle1.copy(fontSize = 13.sp),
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
                        style = MaterialTheme.typography.button.copy(fontSize = 12.sp),
                        color = TealAccent,
                        maxLines = 1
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
                            fontSize = 11.sp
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
                        style = MaterialTheme.typography.button.copy(fontSize = 11.5.sp),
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
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (state.isRecording) RedError else TextSecondary)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (state.isRecording) formatRecTimer(state.recordingElapsedMs) else "REC",
                        style = MaterialTheme.typography.button.copy(
                            fontFamily = if (state.isRecording) SystemMonoFamily else MaterialTheme.typography.button.fontFamily,
                            fontSize = 11.5.sp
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
                        modifier = Modifier.size(19.dp)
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
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = state.playMode.label,
                        style = MaterialTheme.typography.button.copy(fontSize = 11.5.sp),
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
                        modifier = Modifier.size(19.dp)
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
                        modifier = Modifier.size(19.dp)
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
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Scroll track for lower and higher octaves
        OctaveScrollBar(
            scaleConfig = cfg,
            onScrollOctave = viewModel::setScrollOctave,
            onShiftOctave = viewModel::shiftOctave
        )

        // Slim ARP control bar shown only when ARP is active
        if (state.arpConfig.enabled) {
            ArpControlBar(
                config = state.arpConfig,
                onUpdate = viewModel::updateArp
            )
        }

        // Fullscreen expression strips + pinch-zoomable chromatic KEYS or continuous SLIDE keyboard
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
                    onNoteUp = viewModel::onNoteUp,
                    onPinchZoom = viewModel::zoomByFactor
                )
            }
        }
    }
}
