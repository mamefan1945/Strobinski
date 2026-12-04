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
        val frequencies = doubleArrayOf(110.0, 220.0, 331.5, 444.0)
        val amplitudes = doubleArrayOf(0.8, 0.45, 0.3, 0.2)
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
}
