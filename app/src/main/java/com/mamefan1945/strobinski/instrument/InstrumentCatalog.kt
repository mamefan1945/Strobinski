package com.mamefan1945.strobinski.instrument

/** A tuning preset lists open-string targets from the lowest-pitched string to the highest. */
data class TuningPreset(
    val id: String,
    val name: String,
    val strings: List<String>
)

data class InstrumentProfile(
    val id: String,
    val name: String,
    val subOptionLabel: String,
    val presets: List<TuningPreset>,
    val guidanceLabel: String = "STRING GUIDANCE",
    val minFundamentalHz: Double = 25.0,
    val maxFundamentalHz: Double = 5_000.0,
    val harmonicCeilingHz: Double = 12_000.0
)

/**
 * Instrument catalog is deliberately data-driven: future instruments can supply their own
 * sub-option label and choices without changing the selection UI.
 */
object InstrumentCatalog {
    val instruments: List<InstrumentProfile> = listOf(
        InstrumentProfile(
                    id = "armenian_duduk",
                    name = "Armenian Duduk",
                    subOptionLabel = "Instrument key",
                    guidanceLabel = "KEY REFERENCE NOTE",
                    presets = listOf(
                        TuningPreset("a", "A (traditional)", listOf("A3")),
                        TuningPreset("bb", "B♭", listOf("Bb3")),
                        TuningPreset("b", "B", listOf("B3")),
                        TuningPreset("c", "C", listOf("C4")),
                        TuningPreset("d", "D", listOf("D4")),
                        TuningPreset("e", "E", listOf("E4")),
                        TuningPreset("f", "F", listOf("F4")),
                        TuningPreset("g", "G", listOf("G4"))
                    )
                ),
        InstrumentProfile(
                    id = "bulgarian_kaval",
                    name = "Bulgarian Kaval",
                    subOptionLabel = "Instrument key",
                    guidanceLabel = "LOWEST NOTE",
                    presets = listOf(
                        TuningPreset("d", "D (standard)", listOf("D4")),
                        TuningPreset("c", "C", listOf("C4")),
                        TuningPreset("bb", "B♭", listOf("Bb3")),
                        TuningPreset("a", "A", listOf("A3"))
                    )
                ),
        InstrumentProfile(
                    id = "guitar",
                    name = "Guitar",
                    subOptionLabel = "Tuning preset",
                    presets = listOf(
                        TuningPreset("standard", "Standard E", listOf("E2", "A2", "D3", "G3", "B3", "E4")),
                        TuningPreset("drop_d", "Drop D", listOf("D2", "A2", "D3", "G3", "B3", "E4")),
                        TuningPreset("dadgad", "DADGAD", listOf("D2", "A2", "D3", "G3", "A3", "D4")),
                        TuningPreset("open_g", "Open G", listOf("D2", "G2", "D3", "G3", "B3", "D4")),
                        TuningPreset("open_d", "Open D", listOf("D2", "A2", "D3", "F#3", "A3", "D4")),
                        TuningPreset("half_step_down", "Half-step down", listOf("Eb2", "Ab2", "Db3", "Gb3", "Bb3", "Eb4")),
                        TuningPreset("whole_step_down", "Whole-step down", listOf("D2", "G2", "C3", "F3", "A3", "D4"))
                    )
                ),
        InstrumentProfile(
                    id = "piano",
                    name = "Piano",
                    subOptionLabel = "Keyboard range",
                    guidanceLabel = "PIANO NOTE",
                    presets = listOf(
                        TuningPreset("full_88", "Full 88-key range (A0–C8)", listOf("A0", "A#0", "B0", "C1", "C#1", "D1", "D#1", "E1", "F1", "F#1", "G1", "G#1", "A1", "A#1", "B1", "C2", "C#2", "D2", "D#2", "E2", "F2", "F#2", "G2", "G#2", "A2", "A#2", "B2", "C3", "C#3", "D3", "D#3", "E3", "F3", "F#3", "G3", "G#3", "A3", "A#3", "B3", "C4", "C#4", "D4", "D#4", "E4", "F4", "F#4", "G4", "G#4", "A4", "A#4", "B4", "C5", "C#5", "D5", "D#5", "E5", "F5", "F#5", "G5", "G#5", "A5", "A#5", "B5", "C6", "C#6", "D6", "D#6", "E6", "F6", "F#6", "G6", "G#6", "A6", "A#6", "B6", "C7", "C#7", "D7", "D#7", "E7", "F7", "F#7", "G7", "G#7", "A7", "A#7", "B7", "C8"))
                    )
                ),
        InstrumentProfile(
                    id = "turkish_ney",
                    name = "Turkish Ney",
                    subOptionLabel = "Ney type",
                    guidanceLabel = "DÜGÂH REFERENCE NOTE",
                    presets = listOf(
                        TuningPreset("davud_bolahenk_mabeyni", "Davud–Bolahenk Mabeyni (F)", listOf("F3")),
                        TuningPreset("davud", "Davud (F♯)", listOf("F#3")),
                        TuningPreset("shah", "Şah (G)", listOf("G3")),
                        TuningPreset("shah_mansur_mabeyni", "Şah–Mansur Mabeyni (G♯)", listOf("G#3")),
                        TuningPreset("mansur", "Mansur (A, standard)", listOf("A3")),
                        TuningPreset("mansur_kiz_mabeyni", "Mansur–Kız Mabeyni (B♭)", listOf("Bb3")),
                        TuningPreset("kiz", "Kız (B)", listOf("B3")),
                        TuningPreset("yildiz", "Yıldız (C)", listOf("C4")),
                        TuningPreset("mustahsen", "Müstahsen (C♯)", listOf("C#4")),
                        TuningPreset("supurde", "Süpürde (D)", listOf("D4")),
                        TuningPreset("supurde_bolahenk_mabeyni", "Süpürde–Bolahenk Mabeyni (E♭)", listOf("Eb4")),
                        TuningPreset("bolahenk_nisfiye", "Bolahenk Nısfiye (E)", listOf("E4"))
                    )
                ),
        InstrumentProfile(
                    id = "turkish_oud",
                    name = "Turkish Oud",
                    subOptionLabel = "Tuning preset",
                    presets = listOf(
                        TuningPreset(
                            "bolahenk",
                            "Bolahenk (standard Turkish)",
                            listOf("C#2", "F#2", "B2", "E3", "A3", "D4")
                        )
                    )
                ),
        InstrumentProfile(
            id = "banjo",
            name = "Banjo",
            subOptionLabel = "Tuning preset",
            presets = listOf(
                TuningPreset("five_string_open_g", "5-string Open G", listOf("G4", "D3", "G3", "B3", "D4")),
                TuningPreset("five_string_double_c", "5-string Double C", listOf("G4", "C3", "G3", "C4", "D4")),
                TuningPreset("five_string_sawmill", "5-string Sawmill (G modal)", listOf("G4", "D3", "G3", "C4", "D4")),
                TuningPreset("tenor_cgda", "Tenor CGDA", listOf("C3", "G3", "D4", "A4")),
                TuningPreset("irish_gdae", "Irish GDAE", listOf("G2", "D3", "A3", "E4"))
            )
        ),
        InstrumentProfile(
            id = "bass_guitar",
            name = "Bass Guitar",
            subOptionLabel = "Tuning preset",
            presets = listOf(
                TuningPreset("four_string_standard", "4-string Standard", listOf("E1", "A1", "D2", "G2")),
                TuningPreset("four_string_drop_d", "4-string Drop D", listOf("D1", "A1", "D2", "G2")),
                TuningPreset("five_string_standard", "5-string Standard (Low B)", listOf("B0", "E1", "A1", "D2", "G2")),
                TuningPreset("six_string_standard", "6-string Standard", listOf("B0", "E1", "A1", "D2", "G2", "C3"))
            )
        ),
        InstrumentProfile(
            id = "cello",
            name = "Cello",
            subOptionLabel = "Tuning preset",
            presets = listOf(TuningPreset("standard", "Standard (C–G–D–A)", listOf("C2", "G2", "D3", "A3")))
        ),
        InstrumentProfile(
            id = "flute",
            name = "Flute",
            subOptionLabel = "Reference note",
            guidanceLabel = "CONCERT PITCH REFERENCE",
            presets = listOf(
                TuningPreset("a4", "Concert A4 (440 Hz)", listOf("A4")),
                TuningPreset("a3", "Lower A3 reference", listOf("A3")),
                TuningPreset("c4", "Low C4 reference", listOf("C4"))
            )
        ),
        InstrumentProfile(
            id = "mandolin",
            name = "Mandolin",
            subOptionLabel = "Tuning preset",
            presets = listOf(
                TuningPreset("standard", "Standard G–D–A–E", listOf("G3", "D4", "A4", "E5")),
                TuningPreset("cross_g", "Cross G", listOf("G3", "D4", "G4", "D5"))
            )
        ),
        InstrumentProfile(
            id = "viola",
            name = "Viola",
            subOptionLabel = "Tuning preset",
            presets = listOf(TuningPreset("standard", "Standard C–G–D–A", listOf("C3", "G3", "D4", "A4")))
        ),
        InstrumentProfile(
            id = "violin",
            name = "Violin",
            subOptionLabel = "Tuning preset",
            presets = listOf(TuningPreset("standard", "Standard G–D–A–E", listOf("G3", "D4", "A4", "E5")))
        )

    ).map { profile ->
        val range = when (profile.id) {
            "armenian_duduk" -> Triple(100.0, 1000.0, 8000.0),
            "bulgarian_kaval" -> Triple(73.0, 1500.0, 8000.0),
            "banjo" -> Triple(73.0, 1400.0, 8000.0),
            "bass_guitar" -> Triple(25.0, 600.0, 4000.0),
            "cello" -> Triple(65.0, 1200.0, 8000.0),
            "flute" -> Triple(250.0, 2500.0, 10000.0),
            "guitar" -> Triple(40.0, 1500.0, 8000.0),
            "mandolin" -> Triple(190.0, 1400.0, 8000.0),
            "piano" -> Triple(27.5, 4200.0, 12000.0),
            "turkish_ney" -> Triple(80.0, 1600.0, 10000.0),
            "turkish_oud" -> Triple(65.0, 1200.0, 8000.0),
            "viola" -> Triple(130.0, 1200.0, 8000.0),
            "violin" -> Triple(190.0, 2800.0, 10000.0),
            else -> Triple(25.0, 5_000.0, 12_000.0)
        }
        profile.copy(minFundamentalHz = range.first, maxFundamentalHz = range.second, harmonicCeilingHz = range.third)
    }.sortedBy { it.name }

    fun instrument(id: String): InstrumentProfile =
        instruments.firstOrNull { it.id == id } ?: instruments.first()

    fun preset(instrument: InstrumentProfile, id: String): TuningPreset =
        instrument.presets.firstOrNull { it.id == id } ?: instrument.presets.first()
}
