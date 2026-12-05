package com.mamefan1945.strobinski.instrument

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
}
