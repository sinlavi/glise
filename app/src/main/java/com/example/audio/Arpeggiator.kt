package com.example.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Simple, rock-solid arpeggiator driving [SynthEngine] via a reserved negative pointer ID
 * so it never collides with touch pointers or stuck latched voices.
 */
class Arpeggiator(
    private val engine: SynthEngine,
    private val scope: CoroutineScope
) {
    companion object {
        private const val ARP_POINTER_ID = -1000
    }

    private data class HeldKey(
        val midi: Float,
        val normalizedY: Float,
        val ribbonIndex: Int
    )

    private val heldKeys = LinkedHashMap<Int, HeldKey>()
    private val lock = Any()
    private var config = ArpConfig()
    private var holdLatch = false
    private var stepIndex = 0
    private var stepJob: Job? = null
    private var currentNoteSounding = false

    fun updateConfig(newConfig: ArpConfig) {
        val wasEnabled = config.enabled
        config = newConfig
        if (newConfig.enabled && !wasEnabled) {
            stepIndex = 0
            startLoop()
        } else if (!newConfig.enabled && wasEnabled) {
            stopLoop()
            clearHeldKeys()
        }
    }

    fun setHoldMode(enabled: Boolean) {
        holdLatch = enabled
        if (!enabled) {
            synchronized(lock) {
                heldKeys.keys.removeAll { it < 0 }
            }
            if (!hasKeys()) {
                releaseCurrentArpNote()
            }
        }
    }

    fun noteDown(pointerId: Int, midi: Float, normalizedY: Float, ribbonIndex: Int) {
        synchronized(lock) {
            if (holdLatch) {
                // If user has only latched keys and lifts/presses a new chord cleanly, keep adding up to 6
                val latchedKeyId = -(100 + heldKeys.size + (pointerId and 0xFF))
                if (heldKeys.size < 6) {
                    heldKeys[latchedKeyId] = HeldKey(midi, normalizedY, ribbonIndex)
                }
            }
            heldKeys[pointerId] = HeldKey(midi, normalizedY, ribbonIndex)
        }
        ensureRunningIfNeeded()
    }

    fun noteSlide(pointerId: Int, midi: Float, normalizedY: Float) {
        synchronized(lock) {
            val prev = heldKeys[pointerId] ?: return
            heldKeys[pointerId] = prev.copy(midi = midi, normalizedY = normalizedY)
        }
    }

    fun noteUp(pointerId: Int) {
        synchronized(lock) {
            heldKeys.remove(pointerId)
        }
        if (!hasKeys()) {
            releaseCurrentArpNote()
        }
    }

    fun clearHeldKeys() {
        synchronized(lock) {
            heldKeys.clear()
        }
        releaseCurrentArpNote()
        stepIndex = 0
    }

    fun stop() {
        stopLoop()
        clearHeldKeys()
    }

    private fun hasKeys(): Boolean = synchronized(lock) { heldKeys.isNotEmpty() }

    private fun ensureRunningIfNeeded() {
        if (config.enabled && stepJob?.isActive != true) {
            startLoop()
        }
    }

    private fun startLoop() {
        stepJob?.cancel()
        stepJob = scope.launch(Dispatchers.Default) {
            while (isActive && config.enabled) {
                val cfg = config
                val stepMs = ((60_000f / cfg.bpm.coerceIn(40, 240)) * cfg.division.beatsPerStep)
                    .toLong()
                    .coerceIn(40L, 2000L)
                val gateMs = (stepMs * cfg.gate.coerceIn(0.2f, 0.95f)).toLong().coerceAtLeast(25L)

                val sequence = buildSequence(cfg)
                if (sequence.isEmpty()) {
                    releaseCurrentArpNote()
                    stepIndex = 0
                    delay(20L)
                    continue
                }

                val nextKey = when (cfg.mode) {
                    ArpMode.RANDOM -> sequence[Random.nextInt(sequence.size)]
                    else -> sequence[stepIndex % sequence.size]
                }
                stepIndex = (stepIndex + 1) % sequence.size.coerceAtLeast(1)

                currentNoteSounding = true
                engine.noteOn(
                    pointerId = ARP_POINTER_ID,
                    midi = nextKey.midi,
                    normalizedY = nextKey.normalizedY,
                    ribbonIndex = nextKey.ribbonIndex,
                    allowLatch = false
                )
                delay(gateMs)
                releaseCurrentArpNote()
                val restMs = (stepMs - gateMs).coerceAtLeast(5L)
                delay(restMs)
            }
            releaseCurrentArpNote()
        }
    }

    private fun stopLoop() {
        stepJob?.cancel()
        stepJob = null
        releaseCurrentArpNote()
    }

    private fun releaseCurrentArpNote() {
        if (currentNoteSounding) {
            currentNoteSounding = false
            engine.noteOff(ARP_POINTER_ID, allowLatch = false)
        }
    }

    private fun buildSequence(cfg: ArpConfig): List<HeldKey> {
        val base = synchronized(lock) {
            if (heldKeys.isEmpty()) return emptyList()
            // Deduplicate near-identical latched/live notes within 0.05 semitones
            val sorted = heldKeys.values.sortedBy { it.midi }
            val unique = ArrayList<HeldKey>(sorted.size)
            for (k in sorted) {
                if (unique.isEmpty() || kotlin.math.abs(k.midi - unique.last().midi) > 0.05f) {
                    unique.add(k)
                }
            }
            unique
        }

        val expanded = ArrayList<HeldKey>(base.size * cfg.octaves)
        for (oct in 0 until cfg.octaves.coerceIn(1, 3)) {
            for (k in base) {
                expanded.add(k.copy(midi = (k.midi + oct * 12f).coerceIn(12f, 120f)))
            }
        }

        return when (cfg.mode) {
            ArpMode.UP -> expanded
            ArpMode.DOWN -> expanded.asReversed()
            ArpMode.UP_DOWN -> {
                if (expanded.size <= 1) expanded
                else expanded + expanded.subList(1, expanded.size - 1).asReversed()
            }
            ArpMode.RANDOM -> expanded
        }
    }
}
