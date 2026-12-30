package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight, allocation-free, low-latency polyphonic PCM synthesizer engine.
 * Designed for seamless continuous pitch gliding and microtonal MPE-style expression.
 */
class SynthEngine {

    companion object {
        const val SAMPLE_RATE = 44100
        const val MAX_VOICES = 6
        private const val BLOCK_SIZE = 128
        private const val SCOPE_SIZE = 512
        private const val TWO_PI = (2.0 * PI).toFloat()
        private const val INV_SR = 1f / SAMPLE_RATE
        private const val MAX_DELAY_SAMPLES = SAMPLE_RATE // 1 second stereo ping-pong max
    }

    private enum class EnvStage { IDLE, ATTACK, DECAY, SUSTAIN, RELEASE }

    private class Voice {
        @Volatile var active = false
        @Volatile var pointerId = -1
        @Volatile var heldByLatch = false
        @Volatile var gate = false
        @Volatile var targetMidi = 60f
        @Volatile var targetY = 0.5f

        var currentMidi = 60f
        var currentY = 0.5f
        var phase1 = 0f
        var phase1b = 0.31f
        var phase1c = 0.67f
        var phase2 = 0f
        var phaseSub = 0f

        var ampEnv = 0f
        var ampStage = EnvStage.IDLE
        var filterEnv = 0f
        var filterStage = EnvStage.IDLE

        var svfLow = 0f
        var svfBand = 0f
        var ageSamples = 0L
        var lastActiveTick = 0L
        var ribbonIndex = 0
        var stereoPan = 0f // slight stereo spread across voices
    }

    // Current parameters atomically swapped from UI thread
    private val patchRef = AtomicReference(FactoryPresets.ALL.first())
    private val tuningA4Ref = AtomicReference(440f)
    private val holdEnabled = AtomicBoolean(false)
    private val pitchBendRef = AtomicReference(0f) // normalized -1f..+1f
    private val pitchBendRangeRef = AtomicReference(2f) // semitones
    private val modWheelRef = AtomicReference(0f) // normalized 0f..1f
    private val metroTrigger = AtomicInteger(0) // 0=idle, 1=normal, 2=accent
    private val metroVolumeRef = AtomicReference(0.7f)
    @Volatile var wavRecorder: WavRecorder? = null

    private val voices = Array(MAX_VOICES) { i ->
        Voice().apply {
            stereoPan = ((i % 2) * 2 - 1) * (0.08f + (i / 2) * 0.05f)
        }
    }
    private val voiceLock = Any()
    private var eventCounter = 0L

    // Audio thread control
    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    // Lock-free oscilloscope ring buffer
    val scopeBuffer = FloatArray(SCOPE_SIZE)
    val scopeWritePos = AtomicInteger(0)
    @Volatile var peakLevel = 0f
        private set

    // Audio thread internal FX buffers (zero allocations per block)
    private var lfoPhase = 0f
    private var shValue = 0f
    private var lastLfoWrap = false
    private var rngState = 0x12345678

    // Stereo ping-pong delay
    private val delayBufL = FloatArray(MAX_DELAY_SAMPLES)
    private val delayBufR = FloatArray(MAX_DELAY_SAMPLES)
    private var delayWriteIdx = 0

    // Compact Freeverb-style stereo tank (4 comb + 2 allpass per channel)
    private val combLensL = intArrayOf(1116, 1188, 1277, 1356)
    private val combLensR = intArrayOf(1139, 1211, 1300, 1379)
    private val apLensL = intArrayOf(556, 441)
    private val apLensR = intArrayOf(579, 464)

