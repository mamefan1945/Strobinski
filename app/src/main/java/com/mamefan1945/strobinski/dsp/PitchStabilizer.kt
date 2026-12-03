package com.mamefan1945.strobinski.dsp

import kotlin.math.abs
import kotlin.math.ln

/**
 * Rejects isolated pitch spikes and stabilizes small frame-to-frame jitter.
 * Strong, confident note changes snap immediately instead of being averaged.
 */
class PitchStabilizer(
    private val historySize: Int = 3,
    private val snapThresholdCents: Double = 150.0,
    private val snapConfidence: Double = 0.90
) {
    private val history = ArrayDeque<PitchEstimate>()
    private var lastStable: PitchEstimate? = null

    init {
        require(historySize >= 1)
        require(snapThresholdCents > 0.0)
    }

    fun update(candidate: PitchEstimate?): PitchEstimate? {
        if (candidate?.isUsable != true) {
            history.clear()
            lastStable = null
            return null
        }

        val previous = lastStable
        if (previous != null) {
            val cents = 1200.0 * ln(candidate.frequencyHz / previous.frequencyHz) / ln(2.0)
            if (abs(cents) >= snapThresholdCents) {
                if (candidate.confidence < snapConfidence) return previous
                history.clear()
            }
        }

        history.addLast(candidate)
        while (history.size > historySize) history.removeFirst()

        val frequency = if (history.size < historySize) {
            candidate.frequencyHz
        } else {
            history.map { it.frequencyHz }.sorted()[history.size / 2]
        }
        return candidate.copy(frequencyHz = frequency).also { lastStable = it }
    }
}
