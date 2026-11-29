package com.cp1975.acordes

import com.cp1975.acordes.music.SongFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongFormatTest {

    @Test
    fun inlineToChordsOver() {
        assertEquals("G     D/F#\nOlá a todos", SongFormat.inlineToChordsOver("[G]Olá a [D/F#]todos"))
        // Acordes colados: a letra ganha espaço para não se sobreporem.
        assertEquals("Am F\n   la", SongFormat.inlineToChordsOver("[Am][F]la"))
        // Rótulos entre [ ] que não são acordes ficam como estão.
        assertEquals("[Refrão]", SongFormat.inlineToChordsOver("[Refrão]"))
        assertEquals("C  G", SongFormat.inlineToChordsOver("[C]  [G]"))
    }

    @Test
    fun parsesChordPro() {
        val text = """
            {title: Canção}
            {artist: Banda}
            {key: G}
            {capo: 2}
            {tempo: 96}
            {time: 3/4}
            {comment: Intro}
            [G]  [C]

            {soc}
            [G]Olá [C]mundo
            {eoc}
        """.trimIndent()
        val p = SongFormat.parse(text, "x.cho")
        assertEquals("Canção", p.title)
        assertEquals("Banda", p.artist)
        assertEquals("G", p.key)
        assertEquals(2, p.capo)
        assertEquals(96, p.tempo)
        assertEquals("3/4", p.time)
        assertEquals("Intro\nG  C\n\nChorus:\nG   C\nOlá mundo", p.body)
    }

    @Test
    fun parsesOnSongHeader() {
        val text = "Minha Música\nO Artista\nKey: Am\nCapo: 3\nTempo: 120 bpm\n\nVerse 1:\n[Am]Uma [F]letra\n"
        val p = SongFormat.parse(text, "minha.onsong")
        assertEquals("Minha Música", p.title)
        assertEquals("O Artista", p.artist)
        assertEquals("Am", p.key)
        assertEquals(3, p.capo)
        assertEquals(120, p.tempo)
        assertEquals("Verse 1:\nAm  F\nUma letra", p.body)
    }

    @Test
    fun plainTextWithoutHeaderUsesFileName() {
        val p = SongFormat.parse("G      C\nletra aqui\n", "Nome do ficheiro.txt")
        assertEquals("Nome do ficheiro", p.title)
        assertEquals("G      C\nletra aqui", p.body)
    }

    @Test
    fun exportsChordProRoundTrip() {
        val content = "Intro:\nG  C\n\nG     D/F#\nOlá a todos"
        val cp = SongFormat.toChordPro("T", "A", "G", 1, 100, "4/4", content)
        assertTrue(cp.startsWith("{title: T}\n{artist: A}\n{key: G}\n{capo: 1}\n{tempo: 100}\n{time: 4/4}\n"))
        assertTrue(cp.contains("[G]Olá a [D/F#]todos"))
        assertTrue(cp.contains("[G]  [C]"))
        val back = SongFormat.parse(cp)
        assertEquals(content, back.body)
    }
}