    private val combsL = Array(4) { FloatArray(combLensL[it]) }
    private val combsR = Array(4) { FloatArray(combLensR[it]) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combStoreL = FloatArray(4)
    private val combStoreR = FloatArray(4)

    private val apsL = Array(2) { FloatArray(apLensL[it]) }
    private val apsR = Array(2) { FloatArray(apLensR[it]) }
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    // Simple DC blocker state
    private var dcPrevInL = 0f
    private var dcPrevOutL = 0f
    private var dcPrevInR = 0f
    private var dcPrevOutR = 0f

    // Dry metronome woodblock click state (audio thread only)
    private var metroPhase = 0f
    private var metroFreq = 880f
    private var metroEnv = 0f

    // Reusable PCM output buffer
    private val pcmBuffer = ShortArray(BLOCK_SIZE * 2)

    fun start() {
        if (running.getAndSet(true)) return
        audioThread = Thread(::audioLoop, "GlideSynthAudioThread").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        try {
            audioThread?.join(500)
        } catch (_: InterruptedException) {
        }
        audioThread = null
        releaseAudioTrack()
    }

    fun updatePatch(patch: SynthPatch) {
        patchRef.set(patch)
    }

    fun updateTuningA4(a4Hz: Float) {
        tuningA4Ref.set(a4Hz.coerceIn(400f, 480f))
    }

    fun setPitchBend(norm: Float) {
        pitchBendRef.set(norm.coerceIn(-1f, 1f))
    }

    fun setPitchBendRange(semitones: Float) {
        pitchBendRangeRef.set(semitones.coerceIn(1f, 24f))
    }

    fun setModWheel(value: Float) {
        modWheelRef.set(value.coerceIn(0f, 1f))
    }

    fun triggerMetronomeClick(accent: Boolean) {
        metroTrigger.set(if (accent) 2 else 1)
    }

    fun setMetronomeVolume(volume: Float) {
        metroVolumeRef.set(volume.coerceIn(0f, 1f))
    }

    fun setHoldMode(enabled: Boolean) {
        holdEnabled.set(enabled)
        if (!enabled) {
            synchronized(voiceLock) {
                for (v in voices) {
                    if (v.heldByLatch && v.pointerId == -1) {
                        v.gate = false
                        v.heldByLatch = false
                        if (v.ampStage != EnvStage.IDLE) v.ampStage = EnvStage.RELEASE
                        if (v.filterStage != EnvStage.IDLE) v.filterStage = EnvStage.RELEASE
                    }
                }
            }
        }
    }

    fun noteOn(
        pointerId: Int,
        midi: Float,
        normalizedY: Float,
        ribbonIndex: Int = 0,
        allowLatch: Boolean = true
    ) {
        synchronized(voiceLock) {
            // Reuse voice if pointerId already active
            var voice = voices.firstOrNull { it.active && it.pointerId == pointerId }
            if (voice == null) {
                voice = voices.firstOrNull { !it.active }
                    ?: voices.filter { !it.gate }.minByOrNull { it.ampEnv }
                    ?: voices.minByOrNull { it.lastActiveTick }!!
            }

            val wasIdle = !voice.active || voice.ampEnv < 0.01f
            voice.active = true
            voice.pointerId = pointerId
            voice.heldByLatch = allowLatch && holdEnabled.get()
            voice.gate = true
            voice.targetMidi = midi
            voice.targetY = normalizedY.coerceIn(0f, 1f)
            voice.ribbonIndex = ribbonIndex
            voice.lastActiveTick = ++eventCounter

            if (wasIdle) {
                voice.currentMidi = midi
                voice.currentY = normalizedY.coerceIn(0f, 1f)
                voice.phase1 = 0f
                voice.phase1b = 0.27f
                voice.phase1c = 0.63f
                voice.phase2 = 0f
                voice.phaseSub = 0f
                voice.svfLow = 0f
                voice.svfBand = 0f
                voice.ageSamples = 0L
            }
            voice.ampStage = EnvStage.ATTACK
            voice.filterStage = EnvStage.ATTACK
        }
    }

    fun noteSlide(pointerId: Int, midi: Float, normalizedY: Float) {
        synchronized(voiceLock) {
            val voice = voices.firstOrNull { it.active && it.pointerId == pointerId } ?: return
            voice.targetMidi = midi
            voice.targetY = normalizedY.coerceIn(0f, 1f)
        }
    }

    fun noteOff(pointerId: Int, allowLatch: Boolean = true) {
        val isHold = allowLatch && holdEnabled.get()
        synchronized(voiceLock) {
            val voice = voices.firstOrNull { it.active && it.pointerId == pointerId } ?: return
            voice.pointerId = -1
            if (isHold) {
                voice.heldByLatch = true
            } else {
                voice.gate = false
                voice.heldByLatch = false
                if (voice.ampStage != EnvStage.IDLE) voice.ampStage = EnvStage.RELEASE
                if (voice.filterStage != EnvStage.IDLE) voice.filterStage = EnvStage.RELEASE
            }
        }
    }

    fun panic() {
        synchronized(voiceLock) {
            for (v in voices) {
                v.pointerId = -1
                v.gate = false
                v.heldByLatch = false
                v.ampStage = EnvStage.IDLE
                v.filterStage = EnvStage.IDLE
                v.ampEnv = 0f
                v.filterEnv = 0f
                v.svfLow = 0f
                v.svfBand = 0f
                v.active = false
            }
        }
        delayBufL.fill(0f)
        delayBufR.fill(0f)
        for (c in combsL) c.fill(0f)
        for (c in combsR) c.fill(0f)
        combStoreL.fill(0f)
        combStoreR.fill(0f)
        for (a in apsL) a.fill(0f)
        for (a in apsR) a.fill(0f)
    }

    /**
     * Returns currently sounding voices for visual telemetry (note name, cents, frequency).
     */
    fun getActiveVoiceSnapshots(): List<ActivePitchInfo> {
        val list = ArrayList<ActivePitchInfo>(MAX_VOICES)
        val a4 = tuningA4Ref.get()
        synchronized(voiceLock) {
            for (v in voices) {
                if (v.active && (v.gate || v.heldByLatch || v.ampEnv > 0.03f)) {
                    val hz = PitchMath.midiToHz(v.currentMidi, a4)
                    val (label, cents) = PitchMath.formatFlatNote(v.currentMidi, includeOctave = true)
                    list.add(
                        ActivePitchInfo(
                            pointerId = v.pointerId,
                            ribbonIndex = v.ribbonIndex,
                            midi = v.currentMidi,
                            frequencyHz = hz,
                            flatNoteLabel = label,
                            centsOffset = cents,
                            normalizedX = 0f,
                            normalizedY = v.currentY
                        )
                    )
                }
            }
        }
        return list
    }

    private fun createAudioTrack(): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSizeBytes = max(minBuf, BLOCK_SIZE * 4 * 4)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        val builder = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSizeBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        return builder.build()
    }

