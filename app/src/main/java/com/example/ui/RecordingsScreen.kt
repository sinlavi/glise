package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.audio.RecordingInfo
import com.example.ui.theme.NougatAppBar
import com.example.ui.theme.NougatBackground
import com.example.ui.theme.NougatDivider
import com.example.ui.theme.RedError
import com.example.ui.theme.SystemMonoFamily
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}

private fun formatSize(bytes: Long): String {
    val kb = bytes / 1024f
    return if (kb >= 1024f) "${"%.1f".format(kb / 1024f)} MB" else "${kb.toInt()} KB"
}

/**
 * Pure Material 2 / Android 7 dark screen for managing, playing, sharing, and deleting WAV recordings.
 */
@Composable
fun RecordingsScreen(
    state: SynthUiState,
    viewModel: SynthViewModel
) {
    BackHandler { viewModel.showKeyboard() }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NougatBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Recordings (${state.recordings.size})",
                    style = MaterialTheme.typography.h6,
                    color = TextPrimary
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = viewModel::showKeyboard,
                    modifier = Modifier.testTag("recordings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to keyboard",
                        tint = TextPrimary
                    )
                }
            },
            actions = {
                TextButton(
                    onClick = viewModel::toggleRecording,
                    modifier = Modifier.testTag("recordings_record_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(RedError)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isRecording) "STOP ${formatDuration(state.recordingElapsedMs)}" else "RECORD",
                        style = MaterialTheme.typography.button,
                        color = if (state.isRecording) RedError else TextPrimary
                    )
                }
            },
            backgroundColor = NougatAppBar,
            contentColor = TextPrimary,
            elevation = 4.dp
        )

        if (state.recordings.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No WAV recordings yet",
                        style = MaterialTheme.typography.subtitle1,
                        color = TextSecondary
                    )
                    Text(
                        text = "Tap REC on the keyboard bar to capture live stereo PCM audio.",
                        style = MaterialTheme.typography.caption,
                        color = TextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(state.recordings, key = { it.path }) { rec ->
                    RecordingRow(
                        info = rec,
                        isPlaying = state.playingRecordingPath == rec.path,
                        onPlayToggle = { viewModel.togglePlayRecording(rec.path) },
                        onShare = {
                            val file = File(rec.path)
                            if (file.exists()) {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "audio/wav"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share WAV Recording"))
                                }
                            }
                        },
                        onDelete = { viewModel.deleteRecording(rec.path) }
                    )
                    Divider(color = NougatDivider, thickness = 1.dp)
                }
            }
        }
    }
}

@Composable
private fun RecordingRow(
    info: RecordingInfo,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val dateText = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(info.timestampMs))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPlayToggle,
            modifier = Modifier.testTag("recording_play_${info.fileName}")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Stop playback" else "Play recording",
                tint = if (isPlaying) TealAccent else TextPrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                text = info.fileName,
                style = MaterialTheme.typography.body1.copy(
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp
                ),
                color = if (isPlaying) TealAccent else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatDuration(info.durationMs)}  ·  ${formatSize(info.sizeBytes)}  ·  $dateText",
                style = MaterialTheme.typography.caption.copy(fontFamily = SystemMonoFamily),
                color = TextSecondary
            )
        }

        IconButton(
            onClick = onShare,
            modifier = Modifier.testTag("recording_share_${info.fileName}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Share WAV file",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("recording_delete_${info.fileName}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Delete recording",
                tint = RedError,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
