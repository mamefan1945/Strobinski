package com.mamefan1945.strobinski

import kotlin.math.roundToInt

/** Maps the saved 2..8 density control to all seven ring marker counts. */
internal fun strobeMarkerCounts(stripeDensity: Int): List<Int> {
    val scale = stripeDensity.coerceIn(2, 8) / 4f
    return (0 until 7).map { ring ->
        ((256 shr ring) * scale).roundToInt().coerceAtLeast(2)
    }
}
