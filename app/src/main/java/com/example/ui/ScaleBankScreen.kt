package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.ScrollableTabRow
import androidx.compose.material.Tab
import androidx.compose.material.TabRowDefaults
import androidx.compose.material.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.FLAT_NOTE_NAMES
import com.example.audio.PitchMath
import com.example.audio.ScaleDefinition
import com.example.audio.ScaleLibrary
import com.example.ui.theme.AmberMicrotonal
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.NougatSurface
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Pure Material 2 tabbed Scale Browser matching Sounds & Pads.
 * Features a root-key DropdownMenu (strictly flats) and ScrollableTabRow categories.
 */
@Composable
fun ScaleBankScreen(
    state: SynthUiState,
    viewModel: SynthViewModel
) {
    BackHandler { viewModel.showKeyboard() }

    val cfg = state.scaleConfig
    val categories = ScaleLibrary.CATEGORIES
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var rootMenuExpanded by remember { mutableStateOf(false) }

    val selectedCategory = categories[selectedTabIndex]
    val filtered = remember(selectedCategory) {
        if (selectedCategory == "All") ScaleLibrary.ALL
        else ScaleLibrary.ALL.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NougatBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Scales",
                    style = MaterialTheme.typography.h6,
                    color = TextPrimary
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = viewModel::showKeyboard,
                    modifier = Modifier.testTag("scales_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = TextPrimary
                    )
                }
            },
            actions = {
                // Material 2 Root Key DropdownMenu (Flats Only)
                Box {
                    TextButton(
                        onClick = { rootMenuExpanded = true },
                        modifier = Modifier.testTag("scales_root_dropdown_button")
                    ) {
                        Text(
                            text = "ROOT: ${cfg.rootFlatName}",
                            style = MaterialTheme.typography.button,
                            color = TealAccent
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose root key",
                            tint = TealAccent
                        )
                    }
                    DropdownMenu(
                        expanded = rootMenuExpanded,
                        onDismissRequest = { rootMenuExpanded = false },
                        modifier = Modifier.background(NougatSurface)
                    ) {
                        FLAT_NOTE_NAMES.forEachIndexed { idx, flatName ->
                            DropdownMenuItem(
                                onClick = {
                                    viewModel.updateScale { it.copy(rootPitchClass = idx) }
                                    rootMenuExpanded = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = flatName,
                                        color = if (cfg.rootPitchClass == idx) TealAccent else TextPrimary,
                                        style = MaterialTheme.typography.body1
                                    )
                                    if (cfg.rootPitchClass == idx) {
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
            },
            backgroundColor = NougatAppBar,
            elevation = 0.dp
        )

        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            backgroundColor = NougatAppBar,
            contentColor = TealAccent,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                TabRowDefaults.Indicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    height = 2.dp,
                    color = TealAccent
                )
            }
        ) {
            categories.forEachIndexed { idx, cat ->
                val isSelected = idx == selectedTabIndex
                Tab(
                    selected = isSelected,
                    onClick = { selectedTabIndex = idx },
                    text = {
                        Text(
                            text = cat.uppercase(),
                            style = MaterialTheme.typography.button.copy(fontSize = 12.sp),
                            color = if (isSelected) TealAccent else TextSecondary,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("scale_tab_${cat.lowercase()}")
                )
            }
        }
        Divider(color = NougatDivider, thickness = 1.dp)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.id }) { scale ->
                ScaleListRow(
                    scale = scale,
                    rootPitchClass = cfg.rootPitchClass,
                    baseOctave = cfg.baseOctave,
                    selected = scale.id == cfg.scaleId,
                    onSelect = {
                        viewModel.updateScale { it.copy(scaleId = scale.id) }
                        viewModel.showKeyboard()
                    }
                )
                Divider(color = NougatDivider, thickness = 0.8.dp)
            }
        }
    }
}

@Composable
private fun ScaleListRow(
    scale: ScaleDefinition,
    rootPitchClass: Int,
    baseOctave: Int,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val isMicro = scale.category == "Microtonal"
    val accent = if (isMicro) AmberMicrotonal else TealAccent
    val notesPreview = remember(scale.id, rootPitchClass, baseOctave) {
        PitchMath.mapScaleToRibbon(
            minMidi = ((baseOctave + 1) * 12 + rootPitchClass).toFloat(),
            spanOctaves = 0.999f,
            rootPitchClass = rootPitchClass,
            scale = scale
        ).joinToString("  ·  ") { it.flatLabel }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) Color(0xFF3A4443) else NougatBackground)
            .clickable { onSelect() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("scale_row_${scale.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = scale.name,
                    style = MaterialTheme.typography.subtitle1.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp
                    ),
                    color = if (selected) accent else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = scale.category.uppercase(),
                    style = MaterialTheme.typography.caption.copy(fontSize = 10.sp),
                    color = if (isMicro) AmberMicrotonal else TextSecondary
                )
            }
            Text(
                text = notesPreview,
                style = MaterialTheme.typography.caption.copy(
                    fontFamily = SystemMonoFamily,
                    fontSize = 11.sp
                ),
                color = if (selected) accent.copy(alpha = 0.9f) else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
