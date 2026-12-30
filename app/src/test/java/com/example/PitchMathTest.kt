package com.example

import com.example.audio.FLAT_NOTE_NAMES
import com.example.audio.PitchMath
import com.example.audio.ScaleLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PitchMathTest {

    @Test
    fun flatNoteNamesContainZeroSharps() {
        for (name in FLAT_NOTE_NAMES) {
            assertFalse("Note name must use flats only: $name", name.contains("#"))
        }
        assertEquals("Db", FLAT_NOTE_NAMES[1])
        assertEquals("Eb", FLAT_NOTE_NAMES[3])
        assertEquals("Gb", FLAT_NOTE_NAMES[6])
        assertEquals("Ab", FLAT_NOTE_NAMES[8])
        assertEquals("Bb", FLAT_NOTE_NAMES[10])
    }

    @Test
    fun allScalesMapStrictlyFlatNotesWithNoSharps() {
        for (scale in ScaleLibrary.ALL) {
            for (root in 0..11) {
                val mapped = PitchMath.mapScaleToRibbon(
                    minMidi = 48f + root,
                    spanOctaves = 2.0f,
                    rootPitchClass = root,
                    scale = scale
                )
                assertTrue("Scale ${scale.name} should emit markers", mapped.isNotEmpty())
                for (deg in mapped) {
                    assertFalse(
                        "Sharp detected in ${scale.name} root $root: ${deg.flatLabel}",
                        deg.flatLabel.contains("#")
                    )
                    assertTrue(deg.normalizedX in 0f..1f)
                }
            }
        }
    }

    @Test
    fun continuousPitchRoundTripAndZeroQuantization() {
        val testMidi = 63.37f // microtonal pitch between Eb4 and E4
        val hz = PitchMath.midiToHz(testMidi, 440f)
        val back = PitchMath.hzToMidi(hz, 440f)
        assertEquals(testMidi, back, 0.001f)

        // When magneticPull is 0f, pitch MUST remain 100% untouched (pure gradient)
        val scale = ScaleLibrary.findById("major")
        val untouched = PitchMath.applyContinuousMagnet(
            rawMidi = testMidi,
            rootPitchClass = 0,
            scale = scale,
            pull = 0f
        )
        assertEquals(testMidi, untouched, 0.0001f)
    }

    @Test
    fun magneticPullStaysSmoothAndMonotonic() {
        val scale = ScaleLibrary.findById("shur")
        var prev = PitchMath.applyContinuousMagnet(50f, 2, scale, 0.75f)
        var step = 50.05f
        while (step <= 62f) {
            val pulled = PitchMath.applyContinuousMagnet(
                rawMidi = step,
                rootPitchClass = 2,
                scale = scale,
                pull = 0.75f
            )
            assertTrue("Must remain monotonic at $step ($pulled < $prev)", pulled >= prev - 0.0001f)
            assertTrue("Must stay liquid continuous near $step (delta=${pulled - prev})", abs(pulled - prev) < 0.12f)
            prev = pulled
            step += 0.05f
        }
    }

    @Test
    fun chromaticKeysHighlightScaleAndStayStrictlyFlat() {
        val minor = ScaleLibrary.findById("minor")
        val keys = PitchMath.mapChromaticWithScaleHighlights(
            minMidi = 60f,
            spanOctaves = 1.0f,
            rootPitchClass = 0, // C minor
            scale = minor
        )
        assertEquals(13, keys.size) // C4..C5 inclusive
        val inScaleLabels = keys.filter { it.inScale }.map { it.flatLabel }
        assertTrue(inScaleLabels.containsAll(listOf("C", "D", "Eb", "F", "G", "Ab", "Bb")))
        assertFalse(keys.first { it.flatLabel == "Db" }.inScale)
        assertEquals("1", keys.first { it.flatLabel == "C" }.degreeIntervalLabel)
        assertEquals("b3", keys.first { it.flatLabel == "Eb" }.degreeIntervalLabel)
        assertEquals("b7", keys.first { it.flatLabel == "Bb" }.degreeIntervalLabel)

        for (scale in ScaleLibrary.ALL) {
            val allKeys = PitchMath.mapChromaticWithScaleHighlights(48f, 2f, 2, scale)
            for (k in allKeys) {
                assertFalse("Sharp in key label: ${k.flatLabel}", k.flatLabel.contains("#"))
                assertFalse("Sharp in degree label: ${k.degreeIntervalLabel}", k.degreeIntervalLabel.contains("#"))
            }
        }
    }

    @Test
    fun microtonalChromaticMapIncludesQuarterToneSteps() {
        val shur = ScaleLibrary.findById("shur") // intervals: 0, 1.5, 3, 5, 7, 8, 10
        val keys = PitchMath.mapChromaticWithScaleHighlights(
            minMidi = 50f, // D3
            spanOctaves = 1.0f,
            rootPitchClass = 2, // D
            scale = shur
        )
        val microKeys = keys.filter { it.isMicrotonal }
        assertTrue("Shur should include quarter-tone microtonal key", microKeys.isNotEmpty())
        assertTrue(microKeys.all { it.inScale && !it.flatLabel.contains("#") && !it.degreeIntervalLabel.contains("#") })
    }
}
