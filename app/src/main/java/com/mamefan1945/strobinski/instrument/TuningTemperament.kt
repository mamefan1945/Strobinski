package com.mamefan1945.strobinski.instrument

import kotlin.math.pow

/** Reference pitch offsets are anchored so A4 always remains the configured reference frequency. */
enum class TuningTemperament(val displayName: String, private val cMajorOffsets: DoubleArray) {
    EQUAL("Equal temperament", doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
    JUST_C("Just intonation (C major)", doubleArrayOf(0.0, -13.686, 3.910, -9.775, 15.641, -1.955, -15.641, 1.955, -11.731, 13.686, -3.910, 17.596)),
    PYTHAGOREAN_C("Pythagorean (C)", doubleArrayOf(0.0, 13.686, 3.910, 17.596, -5.865, 7.820, -9.776, 1.955, 15.641, -1.955, 11.731, -5.865));

    fun offsetCents(midiNote: Int): Double {
        val pitchClass = Math.floorMod(midiNote, 12)
        return cMajorOffsets[pitchClass] - cMajorOffsets[9]
    }

    /** Frequency of a MIDI note with A4 anchored to the configured reference. */
    fun targetFrequency(referenceHz: Double, midiNote: Int): Double {
        return referenceHz * 2.0.pow(
            (midiNote - 69) / 12.0 + offsetCents(midiNote) / 1200.0
        )
    }
}
