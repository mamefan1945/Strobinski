package com.mamefan1945.strobinski.instrument

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstrumentCatalogTest {
    @Test fun listsInstrumentsAlphabeticallyAndProvidesGuitarTuningPresets() {
        val instruments = InstrumentCatalog.instruments
        assertEquals(listOf("Armenian Duduk", "Banjo", "Bass Guitar", "Bulgarian Kaval", "Cello", "Flute", "Guitar", "Mandolin", "Piano", "Turkish Ney", "Turkish Oud", "Viola", "Violin"), instruments.map { it.name })

        val guitar = InstrumentCatalog.instrument("guitar")
        assertEquals("Tuning preset", guitar.subOptionLabel)
        assertEquals(
            listOf("Standard E", "Drop D", "DADGAD", "Open G", "Open D", "Half-step down", "Whole-step down"),
            guitar.presets.map { it.name }
        )
        assertTrue(guitar.presets.all { it.strings.size == 6 })
    }

    @Test fun presetsContainCorrectOpenStringTargetsFromLowToHigh() {
        val guitar = InstrumentCatalog.instrument("guitar")
        assertEquals(listOf("E2", "A2", "D3", "G3", "B3", "E4"),
            InstrumentCatalog.preset(guitar, "standard").strings)
        assertEquals(listOf("D2", "A2", "D3", "G3", "B3", "E4"),
            InstrumentCatalog.preset(guitar, "drop_d").strings)
        assertEquals(listOf("D2", "A2", "D3", "G3", "A3", "D4"),
            InstrumentCatalog.preset(guitar, "dadgad").strings)
        assertEquals(listOf("D2", "G2", "D3", "G3", "B3", "D4"),
            InstrumentCatalog.preset(guitar, "open_g").strings)
        assertEquals(listOf("D2", "A2", "D3", "F#3", "A3", "D4"),
            InstrumentCatalog.preset(guitar, "open_d").strings)
        assertEquals(listOf("Eb2", "Ab2", "Db3", "Gb3", "Bb3", "Eb4"),
            InstrumentCatalog.preset(guitar, "half_step_down").strings)
        assertEquals(listOf("D2", "G2", "C3", "F3", "A3", "D4"),
            InstrumentCatalog.preset(guitar, "whole_step_down").strings)
    }

    @Test fun bulgarianKavalProvidesCommonInstrumentKeysAndLowestNoteTargets() {
        val kaval = InstrumentCatalog.instrument("bulgarian_kaval")
        assertEquals("Instrument key", kaval.subOptionLabel)
        assertEquals("LOWEST NOTE", kaval.guidanceLabel)
        assertEquals(listOf("D (standard)", "C", "B♭", "A"), kaval.presets.map { it.name })
        assertEquals(listOf("D4"), InstrumentCatalog.preset(kaval, "d").strings)
        assertEquals(listOf("C4"), InstrumentCatalog.preset(kaval, "c").strings)
        assertEquals(listOf("Bb3"), InstrumentCatalog.preset(kaval, "bb").strings)
        assertEquals(listOf("A3"), InstrumentCatalog.preset(kaval, "a").strings)
    }

    @Test fun armenianDudukProvidesCommonInstrumentKeysAndReferenceNotes() {
        val duduk = InstrumentCatalog.instrument("armenian_duduk")
        assertEquals("Instrument key", duduk.subOptionLabel)
        assertEquals("KEY REFERENCE NOTE", duduk.guidanceLabel)
        assertEquals(
            listOf("A (traditional)", "B♭", "B", "C", "D", "E", "F", "G"),
            duduk.presets.map { it.name }
        )
        assertEquals(listOf("A3"), InstrumentCatalog.preset(duduk, "a").strings)
        assertEquals(listOf("Bb3"), InstrumentCatalog.preset(duduk, "bb").strings)
        assertEquals(listOf("B3"), InstrumentCatalog.preset(duduk, "b").strings)
        assertEquals(listOf("C4"), InstrumentCatalog.preset(duduk, "c").strings)
        assertEquals(listOf("D4"), InstrumentCatalog.preset(duduk, "d").strings)
        assertEquals(listOf("E4"), InstrumentCatalog.preset(duduk, "e").strings)
        assertEquals(listOf("F4"), InstrumentCatalog.preset(duduk, "f").strings)
        assertEquals(listOf("G4"), InstrumentCatalog.preset(duduk, "g").strings)
    }

    @Test fun turkishNeyProvidesNamedAhenkOptionsAndDugahReferencePitches() {
        val ney = InstrumentCatalog.instrument("turkish_ney")
        assertEquals("Ney type", ney.subOptionLabel)
        assertEquals("DÜGÂH REFERENCE NOTE", ney.guidanceLabel)
        assertEquals(12, ney.presets.size)
        assertEquals("Mansur (A, standard)", ney.presets[4].name)
        assertEquals(listOf("F3"), InstrumentCatalog.preset(ney, "davud_bolahenk_mabeyni").strings)
        assertEquals(listOf("F#3"), InstrumentCatalog.preset(ney, "davud").strings)
        assertEquals(listOf("G3"), InstrumentCatalog.preset(ney, "shah").strings)
        assertEquals(listOf("G#3"), InstrumentCatalog.preset(ney, "shah_mansur_mabeyni").strings)
        assertEquals(listOf("A3"), InstrumentCatalog.preset(ney, "mansur").strings)
        assertEquals(listOf("Bb3"), InstrumentCatalog.preset(ney, "mansur_kiz_mabeyni").strings)
        assertEquals(listOf("B3"), InstrumentCatalog.preset(ney, "kiz").strings)
        assertEquals(listOf("C4"), InstrumentCatalog.preset(ney, "yildiz").strings)
        assertEquals(listOf("C#4"), InstrumentCatalog.preset(ney, "mustahsen").strings)
        assertEquals(listOf("D4"), InstrumentCatalog.preset(ney, "supurde").strings)
        assertEquals(listOf("Eb4"), InstrumentCatalog.preset(ney, "supurde_bolahenk_mabeyni").strings)
        assertEquals(listOf("E4"), InstrumentCatalog.preset(ney, "bolahenk_nisfiye").strings)
    }

    @Test fun turkishOudProvidesStandardBolahenkCourseTargetsLowToHigh() {
        val oud = InstrumentCatalog.instrument("turkish_oud")
        assertEquals("Tuning preset", oud.subOptionLabel)
        assertEquals(listOf("Bolahenk (standard Turkish)"), oud.presets.map { it.name })
        assertEquals(
            listOf("C#2", "F#2", "B2", "E3", "A3", "D4"),
            InstrumentCatalog.preset(oud, "bolahenk").strings
        )
    }

    @Test fun pianoCoversAllEightyEightKeysFromA0ThroughC8() {
        val piano = InstrumentCatalog.instrument("piano")
        assertEquals("Keyboard range", piano.subOptionLabel)
        assertEquals("PIANO NOTE", piano.guidanceLabel)
        val keys = InstrumentCatalog.preset(piano, "full_88").strings
        assertEquals(88, keys.size)
        assertEquals("A0", keys.first())
        assertEquals("C8", keys.last())
        assertTrue(keys.containsAll(listOf("A4", "C4", "C#4", "F#5")))
    }


    @Test fun newInstrumentsProvidePracticalStandardAndAlternateTunings() {
        assertEquals(listOf("G4", "D3", "G3", "B3", "D4"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("banjo"), "five_string_open_g").strings)
        assertEquals(listOf("E1", "A1", "D2", "G2"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("bass_guitar"), "four_string_standard").strings)
        assertEquals(listOf("B0", "E1", "A1", "D2", "G2"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("bass_guitar"), "five_string_standard").strings)
        assertEquals(listOf("C2", "G2", "D3", "A3"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("cello"), "standard").strings)
        assertEquals(listOf("A4"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("flute"), "a4").strings)
        assertEquals(listOf("G3", "D4", "A4", "E5"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("mandolin"), "standard").strings)
        assertEquals(listOf("C3", "G3", "D4", "A4"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("viola"), "standard").strings)
        assertEquals(listOf("G3", "D4", "A4", "E5"),
            InstrumentCatalog.preset(InstrumentCatalog.instrument("violin"), "standard").strings)
    }

    @Test fun instrumentProfilesExposeInstrumentSpecificPitchAndHarmonicRanges() {
        val bass = InstrumentCatalog.instrument("bass_guitar")
        assertEquals(25.0, bass.minFundamentalHz, 0.0)
        assertEquals(600.0, bass.maxFundamentalHz, 0.0)
        assertEquals(4_000.0, bass.harmonicCeilingHz, 0.0)

        val piano = InstrumentCatalog.instrument("piano")
        assertEquals(27.5, piano.minFundamentalHz, 0.0)
        assertEquals(4_200.0, piano.maxFundamentalHz, 0.0)
        assertEquals(12_000.0, piano.harmonicCeilingHz, 0.0)

        val violin = InstrumentCatalog.instrument("violin")
        assertEquals(2_800.0, violin.maxFundamentalHz, 0.0)
        assertEquals(10_000.0, violin.harmonicCeilingHz, 0.0)
    }

    @Test fun unknownSelectionsFallBackToFirstAvailableOption() {
        val guitar = InstrumentCatalog.instrument("not-yet-supported")
        assertEquals("armenian_duduk", guitar.id)
        assertEquals("a", InstrumentCatalog.preset(guitar, "not-a-preset").id)
    }
}