    private fun releaseAudioTrack() {
        val track = audioTrack
        audioTrack = null
        if (track != null) {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
                track.release()
            } catch (_: IllegalStateException) {
            }
        }
    }

    private fun audioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val track = try {
            createAudioTrack().also {
                audioTrack = it
                it.play()
            }
        } catch (_: Exception) {
            running.set(false)
            return
        }

        val mixL = FloatArray(BLOCK_SIZE)
        val mixR = FloatArray(BLOCK_SIZE)

        while (running.get()) {
            val patch = patchRef.get()
            val a4 = tuningA4Ref.get()

            mixL.fill(0f)
            mixR.fill(0f)

            renderBlock(patch, a4, mixL, mixR)

            var blockPeak = 0f
            var writePos = scopeWritePos.get()

            for (i in 0 until BLOCK_SIZE) {
                // Soft master saturation + safety limiter
                val outL = fastTanh(dcBlockL(mixL[i] * patch.masterGain))
                val outR = fastTanh(dcBlockR(mixR[i] * patch.masterGain))

                val mono = (outL + outR) * 0.5f
                val absMono = abs(mono)
                if (absMono > blockPeak) blockPeak = absMono

                if (i % 2 == 0) {
                    scopeBuffer[writePos] = mono
                    writePos = (writePos + 1) % SCOPE_SIZE
                }

                pcmBuffer[i * 2] = (outL.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                pcmBuffer[i * 2 + 1] = (outR.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }

            scopeWritePos.set(writePos)
            peakLevel = max(blockPeak, peakLevel * 0.85f)

            // Record clean synth mix without metronome click bleed
            wavRecorder?.onPcmBlock(pcmBuffer, pcmBuffer.size)

            // Mix dry woodblock metronome click for live monitoring only
            val trigger = metroTrigger.getAndSet(0)
            if (trigger > 0) {
                metroPhase = 0f
                metroFreq = if (trigger == 2) 1320f else 880f
                metroEnv = if (trigger == 2) 1.0f else 0.72f
            }
            if (metroEnv > 0.002f) {
                val vol = metroVolumeRef.get() * 0.55f
                val phaseInc = metroFreq * INV_SR
                for (i in 0 until BLOCK_SIZE) {
                    val click = (sin(metroPhase * TWO_PI) + 0.35f * sin(metroPhase * TWO_PI * 2.1f)) * metroEnv * vol
                    metroPhase = wrapPhase(metroPhase + phaseInc)
                    metroEnv *= 0.9968f // crisp ~25ms exponential decay
                    val sampleDelta = (click * 32767f).toInt()
                    val l = (pcmBuffer[i * 2].toInt() + sampleDelta).coerceIn(-32767, 32767).toShort()
                    val r = (pcmBuffer[i * 2 + 1].toInt() + sampleDelta).coerceIn(-32767, 32767).toShort()
                    pcmBuffer[i * 2] = l
                    pcmBuffer[i * 2 + 1] = r
                }
            }

            val written = track.write(pcmBuffer, 0, pcmBuffer.size)
            if (written < 0) {
                // Recover quietly if AudioTrack lost focus briefly
                try {
                    Thread.sleep(5)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }

    private fun renderBlock(
        patch: SynthPatch,
        a4Hz: Float,
        mixL: FloatArray,
        mixR: FloatArray
    ) {
        val sr = SAMPLE_RATE.toFloat()

        // Smooth glide coefficient (0ms -> super crisp tracking ~3ms micro-smooth to avoid zipper noise)
        val effectiveGlideSec = max(0.004f, patch.glideMs * 0.001f)
        val glideCoeff = 1f - exp(-1f / (effectiveGlideSec * sr))
        val ySmoothCoeff = 1f - exp(-1f / (0.012f * sr))

        val attackRate = 1f / max(0.002f * sr, patch.attackSec * sr)
        val decayCoeff = 1f - exp(-4.6f / max(0.004f * sr, patch.decaySec * sr))
        val releaseCoeff = 1f - exp(-4.6f / max(0.006f * sr, patch.releaseSec * sr))

        val fAttackRate = 1f / max(0.002f * sr, patch.filterAttackSec * sr)
        val fDecayCoeff = 1f - exp(-4.6f / max(0.006f * sr, patch.filterDecaySec * sr))

        val osc2SemiOffset = patch.osc2Semitones.toFloat() + (patch.osc2FineCents / 100f)
        val subSemiOffset = patch.subOctave * 12f
        val lfoInc = patch.lfoRateHz * INV_SR
        val driveGain = 1f + patch.filterDrive * 4.0f
        val qRes = (1.0f - patch.filterResonance * 0.90f).coerceIn(0.10f, 1.0f)

        val delaySamples = ((patch.delayTimeMs * 0.001f) * sr).toInt()
            .coerceIn(64, MAX_DELAY_SAMPLES - 1)
        val delayFb = patch.delayFeedback.coerceIn(0f, 0.85f)
        val delayMix = patch.delayMix.coerceIn(0f, 0.75f)
        val reverbMix = patch.reverbMix.coerceIn(0f, 0.78f)
        val reverbRoom = (0.50f + patch.reverbSize * 0.44f).coerceIn(0.5f, 0.94f)
        val reverbDamp = patch.reverbDamping.coerceIn(0.05f, 0.85f)

        val pbSemi = pitchBendRef.get() * pitchBendRangeRef.get()
        val modWheel = modWheelRef.get()

        for (i in 0 until BLOCK_SIZE) {
            // Advance global LFO
            val lfoOut = sampleLfo(patch.lfoShape, lfoPhase)
            lfoPhase += lfoInc
            if (lfoPhase >= 1f) {
                lfoPhase -= 1f
                if (patch.lfoShape == LfoShape.SAMPLE_HOLD) {
                    shValue = nextNoise()
                }
            }

            var blockL = 0f
            var blockR = 0f

            for (v in voices) {
                if (!v.active) continue

                // Smooth continuous pitch & Y-expression
                v.currentMidi += (v.targetMidi - v.currentMidi) * glideCoeff
                v.currentY += (v.targetY - v.currentY) * ySmoothCoeff

                // Advance amp envelope
                when (v.ampStage) {
                    EnvStage.ATTACK -> {
                        v.ampEnv += attackRate
                        if (v.ampEnv >= 1f) {
                            v.ampEnv = 1f
                            v.ampStage = EnvStage.DECAY
                        }
                    }
                    EnvStage.DECAY -> {
                        v.ampEnv += (patch.sustainLevel - v.ampEnv) * decayCoeff
                        if (abs(v.ampEnv - patch.sustainLevel) < 0.001f) {
                            v.ampEnv = patch.sustainLevel
                            v.ampStage = EnvStage.SUSTAIN
                        }
                    }
                    EnvStage.SUSTAIN -> {
                        v.ampEnv += (patch.sustainLevel - v.ampEnv) * 0.005f
                    }
                    EnvStage.RELEASE -> {
                        v.ampEnv -= v.ampEnv * releaseCoeff
                        if (v.ampEnv < 0.0008f) {
                            v.ampEnv = 0f
                            v.ampStage = EnvStage.IDLE
                            v.active = false
                            continue
                        }
                    }
                    EnvStage.IDLE -> {
                        v.active = false
                        continue
                    }
                }

                // Advance filter envelope
                when (v.filterStage) {
                    EnvStage.ATTACK -> {
                        v.filterEnv += fAttackRate
                        if (v.filterEnv >= 1f) {
                            v.filterEnv = 1f
                            v.filterStage = EnvStage.DECAY
                        }
                    }
                    EnvStage.DECAY, EnvStage.SUSTAIN -> {
                        v.filterEnv -= v.filterEnv * fDecayCoeff
                    }
                    EnvStage.RELEASE -> {
                        v.filterEnv -= v.filterEnv * releaseCoeff
                    }
                    EnvStage.IDLE -> v.filterEnv = 0f
                }

                // Compute vibrato (base LFO pitch depth + Y-axis vibrato boost + mod wheel)
                val vibCents = patch.lfoPitchDepthCents +
                    (v.currentY * patch.yAxisVibratoDepth * 42f) +
                    (modWheel * 48f)
                val pitchModSemi = (lfoOut * vibCents) / 100f

                val baseMidi = v.currentMidi + pbSemi + pitchModSemi
                val freq1 = midiToHzFast(baseMidi, a4Hz).coerceIn(20f, 16000f)
                val inc1 = freq1 * INV_SR

                val freq2 = midiToHzFast(baseMidi + osc2SemiOffset, a4Hz).coerceIn(20f, 16000f)
                val inc2 = freq2 * INV_SR

                val freqSub = midiToHzFast(baseMidi + subSemiOffset, a4Hz).coerceIn(16f, 8000f)
                val incSub = freqSub * INV_SR

                // Render OSC 1 (with SuperSaw unison option)
                val s1 = if (patch.osc1Wave == Waveform.SUPERSAW) {
                    val oA = polyBlepSaw(v.phase1, inc1)
                    val oB = polyBlepSaw(v.phase1b, inc1 * 1.007f)
                    val oC = polyBlepSaw(v.phase1c, inc1 * 0.993f)
                    v.phase1b = wrapPhase(v.phase1b + inc1 * 1.007f)
                    v.phase1c = wrapPhase(v.phase1c + inc1 * 0.993f)
                    (oA + oB * 0.72f + oC * 0.72f) * 0.48f
                } else {
                    renderOsc(patch.osc1Wave, v.phase1, inc1)
                }
                v.phase1 = wrapPhase(v.phase1 + inc1)

                // Render OSC 2
                val s2 = renderOsc(patch.osc2Wave, v.phase2, inc2)
                v.phase2 = wrapPhase(v.phase2 + inc2)

                // Render Sub Osc (clean sine + subtle harmonic weight)
                val sSub = sin(v.phaseSub * TWO_PI)
                v.phaseSub = wrapPhase(v.phaseSub + incSub)

                // Blend oscillators + noise
                var sig = s1 * patch.osc1Level +
                    s2 * patch.osc2Level +
                    sSub * patch.subLevel +
                    nextNoise() * patch.noiseLevel

                // Subtle analog drive before filter
                sig = fastTanh(sig * 0.55f * driveGain)

                // Compute dynamic cutoff combining Base Cutoff + Filter Env + Y-Axis Expression + LFO + Mod Wheel
                val yNormCutoff = (v.currentY - 0.35f) * patch.yAxisCutoffDepth * 3.4f
                val envOctaves = v.filterEnv * patch.filterEnvAmount * 4.2f
                val lfoOctaves = lfoOut * patch.lfoFilterDepth * 2.5f
                val modOctaves = modWheel * 1.8f
                val dynamicCutoff = (patch.filterCutoffHz * 2f.pow(envOctaves + yNormCutoff + lfoOctaves + modOctaves))
                    .coerceIn(55f, 14500f)

                // 2x oversampled Chamberlin State-Variable Filter for silky stability at high resonance
                val fCoeff = (2f * sin(PI.toFloat() * min(dynamicCutoff * 0.5f * INV_SR, 0.38f)))
                    .coerceIn(0.005f, 0.90f)

                var filtOut = 0f
                for (os in 0..1) {
                    val high = sig - v.svfLow - qRes * v.svfBand
                    v.svfBand += fCoeff * high
                    v.svfLow += fCoeff * v.svfBand
                    // Soft-clamp resonance energy to keep self-oscillation musical
                    v.svfBand = v.svfBand.coerceIn(-4f, 4f)
                    v.svfLow = v.svfLow.coerceIn(-4f, 4f)
                    filtOut = when (patch.filterMode) {
                        FilterMode.LOW_PASS -> v.svfLow
                        FilterMode.BAND_PASS -> v.svfBand * 1.35f
                        FilterMode.HIGH_PASS -> high
                    }
                }

                val voiceOut = filtOut * v.ampEnv * 0.42f
                val panL = 1f - max(0f, v.stereoPan)
                val panR = 1f + min(0f, v.stereoPan)
                blockL += voiceOut * panL
                blockR += voiceOut * panR
                v.ageSamples++
            }

            // Stereo ping-pong delay
            var dryL = blockL
            var dryR = blockR
            if (delayMix > 0.005f) {
                val readIdx = (delayWriteIdx - delaySamples + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES
                val dL = delayBufL[readIdx]
                val dR = delayBufR[readIdx]
                delayBufL[delayWriteIdx] = (blockL + dR * delayFb).coerceIn(-2f, 2f)
                delayBufR[delayWriteIdx] = (blockR + dL * delayFb).coerceIn(-2f, 2f)
                delayWriteIdx = (delayWriteIdx + 1) % MAX_DELAY_SAMPLES
                dryL = blockL * (1f - delayMix * 0.35f) + dL * delayMix
                dryR = blockR * (1f - delayMix * 0.35f) + dR * delayMix
            }

            // Stereo algorithmic reverb
            var outL = dryL
            var outR = dryR
            if (reverbMix > 0.005f) {
                val rvIn = (dryL + dryR) * 0.16f
                var rvL = 0f
                var rvR = 0f
                for (c in 0..3) {
                    val bufL = combsL[c]
                    val idxL = combIdxL[c]
                    val yL = bufL[idxL]
                    combStoreL[c] = yL * (1f - reverbDamp) + combStoreL[c] * reverbDamp
                    bufL[idxL] = rvIn + combStoreL[c] * reverbRoom
                    combIdxL[c] = (idxL + 1) % bufL.size
                    rvL += yL

                    val bufR = combsR[c]
                    val idxR = combIdxR[c]
                    val yR = bufR[idxR]
                    combStoreR[c] = yR * (1f - reverbDamp) + combStoreR[c] * reverbDamp
                    bufR[idxR] = rvIn + combStoreR[c] * reverbRoom
                    combIdxR[c] = (idxR + 1) % bufR.size
                    rvR += yR
                }

                for (a in 0..1) {
                    val bufL = apsL[a]
                    val idxL = apIdxL[a]
                    val bL = bufL[idxL]
                    val outApL = -rvL + bL
                    bufL[idxL] = rvL + bL * 0.5f
                    apIdxL[a] = (idxL + 1) % bufL.size
                    rvL = outApL

                    val bufR = apsR[a]
                    val idxR = apIdxR[a]
                    val bR = bufR[idxR]
                    val outApR = -rvR + bR
                    bufR[idxR] = rvR + bR * 0.5f
                    apIdxR[a] = (idxR + 1) % bufR.size
                    rvR = outApR
                }

                outL = dryL * (1f - reverbMix * 0.35f) + rvL * reverbMix * 0.42f
                outR = dryR * (1f - reverbMix * 0.35f) + rvR * reverbMix * 0.42f
            }

            mixL[i] = outL
            mixR[i] = outR
        }
    }

    private fun renderOsc(wave: Waveform, phase: Float, inc: Float): Float {
        return when (wave) {
            Waveform.SINE -> sin(phase * TWO_PI)
            Waveform.TRIANGLE -> {
                val t = 4f * phase
                if (phase < 0.5f) t - 1f else 3f - t
            }
            Waveform.SAW, Waveform.SUPERSAW -> polyBlepSaw(phase, inc)
            Waveform.SQUARE -> {
                var valOut = if (phase < 0.5f) 1f else -1f
                valOut += polyBlep(phase, inc)
                valOut -= polyBlep(wrapPhase(phase + 0.5f), inc)
                valOut * 0.85f
            }
        }
    }

    private fun polyBlepSaw(phase: Float, inc: Float): Float {
        var saw = 2f * phase - 1f
        saw -= polyBlep(phase, inc)
        return saw
    }

    private fun polyBlep(t: Float, dt: Float): Float {
        if (dt <= 0f) return 0f
        return when {
            t < dt -> {
                val x = t / dt
                x + x - x * x - 1f
            }
            t > 1f - dt -> {
                val x = (t - 1f) / dt
                x * x + x + x + 1f
            }
            else -> 0f
        }
    }

    private fun sampleLfo(shape: LfoShape, phase: Float): Float {
        return when (shape) {
            LfoShape.SINE -> sin(phase * TWO_PI)
            LfoShape.TRIANGLE -> {
                val t = 4f * phase
                if (phase < 0.5f) t - 1f else 3f - t
            }
            LfoShape.SAW -> 2f * phase - 1f
            LfoShape.SQUARE -> if (phase < 0.5f) 1f else -1f
            LfoShape.SAMPLE_HOLD -> shValue
        }
    }

    private fun wrapPhase(p: Float): Float {
        var r = p
        if (r >= 1f) r -= 1f
        if (r < 0f) r += 1f
        return r
    }

    private fun nextNoise(): Float {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngState = x
        return (x.toFloat() / Int.MAX_VALUE.toFloat())
    }

    private fun midiToHzFast(midi: Float, a4Hz: Float): Float {
        return a4Hz * exp(((midi - 69f) / 12f) * LN2)
    }

    private fun fastTanh(x: Float): Float {
        val c = x.coerceIn(-3f, 3f)
        val x2 = c * c
        return c * (27f + x2) / (27f + 9f * x2)
    }

    private fun dcBlockL(x: Float): Float {
        val y = x - dcPrevInL + 0.995f * dcPrevOutL
        dcPrevInL = x
        dcPrevOutL = y
        return y
    }

    private fun dcBlockR(x: Float): Float {
        val y = x - dcPrevInR + 0.995f * dcPrevOutR
        dcPrevInR = x
        dcPrevOutR = y
        return y
    }

    private val LN2 = ln(2.0).toFloat()
}
