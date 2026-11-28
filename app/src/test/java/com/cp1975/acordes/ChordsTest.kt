package com.cp1975.acordes

import com.cp1975.acordes.music.Chords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordsTest {

    @Test
    fun recognisesChords() {
        listOf("C", "Am", "F#m7", "Bb", "D/F#", "C7M", "Am7(9)", "G7/13", "Asus4", "Cadd9", "Bm7(b5)", "E7(#9)", "Cº", "A4")
            .forEach { assertTrue(it, Chords.isChord(it)) }
        listOf("Bad", "Add", "Hello", "Amor", "Em-casa", "Dia").forEach { assertFalse(it, Chords.isChord(it)) }
    }

    @Test
    fun detectsChordLines() {
        assertTrue(Chords.isChordLine("   G        D/F#     Em7    C9"))
        assertTrue(Chords.isChordLine("Intro: Am  F  C  G  (2x)"))
        assertTrue(Chords.isChordLine("| Am | F | C | G |"))
        assertFalse(Chords.isChordLine("Hoje eu acordei a pensar em ti"))
        assertFalse(Chords.isChordLine("A vida é bela"))
        assertFalse(Chords.isChordLine(""))
    }

    @Test
    fun transposesChords() {
        assertEquals("A", Chords.transposeChord("G", 2, false))
        assertEquals("E/G#", Chords.transposeChord("D/F#", 2, false))
        assertEquals("Bb7(9)", Chords.transposeChord("A7(9)", 1, true))
        assertEquals("C", Chords.transposeChord("B", 1, false))
        assertEquals("A", Chords.transposeChord("C", -3, false))
    }

    @Test
    fun keepsAlignment() {
        val line = "G       D/F#    Em"
        val out = Chords.transposeChordLine(line, 2, false)
        assertEquals("A       E/G#    F#m", out)
        // Acorde que cresce empurra o seguinte mas nunca o cola.
        assertEquals("C# D#", Chords.transposeChordLine("C D", 1, false))
    }

    @Test
    fun transposesWholeText() {
        val text = "Intro: G  C\n\nG        C\nOlá mundo [G]ok\n[Refrão]"
        val out = Chords.transposeText(text, 2, false)
        assertEquals("Intro: A  D\n\nA        D\nOlá mundo [A]ok\n[Refrão]", out)
    }

    @Test
    fun keyAndFlats() {
        assertEquals("Am", Chords.detectKey("letra\n  Am7   G\nmais letra"))
        assertTrue(Chords.shouldUseFlats("C", 10)) // Bb
        assertFalse(Chords.shouldUseFlats("C", 2)) // D
        assertEquals("Bb", Chords.transposeKey("C", -2))
        assertEquals("F#m", Chords.transposeKey("Em", 2))
    }
}
