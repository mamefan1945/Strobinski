package com.mamefan1945.strobinski

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


private enum class KavalHoleState { OPEN, HALF, CLOSED, SUPPORT }
private data class KavalFingering(val note: String, val register: String, val holes: String) {
    // Seven front holes, top to bottom, followed by the rear thumb hole.
    // Support is a holding annotation on a front hole, never an extra hole or thumb state.
    init {
        require(holes.length == 8) { "A kaval fingering must contain seven front holes and one thumb hole" }
        require(holes.take(7).all { it in "OHCS" }) { "Front-hole states must be O, H, C, or S" }
        require(holes[7] in "OHC") { "The thumb hole cannot be a support hole" }
    }
    val states: List<KavalHoleState> get() = holes.map {
        when (it) {
            'O' -> KavalHoleState.OPEN
            'H' -> KavalHoleState.HALF
            'S' -> KavalHoleState.SUPPORT
            else -> KavalHoleState.CLOSED
        }
    }
}

/**
 * Transcribed once from Zhivko Vasilev's D-kaval fingering chart.
 * Seven front holes (top-to-bottom) followed by the thumb hole.\n * O=open, H=half-covered, C=covered, S=covered support. The app uses only this bundled data;
 * the reference PDF is not downloaded, rendered, or required at runtime.
 */
private val dKavalFingerings = listOf(
    // Low register — transcribed from page 1, left to right.
    KavalFingering("D4", "Low", "CCCCCCCC"),
    KavalFingering("D#4", "Low", "CCCCCC HC".replace(" ", "")),
    KavalFingering("E4", "Low", "CCCCCCOC"),
    KavalFingering("F4", "Low", "CCCCCOOC"),
    KavalFingering("F#4", "Low", "CCCCOOOC"),
    KavalFingering("G4", "Low", "CCCOOOSC"),
    KavalFingering("G#4", "Low", "CCOOOOSC"),
    KavalFingering("A4", "Low", "COOOOOSC"),
    KavalFingering("A#4", "Low", "OSOOOOSC"),
    KavalFingering("B4", "Low", "CCCCCCSO"),
    KavalFingering("C5", "Low", "OOSOOOSO"),

    // Low-middle register.
    KavalFingering("D5", "Low-mid", "CCCCCCCC"),
    KavalFingering("D#5", "Low-mid", "CCCCCC HC".replace(" ", "")),
    KavalFingering("E5", "Low-mid", "CCCCCCOC"),
    KavalFingering("F5", "Low-mid", "CCCCCOOC"),
    KavalFingering("F#5", "Low-mid", "CCCCOOOC"),
    KavalFingering("G5", "Low-mid", "CCCOOOSC"),
    KavalFingering("G#5", "Low-mid", "CCOOOOSC"),
    KavalFingering("A5", "Low-mid", "COOOOOSC"),
    KavalFingering("A#5", "Low-mid", "OCOOOOSC"),

    // High-middle register.
    KavalFingering("A5", "High-mid", "CCCCCCCC"),
    KavalFingering("A#5", "High-mid", "CCCCCC HC".replace(" ", "")),
    KavalFingering("B5", "High-mid", "CCCCCCOC"),
    KavalFingering("C6", "High-mid", "CCCCCOOC"),
    KavalFingering("C#6", "High-mid", "CCCCOOOC"),
    KavalFingering("D6", "High-mid", "CCCOOOSC"),
    KavalFingering("D#6", "High-mid", "CCOOOOSC"),
    KavalFingering("E6", "High-mid", "COOOOOSC"),
    KavalFingering("F6", "High-mid", "OSOOOOSC"),
    KavalFingering("F#6", "High-mid", "COOOOOSO"),

    // High register.
    KavalFingering("F#6", "High", "CCCCOOCC"),
    KavalFingering("G6", "High", "CCCOOOCC"),
    KavalFingering("G#6", "High", "CCOOO OCC".replace(" ", "")),
    KavalFingering("A6", "High", "COOOOOCC"),
    KavalFingering("A#6", "High", "COCCOOCC"),
    KavalFingering("B6", "High", "OCCOOOCC"),
    KavalFingering("C7", "High", "CCCCCCOC"),
    KavalFingering("C#7", "High", "CCOCCOOC")
)

private fun normalizeKavalNote(note: String): String =
    note.trim().replace("♯", "#").replace("♭", "b")

