package com.mamefan1945.strobinski

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import kotlin.math.roundToInt

private const val KAVAL_CHART_URL = "https://cdn.shopify.com/s/files/1/0991/3476/7439/files/Fingering-Chart-Zhivko-Vasilev.pdf?v=1769376340"

private data class KavalChartPosition(val note: String, val register: String, val x: Int, val top: Int, val bottom: Int) {
    val midi: Int get() = kavalNoteMidi(note)
}

/* Coordinates map to the supplied one-page chart at 1024 x 1448.
   Fingering artwork is cropped from the original PDF, never reconstructed. */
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
    var expanded by remember { mutableStateOf(true) }
    var manual by remember { mutableStateOf<KavalChartPosition?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        val loaded = withContext(Dispatchers.IO) { runCatching { loadKavalPdf(context) }.getOrNull() }
        bitmap = loaded
        loadError = loaded == null
    }

    val auto = detectedNote?.let(::kavalNoteMidi)?.let { midi -> kavalPositions.firstOrNull { it.midi == midi } }
    val selected = manual ?: auto
    val crop = remember(bitmap, selected) {
        if (bitmap == null || selected == null) null else cropKavalPosition(bitmap!!, selected)
    }

    if (compact) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(112.dp)
                .background(Color(0xFF111821), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                crop != null && selected != null -> Image(
                    crop.asImageBitmap(),
                    "Original ${selected.note} fingering from Zhivko Vasilev's D-kaval chart",
                    Modifier.fillMaxWidth().height(112.dp),
                    contentScale = ContentScale.Fit
                )
                loadError -> Text("Kaval source chart unavailable · retry in instrument settings",
                    color = Color(0xFFFFC46B), fontSize = 9.sp)
                else -> Text("D-kaval · play D4–C♯7 to show its source fingering",
                    color = Color(0xFF8493A5), fontSize = 9.sp)
            }
            Text(selected?.let { it.note + " · " + it.register } ?: "LISTENING",
                Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
                color = Color(0xFF111821), fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
        return
    }

    Column(
        Modifier.fillMaxWidth().background(Color(0xFF111821), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("D-KAVAL FINGERING", color = Color(0xFF5BE7D0), fontSize = if (compact) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(if (manual != null) "Manual note selection" else if (auto != null) "Matched to detected note" else "Bulgarian Kaval in D",
                    color = Color(0xFF8493A5), fontSize = 8.sp)
            }
            if (manual != null) TextButton(onClick = { manual = null }) { Text("AUTO", color = Color(0xFF5BE7D0), fontSize = 9.sp) }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "HIDE" else "SHOW", color = Color(0xFF5BE7D0), fontSize = 9.sp) }
        }
        if (expanded) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                kavalPositions.forEach { p ->
                    TextButton(
                        onClick = { manual = p },
                        modifier = Modifier.height(27.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text(p.note + when (p.register) { "Low middle" -> "·LM"; "High middle" -> "·HM"; "High" -> "·H"; else -> "·L" }, color = if (selected == p) Color(0xFF5BE7D0) else Color(0xFF8493A5),
                            fontSize = 10.sp, fontWeight = if (selected == p) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            val fingeringHeight = if (compact) 112.dp else 170.dp
            // Keep this slot the same size whether a note is detected or not.
            // Otherwise the fingering image appears only on a detected note,
            // stealing height from the weighted strobe display and shrinking it.
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().height(fingeringHeight),
                contentAlignment = Alignment.Center
            ) {
                when {
                    crop != null && selected != null -> Image(
                        crop.asImageBitmap(),
                        "Original " + selected.note + " fingering from Zhivko Vasilev's D-kaval chart",
                        Modifier.height(fingeringHeight).align(Alignment.Center),
                        contentScale = ContentScale.Fit
                    )
                    loadError -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Source chart unavailable.", color = Color(0xFFFFC46B), fontSize = 9.sp)
                        TextButton(onClick = { reload++ }) {
                            Text("RETRY", color = Color(0xFF5BE7D0), fontSize = 9.sp)
                        }
                    }
                    else -> Text(
                        "Play a note from D4 to C♯7, or select one above.",
                        color = Color(0xFF8493A5), fontSize = 9.sp
                    )
                }
            }
            Text(
                selected?.let { it.note + " · " + it.register + " register" } ?: "Waiting for a detected note",
                Modifier.fillMaxWidth(),
                color = Color(0xFFF3F7FA), fontSize = 9.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 1
            )
        }
        Text("Source: Zhivko Vasilev · Bulgarian Kaval in D", color = Color(0xFF8493A5), fontSize = 7.sp)
    }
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

private fun cropKavalPosition(bitmap: Bitmap, p: KavalChartPosition): Bitmap {
    val sx = bitmap.width / 1024f
    val sy = bitmap.height / 1448f
    val center = (p.x * sx).roundToInt()
    val halfWidth = (27 * sx).roundToInt()
    val left = (center - halfWidth).coerceIn(0, bitmap.width - 2)
    val right = (center + halfWidth).coerceIn(left + 1, bitmap.width)
    // Keep a small safety margin inside each note's row so markings from
    // neighboring registers cannot leak into the displayed fingering.
    val top = ((p.top + 7) * sy).roundToInt().coerceIn(0, bitmap.height - 2)
    val bottom = ((p.bottom - 7) * sy).roundToInt().coerceIn(top + 1, bitmap.height)
    val cropped = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    return removeKavalPaperBackground(cropped)
}

/* Convert neutral near-white PDF paper to transparency so every fingering
   blends into the same dark Compose card. Preserve antialiased dark strokes. */
private fun removeKavalPaperBackground(source: Bitmap): Bitmap {
    val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(source.width * source.height)
    source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
    for (i in pixels.indices) {
        val color = pixels[i]
        val alpha = android.graphics.Color.alpha(color)
        val r = android.graphics.Color.red(color)
        val g = android.graphics.Color.green(color)
        val b = android.graphics.Color.blue(color)
        // Flatten any transparency onto solid white. This also restores the
        // near-white PDF paper that was made transparent in the previous pass.
        val outR = (r * alpha + 255 * (255 - alpha)) / 255
        val outG = (g * alpha + 255 * (255 - alpha)) / 255
        val outB = (b * alpha + 255 * (255 - alpha)) / 255
        pixels[i] = android.graphics.Color.rgb(outR, outG, outB)
    }
    result.setPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
    return result
}
