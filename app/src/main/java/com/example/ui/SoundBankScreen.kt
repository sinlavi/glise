package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.ScrollableTabRow
import androidx.compose.material.Tab
import androidx.compose.material.TabRowDefaults
import androidx.compose.material.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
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
import com.example.audio.FactoryPresets
import com.example.audio.SynthPatch
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.NougatSurface
import com.example.ui.theme.RedError
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Pure Material 2 tabbed Sounds & Pads Browser.
 */
@Composable
fun SoundBankScreen(
    state: SynthUiState,
    viewModel: SynthViewModel
) {
    BackHandler { viewModel.showKeyboard() }

    val categories = remember(state.userPresets.size) {
        if (state.userPresets.isNotEmpty()) FactoryPresets.CATEGORIES + "Saved"
        else FactoryPresets.CATEGORIES
    }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val safeTabIndex = selectedTabIndex.coerceIn(0, categories.lastIndex)
    val selectedCategory = categories[safeTabIndex]

    var showSaveDialog by remember { mutableStateOf(false) }
    var newPatchName by remember { mutableStateOf("") }

    val allPresets = remember(state.userPresets, state.factoryPresets) {
        state.userPresets + state.factoryPresets
    }
    val filtered = remember(allPresets, selectedCategory) {
        when (selectedCategory) {
            "All" -> allPresets
            "Saved" -> allPresets.filter { !it.isFactory }
            else -> allPresets.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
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
                    text = "Sounds & Pads",
                    style = MaterialTheme.typography.h6,
                    color = TextPrimary
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = viewModel::showKeyboard,
                    modifier = Modifier.testTag("sounds_back_button")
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
                        newPatchName = "${state.patch.name} Custom"
                        showSaveDialog = true
                    },
                    modifier = Modifier.testTag("sounds_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = TealAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SAVE",
                        style = MaterialTheme.typography.button,
                        color = TealAccent
                    )
                }
            },
            backgroundColor = NougatAppBar,
            elevation = 0.dp
        )

        // Authentic Material 2 ScrollableTabRow
        ScrollableTabRow(
            selectedTabIndex = safeTabIndex,
            backgroundColor = NougatAppBar,
            contentColor = TealAccent,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                if (safeTabIndex < tabPositions.size) {
                    TabRowDefaults.Indicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[safeTabIndex]),
                        height = 2.dp,
                        color = TealAccent
                    )
                }
            }
        ) {
            categories.forEachIndexed { idx, cat ->
                val isSelected = idx == safeTabIndex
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
                    modifier = Modifier.testTag("sound_tab_${cat.lowercase()}")
                )
            }
        }
        Divider(color = NougatDivider, thickness = 1.dp)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.id }) { patch ->
                SoundListRow(
                    patch = patch,
                    selected = patch.id == state.patch.id,
                    onSelect = {
                        viewModel.loadPreset(patch)
                        viewModel.showKeyboard()
                    },
                    onDelete = if (!patch.isFactory) {
                        { viewModel.deleteUserPreset(patch.id) }
                    } else null
                )
                Divider(color = NougatDivider, thickness = 0.8.dp)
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
private fun SoundListRow(
    patch: SynthPatch,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) Color(0xFF3A4443) else NougatBackground)
            .clickable { onSelect() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("sound_row_${patch.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = patch.name,
                    style = MaterialTheme.typography.subtitle1.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp
                    ),
                    color = if (selected) TealAccent else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = patch.category.uppercase(),
                    style = MaterialTheme.typography.caption.copy(fontSize = 10.sp),
                    color = if (selected) TealAccent else TextSecondary
                )
            }
            Text(
                text = "${patch.osc1Wave.label} + ${patch.osc2Wave.label}  ·  ${patch.filterMode.label} ${patch.filterCutoffHz.toInt()} Hz  ·  ATK ${(patch.attackSec * 1000).toInt()} ms  ·  RVB ${(patch.reverbMix * 100).toInt()}%",
                style = MaterialTheme.typography.caption.copy(
                    fontFamily = SystemMonoFamily,
                    fontSize = 10.5.sp
                ),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = TealAccent,
                modifier = Modifier.size(20.dp)
            )
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_preset),
                    tint = RedError,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
