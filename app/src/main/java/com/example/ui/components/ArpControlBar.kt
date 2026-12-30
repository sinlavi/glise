package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ArpConfig
import com.example.audio.ArpDivision
import com.example.audio.ArpMode
import com.example.ui.theme.NougatBarDark
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.NougatSurface
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Slim flat Material 2 arpeggiator strip shown directly below the octave scroll bar when ARP is active.
 */
@Composable
fun ArpControlBar(
    config: ArpConfig,
    onUpdate: ((ArpConfig) -> ArpConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var modeExpanded by remember { mutableStateOf(false) }
    var divExpanded by remember { mutableStateOf(false) }

    Surface(
        color = NougatBarDark,
        elevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        ColumnLikeRow(
            content = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "ARP",
                        style = MaterialTheme.typography.caption.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = TealAccent,
                        modifier = Modifier.padding(end = 2.dp)
                    )

                    // BPM stepper
                    IconButton(
                        onClick = { onUpdate { it.copy(bpm = (it.bpm - 5).coerceAtLeast(40)) } },
                        modifier = Modifier.testTag("arp_bpm_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease BPM",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "${config.bpm} BPM",
                        style = MaterialTheme.typography.caption.copy(
                            fontFamily = SystemMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = { onUpdate { it.copy(bpm = (it.bpm + 5).coerceAtMost(240)) } },
                        modifier = Modifier.testTag("arp_bpm_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase BPM",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Mode dropdown
                    Box {
                        TextButton(
                            onClick = { modeExpanded = true },
                            modifier = Modifier.testTag("arp_mode_button")
                        ) {
                            Text(
                                text = config.mode.label,
                                style = MaterialTheme.typography.button.copy(fontSize = 11.sp),
                                color = TealAccent
                            )
                        }
                        DropdownMenu(
                            expanded = modeExpanded,
                            onDismissRequest = { modeExpanded = false },
                            modifier = Modifier.background(NougatSurface)
                        ) {
                            ArpMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    onClick = {
                                        onUpdate { it.copy(mode = m) }
                                        modeExpanded = false
                                    }
                                ) {
                                    Text(
                                        text = m.displayName,
                                        color = if (m == config.mode) TealAccent else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Division dropdown
                    Box {
                        TextButton(
                            onClick = { divExpanded = true },
                            modifier = Modifier.testTag("arp_div_button")
                        ) {
                            Text(
                                text = config.division.label,
                                style = MaterialTheme.typography.button.copy(
                                    fontFamily = SystemMonoFamily,
                                    fontSize = 11.sp
                                ),
                                color = TealAccent
                            )
                        }
                        DropdownMenu(
                            expanded = divExpanded,
                            onDismissRequest = { divExpanded = false },
                            modifier = Modifier.background(NougatSurface)
                        ) {
                            ArpDivision.entries.forEach { d ->
                                DropdownMenuItem(
                                    onClick = {
                                        onUpdate { it.copy(division = d) }
                                        divExpanded = false
                                    }
                                ) {
                                    Text(
                                        text = d.label,
                                        color = if (d == config.division) TealAccent else TextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Octaves cycle
                    TextButton(
                        onClick = {
                            onUpdate { it.copy(octaves = if (it.octaves >= 3) 1 else it.octaves + 1) }
                        },
                        modifier = Modifier.testTag("arp_oct_button")
                    ) {
                        Text(
                            text = "${config.octaves} OCT",
                            style = MaterialTheme.typography.button.copy(fontSize = 10.5.sp),
                            color = TextPrimary
                        )
                    }

                    // Gate cycle
                    TextButton(
                        onClick = {
                            onUpdate {
                                val next = when {
                                    it.gate < 0.35f -> 0.5f
                                    it.gate < 0.65f -> 0.75f
                                    it.gate < 0.85f -> 0.92f
                                    else -> 0.25f
                                }
                                it.copy(gate = next)
                            }
                        },
                        modifier = Modifier.testTag("arp_gate_button")
                    ) {
                        Text(
                            text = "G ${(config.gate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.button.copy(
                                fontFamily = SystemMonoFamily,
                                fontSize = 10.5.sp
                            ),
                            color = TextMuted
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun ColumnLikeRow(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column {
        content()
        Divider(color = NougatDivider, thickness = 1.dp)
    }
}