@Composable
internal fun KavalFingeringChart(instrumentId: String, presetId: String, detectedNote: String?, compact: Boolean = false) {
    if (instrumentId != "bulgarian_kaval" || presetId != "d") return
    val note = detectedNote?.let(::normalizeKavalNote)
    val matchingFingerings = note?.let { n -> dKavalFingerings.filter { it.note == n } }.orEmpty()
    // Some notes have multiple source-chart patterns in different register sections.
    // Never silently choose one when the chart does not identify a unique pattern.
    val fingering = matchingFingerings.singleOrNull()
    Column(
        Modifier.fillMaxWidth().height(112.dp).background(Color(0xFF111821), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("BULGARIAN KAVAL · D", color = Color(0xFF5BE7D0), fontSize = 8.sp,
                letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(fingering?.note ?: detectedNote ?: "LISTENING",
                color = Color(0xFFF3F7FA), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                matchingFingerings.isEmpty() -> Text(
                    "Play a charted D-kaval note",
                    color = Color(0xFF8493A5), fontSize = 9.sp
                )
                matchingFingerings.size == 1 -> KavalPatternRow(matchingFingerings.single(), matchingFingerings.single().register, compact = false)
                else -> Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    matchingFingerings.forEachIndexed { index, pattern ->
                        KavalPatternRow(pattern, pattern.register, compact = true)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("●", color = Color.White, fontSize = 9.sp); Text(" open  ", color = Color(0xFF8493A5), fontSize = 8.sp)
            Text("◐", color = Color.White, fontSize = 9.sp); Text(" half  ", color = Color(0xFF8493A5), fontSize = 8.sp)
            Text("●", color = Color(0xFF080808), fontSize = 9.sp); Text(" covered  ", color = Color(0xFF8493A5), fontSize = 8.sp)
            Text("▨", color = Color.White, fontSize = 9.sp); Text(" support", color = Color(0xFF8493A5), fontSize = 8.sp)
        }
    }
}

@Composable
private fun KavalPatternRow(fingering: KavalFingering, label: String?, compact: Boolean) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        if (label != null) {
            Text(label, color = Color(0xFF5BE7D0), fontSize = 7.sp, lineHeight = 8.sp)
        }
        Canvas(Modifier.fillMaxWidth().height(if (compact) 31.dp else 66.dp)) {
            val radius = (if (compact) 4.5f else 7f).dp.toPx()
            val step = minOf((if (compact) 22f else 30f).dp.toPx(), (size.width - 48.dp.toPx()) / 6f)
            val firstX = size.width / 2f - step * 3f
            val frontY = if (compact) 22.dp.toPx() else 42.dp.toPx()
            fingering.states.take(7).forEachIndexed { index, state ->
                drawKavalDot(firstX + step * index, frontY, radius, state)
            }
            drawKavalDot(firstX - 19.dp.toPx(), if (compact) 6.dp.toPx() else 13.dp.toPx(), radius, fingering.states[7])
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawKavalDot(
    x: Float, y: Float, radius: Float, state: KavalHoleState
) {
    val center = androidx.compose.ui.geometry.Offset(x, y)
    val innerRadius = radius * 0.78f
    drawCircle(Color(0xFF526171), radius, center)
    drawCircle(Color.White, innerRadius, center)
    when (state) {
        KavalHoleState.OPEN -> Unit
        KavalHoleState.HALF -> drawArc(
            color = Color(0xFF080808),
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = androidx.compose.ui.geometry.Offset(x - innerRadius, y - innerRadius),
            size = androidx.compose.ui.geometry.Size(innerRadius * 2f, innerRadius * 2f)
        )
        KavalHoleState.CLOSED -> drawCircle(Color(0xFF080808), innerRadius, center)
        KavalHoleState.SUPPORT -> {
            // Hatched covered support marker in one of the existing seven positions.
            // This visual holding aid does not alter the detected pitch.
            drawCircle(Color(0xFF080808), innerRadius, center)
            val hatch = androidx.compose.ui.graphics.Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(x - innerRadius, y - innerRadius, x + innerRadius, y + innerRadius))
            }
            clipPath(hatch) {
                val span = innerRadius * 2.8f
                var offset = -span
                while (offset <= span) {
                    drawLine(
                        color = Color.White,
                        start = androidx.compose.ui.geometry.Offset(x - span, y + offset),
                        end = androidx.compose.ui.geometry.Offset(x + span, y + offset - span),
                        strokeWidth = 1.15.dp.toPx()
                    )
                    offset += 3.dp.toPx()
                }
            }
        }
    }
}
