package com.mamefan1945.strobinski

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val VisualMetal = Color(0xFF8796A6)
private val VisualString = Color(0xFFD5DCE3)
private val VisualAccent = Color(0xFF5BE7D0)

@Composable
internal fun InstrumentNoteVisual(
    instrumentId: String, presetId: String, strings: List<String>,
    detectedNote: String?, activeStringIndex: Int?
) {
    if (instrumentId == "bulgarian_kaval" && presetId == "d") {
        KavalFingeringChart(instrumentId, presetId, detectedNote, compact = true)
        return
    }
    val title = when (instrumentId) {
        "guitar" -> "GUITAR · HEADSTOCK / FIRST FIVE FRETS"
        "bass_guitar" -> "BASS · NECK / FRETS"
        "piano" -> "PIANO · DETECTED KEY"
        "violin" -> "VIOLIN · STRINGS"
        "viola" -> "VIOLA · STRINGS"
        "cello" -> "CELLO · STRINGS"
        "mandolin" -> "MANDOLIN · STRINGS"
        "banjo" -> "BANJO · STRINGS"
        "turkish_oud" -> {
            val pegPair = activeStringIndex?.let(::oudPegNumbers)
            if (pegPair == null) "OUD · 11-PEG LAYOUT"
            else "OUD · COURSE ${6 - activeStringIndex} · PEG${if (pegPair.size == 1) "" else "S"} ${pegPair.joinToString(" & ")}"
        }
        "flute" -> "FLUTE · NOTE REFERENCE"
        "armenian_duduk" -> "DUDUK · NOTE REFERENCE"
        "turkish_ney" -> "NEY · NOTE REFERENCE"
        else -> "DETECTED NOTE"
    }
    val visualHeight = if (instrumentId == "armenian_duduk") 164.dp else 112.dp
    Column(Modifier.fillMaxWidth().height(visualHeight).background(Color(0xFF111821), RoundedCornerShape(14.dp))
        .padding(horizontal = 10.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = VisualAccent, fontSize = 8.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(detectedNote ?: "LISTENING", color = if (detectedNote == null) Color(0xFF8493A5) else Color(0xFFF3F7FA),
                fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 3.dp, vertical = 1.dp)) {
            val w = size.width
            val h = size.height
            val noteMidi = detectedNote?.let(::visualMidi)
            if (instrumentId == "turkish_oud") {
                // Conventional 11-peg Turkish oud layout, viewed from the back.
                // Course indices are bass to treble: 11; 9/10; 7/8; 5/6; 3/4; 1/2.
                val center = w / 2f
                val pegRadius = 5.dp.toPx()
                val activePegs = activeStringIndex?.let(::oudPegNumbers)?.toSet() ?: emptySet()
                val rows = listOf(
                    Triple(10, -1f, 0), Triple(11, 1f, 0),
                    Triple(9, -1f, 1), Triple(8, 1f, 1),
                    Triple(6, -1f, 2), Triple(7, 1f, 2),
                    Triple(5, -1f, 3), Triple(2, 1f, 3),
                    Triple(4, -1f, 4), Triple(1, 1f, 4),
                    Triple(3, -1f, 5)
                )
                drawRoundRect(Color(0xFF5B4636), Offset(center - 9.dp.toPx(), 2f),
                    Size(18.dp.toPx(), h - 4f), cornerRadius = CornerRadius(7.dp.toPx()))
                val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textSize = 8.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                }
                rows.forEach { (number, side, row) ->
                    val y = h * (row + 0.5f) / 6f
                    val x = center + side * 25.dp.toPx()
                    val active = number in activePegs
                    drawLine(VisualMetal, Offset(center + side * 8.dp.toPx(), y), Offset(x, y), 2.dp.toPx())
                    drawCircle(if (active) VisualAccent else Color(0xFFB5A18A), pegRadius, Offset(x, y))
                    drawCircle(Color(0xFF202A35), pegRadius * 0.35f, Offset(x, y))
                    drawContext.canvas.nativeCanvas.drawText(number.toString(),
                        x + side * 11.dp.toPx(), y + 3.dp.toPx(), labelPaint)
                }
            } else if (instrumentId == "piano") {
                val whiteCount = 14
                val keyW = w / whiteCount
                val whiteNotes = listOf(0, 2, 4, 5, 7, 9, 11)
                for (i in 0 until whiteCount) {
                    val midi = 48 + (i / 7) * 12 + whiteNotes[i % 7]
                    val active = noteMidi != null && midi == noteMidi
                    drawRect(if (active) VisualAccent else Color(0xFFE5E9ED), Offset(i * keyW, 3f), Size(keyW - 1f, h - 6f))
                    drawRect(Color(0xFF202A35), Offset(i * keyW, 3f), Size(keyW - 1f, h - 6f), style = Stroke(1f))
                }
                // Black keys sit over the white keys, but must still show the
                // detected pitch when the active note is a sharp/flat.
                val blackAfter = listOf(0, 1, 3, 4, 5)
                val blackSemitoneOffsets = listOf(1, 3, 6, 8, 10)
                for (octave in 0..1) for (index in blackAfter.indices) {
                    val position = blackAfter[index]
                    val midi = 48 + octave * 12 + blackSemitoneOffsets[index]
                    val active = noteMidi != null && midi == noteMidi
                    val x = (octave * 7 + position + 1) * keyW - keyW * 0.28f
                    drawRoundRect(if (active) VisualAccent else Color(0xFF202A35),
                        Offset(x, 3f), Size(keyW * 0.56f, h * 0.57f))
                    drawRoundRect(if (active) VisualAccent.copy(alpha = 0.9f) else Color(0xFF080B10),
                        Offset(x, 3f), Size(keyW * 0.56f, h * 0.57f), style = Stroke(1f))
                }
            } else if (instrumentId == "armenian_duduk") {
                // Armenian duduk: straight cylindrical body, with the reed at the TOP.
                // The reed is about as wide as the body and tapers into its opening.
                // Eight front holes plus a separate rear thumb hole.
                val bodyTop = 25.dp.toPx()
                val bodyBottom = h - 5.dp.toPx()
                val bodyHeight = (bodyBottom - bodyTop).coerceAtLeast(1f)
                val bodyWidth = 12.dp.toPx()
                val centerX = w / 2f
                val bodyLeft = centerX - bodyWidth / 2f
                val wood = Color(0xFF9A7954)
                val reedTipWidth = 4.dp.toPx()
                val reedPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(centerX - bodyWidth / 2f, 1.dp.toPx())
                    lineTo(centerX + bodyWidth / 2f, 1.dp.toPx())
                    lineTo(centerX + reedTipWidth / 2f, bodyTop)
                    lineTo(centerX - reedTipWidth / 2f, bodyTop)
                    close()
                }
                drawPath(reedPath, Color(0xFF6D5540))
                drawRect(wood, Offset(bodyLeft, bodyTop), Size(bodyWidth, bodyBottom - bodyTop))
                // Flat, straight lower end: deliberately no flared bell.
                drawLine(Color(0xFF6D5540), Offset(bodyLeft, bodyBottom),
                    Offset(bodyLeft + bodyWidth, bodyBottom), 1.dp.toPx())
                // Duduk in A reference fingering, transposed to the selected instrument key.
                // Standard scale positions use the thumb and eight front holes.
                val rootMidi = strings.firstOrNull()?.let(::visualMidi) ?: visualMidi("A3")
                val intervals = listOf(-4, -2, 0, 2, 4, 5, 7, 9, 11, 12)
                val fingeringIndex = noteMidi?.let { intervals.indexOf(it - rootMidi) } ?: -1
                // Hole 1 is nearest the reed; hole 8 is nearest the foot.
                val closedFrontCount = when (fingeringIndex) {
                    0 -> 8; 1 -> 7; 2 -> 6; 3 -> 5; 4 -> 4
                    5 -> 3; 6 -> 2; 7 -> 1; 8, 9 -> 0
                    else -> -1
                }
                val thumbClosed = fingeringIndex in 0..7
                val frontHoleRadius = 3.1.dp.toPx()
                for (i in 0 until 8) {
                    val y = bodyTop + bodyHeight * (0.08f + i * 0.12f)
                    val covered = closedFrontCount >= 0 && i < closedFrontCount
                    drawCircle(Color(0xFF30251D), frontHoleRadius, Offset(centerX, y))
                    drawCircle(if (covered) Color(0xFF080808) else Color.White,
                        frontHoleRadius * 0.72f, Offset(centerX, y))
                    drawCircle(Color(0xFFB99A73), frontHoleRadius, Offset(centerX, y),
                        style = Stroke(0.7.dp.toPx()))
                }
                // Rear thumb hole is shown separately at the side, not over a front hole.
                val thumbY = bodyTop + bodyHeight * 0.08f
                val thumbX = centerX + 11.dp.toPx()
                drawLine(Color(0xFFB99A73), Offset(centerX + bodyWidth / 2f, thumbY),
                    Offset(thumbX - 3.dp.toPx(), thumbY), 0.8.dp.toPx())
                drawCircle(Color(0xFF30251D), 2.8.dp.toPx(), Offset(thumbX, thumbY))
                drawCircle(if (thumbClosed) Color(0xFF080808) else Color.White, 2.dp.toPx(), Offset(thumbX, thumbY))
                drawCircle(Color(0xFFB99A73), 2.8.dp.toPx(), Offset(thumbX, thumbY),
                    style = Stroke(0.7.dp.toPx()))
                val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(91, 231, 208)
                    textSize = 15.dp.toPx()
                    textAlign = android.graphics.Paint.Align.LEFT
                    typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
                }
                val fingeringLabel = if (noteMidi == null) "—" else detectedNote ?: "—"
                drawContext.canvas.nativeCanvas.drawText(fingeringLabel,
                    centerX + 30.dp.toPx(), bodyTop + bodyHeight * 0.52f, labelPaint)
                val thumbLabelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(185, 154, 115)
                    textSize = 8.dp.toPx()
                    textAlign = android.graphics.Paint.Align.LEFT
                }
                drawContext.canvas.nativeCanvas.drawText("THUMB",
                    thumbX + 5.dp.toPx(), thumbY + 3.dp.toPx(), thumbLabelPaint)
            } else if (instrumentId in listOf("flute", "turkish_ney")) {
                val tubeW = w * 0.12f
                val left = (w - tubeW) / 2f
                drawRoundRect(Color(0xFF9A7954), Offset(left, 5f), Size(tubeW, h - 10f), cornerRadius = CornerRadius(tubeW / 2))
                for (i in 0..5) {
                    val y = 12f + i * ((h - 28f) / 5f)
                    drawCircle(if (noteMidi != null && i == Math.floorMod(noteMidi, 6)) VisualAccent else Color(0xFF26313B),
                        radius = 3.2.dp.toPx(), center = Offset(w / 2f, y))
                }
            } else {
                // Fretted strummed instruments share a fretboard view. Sort their strings by pitch
                // below rather than relying on catalog order (the banjo fifth string is unusual).
                val fretboard = instrumentId in setOf("guitar", "bass_guitar", "mandolin", "banjo")
                val guitar = fretboard
                val left = if (fretboard) w * 0.12f else w * 0.06f
                val right = w * 0.96f
                val top = h * 0.16f
                val bottom = h * 0.84f
                if (fretboard) {
                    drawRoundRect(Color(0xFF76583D), Offset(left - 10f, top - 7f), Size(22f, bottom - top + 14f), cornerRadius = CornerRadius(5f))
                    drawRect(Color(0xFF5B4636), Offset(left, top), Size(right - left, bottom - top))
                    drawLine(VisualMetal, Offset(left, top - 2f), Offset(left, bottom + 2f), 3.dp.toPx())
                    for (fret in 1..5) {
                        val x = left + (right - left) * (fret / 6f)
                        drawLine(VisualMetal, Offset(x, top), Offset(x, bottom), 1.3.dp.toPx())
                    }
                }
                val count = strings.size.coerceIn(1, 6)
                val spacing = (bottom - top) / (count - 1).coerceAtLeast(1)
                val displayOrder = if (fretboard) strings.indices.sortedByDescending { visualMidi(strings[it]) } else strings.indices.toList()
                for (i in 0 until count) {
                    // Highest pitch at the top; lowest pitch at the bottom. Preserve source
                    // indices so active-string highlighting and fret positions stay aligned.
                    val stringIndex = displayOrder[i]
                    val y = if (count == 1) h / 2f else top + i * spacing
                    drawLine(if (activeStringIndex == stringIndex) VisualAccent else VisualString,
                        Offset(left, y), Offset(right, y),
                        if (activeStringIndex == stringIndex) 2.dp.toPx() else 1.dp.toPx())
                    if (fretboard && noteMidi != null && stringIndex < strings.size) {
                        val fret = noteMidi - visualMidi(strings[stringIndex])
                        if (fret in 0..5) {
                            val x = if (fret == 0) left else left + (right - left) * ((fret - 0.5f) / 6f)
                            drawCircle(VisualAccent, 4.dp.toPx(), Offset(x, y))
                        }
                    }
                }
                if (!guitar) {
                    drawRoundRect(VisualMetal.copy(alpha = 0.65f), Offset(left, top - 5f), Size(right - left, bottom - top + 10f),
                        cornerRadius = CornerRadius(8f), style = Stroke(1.dp.toPx()))
                    if (noteMidi != null) drawCircle(VisualAccent, 4.dp.toPx(),
                        Offset(left + (right - left) * (Math.floorMod(noteMidi, 12) / 11f), h / 2f))
                } else if (fretboard) drawLine(Color(0xFFE2C58E), Offset(left, top - 4f), Offset(left, bottom + 4f), 2.dp.toPx())
            }
        }
    }
}

/** Conventional 11-peg oud mapping; course indices are ordered bass to treble. */
private fun oudPegNumbers(courseIndex: Int): List<Int> = when (courseIndex) {
    0 -> listOf(11)
    1 -> listOf(9, 10)
    2 -> listOf(7, 8)
    3 -> listOf(5, 6)
    4 -> listOf(3, 4)
    5 -> listOf(1, 2)
    else -> emptyList()
}

private fun visualMidi(note: String): Int {
    val m = Regex("^([A-G])([#b]?)(-?\\d+)$").matchEntire(note.replace("♯", "#").replace("♭", "b"))
        ?: return Int.MIN_VALUE
    val base = mapOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "B" to 11).getValue(m.groupValues[1])
    val accidental = when (m.groupValues[2]) { "#" -> 1; "b" -> -1; else -> 0 }
    return (m.groupValues[3].toInt() + 1) * 12 + base + accidental
}
