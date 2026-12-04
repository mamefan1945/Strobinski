package com.mamefan1945.strobinski.instrument

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstrumentCatalogTest {
    @Test fun startsWithGuitarAndProvidesItsTuningPresets() {
        val instruments = InstrumentCatalog.instruments
        assertEquals(listOf("Guitar", "Bulgarian Kaval", "Armenian Duduk"), instruments.map { it.name })

        val guitar = instruments.first()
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

    @Test fun unknownSelectionsFallBackToFirstAvailableOption() {
        val guitar = InstrumentCatalog.instrument("not-yet-supported")
        assertEquals("guitar", guitar.id)
        assertEquals("standard", InstrumentCatalog.preset(guitar, "not-a-preset").id)
    }
}
