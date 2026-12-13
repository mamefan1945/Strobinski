package com.mamefan1945.strobinski.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class YinPitchDetectorTest {
    // Match the production analysis stream after 4:1 decimation.
    private val detector = YinPitchDetector(sampleRate = 12_000)

    private fun tone(frequency: Double, harmonics: Boolean = false): FloatArray {
        val n = 4_096
        return FloatArray(n) { i ->
            val t = i.toDouble() / 12_000.0
            val fundamental = sin(2.0 * PI * frequency * t) * if (harmonics) 0.18 else 0.8
            val overtone = if (harmonics) sin(4.0 * PI * frequency * t) * 0.65 + sin(6.0 * PI * frequency * t) * 0.3 else 0.0
            (fundamental + overtone).toFloat()
        }
    }

    @Test fun detectsConcertA() {
        val result = detector.estimate(tone(440.0))
        assertNotNull(result)
        assertEquals(440.0, result!!.frequencyHz, 0.15)
    }

    @Test fun detectsLowBassFundamental() {
        val result = detector.estimate(tone(41.203, harmonics = true))
        assertNotNull(result)
        assertEquals(41.203, result!!.frequencyHz, 0.25)
    }

    @Test fun detectsHarmonicDominantSignalWithoutOctaveError() {
        val result = detector.estimate(tone(110.0, harmonics = true))
        assertNotNull(result)
        assertTrue("Expected fundamental, got ${result!!.frequencyHz}", kotlin.math.abs(result.frequencyHz - 110.0) < 0.5)
    }

    @Test fun confidenceUsesNormalizedDifferenceAndRemainsUsableAcrossInstrumentRange() {
        val frequencies = listOf(27.5, 30.868, 41.203, 82.407, 110.0, 440.0, 1760.0)
        frequencies.forEach { frequency ->
            val result = detector.estimate(tone(frequency))
            assertNotNull("No estimate for $frequency Hz", result)
            assertTrue("Confidence not normalized for $frequency Hz: ${result!!.confidence}",
                result.confidence in 0.0..1.0)
            assertTrue("Clean tone should be usable at $frequency Hz: ${result.confidence}",
                result.isUsable)
            assertEquals(frequency, result.frequencyHz, maxOf(0.3, frequency * 0.002))
        }
    }


    @Test fun remainsAccurateAcrossPhaseAndInputLevelWithDcOffsetAndLowNoise() {
        val random = Random(7319)
        val frequencies = listOf(27.5, 82.407, 110.0, 440.0, 1_760.0)
        val phases = listOf(0.0, 0.73, 1.91)
        frequencies.forEach { frequency ->
            phases.forEach { phase ->
                val amplitude = 0.22
                val samples = FloatArray(4_096) { i ->
                    val time = i.toDouble() / 12_000.0
                    val signal = amplitude * sin(2.0 * PI * frequency * time + phase)
                    val noise = (random.nextDouble() - 0.5) * 0.004
                    (0.12 + signal + noise).toFloat()
                }
                val result = detector.estimate(samples)
                assertNotNull("No estimate for $frequency Hz at phase $phase", result)
                assertTrue("Unusable estimate for $frequency Hz at phase $phase: ${result!!.confidence}",
                    result.isUsable)
                val relativeError = kotlin.math.abs(result!!.frequencyHz - frequency) / frequency
                assertTrue(
                    "Frequency error at $frequency Hz, phase $phase: ${result.frequencyHz} Hz",
                    relativeError < 0.0025
                )
            }
        }
    }

    @Test fun instrumentSpecificRangeRejectsNotesOutsideSelectedInstrumentRange() {
        val pianoLikeDetector = YinPitchDetector(sampleRate = 12_000)
        pianoLikeDetector.setFrequencyRange(80.0, 1_000.0)
        assertNotNull(pianoLikeDetector.estimate(tone(440.0)))
        assertEquals(null, pianoLikeDetector.estimate(tone(41.203)))
        val aboveRange = pianoLikeDetector.estimate(tone(1_760.0))
        assertTrue("Detector must not return a pitch above its configured maximum",
            aboveRange == null || aboveRange.frequencyHz <= 1_000.0)
    }

    @Test fun rejectsSilenceAndBroadbandNoise() {
        assertEquals(null, detector.estimate(FloatArray(4_096)))
        val random = Random(42)
        val noise = FloatArray(4_096) { random.nextFloat() * 0.8f - 0.4f }
        assertEquals(null, detector.estimate(noise))
    }

    @Test fun rejectsLowConfidenceOctaveSpike() {
        val stabilizer = PitchStabilizer()
        val first = PitchEstimate(440.0, 0.99, 0.1)
        stabilizer.update(first)
        val second = stabilizer.update(first.copy(frequencyHz = 440.1))
        val spike = stabilizer.update(first.copy(frequencyHz = 880.0, confidence = 0.80))
        assertEquals(440.1, second!!.frequencyHz, 0.01)
        assertEquals(440.1, spike!!.frequencyHz, 0.01)
    }

    @Test fun confidentNewNoteSnapsImmediately() {
        val stabilizer = PitchStabilizer()
        stabilizer.update(PitchEstimate(440.0, 0.99, 0.1))
        val changed = stabilizer.update(PitchEstimate(659.255, 0.99, 0.1))
        assertEquals(659.255, changed!!.frequencyHz, 0.001)
    }

}
