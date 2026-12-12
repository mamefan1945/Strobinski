package com.mamefan1945.strobinski

import org.junit.Assert.assertEquals
import org.junit.Test

class StrobeDensityTest {
    @Test fun defaultDensityPreservesSevenRingCounts() {
        assertEquals(listOf(256, 128, 64, 32, 16, 8, 4), strobeMarkerCounts(4))
    }

    @Test fun densityControlChangesAllRingCountsProportionally() {
        assertEquals(listOf(128, 64, 32, 16, 8, 4, 2), strobeMarkerCounts(2))
        assertEquals(listOf(512, 256, 128, 64, 32, 16, 8), strobeMarkerCounts(8))
    }

    @Test fun densityIsClampedToSupportedRange() {
        assertEquals(strobeMarkerCounts(2), strobeMarkerCounts(-10))
        assertEquals(strobeMarkerCounts(8), strobeMarkerCounts(99))
    }
}
