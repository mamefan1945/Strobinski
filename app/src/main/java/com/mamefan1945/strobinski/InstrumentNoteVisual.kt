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
import androidx.compose.foundation.layout.weight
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
        "turkish_oud" -> "OUD · COURSES"
        "flute" -> "FLUTE · NOTE REFERENCE"
        "armenian_duduk" -> "DUDUK · NOTE REFERENCE"
        "turkish_ney" -> "NEY · NOTE REFERENCE"
        else -> "DETECTED NOTE"
    }
    Column(Modifier.fillMaxWidth().height(112.dp).background(Color(0xFF111821), RoundedCornerShape(14.dp))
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
            if (instrumentId == "piano") {
                val whiteCount = 14
                val keyW = w / whiteCount
                val whiteNotes = listOf(0, 2, 4, 5, 7, 9, 11)
                for (i in 0 until whiteCount) {
                    val midi = 48 + (i / 7) * 12 + whiteNotes[i % 7]
                    val active = noteMidi != null && midi == noteMidi
                    drawRect(if (active) VisualAccent else Color(0xFFE5E9ED), Offset(i * keyW, 3f), Size(keyW - 1f, h - 6f))
                    drawRect(Color(0xFF202A35), Offset(i * keyW, 3f), Size(keyW - 1f, h - 6f), style = Stroke(1f))
                }
                val blackAfter = listOf(0, 1, 3, 4, 5)
                for (octave in 0..1) for (position in blackAfter) {
                    val x = (octave * 7 + position + 1) * keyW - keyW * 0.28f
                    drawRoundRect(Color(0xFF202A35), Offset(x, 3f), Size(keyW * 0.56f, h * 0.57f))
                }
            } else if (instrumentId in listOf("flute", "armenian_duduk", "turkish_ney")) {
                val tubeW = w * 0.12f
                val left = (w - tubeW) / 2f
                drawRoundRect(Color(0xFF9A7954), Offset(left, 5f), Size(tubeW, h - 10f), cornerRadius = CornerRadius(tubeW / 2))
                for (i in 0..5) {
                    val y = 12f + i * ((h - 28f) / 5f)
                    drawCircle(if (noteMidi != null && i == Math.floorMod(noteMidi, 6)) VisualAccent else Color(0xFF26313B),
                        radius = 3.2.dp.toPx(), center = Offset(w / 2f, y))
                }
            } else {
                val guitar = instrumentId == "guitar" || instrumentId == "bass_guitar"
                val left = if (guitar) w * 0.12f else w * 0.06f
                val right = w * 0.96f
                val top = h * 0.16f
                val bottom = h * 0.84f
                if (guitar) {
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
                for (i in 0 until count) {
                    val y = if (count == 1) h / 2f else top + i * spacing
                    drawLine(if (activeStringIndex == i) VisualAccent else VisualString, Offset(left, y), Offset(right, y),
                        if (activeStringIndex == i) 2.dp.toPx() else 1.dp.toPx())
                    if (guitar && noteMidi != null && i < strings.size) {
                        val fret = noteMidi - visualMidi(strings[i])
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
                } else drawLine(Color(0xFFE2C58E), Offset(left, top - 4f), Offset(left, bottom + 4f), 2.dp.toPx())
            }
        }
    }
}

private fun visualMidi(note: String): Int {
    val m = Regex("^([A-G])([#b]?)(-?\\d+)$").matchEntire(note.replace("♯", "#").replace("♭", "b"))
        ?: return Int.MIN_VALUE
    val base = mapOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "B" to 11).getValue(m.groupValues[1])
    val accidental = when (m.groupValues[2]) { "#" -> 1; "b" -> -1; else -> 0 }
    return (m.groupValues[3].toInt() + 1) * 12 + base + accidental
}
