package com.example.data

import android.content.Context
import com.example.audio.ArpConfig
import com.example.audio.ArpDivision
import com.example.audio.ArpMode
import com.example.audio.KeyLabelMode
import com.example.audio.MetronomeConfig
import com.example.audio.ScaleConfig
import com.example.ui.PlayMode

data class SavedSession(
    val lastPatchId: String = "warm_juno",
    val scaleConfig: ScaleConfig = ScaleConfig(),
    val playMode: PlayMode = PlayMode.KEYS,
    val keyLabelMode: KeyLabelMode = KeyLabelMode.FULL,
    val showExprStrips: Boolean = true,
    val pitchBendRange: Float = 2f,
    val arpConfig: ArpConfig = ArpConfig(),
    val metronomeConfig: MetronomeConfig = MetronomeConfig()
)

/**
 * Lightweight SharedPreferences persistence for the last active sound, scale,
 * zoom level, keyboard mode, expression strips, and arpeggiator settings.
 */
class SessionPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("glidesynth_session", Context.MODE_PRIVATE)

    fun load(): SavedSession {
        val defaultScale = ScaleConfig()
        val scaleConfig = ScaleConfig(
            rootPitchClass = prefs.getInt(KEY_ROOT_PC, defaultScale.rootPitchClass).coerceIn(0, 11),
            scaleId = prefs.getString(KEY_SCALE_ID, defaultScale.scaleId) ?: defaultScale.scaleId,
            baseOctave = prefs.getInt(KEY_BASE_OCT, defaultScale.baseOctave).coerceIn(1, 6),
            scrollOctave = prefs.getFloat(KEY_SCROLL_OCT, defaultScale.scrollOctave).coerceIn(1f, 6.25f),
            spanOctaves = prefs.getFloat(KEY_SPAN_OCT, defaultScale.spanOctaves).coerceIn(0.75f, 4.0f),
            dualRibbon = prefs.getBoolean(KEY_DUAL_RIBBON, defaultScale.dualRibbon),
            tuningA4Hz = prefs.getFloat(KEY_TUNING_A4, defaultScale.tuningA4Hz).coerceIn(415f, 465f)
        )

        val playModeName = prefs.getString(KEY_PLAY_MODE, PlayMode.KEYS.name)
        val playMode = runCatching { PlayMode.valueOf(playModeName ?: "") }.getOrDefault(PlayMode.KEYS)

        val labelModeName = prefs.getString(KEY_LABEL_MODE, KeyLabelMode.FULL.name)
        val keyLabelMode = runCatching { KeyLabelMode.valueOf(labelModeName ?: "") }.getOrDefault(KeyLabelMode.FULL)

        val arpModeName = prefs.getString(KEY_ARP_MODE, ArpMode.UP.name)
        val arpMode = runCatching { ArpMode.valueOf(arpModeName ?: "") }.getOrDefault(ArpMode.UP)

        val arpDivName = prefs.getString(KEY_ARP_DIV, ArpDivision.EIGHTH.name)
        val arpDiv = runCatching { ArpDivision.valueOf(arpDivName ?: "") }.getOrDefault(ArpDivision.EIGHTH)

        val arpConfig = ArpConfig(
            enabled = prefs.getBoolean(KEY_ARP_ENABLED, false),
            bpm = prefs.getInt(KEY_ARP_BPM, 120).coerceIn(40, 240),
            mode = arpMode,
            division = arpDiv,
            octaves = prefs.getInt(KEY_ARP_OCTAVES, 1).coerceIn(1, 3),
            gate = prefs.getFloat(KEY_ARP_GATE, 0.6f).coerceIn(0.2f, 0.95f)
        )

        val metronomeConfig = MetronomeConfig(
            enabled = false, // never click unexpectedly on cold launch
            beatsPerBar = prefs.getInt(KEY_METRO_BEATS, 4).coerceIn(2, 6),
            volume = prefs.getFloat(KEY_METRO_VOL, 0.7f).coerceIn(0f, 1f)
        )

        return SavedSession(
            lastPatchId = prefs.getString(KEY_PATCH_ID, "") ?: "",
            scaleConfig = scaleConfig,
            playMode = playMode,
            keyLabelMode = keyLabelMode,
            showExprStrips = prefs.getBoolean(KEY_SHOW_STRIPS, true),
            pitchBendRange = prefs.getFloat(KEY_PB_RANGE, 2f).coerceIn(1f, 24f),
            arpConfig = arpConfig,
            metronomeConfig = metronomeConfig
        )
    }

    fun savePatchId(patchId: String) {
        prefs.edit().putString(KEY_PATCH_ID, patchId).apply()
    }

    fun saveScaleConfig(cfg: ScaleConfig) {
        prefs.edit()
            .putInt(KEY_ROOT_PC, cfg.rootPitchClass)
            .putString(KEY_SCALE_ID, cfg.scaleId)
            .putInt(KEY_BASE_OCT, cfg.baseOctave)
            .putFloat(KEY_SCROLL_OCT, cfg.scrollOctave)
            .putFloat(KEY_SPAN_OCT, cfg.spanOctaves)
            .putBoolean(KEY_DUAL_RIBBON, cfg.dualRibbon)
            .putFloat(KEY_TUNING_A4, cfg.tuningA4Hz)
            .apply()
    }

    fun savePlayMode(mode: PlayMode) {
        prefs.edit().putString(KEY_PLAY_MODE, mode.name).apply()
    }

    fun saveKeyLabelMode(mode: KeyLabelMode) {
        prefs.edit().putString(KEY_LABEL_MODE, mode.name).apply()
    }

    fun saveShowExprStrips(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_STRIPS, show).apply()
    }

    fun savePitchBendRange(range: Float) {
        prefs.edit().putFloat(KEY_PB_RANGE, range).apply()
    }

    fun saveArpConfig(arp: ArpConfig) {
        prefs.edit()
            .putBoolean(KEY_ARP_ENABLED, arp.enabled)
            .putInt(KEY_ARP_BPM, arp.bpm)
            .putString(KEY_ARP_MODE, arp.mode.name)
            .putString(KEY_ARP_DIV, arp.division.name)
            .putInt(KEY_ARP_OCTAVES, arp.octaves)
            .putFloat(KEY_ARP_GATE, arp.gate)
            .apply()
    }

    fun saveMetronomeConfig(metro: MetronomeConfig) {
        prefs.edit()
            .putInt(KEY_METRO_BEATS, metro.beatsPerBar)
            .putFloat(KEY_METRO_VOL, metro.volume)
            .apply()
    }

    companion object {
        private const val KEY_PATCH_ID = "last_patch_id"
        private const val KEY_ROOT_PC = "root_pitch_class"
        private const val KEY_SCALE_ID = "scale_id"
        private const val KEY_BASE_OCT = "base_octave"
        private const val KEY_SCROLL_OCT = "scroll_octave"
        private const val KEY_SPAN_OCT = "span_octaves"
        private const val KEY_DUAL_RIBBON = "dual_ribbon"
        private const val KEY_TUNING_A4 = "tuning_a4"
        private const val KEY_PLAY_MODE = "play_mode"
        private const val KEY_LABEL_MODE = "key_label_mode"
        private const val KEY_SHOW_STRIPS = "show_expr_strips"
        private const val KEY_PB_RANGE = "pb_range"
        private const val KEY_ARP_ENABLED = "arp_enabled"
        private const val KEY_ARP_BPM = "arp_bpm"
        private const val KEY_ARP_MODE = "arp_mode"
        private const val KEY_ARP_DIV = "arp_div"
        private const val KEY_ARP_OCTAVES = "arp_octaves"
        private const val KEY_ARP_GATE = "arp_gate"
        private const val KEY_METRO_BEATS = "metro_beats"
        private const val KEY_METRO_VOL = "metro_vol"
    }
}
