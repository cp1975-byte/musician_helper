package com.cp1975.acordes

import com.cp1975.acordes.music.ChordShapes
import com.cp1975.acordes.music.ChordShapes.notation
import com.cp1975.acordes.music.PitchDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class ChordShapesTest {

    private fun n(chord: String) = ChordShapes.shape(chord)!!.notation()

    @Test
    fun openChords() {
        assertEquals("x32010", n("C"))
        assertEquals("x02210", n("Am"))
        assertEquals("022100", n("E"))
        assertEquals("022000", n("Em"))
        assertEquals("xx0232", n("D"))
        assertEquals("x02220", n("A"))
        assertTrue(n("G"), n("G") in setOf("320003", "320033"))
    }

    @Test
    fun barreAndOthers() {
        assertTrue(n("F"), n("F") in setOf("133211", "xx3211"))
        assertTrue(n("Bm"), n("Bm") in setOf("x24432", "x24433"))
        assertEquals("2", n("D/F#").take(1))
        listOf("C7M", "Am7(9)", "G7/13", "Bb", "F#m7(b5)", "E7(#9)", "Cº", "A4", "Dsus2", "C#m").forEach {
            assertNotNull(it, ChordShapes.shape(it))
        }
    }

    @Test
    fun detectsPitch() {
        val rate = 44100
        for (f in listOf(82.41, 110.0, 196.0, 329.63, 440.0)) {
            val buf = FloatArray(4096) { i -> (0.5 * sin(2 * PI * f * i / rate) + 0.2 * sin(4 * PI * f * i / rate)).toFloat() }
            val got = PitchDetector.detect(buf, rate)!!
            assertTrue("$f -> $got", abs(got - f) / f < 0.01)
        }
        val r = PitchDetector.reading(442.0)
        assertEquals("A", r.note)
        assertEquals(4, r.octave)
        assertEquals(8, r.cents)
    }
}

class NotationTest {
    @Test
    fun latinAndGerman() {
        val latin = com.cp1975.acordes.music.Chords.Notation.LATIN
        val german = com.cp1975.acordes.music.Chords.Notation.GERMAN
        assertEquals("Fa#m7/Do#", com.cp1975.acordes.music.Chords.displayChord("F#m7/C#", latin))
        assertEquals("Sol", com.cp1975.acordes.music.Chords.displayChord("G", latin))
        assertEquals("H7", com.cp1975.acordes.music.Chords.displayChord("B7", german))
        assertEquals("B", com.cp1975.acordes.music.Chords.displayChord("Bb", german))
        // Alinhamento mantém-se mesmo com nomes mais compridos.
        assertEquals("Sol     Re/Fa#", com.cp1975.acordes.music.Chords.displayLine("G       D/F#", true, latin))
        assertEquals("Olá [La]mundo", com.cp1975.acordes.music.Chords.displayLine("Olá [A]mundo", false, latin))
    }

    @Test
    fun lyricsOnly() {
        val text = "Intro: G C\n\nG       C\nOlá mundo\n[Am]Outra [F]linha\n\n\nFim"
        assertEquals("Olá mundo\nOutra linha\n\nFim", com.cp1975.acordes.music.Chords.lyricsOnly(text))
    }

    @Test
    fun ukulele() {
        val u = ChordShapes.Instrument.UKULELE
        fun n(c: String) = ChordShapes.shape(c, u)!!.notation()
        assertEquals("0003", n("C"))
        assertEquals("2000", n("Am"))
        assertEquals("0232", n("G"))
        assertEquals("2010", n("F"))
        assertEquals("2220", n("D"))
    }
}
