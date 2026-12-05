package com.mamefan1945.strobinski.dsp

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class HarmonicAnalyzerTest {
    @Test fun measuresPartialsIndependentlyIncludingInharmonicity() {
        val sampleRate = 12_000
        val n = 4_096
        val frequencies = doubleArrayOf(110.0, 220.0, 331.5)
        val amplitudes = doubleArrayOf(0.8, 0.45, 0.3)
        val samples = FloatArray(n) { i ->
            val t = i.toDouble() / sampleRate
            frequencies.indices.sumOf { h ->
                amplitudes[h] * sin(2.0 * PI * frequencies[h] * t)
            }.toFloat()
        }
        val measured = HarmonicAnalyzer(sampleRate).estimate(samples, 110.0)
        for (i in frequencies.indices) {
            assertNotNull("Missing partial ${i + 1}", measured[i])
            assertTrue(
                "Partial ${i + 1}: expected ${frequencies[i]}, got ${measured[i]}",
                kotlin.math.abs(measured[i]!! - frequencies[i]) < 1.2
            )
        }
        assertTrue("Third partial must not be forced to 3x fundamental",
            kotlin.math.abs(measured[2]!! - measured[0]!! * 3.0) > 0.5)
    }
    @Test fun fullRateAnalysisCanMeasureHarmonicsAboveSixKilohertz() {
        val sampleRate = 48_000
        val n = 8_192
        val fundamental = 2_400.0
        val samples = FloatArray(n) { i ->
            val t = i.toDouble() / sampleRate
            (0.8 * sin(2.0 * PI * fundamental * t) +
                0.45 * sin(2.0 * PI * fundamental * 2.0 * t) +
                0.3 * sin(2.0 * PI * fundamental * 3.0 * t)).toFloat()
        }
        val measured = HarmonicAnalyzer(sampleRate, 12_000.0).estimate(samples, fundamental)
        assertNotNull("Third harmonic above 6 kHz should be measurable", measured[2])
        assertTrue(kotlin.math.abs(measured[2]!! - 7_200.0) < 8.0)

        val limitedAnalyzer = HarmonicAnalyzer(sampleRate, 12_000.0)
        limitedAnalyzer.setMaxAnalysisFrequencyHz(6_000.0)
        val limited = limitedAnalyzer.estimate(samples, fundamental)
        assertTrue("Configured ceiling must exclude the 7.2 kHz partial", limited[2] == null)
    }

}
