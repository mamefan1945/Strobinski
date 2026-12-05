package com.mamefan1945.strobinski.instrument

/** Reference pitch offsets are anchored so A4 always remains the configured reference frequency. */
enum class TuningTemperament(val displayName: String, private val cMajorOffsets: DoubleArray) {
    EQUAL("Equal temperament", doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
    JUST_C("Just intonation (C major)", doubleArrayOf(0.0, -13.686, 3.910, -9.775, 15.641, -1.955, -15.641, 1.955, -11.731, 13.686, -3.910, 17.596)),
    PYTHAGOREAN_C("Pythagorean (C)", doubleArrayOf(0.0, 13.686, 3.910, 17.596, -5.865, 7.820, -9.776, 1.955, 15.641, -1.955, 11.731, -5.865));

    fun offsetCents(midiNote: Int): Double {
        val pitchClass = Math.floorMod(midiNote, 12)
        return cMajorOffsets[pitchClass] - cMajorOffsets[9]
    }
}
