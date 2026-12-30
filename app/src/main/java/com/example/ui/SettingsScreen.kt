package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.ArpDivision
import com.example.audio.ArpMode
import com.example.audio.FLAT_NOTE_NAMES
import com.example.audio.FilterMode
import com.example.audio.KeyLabelMode
import com.example.audio.LfoShape
import com.example.audio.PitchMath
import com.example.audio.Waveform
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.NougatSurface
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

private fun hzToNorm(hz: Float): Float =
    (ln(hz.coerceIn(60f, 12000f) / 60f) / ln(12000f / 60f)).coerceIn(0f, 1f)

private fun normToHz(norm: Float): Float =
    (60f * (12000f / 60f).pow(norm.coerceIn(0f, 1f))).coerceIn(60f, 12000f)

private fun secLabel(sec: Float): String =
    if (sec < 1f) "${(sec * 1000f).roundToInt()} ms" else "${"%.2f".format(sec)} s"

/**
 * Authentic Android 7 / Material 2 Settings screen built exclusively with native
 * Material 2 components: TopAppBar, DropdownMenu, OutlinedButton, Slider, Switch, Divider, AlertDialog.
 */
@Composable
fun SettingsScreen(
    state: SynthUiState,
    viewModel: SynthViewModel
) {
    BackHandler { viewModel.closeSettings() }

    val patch = state.patch
    val cfg = state.scaleConfig
    var showSaveDialog by remember { mutableStateOf(false) }
    var newPatchName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NougatBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.h6,
                    color = TextPrimary
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = viewModel::closeSettings,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = TextPrimary
                    )
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        newPatchName = "${patch.name} Custom"
                        showSaveDialog = true
                    },
                    modifier = Modifier.testTag("save_patch_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = TealAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SAVE PATCH",
                        style = MaterialTheme.typography.button,
                        color = TealAccent
                    )
                }
            },
            backgroundColor = NougatAppBar,
            contentColor = TextPrimary,
            elevation = 4.dp
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // === NAVIGATION ROWS (Sounds & Pads / Scales) ===
                SectionHeader("Library")
                PreferenceNavRow(
                    title = "Sounds & Pads",
                    subtitle = "${patch.name} (${patch.category})",
                    onClick = viewModel::openSounds,
                    testTag = "settings_nav_sounds"
                )
                val mappedNotes = PitchMath.mapScaleToRibbon(
                    minMidi = ((cfg.baseOctave + 1) * 12 + cfg.rootPitchClass).toFloat(),
                    spanOctaves = 0.999f,
                    rootPitchClass = cfg.rootPitchClass,
                    scale = cfg.scale
                ).joinToString(" · ") { it.flatLabel }
                PreferenceNavRow(
                    title = "Scales",
                    subtitle = "${cfg.rootFlatName} ${cfg.scale.name}  —  $mappedNotes",
                    onClick = viewModel::openScales,
                    testTag = "settings_nav_scales"
                )
                PreferenceNavRow(
                    title = "Recordings",
                    subtitle = if (state.recordings.isEmpty()) "No WAV captures yet" else "${state.recordings.size} saved WAV file(s)",
                    onClick = viewModel::openRecordings,
                    testTag = "settings_nav_recordings"
                )

                Divider(color = NougatDivider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))

                // === KEYBOARD & SCALE DROPDOWNS ===
                SectionHeader("Keyboard & Tuning")
                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Keyboard mode",
                            selectedText = if (state.playMode == PlayMode.KEYS) "Flat Keys" else "Continuous Slide",
                            options = PlayMode.entries,
                            optionLabel = { if (it == PlayMode.KEYS) "Flat Keys" else "Continuous Slide" },
                            selectedOption = state.playMode,
                            onSelect = viewModel::setPlayMode,
                            testTag = "dropdown_play_mode"
                        )
                    },
                    right = {
                        MaterialDropdownField(
                            label = "Root note (flats)",
                            selectedText = cfg.rootFlatName,
                            options = (0..11).toList(),
                            optionLabel = { FLAT_NOTE_NAMES[it] },
                            selectedOption = cfg.rootPitchClass,
                            onSelect = { pc -> viewModel.updateScale { it.copy(rootPitchClass = pc) } },
                            testTag = "dropdown_root_note"
                        )
                    }
                )
                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Visible octaves (or pinch to zoom)",
                            selectedText = "${"%.2f".format(cfg.spanOctaves).trimEnd('0').trimEnd('.')} Oct",
                            options = listOf(1.0f, 1.5f, 2.0f, 2.5f, 3.0f, 4.0f),
                            optionLabel = { if (it % 1f == 0f) "${it.toInt()} Oct" else "$it Oct" },
                            selectedOption = cfg.spanOctaves,
                            onSelect = { sp -> viewModel.updateScale { it.copy(spanOctaves = sp) } },
                            testTag = "dropdown_span"
                        )
                    },
                    right = {
                        OutlinedButton(
                            onClick = { viewModel.updateScale { it.copy(spanOctaves = 2.0f, scrollOctave = 3.0f) } },
                            colors = ButtonDefaults.outlinedButtonColors(
                                backgroundColor = Color.Transparent,
                                contentColor = TealAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                                .height(46.dp)
                                .testTag("reset_zoom_button")
                        ) {
                            Text("RESET ZOOM", style = MaterialTheme.typography.button)
                        }
                    }
                )

                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Key labels",
                            selectedText = state.keyLabelMode.displayName,
                            options = KeyLabelMode.entries,
                            optionLabel = { it.displayName },
                            selectedOption = state.keyLabelMode,
                            onSelect = viewModel::setKeyLabelMode,
                            testTag = "dropdown_key_labels"
                        )
                    },
                    right = {
                        MaterialDropdownField(
                            label = "Pitch bend range",
                            selectedText = "±${state.pitchBendRange.roundToInt()} semitones",
                            options = listOf(2f, 7f, 12f),
                            optionLabel = { "±${it.roundToInt()} semitones" },
                            selectedOption = state.pitchBendRange,
                            onSelect = viewModel::setPitchBendRange,
                            testTag = "dropdown_pb_range"
                        )
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setShowExprStrips(!state.showExprStrips) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pitch-bend & Mod strips", style = MaterialTheme.typography.body1, color = TextPrimary)
                        Text("Show PB and MOD touch strips on the left edge", style = MaterialTheme.typography.caption, color = TextMuted)
                    }
                    Switch(
                        checked = state.showExprStrips,
                        onCheckedChange = viewModel::setShowExprStrips,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TealAccent,
                            checkedTrackColor = TealAccent.copy(alpha = 0.5f),
                            uncheckedThumbColor = Color(0xFFBDBDBD),
                            uncheckedTrackColor = Color(0x66FFFFFF)
                        ),
                        modifier = Modifier.testTag("expr_strips_switch")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.updateScale { it.copy(dualRibbon = !it.dualRibbon) } }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dual keyboard row", style = MaterialTheme.typography.body1, color = TextPrimary)
                        Text("Stack two octave rows for two-hand chords", style = MaterialTheme.typography.caption, color = TextMuted)
                    }
                    Switch(
                        checked = cfg.dualRibbon,
                        onCheckedChange = { enabled -> viewModel.updateScale { it.copy(dualRibbon = enabled) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TealAccent,
                            checkedTrackColor = TealAccent.copy(alpha = 0.5f),
                            uncheckedThumbColor = Color(0xFFBDBDBD),
                            uncheckedTrackColor = Color(0x66FFFFFF)
                        ),
                        modifier = Modifier.testTag("dual_ribbon_switch")
                    )
                }

                Divider(color = NougatDivider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))

                // === ARPEGGIATOR ===
                SectionHeader("Arpeggiator")
                val arp = state.arpConfig
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleArp() }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable arpeggiator", style = MaterialTheme.typography.body1, color = TextPrimary)
                        Text("Step held notes rhythmically with BPM sync", style = MaterialTheme.typography.caption, color = TextMuted)
                    }
                    Switch(
                        checked = arp.enabled,
                        onCheckedChange = { enabled -> viewModel.updateArp { it.copy(enabled = enabled) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TealAccent,
                            checkedTrackColor = TealAccent.copy(alpha = 0.5f),
                            uncheckedThumbColor = Color(0xFFBDBDBD),
                            uncheckedTrackColor = Color(0x66FFFFFF)
                        ),
                        modifier = Modifier.testTag("settings_arp_switch")
                    )
                }
                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Pattern mode",
                            selectedText = arp.mode.displayName,
                            options = ArpMode.entries,
                            optionLabel = { it.displayName },
                            selectedOption = arp.mode,
                            onSelect = { m -> viewModel.updateArp { it.copy(mode = m) } },
                            testTag = "dropdown_arp_mode"
                        )
                    },
                    right = {
                        MaterialDropdownField(
                            label = "Step division",
                            selectedText = arp.division.label,
                            options = ArpDivision.entries,
                            optionLabel = { it.label },
                            selectedOption = arp.division,
                            onSelect = { d -> viewModel.updateArp { it.copy(division = d) } },
                            testTag = "dropdown_arp_div"
                        )
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider(
                            label = "Tempo (BPM)",
                            valueText = "${arp.bpm} BPM",
                            value = ((arp.bpm - 40f) / 200f).coerceIn(0f, 1f),
                            onValueChange = { v -> viewModel.updateArp { it.copy(bpm = (40f + v * 200f).roundToInt()) } }
                        )
                    },
                    right = {
                        NougatSlider(
                            label = "Gate length",
                            valueText = "${(arp.gate * 100).roundToInt()}%",
                            value = ((arp.gate - 0.2f) / 0.75f).coerceIn(0f, 1f),
                            onValueChange = { v -> viewModel.updateArp { it.copy(gate = 0.2f + v * 0.75f) } }
                        )
                    }
                )
                MaterialDropdownField(
                    label = "Octave range",
                    selectedText = "${arp.octaves} octave${if (arp.octaves > 1) "s" else ""}",
                    options = listOf(1, 2, 3),
                    optionLabel = { "$it octave${if (it > 1) "s" else ""}" },
                    selectedOption = arp.octaves,
                    onSelect = { o -> viewModel.updateArp { it.copy(octaves = o) } },
                    testTag = "dropdown_arp_octaves"
                )

                val metro = state.metronomeConfig
                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Metronome meter",
                            selectedText = when (metro.beatsPerBar) {
                                2 -> "2/4"
                                3 -> "3/4"
                                6 -> "6/8"
                                else -> "4/4"
                            },
                            options = listOf(2, 3, 4, 6),
                            optionLabel = { if (it == 6) "6/8" else "$it/4" },
                            selectedOption = metro.beatsPerBar,
                            onSelect = viewModel::setBeatsPerBar,
                            testTag = "dropdown_metro_meter"
                        )
                    },
                    right = {
                        NougatSlider(
                            label = "Metronome click volume",
                            valueText = "${(metro.volume * 100).roundToInt()}%",
                            value = metro.volume,
                            onValueChange = viewModel::setMetronomeVolume
                        )
                    }
                )

                TwoColumnRow(
                    left = {
                        NougatSlider(
                            label = "Slide pitch pull (0% = free)",
                            valueText = if (patch.magneticPull < 0.01f) "OFF" else "${(patch.magneticPull * 100).roundToInt()}%",
                            value = patch.magneticPull,
                            onValueChange = { v -> viewModel.updatePatch { it.copy(magneticPull = v) } }
                        )
                    },
                    right = {
                        NougatSlider(
                            label = "Glide / portamento",
                            valueText = "${patch.glideMs.roundToInt()} ms",
                            value = (patch.glideMs / 260f).coerceIn(0f, 1f),
                            onValueChange = { v -> viewModel.updatePatch { it.copy(glideMs = v * 260f) } }
                        )
                    }
                )
                NougatSlider(
                    label = "A4 tuning reference",
                    valueText = "${cfg.tuningA4Hz.roundToInt()} Hz",
                    value = ((cfg.tuningA4Hz - 415f) / 50f).coerceIn(0f, 1f),
                    onValueChange = { v ->
                        viewModel.updateScale { it.copy(tuningA4Hz = (415f + v * 50f).roundToInt().toFloat()) }
                    }
                )

                Divider(color = NougatDivider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))

                // === OSCILLATORS ===
                SectionHeader("Oscillators")
                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Oscillator 1 waveform",
                            selectedText = patch.osc1Wave.displayName,
                            options = Waveform.entries,
                            optionLabel = { it.displayName },
                            selectedOption = patch.osc1Wave,
                            onSelect = { w -> viewModel.updatePatch { it.copy(osc1Wave = w) } },
                            testTag = "dropdown_osc1"
                        )
                    },
                    right = {
                        MaterialDropdownField(
                            label = "Oscillator 2 waveform",
                            selectedText = patch.osc2Wave.displayName,
                            options = listOf(Waveform.SINE, Waveform.TRIANGLE, Waveform.SAW, Waveform.SQUARE),
                            optionLabel = { it.displayName },
                            selectedOption = patch.osc2Wave,
                            onSelect = { w -> viewModel.updatePatch { it.copy(osc2Wave = w) } },
                            testTag = "dropdown_osc2"
                        )
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("OSC 1 level", "${(patch.osc1Level * 100).roundToInt()}%", patch.osc1Level) { v ->
                            viewModel.updatePatch { it.copy(osc1Level = v) }
                        }
                    },
                    right = {
                        NougatSlider("OSC 2 level", "${(patch.osc2Level * 100).roundToInt()}%", patch.osc2Level) { v ->
                            viewModel.updatePatch { it.copy(osc2Level = v) }
                        }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider(
                            "OSC 2 semitones",
                            "${if (patch.osc2Semitones > 0) "+" else ""}${patch.osc2Semitones}",
                            (patch.osc2Semitones + 24) / 48f
                        ) { v -> viewModel.updatePatch { it.copy(osc2Semitones = (v * 48f - 24f).roundToInt()) } }
                    },
                    right = {
                        NougatSlider(
                            "OSC 2 detune",
                            "${if (patch.osc2FineCents > 0) "+" else ""}${patch.osc2FineCents.roundToInt()}¢",
                            (patch.osc2FineCents + 50f) / 100f
                        ) { v -> viewModel.updatePatch { it.copy(osc2FineCents = v * 100f - 50f) } }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("Sub oscillator", "${(patch.subLevel * 100).roundToInt()}%", patch.subLevel) { v ->
                            viewModel.updatePatch { it.copy(subLevel = v) }
                        }
                    },
                    right = {
                        NougatSlider("Noise", "${(patch.noiseLevel * 200).roundToInt()}%", (patch.noiseLevel / 0.5f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(noiseLevel = v * 0.5f) }
                        }
                    }
                )

                Divider(color = NougatDivider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))

                // === FILTER & ENVELOPE ===
                SectionHeader("Filter & Envelope")
                TwoColumnRow(
                    left = {
                        MaterialDropdownField(
                            label = "Filter mode",
                            selectedText = patch.filterMode.displayName,
                            options = FilterMode.entries,
                            optionLabel = { it.displayName },
                            selectedOption = patch.filterMode,
                            onSelect = { m -> viewModel.updatePatch { it.copy(filterMode = m) } },
                            testTag = "dropdown_filter_mode"
                        )
                    },
                    right = {
                        MaterialDropdownField(
                            label = "LFO shape",
                            selectedText = patch.lfoShape.displayName,
                            options = LfoShape.entries,
                            optionLabel = { it.displayName },
                            selectedOption = patch.lfoShape,
                            onSelect = { s -> viewModel.updatePatch { it.copy(lfoShape = s) } },
                            testTag = "dropdown_lfo_shape"
                        )
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider(
                            "Cutoff",
                            if (patch.filterCutoffHz >= 1000f) "${"%.1f".format(patch.filterCutoffHz / 1000f)} kHz" else "${patch.filterCutoffHz.roundToInt()} Hz",
                            hzToNorm(patch.filterCutoffHz)
                        ) { v -> viewModel.updatePatch { it.copy(filterCutoffHz = normToHz(v)) } }
                    },
                    right = {
                        NougatSlider("Resonance", "${(patch.filterResonance * 100).roundToInt()}%", patch.filterResonance) { v ->
                            viewModel.updatePatch { it.copy(filterResonance = v) }
                        }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("Drive", "${(patch.filterDrive * 100).roundToInt()}%", patch.filterDrive) { v ->
                            viewModel.updatePatch { it.copy(filterDrive = v) }
                        }
                    },
                    right = {
                        NougatSlider("Y-axis filter depth", "${(patch.yAxisCutoffDepth * 100).roundToInt()}%", patch.yAxisCutoffDepth) { v ->
                            viewModel.updatePatch { it.copy(yAxisCutoffDepth = v) }
                        }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("Attack", secLabel(patch.attackSec), (patch.attackSec / 1.5f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(attackSec = 0.003f + v * 1.497f) }
                        }
                    },
                    right = {
                        NougatSlider("Decay", secLabel(patch.decaySec), (patch.decaySec / 2.0f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(decaySec = 0.01f + v * 1.99f) }
                        }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("Sustain", "${(patch.sustainLevel * 100).roundToInt()}%", patch.sustainLevel) { v ->
                            viewModel.updatePatch { it.copy(sustainLevel = v) }
                        }
                    },
                    right = {
                        NougatSlider("Release", secLabel(patch.releaseSec), (patch.releaseSec / 2.5f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(releaseSec = 0.01f + v * 2.49f) }
                        }
                    }
                )

                Divider(color = NougatDivider, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))

                // === MODULATION & EFFECTS ===
                SectionHeader("Modulation & Effects")
                TwoColumnRow(
                    left = {
                        NougatSlider("LFO rate", "${"%.1f".format(patch.lfoRateHz)} Hz", (patch.lfoRateHz / 14f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(lfoRateHz = 0.1f + v * 13.9f) }
                        }
                    },
                    right = {
                        NougatSlider("Vibrato depth", "${patch.lfoPitchDepthCents.roundToInt()}¢", (patch.lfoPitchDepthCents / 60f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(lfoPitchDepthCents = v * 60f) }
                        }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("Delay time", "${patch.delayTimeMs.roundToInt()} ms", ((patch.delayTimeMs - 40f) / 860f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(delayTimeMs = 40f + v * 860f) }
                        }
                    },
                    right = {
                        NougatSlider("Delay mix", "${(patch.delayMix * 100).roundToInt()}%", (patch.delayMix / 0.7f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(delayMix = v * 0.7f) }
                        }
                    }
                )
                TwoColumnRow(
                    left = {
                        NougatSlider("Reverb size", "${(patch.reverbSize * 100).roundToInt()}%", patch.reverbSize) { v ->
                            viewModel.updatePatch { it.copy(reverbSize = v) }
                        }
                    },
                    right = {
                        NougatSlider("Reverb mix", "${(patch.reverbMix * 100).roundToInt()}%", (patch.reverbMix / 0.75f).coerceIn(0f, 1f)) { v ->
                            viewModel.updatePatch { it.copy(reverbMix = v * 0.75f) }
                        }
                    }
                )
                NougatSlider(
                    label = "Master volume",
                    valueText = "${(patch.masterGain * 100).roundToInt()}%",
                    value = patch.masterGain,
                    onValueChange = { v -> viewModel.updatePatch { it.copy(masterGain = v) } }
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            backgroundColor = NougatSurface,
            contentColor = TextPrimary,
            title = { Text(stringResource(R.string.label_save_patch), style = MaterialTheme.typography.h6) },
            text = {
                OutlinedTextField(
                    value = newPatchName,
                    onValueChange = { if (it.length <= 24) newPatchName = it },
                    label = { Text(stringResource(R.string.label_patch_name)) },
                    singleLine = true,
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = TealAccent,
                        unfocusedBorderColor = NougatDivider,
                        focusedLabelColor = TealAccent,
                        unfocusedLabelColor = TextSecondary,
                        cursorColor = TealAccent,
                        textColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentPatch(newPatchName)
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = TealAccent,
                        contentColor = Color.Black
                    )
                ) {
                    Text(stringResource(R.string.label_save).uppercase())
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.label_cancel).uppercase(), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.subtitle2.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            letterSpacing = 0.2.sp
        ),
        color = TealAccent,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun PreferenceNavRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.body1, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.caption, color = TextSecondary)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted
        )
    }
}

@Composable
private fun <T> MaterialDropdownField(
    label: String,
    selectedText: String,
    options: List<T>,
    optionLabel: (T) -> String,
    selectedOption: T,
    onSelect: (T) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.caption,
            color = TextSecondary,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                colors = ButtonDefaults.outlinedButtonColors(
                    backgroundColor = NougatSurface,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.body1,
                        color = TextPrimary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(NougatSurface)
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = optionLabel(option),
                                color = if (option == selectedOption) TealAccent else TextPrimary,
                                style = MaterialTheme.typography.body1
                            )
                            if (option == selectedOption) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = TealAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TwoColumnRow(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.weight(1f)) { left() }
        Box(modifier = Modifier.weight(1f)) { right() }
    }
}

@Composable
private fun NougatSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.body1, color = TextPrimary)
            Text(
                text = valueText,
                style = MaterialTheme.typography.caption.copy(
                    fontFamily = SystemMonoFamily,
                    fontSize = 12.sp
                ),
                color = TealAccent
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = TealAccent,
                activeTrackColor = TealAccent,
                inactiveTrackColor = Color(0x52FFFFFF)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
