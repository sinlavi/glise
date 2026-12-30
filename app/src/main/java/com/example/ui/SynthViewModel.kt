package com.example.ui

import android.app.Application
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ActivePitchInfo
import com.example.audio.ArpConfig
import com.example.audio.Arpeggiator
import com.example.audio.FactoryPresets
import com.example.audio.KeyLabelMode
import com.example.audio.MetronomeConfig
import com.example.audio.RecordingInfo
import com.example.audio.ScaleConfig
import com.example.audio.SynthEngine
import com.example.audio.SynthPatch
import com.example.audio.WavRecorder
import com.example.data.PresetRepository
import com.example.data.SessionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AppScreen { KEYBOARD, SOUNDS, SCALES, RECORDINGS, SETTINGS }

enum class PlayMode(val label: String) {
    KEYS("KEYS"),
    SLIDE("SLIDE")
}

data class SynthUiState(
    val screen: AppScreen = AppScreen.KEYBOARD,
    val playMode: PlayMode = PlayMode.KEYS,
    val keyLabelMode: KeyLabelMode = KeyLabelMode.FULL,
    val topBarVisible: Boolean = true,
    val showExprStrips: Boolean = true,
    val pitchBendRange: Float = 2f,
    val modWheelValue: Float = 0f,
    val arpConfig: ArpConfig = ArpConfig(),
    val metronomeConfig: MetronomeConfig = MetronomeConfig(),
    val currentBeat: Int = -1,
    val patch: SynthPatch = FactoryPresets.ALL.first(),
    val scaleConfig: ScaleConfig = ScaleConfig(),
    val holdMode: Boolean = false,
    val userPresets: List<SynthPatch> = emptyList(),
    val factoryPresets: List<SynthPatch> = FactoryPresets.ALL,
    val activeVoices: List<ActivePitchInfo> = emptyList(),
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordings: List<RecordingInfo> = emptyList(),
    val playingRecordingPath: String? = null
)

class SynthViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val MIN_OCTAVE = 1.0f
        const val MAX_OCTAVE_TOP = 7.0f
        const val MIN_SPAN_OCTAVES = 0.75f
        const val MAX_SPAN_OCTAVES = 4.0f
    }

    val engine = SynthEngine()
    private val presetRepo = PresetRepository(application)
    private val sessionPrefs = SessionPreferences(application)
    private val wavRecorder = WavRecorder(application)
    private val arpeggiator = Arpeggiator(engine, viewModelScope)
    private var mediaPlayer: MediaPlayer? = null
    private var metroJob: Job? = null
    private val tapTimestamps = ArrayDeque<Long>()

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<SynthUiState> = _uiState.asStateFlow()

    private fun buildInitialState(): SynthUiState {
        val userPresets = presetRepo.loadUserPresets()
        val saved = sessionPrefs.load()
        val restoredPatch = (userPresets + FactoryPresets.ALL)
            .firstOrNull { it.id == saved.lastPatchId }
            ?: FactoryPresets.ALL.first()
        return SynthUiState(
            playMode = saved.playMode,
            keyLabelMode = saved.keyLabelMode,
            showExprStrips = saved.showExprStrips,
            pitchBendRange = saved.pitchBendRange,
            arpConfig = saved.arpConfig,
            metronomeConfig = saved.metronomeConfig,
            patch = restoredPatch,
            scaleConfig = saved.scaleConfig,
            userPresets = userPresets,
            recordings = wavRecorder.listRecordings()
        )
    }

    init {
        val init = _uiState.value
        engine.wavRecorder = wavRecorder
        engine.updatePatch(init.patch)
        engine.updateTuningA4(init.scaleConfig.tuningA4Hz)
        engine.setPitchBendRange(init.pitchBendRange)
        engine.setMetronomeVolume(init.metronomeConfig.volume)
        arpeggiator.updateConfig(init.arpConfig)

        viewModelScope.launch {
            while (isActive) {
                val voices = engine.getActiveVoiceSnapshots()
                val rec = wavRecorder.isRecording
                val elapsed = if (rec) wavRecorder.elapsedMs else 0L
                val cur = _uiState.value
                if (voices != cur.activeVoices || rec != cur.isRecording || (rec && elapsed != cur.recordingElapsedMs)) {
                    _uiState.update {
                        it.copy(
                            activeVoices = voices,
                            isRecording = rec,
                            recordingElapsedMs = elapsed
                        )
                    }
                }
                delay(32)
            }
        }
    }

    fun startAudio() = engine.start()

    fun stopAudio() {
        stopMetronomeLoop()
        arpeggiator.clearHeldKeys()
        if (wavRecorder.isRecording) {
            stopRecording()
        }
        engine.stop()
    }

    fun toggleTopBar() {
        _uiState.update { it.copy(topBarVisible = !it.topBarVisible) }
    }

    fun setTopBarVisible(visible: Boolean) {
        _uiState.update { it.copy(topBarVisible = visible) }
    }

    fun showKeyboard() {
        _uiState.update { it.copy(screen = AppScreen.KEYBOARD) }
    }

    fun openSounds() {
        _uiState.update { it.copy(screen = AppScreen.SOUNDS) }
    }

    fun openScales() {
        _uiState.update { it.copy(screen = AppScreen.SCALES) }
    }

    fun openRecordings() {
        _uiState.update {
            it.copy(
                screen = AppScreen.RECORDINGS,
                recordings = wavRecorder.listRecordings()
            )
        }
    }

    fun openSettings() {
        _uiState.update { it.copy(screen = AppScreen.SETTINGS) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(screen = AppScreen.KEYBOARD) }
    }

    fun togglePlayMode() {
        engine.panic()
        arpeggiator.clearHeldKeys()
        _uiState.update { state ->
            val next = if (state.playMode == PlayMode.KEYS) PlayMode.SLIDE else PlayMode.KEYS
            sessionPrefs.savePlayMode(next)
            state.copy(playMode = next, activeVoices = emptyList())
        }
    }

    fun setPlayMode(mode: PlayMode) {
        if (_uiState.value.playMode == mode) return
        engine.panic()
        arpeggiator.clearHeldKeys()
        sessionPrefs.savePlayMode(mode)
        _uiState.update { it.copy(playMode = mode, activeVoices = emptyList()) }
    }

    fun setKeyLabelMode(mode: KeyLabelMode) {
        sessionPrefs.saveKeyLabelMode(mode)
        _uiState.update { it.copy(keyLabelMode = mode) }
    }

    fun setShowExprStrips(show: Boolean) {
        sessionPrefs.saveShowExprStrips(show)
        if (!show) {
            engine.setPitchBend(0f)
            engine.setModWheel(0f)
        }
        _uiState.update {
            it.copy(
                showExprStrips = show,
                modWheelValue = if (show) it.modWheelValue else 0f
            )
        }
    }

    fun setPitchBendRange(semitones: Float) {
        val clamped = semitones.coerceIn(1f, 24f)
        engine.setPitchBendRange(clamped)
        sessionPrefs.savePitchBendRange(clamped)
        _uiState.update { it.copy(pitchBendRange = clamped) }
    }

    fun setPitchBend(norm: Float) {
        engine.setPitchBend(norm)
    }

    fun setModWheel(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        engine.setModWheel(clamped)
        _uiState.update { it.copy(modWheelValue = clamped) }
    }

    fun toggleArp() {
        updateArp { it.copy(enabled = !it.enabled) }
    }

    fun setBpm(bpm: Int) {
        updateArp { it.copy(bpm = bpm.coerceIn(40, 240)) }
    }

    fun tapTempo() {
        val now = System.currentTimeMillis()
        val last = tapTimestamps.lastOrNull()
        if (last != null && now - last > 2000L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        while (tapTimestamps.size > 5) {
            tapTimestamps.removeFirst()
        }
        if (tapTimestamps.size >= 2) {
            val intervals = tapTimestamps.zipWithNext { a, b -> (b - a).toFloat() }
            val avgMs = intervals.average().toFloat()
            if (avgMs > 1f) {
                val bpm = (60_000f / avgMs).roundToInt().coerceIn(40, 240)
                setBpm(bpm)
            }
        }
    }

    fun toggleMetronome() {
        val nextEnabled = !_uiState.value.metronomeConfig.enabled
        _uiState.update { state ->
            state.copy(
                metronomeConfig = state.metronomeConfig.copy(enabled = nextEnabled),
                currentBeat = if (nextEnabled) 0 else -1
            )
        }
        if (nextEnabled) {
            startMetronomeLoop()
        } else {
            stopMetronomeLoop()
        }
    }

    fun setBeatsPerBar(beats: Int) {
        val clamped = beats.coerceIn(2, 6)
        _uiState.update { state ->
            val updated = state.metronomeConfig.copy(beatsPerBar = clamped)
            sessionPrefs.saveMetronomeConfig(updated)
            state.copy(metronomeConfig = updated)
        }
    }

    fun setMetronomeVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        engine.setMetronomeVolume(clamped)
        _uiState.update { state ->
            val updated = state.metronomeConfig.copy(volume = clamped)
            sessionPrefs.saveMetronomeConfig(updated)
            state.copy(metronomeConfig = updated)
        }
    }

    private fun startMetronomeLoop() {
        metroJob?.cancel()
        metroJob = viewModelScope.launch(Dispatchers.Default) {
            var beat = 0
            while (isActive && _uiState.value.metronomeConfig.enabled) {
                val cur = _uiState.value
                val beatsPerBar = cur.metronomeConfig.beatsPerBar.coerceIn(2, 6)
                val bpm = cur.arpConfig.bpm.coerceIn(40, 240)
                val beatIndex = beat % beatsPerBar
                engine.triggerMetronomeClick(accent = beatIndex == 0)
                _uiState.update { it.copy(currentBeat = beatIndex) }
                beat = (beatIndex + 1) % beatsPerBar
                val intervalMs = (60_000f / bpm).toLong().coerceIn(250L, 1500L)
                delay(intervalMs)
            }
            _uiState.update { it.copy(currentBeat = -1) }
        }
    }

    private fun stopMetronomeLoop() {
        metroJob?.cancel()
        metroJob = null
        _uiState.update {
            it.copy(
                metronomeConfig = it.metronomeConfig.copy(enabled = false),
                currentBeat = -1
            )
        }
    }

    fun updateArp(transform: (ArpConfig) -> ArpConfig) {
        _uiState.update { state ->
            val raw = transform(state.arpConfig)
            val updated = raw.copy(
                bpm = raw.bpm.coerceIn(40, 240),
                octaves = raw.octaves.coerceIn(1, 3),
                gate = raw.gate.coerceIn(0.2f, 0.95f)
            )
            arpeggiator.updateConfig(updated)
            sessionPrefs.saveArpConfig(updated)
            state.copy(arpConfig = updated)
        }
    }

    fun toggleRecording() {
        if (wavRecorder.isRecording) {
            stopRecording()
        } else {
            stopPlayback()
            wavRecorder.start()
            _uiState.update { it.copy(isRecording = true, recordingElapsedMs = 0L) }
        }
    }

    private fun stopRecording() {
        wavRecorder.stop()
        val updatedList = wavRecorder.listRecordings()
        _uiState.update {
            it.copy(
                isRecording = false,
                recordingElapsedMs = 0L,
                recordings = updatedList
            )
        }
    }

    fun togglePlayRecording(path: String) {
        if (_uiState.value.playingRecordingPath == path) {
            stopPlayback()
            return
        }
        stopPlayback()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _uiState.update { it.copy(playingRecordingPath = path) }
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: IllegalStateException) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
        }
        if (_uiState.value.playingRecordingPath != null) {
            _uiState.update { it.copy(playingRecordingPath = null) }
        }
    }

    fun deleteRecording(path: String) {
        if (_uiState.value.playingRecordingPath == path) {
            stopPlayback()
        }
        val updated = wavRecorder.deleteRecording(path)
        _uiState.update { it.copy(recordings = updated) }
    }

    fun updatePatch(transform: (SynthPatch) -> SynthPatch) {
        _uiState.update { state ->
            val updated = transform(state.patch)
            engine.updatePatch(updated)
            state.copy(patch = updated)
        }
    }

    fun updateScale(transform: (ScaleConfig) -> ScaleConfig) {
        _uiState.update { state ->
            val raw = transform(state.scaleConfig)
            val clampedSpan = raw.spanOctaves.coerceIn(MIN_SPAN_OCTAVES, MAX_SPAN_OCTAVES)
            val maxStart = (MAX_OCTAVE_TOP - clampedSpan).coerceAtLeast(MIN_OCTAVE)
            val clampedScroll = raw.scrollOctave.coerceIn(MIN_OCTAVE, maxStart)
            val updated = raw.copy(
                spanOctaves = clampedSpan,
                scrollOctave = clampedScroll,
                baseOctave = clampedScroll.roundToInt()
            )
            engine.updateTuningA4(updated.tuningA4Hz)
            sessionPrefs.saveScaleConfig(updated)
            state.copy(scaleConfig = updated)
        }
    }

    /**
     * Smooth pinch-to-zoom resizing of visible octave span while keeping [anchorNormalizedX] centered.
     */
    fun zoomByFactor(scaleFactor: Float, anchorNormalizedX: Float = 0.5f) {
        if (scaleFactor <= 0.01f) return
        _uiState.update { state ->
            val cfg = state.scaleConfig
            val anchorOctave = cfg.scrollOctave + cfg.spanOctaves * anchorNormalizedX
            val newSpan = (cfg.spanOctaves / scaleFactor).coerceIn(MIN_SPAN_OCTAVES, MAX_SPAN_OCTAVES)
            val maxStart = (MAX_OCTAVE_TOP - newSpan).coerceAtLeast(MIN_OCTAVE)
            val newScroll = (anchorOctave - newSpan * anchorNormalizedX).coerceIn(MIN_OCTAVE, maxStart)
            val updated = cfg.copy(
                spanOctaves = newSpan,
                scrollOctave = newScroll,
                baseOctave = newScroll.roundToInt()
            )
            sessionPrefs.saveScaleConfig(updated)
            state.copy(scaleConfig = updated)
        }
    }

    fun setScrollOctave(octave: Float) {
        updateScale { it.copy(scrollOctave = octave) }
    }

    fun shiftOctave(delta: Int) {
        updateScale { it.copy(scrollOctave = (it.scrollOctave + delta).roundToInt().toFloat()) }
    }

    fun toggleHold() {
        _uiState.update { state ->
            val next = !state.holdMode
            engine.setHoldMode(next)
            arpeggiator.setHoldMode(next)
            state.copy(holdMode = next)
        }
    }

    fun panic() {
        arpeggiator.clearHeldKeys()
        arpeggiator.setHoldMode(false)
        engine.panic()
        engine.setHoldMode(false)
        _uiState.update { it.copy(holdMode = false, activeVoices = emptyList()) }
    }

    fun loadPreset(patch: SynthPatch) {
        engine.updatePatch(patch)
        sessionPrefs.savePatchId(patch.id)
        _uiState.update { it.copy(patch = patch) }
    }

    fun saveCurrentPatch(name: String) {
        val current = _uiState.value.patch
        val updatedList = presetRepo.saveUserPreset(name, current)
        val newlySaved = updatedList.firstOrNull() ?: current
        sessionPrefs.savePatchId(newlySaved.id)
        _uiState.update { it.copy(userPresets = updatedList, patch = newlySaved) }
    }

    fun deleteUserPreset(id: String) {
        val updated = presetRepo.deleteUserPreset(id)
        _uiState.update { it.copy(userPresets = updated) }
    }

    fun onNoteDown(pointerId: Int, midi: Float, normalizedY: Float, ribbonIndex: Int) {
        if (_uiState.value.arpConfig.enabled) {
            arpeggiator.noteDown(pointerId, midi, normalizedY, ribbonIndex)
        } else {
            engine.noteOn(pointerId, midi, normalizedY, ribbonIndex)
        }
    }

    fun onNoteSlide(pointerId: Int, midi: Float, normalizedY: Float) {
        if (_uiState.value.arpConfig.enabled) {
            arpeggiator.noteSlide(pointerId, midi, normalizedY)
        } else {
            engine.noteSlide(pointerId, midi, normalizedY)
        }
    }

    fun onNoteUp(pointerId: Int) {
        if (_uiState.value.arpConfig.enabled) {
            arpeggiator.noteUp(pointerId)
        } else {
            engine.noteOff(pointerId)
        }
    }

    override fun onCleared() {
        stopMetronomeLoop()
        arpeggiator.stop()
        if (wavRecorder.isRecording) {
            wavRecorder.stop()
        }
        stopPlayback()
        engine.stop()
        super.onCleared()
    }
}
