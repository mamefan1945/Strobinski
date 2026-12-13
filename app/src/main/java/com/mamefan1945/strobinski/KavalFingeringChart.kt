package com.mamefan1945.strobinski

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt

private const val KAVAL_CHART_URL = "https://cdn.shopify.com/s/files/1/0991/3476/7439/files/Fingering-Chart-Zhivko-Vasilev.pdf?v=1769376340"

private data class KavalChartPosition(val note: String, val register: String, val x: Int, val top: Int, val bottom: Int) {
    val midi: Int get() = kavalNoteMidi(note)
}
private enum class KavalHoleState { OPEN, HALF, CLOSED }
private data class HoleMark(val x: Float, val y: Float, val state: KavalHoleState)

private val kavalPositions = buildList {
    val a = listOf("D4", "D#4", "E4", "F4", "F#4", "G4", "G#4", "A4", "A#4", "B4", "C5")
    val ax = listOf(197, 260, 333, 395, 467, 539, 610, 679, 752, 824, 896)
    a.forEachIndexed { i, n -> add(KavalChartPosition(n, "Low", ax[i], 135, 370)) }
    val b = listOf("D5", "D#5", "E5", "F5", "F#5", "G5", "G#5", "A5", "A#5")
    val bx = listOf(202, 287, 365, 442, 526, 606, 692, 777, 860)
    b.forEachIndexed { i, n -> add(KavalChartPosition(n, "Low middle", bx[i], 400, 705)) }
    val c = listOf("A5", "A#5", "B5", "C6", "C#6", "D6", "D#6", "E6", "F6", "F#6")
    val cx = listOf(198, 263, 341, 415, 489, 563, 643, 720, 796, 876)
    c.forEachIndexed { i, n -> add(KavalChartPosition(n, "High middle", cx[i], 715, 1025)) }
    val d = listOf("F#6", "G6", "G#6", "A6", "A#6", "B6", "C7", "C#7")
    val dx = listOf(191, 287, 382, 480, 573, 676, 769, 862)
    d.forEachIndexed { i, n -> add(KavalChartPosition(n, "High", dx[i], 1028, 1325)) }
}

private fun kavalNoteMidi(note: String): Int {
    val normalized = note.replace("♯", "#").replace("♭", "b")
    val m = Regex("^([A-G])([#b]?)(-?\\d+)$").matchEntire(normalized) ?: return Int.MIN_VALUE
    val semitone = mapOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "B" to 11)[m.groupValues[1]] ?: 0
    val accidental = when (m.groupValues[2]) { "#" -> 1; "b" -> -1; else -> 0 }
    return (m.groupValues[3].toInt() + 1) * 12 + semitone + accidental
}

