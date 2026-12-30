package com.example.audio

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Strictly flat-note chromatic naming across all scales and readouts.
 * Accidentals are ALWAYS written as flats (Db, Eb, Gb, Ab, Bb).
 */
val FLAT_NOTE_NAMES: Array<String> = arrayOf(
    "C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"
)

enum class Waveform(val label: String, val displayName: String) {
    SINE("SIN", "Sine"),
    TRIANGLE("TRI", "Triangle"),
    SAW("SAW", "Sawtooth"),
    SQUARE("SQR", "Square"),
    SUPERSAW("SUP", "SuperSaw")
}

enum class FilterMode(val label: String, val displayName: String) {
    LOW_PASS("LP", "Low-Pass (LP)"),
    BAND_PASS("BP", "Band-Pass (BP)"),
    HIGH_PASS("HP", "High-Pass (HP)")
}

enum class LfoShape(val label: String, val displayName: String) {
    SINE("SIN", "Sine"),
    TRIANGLE("TRI", "Triangle"),
    SAW("SAW", "Sawtooth"),
    SQUARE("SQR", "Square"),
    SAMPLE_HOLD("S&H", "Sample & Hold")
}

/**
 * Defines a musical scale in continuous semitones relative to root (0f).
 * Supports microtonal quarter-tone steps (e.g. 1.5f for Koron / half-flat).
 */
data class ScaleDefinition(
    val id: String,
    val name: String,
    val shortName: String,
    val intervals: FloatArray,
    val category: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ScaleDefinition) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

object ScaleLibrary {
    val CATEGORIES: List<String> = listOf(
        "All", "Western", "Microtonal", "Pentatonic", "World", "Symmetric"
    )

