package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.audio.FactoryPresets
import com.example.audio.FilterMode
import com.example.audio.LfoShape
import com.example.audio.SynthPatch
import com.example.audio.Waveform
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Ultra-lightweight local preset persistence backed by SharedPreferences + org.json.
 * Zero extra dependencies or startup latency.
 */
class PresetRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadUserPresets(): List<SynthPatch> {
        val raw = prefs.getString(KEY_USER_PRESETS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(fromJson(arr.getJSONObject(i)))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveUserPreset(name: String, patch: SynthPatch): List<SynthPatch> {
        val current = loadUserPresets().toMutableList()
        val trimmed = name.trim().ifEmpty { "Custom ${current.size + 1}" }
        val saved = patch.copy(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            category = "Saved",
            isFactory = false
        )
        current.add(0, saved)
        persist(current)
        return current
    }

    fun deleteUserPreset(id: String): List<SynthPatch> {
        val updated = loadUserPresets().filterNot { it.id == id }
        persist(updated)
        return updated
    }

    fun getAllPresets(): List<SynthPatch> = loadUserPresets() + FactoryPresets.ALL

    private fun persist(list: List<SynthPatch>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(toJson(p))
        }
        prefs.edit().putString(KEY_USER_PRESETS, arr.toString()).apply()
    }

    private fun toJson(p: SynthPatch): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("category", p.category)
        put("osc1Wave", p.osc1Wave.name)
        put("osc1Level", p.osc1Level.toDouble())
        put("osc2Wave", p.osc2Wave.name)
        put("osc2Level", p.osc2Level.toDouble())
        put("osc2Semitones", p.osc2Semitones)
        put("osc2FineCents", p.osc2FineCents.toDouble())
        put("subLevel", p.subLevel.toDouble())
        put("subOctave", p.subOctave)
        put("noiseLevel", p.noiseLevel.toDouble())
        put("glideMs", p.glideMs.toDouble())
        put("magneticPull", p.magneticPull.toDouble())
        put("filterMode", p.filterMode.name)
        put("filterCutoffHz", p.filterCutoffHz.toDouble())
        put("filterResonance", p.filterResonance.toDouble())
        put("filterDrive", p.filterDrive.toDouble())
        put("filterEnvAmount", p.filterEnvAmount.toDouble())
        put("yAxisCutoffDepth", p.yAxisCutoffDepth.toDouble())
        put("attackSec", p.attackSec.toDouble())
        put("decaySec", p.decaySec.toDouble())
        put("sustainLevel", p.sustainLevel.toDouble())
        put("releaseSec", p.releaseSec.toDouble())
        put("filterAttackSec", p.filterAttackSec.toDouble())
        put("filterDecaySec", p.filterDecaySec.toDouble())
        put("lfoShape", p.lfoShape.name)
        put("lfoRateHz", p.lfoRateHz.toDouble())
        put("lfoPitchDepthCents", p.lfoPitchDepthCents.toDouble())
        put("lfoFilterDepth", p.lfoFilterDepth.toDouble())
        put("yAxisVibratoDepth", p.yAxisVibratoDepth.toDouble())
        put("delayTimeMs", p.delayTimeMs.toDouble())
        put("delayFeedback", p.delayFeedback.toDouble())
        put("delayMix", p.delayMix.toDouble())
        put("reverbSize", p.reverbSize.toDouble())
        put("reverbDamping", p.reverbDamping.toDouble())
        put("reverbMix", p.reverbMix.toDouble())
        put("masterGain", p.masterGain.toDouble())
    }

    private fun fromJson(o: JSONObject): SynthPatch {
        fun wave(key: String, def: Waveform) =
            runCatching { Waveform.valueOf(o.optString(key, def.name)) }.getOrDefault(def)
        fun fMode(key: String, def: FilterMode) =
            runCatching { FilterMode.valueOf(o.optString(key, def.name)) }.getOrDefault(def)
        fun lShape(key: String, def: LfoShape) =
            runCatching { LfoShape.valueOf(o.optString(key, def.name)) }.getOrDefault(def)

        return SynthPatch(
            id = o.optString("id", "user"),
            name = o.optString("name", "Custom Patch"),
            category = o.optString("category", "Saved"),
            isFactory = false,
            osc1Wave = wave("osc1Wave", Waveform.SAW),
            osc1Level = o.optDouble("osc1Level", 0.7).toFloat(),
            osc2Wave = wave("osc2Wave", Waveform.TRIANGLE),
            osc2Level = o.optDouble("osc2Level", 0.48).toFloat(),
            osc2Semitones = o.optInt("osc2Semitones", 0),
            osc2FineCents = o.optDouble("osc2FineCents", 8.0).toFloat(),
            subLevel = o.optDouble("subLevel", 0.3).toFloat(),
            subOctave = o.optInt("subOctave", -1),
            noiseLevel = o.optDouble("noiseLevel", 0.04).toFloat(),
            glideMs = o.optDouble("glideMs", 28.0).toFloat(),
            magneticPull = o.optDouble("magneticPull", 0.0).toFloat(),
            filterMode = fMode("filterMode", FilterMode.LOW_PASS),
            filterCutoffHz = o.optDouble("filterCutoffHz", 2600.0).toFloat(),
            filterResonance = o.optDouble("filterResonance", 0.24).toFloat(),
            filterDrive = o.optDouble("filterDrive", 0.16).toFloat(),
            filterEnvAmount = o.optDouble("filterEnvAmount", 0.36).toFloat(),
            yAxisCutoffDepth = o.optDouble("yAxisCutoffDepth", 0.75).toFloat(),
            attackSec = o.optDouble("attackSec", 0.035).toFloat(),
            decaySec = o.optDouble("decaySec", 0.28).toFloat(),
            sustainLevel = o.optDouble("sustainLevel", 0.80).toFloat(),
            releaseSec = o.optDouble("releaseSec", 0.42).toFloat(),
            filterAttackSec = o.optDouble("filterAttackSec", 0.02).toFloat(),
            filterDecaySec = o.optDouble("filterDecaySec", 0.38).toFloat(),
            lfoShape = lShape("lfoShape", LfoShape.SINE),
            lfoRateHz = o.optDouble("lfoRateHz", 5.2).toFloat(),
            lfoPitchDepthCents = o.optDouble("lfoPitchDepthCents", 6.0).toFloat(),
            lfoFilterDepth = o.optDouble("lfoFilterDepth", 0.06).toFloat(),
            yAxisVibratoDepth = o.optDouble("yAxisVibratoDepth", 0.28).toFloat(),
            delayTimeMs = o.optDouble("delayTimeMs", 290.0).toFloat(),
            delayFeedback = o.optDouble("delayFeedback", 0.34).toFloat(),
            delayMix = o.optDouble("delayMix", 0.20).toFloat(),
            reverbSize = o.optDouble("reverbSize", 0.62).toFloat(),
            reverbDamping = o.optDouble("reverbDamping", 0.42).toFloat(),
            reverbMix = o.optDouble("reverbMix", 0.24).toFloat(),
            masterGain = o.optDouble("masterGain", 0.78).toFloat()
        )
    }

    companion object {
        private const val PREFS_NAME = "glidesynth_presets"
        private const val KEY_USER_PRESETS = "user_presets_v1"
    }
}
