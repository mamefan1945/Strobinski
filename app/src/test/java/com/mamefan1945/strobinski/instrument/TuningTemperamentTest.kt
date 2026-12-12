package com.mamefan1945.strobinski.instrument

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Test

class TuningTemperamentTest {
    @Test fun equalTemperamentHasNoPitchOffsets() {
        for (midi in 0..127) assertEquals(0.0, TuningTemperament.EQUAL.offsetCents(midi), 0.0001)
    }

    @Test fun configuredA4RemainsTheReferenceInEveryTemperament() {
        TuningTemperament.entries.forEach {
            assertEquals(0.0, it.offsetCents(69), 0.0001)
        }
    }

    @Test fun nonEqualTemperamentsApplyDistinctOffsets() {
        assertEquals(-13.686 - 13.686, TuningTemperament.JUST_C.offsetCents(61), 0.01)
        assertEquals(13.686 + 1.955, TuningTemperament.PYTHAGOREAN_C.offsetCents(61), 0.01)
    }
    @Test fun targetFrequencyMatchesTheSelectedTemperamentOffset() {
        val reference = 442.0
        TuningTemperament.entries.forEach { temperament ->
            for (midi in 48..84) {
                val expected = reference * 2.0.pow(
                    (midi - 69) / 12.0 + temperament.offsetCents(midi) / 1200.0
                )
                assertEquals(expected, temperament.targetFrequency(reference, midi), 1e-9)
            }
            assertEquals(reference, temperament.targetFrequency(reference, 69), 1e-9)
        }
    }

}