    val ALL: List<ScaleDefinition> = listOf(
        // === STANDARD / WESTERN ===
        ScaleDefinition(
            id = "chromatic",
            name = "Chromatic (12-TET)",
            shortName = "CHR",
            intervals = floatArrayOf(0f, 1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "major",
            name = "Major (Ionian)",
            shortName = "MAJ",
            intervals = floatArrayOf(0f, 2f, 4f, 5f, 7f, 9f, 11f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "minor",
            name = "Natural Minor (Aeolian)",
            shortName = "MIN",
            intervals = floatArrayOf(0f, 2f, 3f, 5f, 7f, 8f, 10f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "harmonic_minor",
            name = "Harmonic Minor",
            shortName = "HRM",
            intervals = floatArrayOf(0f, 2f, 3f, 5f, 7f, 8f, 11f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "melodic_minor",
            name = "Melodic Minor (Jazz)",
            shortName = "MEL",
            intervals = floatArrayOf(0f, 2f, 3f, 5f, 7f, 9f, 11f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "dorian",
            name = "Dorian",
            shortName = "DOR",
            intervals = floatArrayOf(0f, 2f, 3f, 5f, 7f, 9f, 10f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "phrygian",
            name = "Phrygian",
            shortName = "PHR",
            intervals = floatArrayOf(0f, 1f, 3f, 5f, 7f, 8f, 10f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "phrygian_dom",
            name = "Phrygian Dominant",
            shortName = "PHD",
            intervals = floatArrayOf(0f, 1f, 4f, 5f, 7f, 8f, 10f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "lydian",
            name = "Lydian",
            shortName = "LYD",
            intervals = floatArrayOf(0f, 2f, 4f, 6f, 7f, 9f, 11f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "lydian_dom",
            name = "Lydian Dominant",
            shortName = "LYD+",
            intervals = floatArrayOf(0f, 2f, 4f, 6f, 7f, 9f, 10f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "mixolydian",
            name = "Mixolydian",
            shortName = "MIX",
            intervals = floatArrayOf(0f, 2f, 4f, 5f, 7f, 9f, 10f),
            category = "Western"
        ),
        ScaleDefinition(
            id = "locrian",
            name = "Locrian",
            shortName = "LOC",
            intervals = floatArrayOf(0f, 1f, 3f, 5f, 6f, 8f, 10f),
            category = "Western"
        ),

        // === PENTATONIC & BLUES ===
        ScaleDefinition(
            id = "pent_minor",
            name = "Minor Pentatonic",
            shortName = "Pm5",
            intervals = floatArrayOf(0f, 3f, 5f, 7f, 10f),
            category = "Pentatonic"
        ),
        ScaleDefinition(
            id = "pent_major",
            name = "Major Pentatonic",
            shortName = "PM5",
            intervals = floatArrayOf(0f, 2f, 4f, 7f, 9f),
            category = "Pentatonic"
        ),
        ScaleDefinition(
            id = "blues",
            name = "Minor Blues",
            shortName = "BLU",
            intervals = floatArrayOf(0f, 3f, 5f, 6f, 7f, 10f),
            category = "Pentatonic"
        ),
        ScaleDefinition(
            id = "major_blues",
            name = "Major Blues",
            shortName = "MBL",
            intervals = floatArrayOf(0f, 2f, 3f, 4f, 7f, 9f),
            category = "Pentatonic"
        ),
        ScaleDefinition(
            id = "egyptian",
            name = "Egyptian Suspended",
            shortName = "EGY",
            intervals = floatArrayOf(0f, 2f, 5f, 7f, 10f),
            category = "Pentatonic"
        ),

        // === PERSIAN & MICROTONAL ===
        ScaleDefinition(
            id = "shur",
            name = "Dastgah Shur",
            shortName = "SHR",
            intervals = floatArrayOf(0f, 1.5f, 3f, 5f, 7f, 8f, 10f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "segah",
            name = "Dastgah Segah",
            shortName = "SEG",
            intervals = floatArrayOf(0f, 1.5f, 3.5f, 5f, 6.5f, 8.5f, 10f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "chahargah",
            name = "Dastgah Chahargah",
            shortName = "CHG",
            intervals = floatArrayOf(0f, 1.5f, 4f, 5f, 7f, 8.5f, 11f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "homayoun",
            name = "Dastgah Homayoun",
            shortName = "HOM",
            intervals = floatArrayOf(0f, 1.5f, 4f, 5f, 7f, 8f, 10f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "mahur",
            name = "Dastgah Mahur",
            shortName = "MHR",
            intervals = floatArrayOf(0f, 2f, 4f, 5f, 7f, 8.5f, 11f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "nava",
            name = "Dastgah Nava",
            shortName = "NAV",
            intervals = floatArrayOf(0f, 2f, 3f, 5f, 7f, 8.5f, 10f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "bayati",
            name = "Bayati / Dashti",
            shortName = "BAY",
            intervals = floatArrayOf(0f, 1.5f, 3f, 5f, 7f, 8f, 10f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "rast",
            name = "Maqam Rast",
            shortName = "RST",
            intervals = floatArrayOf(0f, 2f, 3.5f, 5f, 7f, 9f, 10.5f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "saba",
            name = "Maqam Saba",
            shortName = "SAB",
            intervals = floatArrayOf(0f, 1.5f, 3f, 4f, 7f, 8f, 10f),
            category = "Microtonal"
        ),
        ScaleDefinition(
            id = "hijaz_kar",
            name = "Hijaz Kar",
            shortName = "HJK",
            intervals = floatArrayOf(0f, 1f, 4f, 5f, 7f, 8f, 11f),
            category = "Microtonal"
        ),

        // === WORLD & JAZZ ===
        ScaleDefinition(
            id = "double_harmonic",
            name = "Double Harmonic (Byzantine)",
            shortName = "BYZ",
            intervals = floatArrayOf(0f, 1f, 4f, 5f, 7f, 8f, 11f),
            category = "World"
        ),
        ScaleDefinition(
            id = "hungarian_minor",
            name = "Hungarian Minor",
            shortName = "HUN",
            intervals = floatArrayOf(0f, 2f, 3f, 6f, 7f, 8f, 11f),
            category = "World"
        ),
        ScaleDefinition(
            id = "hirajoshi",
            name = "Japanese Hirajoshi",
            shortName = "HIR",
            intervals = floatArrayOf(0f, 2f, 3f, 7f, 8f),
            category = "World"
        ),
        ScaleDefinition(
            id = "in_sen",
            name = "Japanese In Sen",
            shortName = "INS",
            intervals = floatArrayOf(0f, 1f, 5f, 7f, 10f),
            category = "World"
        ),
        ScaleDefinition(
            id = "bebop_dominant",
            name = "Bebop Dominant",
            shortName = "BEB",
            intervals = floatArrayOf(0f, 2f, 4f, 5f, 7f, 9f, 10f, 11f),
            category = "World"
        ),
        ScaleDefinition(
            id = "altered",
            name = "Altered (Super Locrian)",
            shortName = "ALT",
            intervals = floatArrayOf(0f, 1f, 3f, 4f, 6f, 8f, 10f),
            category = "World"
        ),

        // === SYMMETRIC ===
        ScaleDefinition(
            id = "whole_tone",
            name = "Whole Tone",
            shortName = "WHL",
            intervals = floatArrayOf(0f, 2f, 4f, 6f, 8f, 10f),
            category = "Symmetric"
        ),
        ScaleDefinition(
            id = "diminished_hw",
            name = "Diminished (Half-Whole)",
            shortName = "DIM",
            intervals = floatArrayOf(0f, 1f, 3f, 4f, 6f, 7f, 9f, 10f),
            category = "Symmetric"
        ),
        ScaleDefinition(
            id = "augmented",
            name = "Augmented (Hexatonic)",
            shortName = "AUG",
            intervals = floatArrayOf(0f, 3f, 4f, 7f, 8f, 11f),
            category = "Symmetric"
        )
    )

    fun findById(id: String): ScaleDefinition = ALL.firstOrNull { it.id == id } ?: ALL[2]
}

data class SynthPatch(
    val id: String = "init",
    val name: String = "Warm Juno Pad",
    val category: String = "Pads",
    val isFactory: Boolean = true,

    // Oscillators
    val osc1Wave: Waveform = Waveform.SAW,
    val osc1Level: Float = 0.72f,
    val osc2Wave: Waveform = Waveform.TRIANGLE,
    val osc2Level: Float = 0.48f,
    val osc2Semitones: Int = 0,
    val osc2FineCents: Float = 9f,
    val subLevel: Float = 0.30f,
    val subOctave: Int = -1,
    val noiseLevel: Float = 0.04f,
    val glideMs: Float = 28f,

    // Magnetic assist: 0.0f = pure unquantized gradient (default)
    val magneticPull: Float = 0.0f,

    // Filter
    val filterMode: FilterMode = FilterMode.LOW_PASS,
    val filterCutoffHz: Float = 2600f,
    val filterResonance: Float = 0.24f,
    val filterDrive: Float = 0.16f,
    val filterEnvAmount: Float = 0.36f,
    val yAxisCutoffDepth: Float = 0.75f,

    // Amp ADSR (seconds)
    val attackSec: Float = 0.035f,
    val decaySec: Float = 0.28f,
    val sustainLevel: Float = 0.80f,
    val releaseSec: Float = 0.42f,

    // Filter Envelope (seconds)
    val filterAttackSec: Float = 0.02f,
    val filterDecaySec: Float = 0.38f,

    // LFO
    val lfoShape: LfoShape = LfoShape.SINE,
    val lfoRateHz: Float = 5.2f,
    val lfoPitchDepthCents: Float = 6f,
    val lfoFilterDepth: Float = 0.06f,
    val yAxisVibratoDepth: Float = 0.28f,

    // Effects
    val delayTimeMs: Float = 290f,
    val delayFeedback: Float = 0.34f,
    val delayMix: Float = 0.20f,
    val reverbSize: Float = 0.62f,
    val reverbDamping: Float = 0.42f,
    val reverbMix: Float = 0.24f,

    // Output
    val masterGain: Float = 0.78f
)

data class ScaleConfig(
    val rootPitchClass: Int = 2,
    val scaleId: String = "minor",
    val baseOctave: Int = 3,
    val scrollOctave: Float = 3.0f,
    val spanOctaves: Float = 2.0f,
    val dualRibbon: Boolean = false,
    val tuningA4Hz: Float = 440f
) {
    val scale: ScaleDefinition get() = ScaleLibrary.findById(scaleId)
    val rootFlatName: String get() = FLAT_NOTE_NAMES[((rootPitchClass % 12) + 12) % 12]
    val minMidi: Float get() = ((scrollOctave + 1f) * 12f + rootPitchClass)
    val maxMidi: Float get() = minMidi + spanOctaves * 12f
}

data class MappedScaleDegree(
    val midi: Float,
    val normalizedX: Float,
    val flatLabel: String,
    val degreeIndex: Int,
    val isRoot: Boolean,
    val isMicrotonal: Boolean,
    val octave: Int
)

data class ActivePitchInfo(
    val pointerId: Int,
    val ribbonIndex: Int,
    val midi: Float,
    val frequencyHz: Float,
    val flatNoteLabel: String,
    val centsOffset: Float,
    val normalizedX: Float,
    val normalizedY: Float
)

enum class KeyLabelMode(val displayName: String) {
    FULL("All: Note + Oct + Degree"),
    NOTE_OCT("Note + Octave"),
    DEGREE("Scale Degree"),
    ROOT_ONLY("Root Only")
}

enum class ArpMode(val label: String, val displayName: String) {
    UP("UP", "Up"),
    DOWN("DN", "Down"),
    UP_DOWN("U/D", "Up-Down"),
    RANDOM("RND", "Random")
}

enum class ArpDivision(val label: String, val beatsPerStep: Float) {
    QUARTER("1/4", 1.0f),
    EIGHTH("1/8", 0.5f),
    EIGHTH_TRIPLET("1/8T", 1f / 3f),
    SIXTEENTH("1/16", 0.25f)
}

data class ArpConfig(
    val enabled: Boolean = false,
    val bpm: Int = 120,
    val mode: ArpMode = ArpMode.UP,
    val division: ArpDivision = ArpDivision.EIGHTH,
    val octaves: Int = 1,
    val gate: Float = 0.6f
)

data class MetronomeConfig(
    val enabled: Boolean = false,
    val beatsPerBar: Int = 4,
    val volume: Float = 0.7f
)

data class RecordingInfo(
    val fileName: String,
    val path: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val timestampMs: Long
)

data class ChromaticKey(
    val midi: Float,
    val flatLabel: String,
    val octave: Int,
    val degreeIntervalLabel: String,
    val inScale: Boolean,
    val isRoot: Boolean,
    val isMicrotonal: Boolean,
    val isFlatAccidental: Boolean
)

object PitchMath {
    private val CHROMATIC_INTERVAL_LABELS: Array<String> = arrayOf(
        "1", "b2", "2", "b3", "3", "4", "b5", "5", "b6", "6", "b7", "7"
    )

    fun midiToHz(midi: Float, a4Hz: Float = 440f): Float {
        return (a4Hz * 2.0.pow((midi - 69.0) / 12.0)).toFloat()
    }

    fun hzToMidi(hz: Float, a4Hz: Float = 440f): Float {
        if (hz <= 0f) return 60f
        return (69.0 + 12.0 * log2(hz / a4Hz)).toFloat()
    }

    fun formatFlatNote(midi: Float, includeOctave: Boolean = true): Pair<String, Float> {
        val roundedMidi = midi.roundToInt()
        val cents = ((midi - roundedMidi) * 100f).coerceIn(-50f, 50f)
        val pitchClass = ((roundedMidi % 12) + 12) % 12
        val octave = (roundedMidi / 12) - 1
        val base = FLAT_NOTE_NAMES[pitchClass]
        val label = if (includeOctave) "$base$octave" else base
        return label to cents
    }

    fun formatScaleDegreeFlat(midi: Float): String {
        val nearestHalf = (midi * 2f).roundToInt() / 2f
        val frac = nearestHalf - floor(nearestHalf)
        return if (abs(frac - 0.5f) < 0.08f) {
            val upperSemi = (floor(nearestHalf).toInt() + 1)
            val pitchClass = ((upperSemi % 12) + 12) % 12
            val upperName = FLAT_NOTE_NAMES[pitchClass]
            if (upperName.endsWith("b")) {
                "${upperName.first()}¾b"
            } else {
                "${upperName}½b"
            }
        } else {
            val semi = nearestHalf.roundToInt()
            val pitchClass = ((semi % 12) + 12) % 12
            FLAT_NOTE_NAMES[pitchClass]
        }
    }

    /**
     * Returns strictly flat interval degree label relative to [rootPitchClass]
     * (e.g. "1", "b2", "2", "b3", "3", "4", "b5", "5", "b6", "6", "b7", "7",
     * or "2½b"/"3¾b" for microtonal quarter-flat intervals).
     */
    fun formatScaleDegreeInterval(midi: Float, rootPitchClass: Int): String {
        val rel = ((midi - rootPitchClass) % 12f + 12f) % 12f
        val nearestHalf = (rel * 2f).roundToInt() / 2f
        val wrappedHalf = ((nearestHalf % 12f) + 12f) % 12f
        val frac = wrappedHalf - floor(wrappedHalf)
        return if (abs(frac - 0.5f) < 0.08f) {
            val upperSemi = (floor(wrappedHalf).toInt() + 1) % 12
            val upperLabel = CHROMATIC_INTERVAL_LABELS[upperSemi]
            if (upperLabel.startsWith("b")) {
                "${upperLabel.drop(1)}¾b"
            } else {
                "${upperLabel}½b"
            }
        } else {
            val semi = (wrappedHalf.roundToInt()) % 12
            CHROMATIC_INTERVAL_LABELS[semi]
        }
    }

    fun mapScaleToRibbon(
        minMidi: Float,
        spanOctaves: Float,
        rootPitchClass: Int,
        scale: ScaleDefinition
    ): List<MappedScaleDegree> {
        val maxMidi = minMidi + spanOctaves * 12f
        val spanSemi = maxMidi - minMidi
        if (spanSemi <= 0f) return emptyList()

        val result = ArrayList<MappedScaleDegree>(32)
        val startOctave = floor((minMidi - rootPitchClass) / 12f).toInt() - 1
        val endOctave = floor((maxMidi - rootPitchClass) / 12f).toInt() + 2

        for (oct in startOctave..endOctave) {
            for (i in scale.intervals.indices) {
                val interval = scale.intervals[i]
                val midi = (oct * 12 + rootPitchClass) + interval
                if (midi in (minMidi - 0.001f)..(maxMidi + 0.001f)) {
                    val normX = ((midi - minMidi) / spanSemi).coerceIn(0f, 1f)
                    val isMicro = abs(interval - interval.roundToInt()) > 0.1f
                    val displayOct = (floor(midi / 12f).toInt()) - 1
                    val label = if (isMicro) {
                        formatScaleDegreeFlat(midi)
                    } else {
                        val pc = ((midi.roundToInt() % 12) + 12) % 12
                        FLAT_NOTE_NAMES[pc]
                    }
                    result.add(
                        MappedScaleDegree(
                            midi = midi,
                            normalizedX = normX,
                            flatLabel = label,
                            degreeIndex = i,
                            isRoot = i == 0,
                            isMicrotonal = isMicro,
                            octave = displayOct
                        )
                    )
                }
            }
        }
        return result
    }

    /**
     * Emits all 12 chromatic keys per octave across [minMidi..minMidi + spanOctaves * 12],
     * PLUS any quarter-tone microtonal steps belonging to [scale].
     * Each key indicates whether it belongs to the active scale so the keyboard can
     * highlight in-scale notes and dim non-scale keys while staying strictly flat-notated.
     */
    fun mapChromaticWithScaleHighlights(
        minMidi: Float,
        spanOctaves: Float,
        rootPitchClass: Int,
        scale: ScaleDefinition
    ): List<ChromaticKey> {
        val maxMidi = minMidi + spanOctaves * 12f
        if (maxMidi <= minMidi) return emptyList()

        val normRoot = ((rootPitchClass % 12) + 12) % 12
        val chromaticScaleSet = HashSet<Int>(scale.intervals.size)
        val microIntervals = ArrayList<Float>()
        for (interval in scale.intervals) {
            val isMicro = abs(interval - interval.roundToInt()) > 0.1f
            if (isMicro) {
                microIntervals.add(((interval % 12f) + 12f) % 12f)
            } else {
                chromaticScaleSet.add(((interval.roundToInt() % 12) + 12) % 12)
            }
        }

        val result = ArrayList<ChromaticKey>(48)
        val firstSemi = kotlin.math.ceil(minMidi.toDouble() - 0.001).toInt()
        val lastSemi = floor(maxMidi.toDouble() + 0.001).toInt()

        for (semi in firstSemi..lastSemi) {
            val pc = ((semi % 12) + 12) % 12
            val relSemi = ((semi - normRoot) % 12 + 12) % 12
            val label = FLAT_NOTE_NAMES[pc]
            val oct = (floor(semi / 12.0).toInt()) - 1
            val inScale = relSemi in chromaticScaleSet
            result.add(
                ChromaticKey(
                    midi = semi.toFloat(),
                    flatLabel = label,
                    octave = oct,
                    degreeIntervalLabel = CHROMATIC_INTERVAL_LABELS[relSemi],
                    inScale = inScale,
                    isRoot = relSemi == 0,
                    isMicrotonal = false,
                    isFlatAccidental = label.endsWith("b")
                )
            )
        }

        // Insert active microtonal quarter-tone steps from the scale at their exact pitch positions
        if (microIntervals.isNotEmpty()) {
            val startOct = floor((minMidi - normRoot) / 12f).toInt() - 1
            val endOct = floor((maxMidi - normRoot) / 12f).toInt() + 2
            for (oct in startOct..endOct) {
                for (mi in microIntervals) {
                    val midi = (oct * 12 + normRoot) + mi
                    if (midi in (minMidi - 0.001f)..(maxMidi + 0.001f)) {
                        val octDisp = (floor(midi / 12f).toInt()) - 1
                        result.add(
                            ChromaticKey(
                                midi = midi,
                                flatLabel = formatScaleDegreeFlat(midi),
                                octave = octDisp,
                                degreeIntervalLabel = formatScaleDegreeInterval(midi, normRoot),
                                inScale = true,
                                isRoot = false,
                                isMicrotonal = true,
                                isFlatAccidental = false
                            )
                        )
                    }
                }
            }
            result.sortBy { it.midi }
        }

        return result
    }

    fun applyContinuousMagnet(
        rawMidi: Float,
        rootPitchClass: Int,
        scale: ScaleDefinition,
        pull: Float
    ): Float {
        if (pull <= 0.001f) return rawMidi

        val rel = rawMidi - rootPitchClass
        val oct = floor(rel / 12f).toInt()
        val intervals = scale.intervals

        var lowerMidi = Float.NEGATIVE_INFINITY
        var upperMidi = Float.POSITIVE_INFINITY

        for (octOffset in -1..1) {
            for (interval in intervals) {
                val candidate = rootPitchClass + (oct + octOffset) * 12f + interval
                if (candidate <= rawMidi && candidate > lowerMidi) {
                    lowerMidi = candidate
                }
                if (candidate >= rawMidi && candidate < upperMidi) {
                    upperMidi = candidate
                }
            }
        }

        val span = upperMidi - lowerMidi
        if (span <= 0.0001f || !lowerMidi.isFinite() || !upperMidi.isFinite()) return rawMidi

        val u = ((rawMidi - lowerMidi) / span).coerceIn(0f, 1f)
        val sCurve = u - (sin(2f * Math.PI.toFloat() * u) / (2f * Math.PI.toFloat()))
        val strength = (pull.coerceIn(0f, 1f) * 0.82f)
        val warpedU = u + (sCurve - u) * strength
        return lowerMidi + warpedU * span
    }
}