@Composable
internal fun KavalFingeringChart(instrumentId: String, presetId: String, detectedNote: String?, compact: Boolean = false) {
    if (instrumentId != "bulgarian_kaval" || presetId != "d") return
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { runCatching { loadKavalPdf(context) }.getOrNull() }
        bitmap = loaded
        loadError = loaded == null
    }
    val selected = detectedNote?.let(::kavalNoteMidi)?.let { midi -> kavalPositions.firstOrNull { it.midi == midi } }
    val marks = remember(bitmap, selected) {
        if (bitmap == null || selected == null) null else extractKavalHoleMarks(bitmap!!, selected)
    }
    Column(
        Modifier.fillMaxWidth().height(112.dp).background(Color(0xFF111821), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("BULGARIAN KAVAL · D", color = Color(0xFF5BE7D0), fontSize = 8.sp,
                letterSpacing = 0.8.sp, fontWeight = FontWeight.Bold)
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            Text(selected?.note ?: detectedNote ?: "LISTENING",
                color = Color(0xFFF3F7FA), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                marks != null -> Canvas(Modifier.fillMaxWidth().height(66.dp)) {
                    val radius = 7.dp.toPx()
                    val frontX = size.width * 0.54f
                    val top = 5.dp.toPx()
                    val step = (size.height - 10.dp.toPx()) / 6f
                    // The seven front holes are vertical; the rear thumb hole sits above-left.
                    marks.take(7).forEachIndexed { index, mark ->
                        val state = mark.state
                        drawKavalDot(frontX, top + step * index, radius, state)
                    }
                    marks.getOrNull(7)?.let { drawKavalDot(frontX - 31.dp.toPx(), top - 1.dp.toPx(), radius, it.state) }
                }
                loadError -> Text("Kaval reference chart could not be loaded", color = Color(0xFFFFC46B), fontSize = 9.sp)
                selected == null -> Text("Play a note from D4 to C♯7", color = Color(0xFF8493A5), fontSize = 9.sp)
                else -> Text("Reading source fingering…", color = Color(0xFF8493A5), fontSize = 9.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("●", color = Color.White, fontSize = 9.sp); Text(" open  ", color = Color(0xFF8493A5), fontSize = 8.sp)
            Text("●", color = Color(0xFF929BA5), fontSize = 9.sp); Text(" half  ", color = Color(0xFF8493A5), fontSize = 8.sp)
            Text("●", color = Color(0xFF080808), fontSize = 9.sp); Text(" covered", color = Color(0xFF8493A5), fontSize = 8.sp)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawKavalDot(
    x: Float, y: Float, radius: Float, state: KavalHoleState
) {
    val fill = when (state) {
        KavalHoleState.OPEN -> Color.White
        KavalHoleState.HALF -> Color(0xFF929BA5)
        KavalHoleState.CLOSED -> Color(0xFF080808)
    }
    drawCircle(Color(0xFF526171), radius, androidx.compose.ui.geometry.Offset(x, y))
    drawCircle(fill, radius * 0.78f, androidx.compose.ui.geometry.Offset(x, y))
}

private fun extractKavalHoleMarks(bitmap: Bitmap, p: KavalChartPosition): List<HoleMark>? {
    val sx = bitmap.width / 1024f
    val sy = bitmap.height / 1448f
    val centerX = (p.x * sx).roundToInt()
    val halfWidth = (27 * sx).roundToInt()
    val left = (centerX - halfWidth).coerceIn(0, bitmap.width - 1)
    val right = (centerX + halfWidth).coerceIn(left + 1, bitmap.width)
    val top = ((p.top + 7) * sy).roundToInt().coerceIn(0, bitmap.height - 1)
    val bottom = ((p.bottom - 7) * sy).roundToInt().coerceIn(top + 1, bitmap.height)
    val width = right - left
    val height = bottom - top
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, left, top, width, height)
    val seen = BooleanArray(pixels.size)
    val components = mutableListOf<HoleMark>()
    val queue = IntArray(pixels.size)
    for (start in pixels.indices) {
        if (seen[start] || !isKavalInk(pixels[start])) continue
        var head = 0; var tail = 0
        queue[tail++] = start; seen[start] = true
        var minX = width; var maxX = 0; var minY = height; var maxY = 0
        var sumX = 0L; var sumY = 0L; var count = 0
        while (head < tail) {
            val index = queue[head++]
            val x = index % width; val y = index / width
            minX = minOf(minX, x); maxX = maxOf(maxX, x)
            minY = minOf(minY, y); maxY = maxOf(maxY, y)
            sumX += x; sumY += y; count++
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx; val ny = y + dy
                if (nx !in 0 until width || ny !in 0 until height) continue
                val ni = ny * width + nx
                if (!seen[ni] && isKavalInk(pixels[ni])) {
                    seen[ni] = true
                    if (tail < queue.size) queue[tail++] = ni
                }
            }
        }
        val bw = maxX - minX + 1; val bh = maxY - minY + 1
        // Circle outlines/fills are compact, approximately round components.
        if (count >= 8 && bw in 7..34 && bh in 7..34 && abs(bw - bh) <= maxOf(5, maxOf(bw, bh) / 2)) {
            val cx = (sumX.toFloat() / count)
            val cy = (sumY.toFloat() / count)
            val sampleX = cx.roundToInt().coerceIn(0, width - 1)
            val sampleY = cy.roundToInt().coerceIn(0, height - 1)
            val color = pixels[sampleY * width + sampleX]
            components += HoleMark(cx, cy, classifyKavalHole(color))
        }
    }
    if (components.size < 8) return null
    // Seven front holes share a vertical centerline. The thumb marker is the remaining
    // compact circle offset horizontally; choose the best seven-hole aligned group.
    // PDF antialiasing shifts circle centroids by a few pixels; exact-coordinate
    // grouping rejected valid marker columns.
    val sortedX = components.sortedBy { it.x }
    val xClusters = mutableListOf<MutableList<HoleMark>>()
    for (mark in sortedX) {
        val cluster = xClusters.lastOrNull()
        val center = cluster?.map { it.x }?.average()?.toFloat()
        if (cluster == null || center == null || abs(mark.x - center) > 5.5f) {
            xClusters += mutableListOf(mark)
        } else {
            cluster += mark
        }
    }
    val front = xClusters.filter { it.size >= 7 }
        .maxByOrNull { it.size }?.sortedBy { it.y }?.take(7) ?: run {
            val byY = components.sortedBy { it.y }
            val best = (0..byY.size - 7).map { byY.subList(it, it + 7) }
                .minByOrNull { group -> group.maxOf { it.x } - group.minOf { it.x } } ?: return null
            if (best.maxOf { it.x } - best.minOf { it.x } > 12f) return null
            best
        }
    val remaining = components.filterNot { it in front }
    val thumb = remaining.minByOrNull { abs(it.y - front.first().y) + abs(it.x - front.map { f -> f.x }.average().toFloat()) }
        ?: return null
    return front.sortedBy { it.y } + thumb
}

private fun isKavalInk(color: Int): Boolean {
    val r = android.graphics.Color.red(color)
    val g = android.graphics.Color.green(color)
    val b = android.graphics.Color.blue(color)
    return (r < 105 && g < 105 && b < 105) ||
        (r < 150 && g < 150 && b < 150 && abs(r - g) < 18 && abs(g - b) < 18) ||
        (b > r + 35 && b > g + 20 && b < 245)
}

private fun classifyKavalHole(color: Int): KavalHoleState {
    val r = android.graphics.Color.red(color)
    val g = android.graphics.Color.green(color)
    val b = android.graphics.Color.blue(color)
    if (r < 95 && g < 95 && b < 95) return KavalHoleState.CLOSED
    if (abs(r - g) < 20 && abs(g - b) < 20 && r in 95..205) return KavalHoleState.HALF
    return KavalHoleState.OPEN
}

private fun loadKavalPdf(context: Context): Bitmap {
    val file = File(context.cacheDir, "zhivko_vasilev_d_kaval.pdf")
    if (!file.exists() || file.length() < 2_000L) {
        val connection = URL(KAVAL_CHART_URL).openConnection().apply {
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "Strobinski/1.0")
        }
        connection.getInputStream().use { input -> file.outputStream().use { output -> input.copyTo(output) } }
    }
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            val page = renderer.openPage(0)
            try {
                val width = 1600
                val height = (width.toFloat() * page.height / page.width).roundToInt()
                val pageBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                return pageBitmap
            } finally { page.close() }
        }
    }
}
