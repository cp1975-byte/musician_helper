package com.cp1975.acordes

import com.cp1975.acordes.importer.Importer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImporterTest {

    @Test
    fun cifraClub() {
        val html = """
            <html><head><title>Canção Teste - Banda X - Cifra Club</title></head><body>
            <h1 class="t1">Canção Teste</h1><h2 class="t3"><a href="#">Banda X</a></h2>
            <span id="cifra_tom">Tom: <a>G</a></span>
            <div class="cifra_cnt"><pre>[Intro] <b>G</b>  <b>C</b>

<b>G</b>          <b>D/F#</b>
Uma letra qualquer aqui
<b>Em</b>       <b>C</b>
Outra linha de letra</pre></div></body></html>
        """.trimIndent()
        val s = Importer.import(html, "https://www.cifraclub.com.br/banda-x/cancao-teste/")
        assertNotNull(s)
        s!!
        assertEquals("Canção Teste", s.title)
        assertEquals("Banda X", s.artist)
        assertEquals("G", s.key)
        assertTrue(s.content.contains("G          D/F#\nUma letra qualquer aqui"))
    }

    @Test
    fun ultimateGuitar() {
        val json = """{"store":{"page":{"data":{"tab":{"song_name":"Song","artist_name":"Artist","tonality_name":"Am"},
            "tab_view":{"wiki_tab":{"content":"[Verse]\r\n[tab][ch]Am[/ch]      [ch]F[/ch]\r\nSome words here[/tab]"}}}}}}"""
        val attr = json.replace("\"", "&quot;")
        val html = "<html><body><div class=\"js-store\" data-content=\"$attr\"></div></body></html>"
        val s = Importer.import(html, "https://tabs.ultimate-guitar.com/tab/artist/song-chords-123")!!
        assertEquals("Song", s.title)
        assertEquals("Artist", s.artist)
        assertEquals("Am", s.key)
        assertEquals("[Verse]\nAm      F\nSome words here", s.content)
    }

    @Test
    fun genericAndSelector() {
        val html = """<html><head><title>Musica - Artista</title></head><body>
            <div class="letra">  C     G<br>linha um<br>  Am    F<br>linha dois</div>
            <pre>nada de acordes aqui</pre></body></html>"""
        assertNull(Importer.import(html, "https://exemplo.pt/musica"))
        val s = Importer.import(html, "https://exemplo.pt/musica", ".letra")!!
        assertEquals("Musica", s.title)
        assertEquals("Artista", s.artist)
        assertEquals("  C     G\nlinha um\n  Am    F\nlinha dois", s.content)
    }
}

class SiteSearchTest {
    @Test
    fun buildsSearchUrls() {
        assertEquals(
            "https://www.cifraclub.com.br/?q=Coração+de+Papel".replace("Coração", "Cora%C3%A7%C3%A3o"),
            com.cp1975.acordes.importer.SiteSearch.url("https://www.cifraclub.com.br/", "https://www.cifraclub.com.br/?q=%s", "Coração de Papel"),
        )
        assertEquals(
            "https://www.google.com/search?q=Wonderwall+site%3Acifras.com.br",
            com.cp1975.acordes.importer.SiteSearch.url("https://www.cifras.com.br/", null, "Wonderwall"),
        )
    }
}

class SearchParsersTest {
    private val sp = com.cp1975.acordes.importer.SearchParsers

    @Test
    fun ultimateGuitarResults() {
        val json = """{"store":{"page":{"data":{"results":[
            {"song_name":"Wonderwall","artist_name":"Oasis","type":"Tabs","version":1,"rating":4.5,"votes":300,"tab_url":"https://tabs.ultimate-guitar.com/tab/oasis/wonderwall-tabs-1"},
            {"song_name":"Wonderwall","artist_name":"Oasis","type":"Chords","version":2,"rating":4.0,"votes":10,"tab_url":"https://tabs.ultimate-guitar.com/tab/oasis/wonderwall-chords-2"},
            {"song_name":"Wonderwall","artist_name":"Oasis","type":"Chords","version":1,"rating":4.8,"votes":5000,"tonality_name":"F#m","tab_url":"https://tabs.ultimate-guitar.com/tab/oasis/wonderwall-chords-1"},
            {"song_name":"Wonderwall","artist_name":"Oasis","type":"Pro","marketing_type":"TabPro"}
        ]}}}}"""
        val html = "<html><body><div class=\"js-store\" data-content=\"${json.replace("\"", "&quot;")}\"></div></body></html>"
        val r = sp.parseUltimateGuitar(html)
        assertEquals(3, r.size)
        assertEquals("https://tabs.ultimate-guitar.com/tab/oasis/wonderwall-chords-1", r[0].url)
        assertEquals("F#m", r[0].key)
        assertEquals(4.8, r[0].rating!!, 0.001)
        assertEquals("Chords", r[1].type)
        assertEquals("Tabs", r[2].type)
    }

    @Test
    fun duckDuckGoResults() {
        val html = """<html><body>
            <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.cifraclub.com.br%2Foasis%2Fwonderwall%2F&rut=x">Wonderwall - Oasis - Cifra Club</a>
            <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.cifraclub.com.br%2Foasis%2F&rut=y">Oasis - Cifra Club</a>
            <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.outro.com%2Fa%2Fb%2F">Outro site</a>
            <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.cifraclub.com.br%2Foasis%2Fwonderwall%2Fsimplificada.html">Wonderwall (simplificada) - Oasis - Cifra Club</a>
        </body></html>"""
        val r = sp.parseDuckDuckGo(html, "cifraclub.com.br", "Cifra Club")
        assertEquals(2, r.size)
        assertEquals("Wonderwall", r[0].title)
        assertEquals("Oasis", r[0].artist)
        assertEquals("https://www.cifraclub.com.br/oasis/wonderwall/", r[0].url)
    }

    @Test
    fun stars() {
        assertEquals("★★★★½", sp.stars(4.5))
        assertEquals("★★★★★", sp.stars(4.9))
        assertEquals("★★★☆☆", sp.stars(3.1))
    }
}

class ArtistSearchTest {
    private val sp = com.cp1975.acordes.importer.SearchParsers

    @Test
    fun candidatesAndSlugs() {
        assertEquals("rui-veloso", sp.slugify("Rui Veloso"))
        assertEquals("beira", sp.slugify("Beirã"))
        assertEquals(listOf("rui-veloso-beira", "rui-veloso", "rui", "veloso-beira", "beira"), sp.artistCandidates("Rui Veloso Beirã"))
    }

    @Test
    fun artistPageCifraClub() {
        val html = """<html><body><h1>Rui Veloso</h1>
            <a href="/rui-veloso/">Rui Veloso</a>
            <a href="/rui-veloso/porto-sentido/">Porto Sentido</a>
            <a href="/rui-veloso/beira/">Beirã</a>
            <a href="/rui-veloso/beira/simplificada.html">Beirã simplificada</a>
            <a href="/rui-veloso/albuns/">Álbuns</a>
            <a href="/rui-veloso/a-paixao/">A Paixão</a>
            <a href="/outro-artista/musica/">Outra</a>
            <a href="https://www.google.com/rui-veloso/x/">Fora</a>
        </body></html>"""
        val r = sp.parseArtistPage(html, "https://www.cifraclub.com.br/rui-veloso/", "rui-veloso", "Cifra Club")
        assertEquals(listOf("Porto Sentido", "Beirã", "A Paixão"), r.map { it.title })
        assertEquals("https://www.cifraclub.com.br/rui-veloso/beira/", r[1].url)
        assertEquals("Rui Veloso", r[1].artist)
        assertEquals(listOf("Beirã"), sp.filterByWords(r, sp.words("beira")).map { it.title })
    }

    @Test
    fun artistPageCifrasComBr() {
        val html = """<html><body><h1>Rui Veloso</h1>
            <a href="https://www.cifras.com.br/cifra/rui-veloso/porto-covo">Porto Covo</a>
            <a href="https://www.cifras.com.br/cifra-viola/rui-veloso/intervalo">Intervalo</a>
            <a href="https://www.cifras.com.br/albuns/rui-veloso">Álbuns</a>
        </body></html>"""
        val r = sp.parseArtistPage(html, "https://www.cifras.com.br/rui-veloso", "rui-veloso", "Cifras.com.br")
        assertEquals(listOf("Porto Covo", "Intervalo"), r.map { it.title })
    }

    @Test
    fun ultimateGuitarLinks() {
        val html = """<html><body>
            <a href="https://tabs.ultimate-guitar.com/tab/rui-veloso/beira-chords-3089378">Beirã</a>
            <a href="https://tabs.ultimate-guitar.com/tab/rui-veloso/porto-covo-tabs-98396">Porto Covo</a>
            <a href="https://www.ultimate-guitar.com/pro/x">Pro</a>
        </body></html>"""
        val r = sp.parseUltimateGuitarLinks(html)
        assertEquals(2, r.size)
        assertEquals("Beirã", r[0].title)
        assertEquals("Chords", r[0].type)
        assertEquals("Rui Veloso", r[0].artist)
    }

    @Test
    fun bing() {
        val html = """<html><body><ol><li class="b_algo"><h2><a href="https://www.cifraclub.com.br/rui-veloso/beira/">Beirã - Rui Veloso - Cifra Club</a></h2></li>
            <li class="b_algo"><h2><a href="https://pt.wikipedia.org/wiki/Rui_Veloso">Rui Veloso – Wikipédia</a></h2></li></ol></body></html>"""
        val r = sp.parseBing(html, "cifraclub.com.br", "Cifra Club")
        assertEquals(1, r.size)
        assertEquals("Beirã", r[0].title)
    }
}

class GoogleSearchTest {
    @Test
    fun google() {
        val sp = com.cp1975.acordes.importer.SearchParsers
        val html = """<html><body><div id="search">
            <a href="https://www.cifraclub.com.br/rui-veloso/beira/"><h3>Beirã - Rui Veloso - Cifra Club</h3></a>
            <a href="/url?q=https://www.cifraclub.com.br/rui-veloso/porto-sentido/&sa=U"><h3>Porto Sentido - Rui Veloso - Cifra Club</h3></a>
            <a href="https://pt.wikipedia.org/wiki/Rui_Veloso"><h3>Rui Veloso - Wikipédia</h3></a>
            <a href="https://www.google.com/search?q=x"><h3>Mais resultados</h3></a>
        </div></body></html>"""
        val r = sp.parseGoogle(html, "cifraclub.com.br", "Cifra Club")
        assertEquals(listOf("Beirã", "Porto Sentido"), r.map { it.title })
        assertEquals("https://www.cifraclub.com.br/rui-veloso/porto-sentido/", r[1].url)
        assertEquals("Rui Veloso", r[0].artist)
    }
}

class NbspTest {
    @Test
    fun chordsWithInvisibleSpaces() {
        assertTrue(com.cp1975.acordes.music.Chords.isChordLine("C#m   Asus2   E"))
        val html = "<html><head><title>Beirã - Rui Veloso - Cifra Club</title></head><body>" +
            "<div class=\"cifra_cnt\"><pre><b>C#m</b>&nbsp;&nbsp;&nbsp;<b>Asus2</b>&nbsp;&nbsp;&nbsp;<b>E</b>\n" +
            "Quero ir à tua terra, beirã\n<b>F#m11</b>&nbsp;&nbsp;<b>C#m</b>\nO melro da cotovia</pre></div></body></html>"
        val s = com.cp1975.acordes.importer.Importer.import(html, "https://www.cifraclub.com.br/rui-veloso/beira/")
        assertNotNull(s)
        assertEquals("C#m   Asus2   E\nQuero ir à tua terra, beirã\nF#m11  C#m\nO melro da cotovia", s!!.content)
    }

    @Test
    fun pageTextFallback() {
        val html = "<html><body><div><p>Menu</p><div class=\"x\">" +
            "<div>G      D</div><div>linha um</div><div>Em     C</div><div>linha dois</div>" +
            "<div>G      D</div><div>linha tres</div><div>Am     D</div><div>fim</div></div><p>Rodapé</p></div></body></html>"
        val s = com.cp1975.acordes.importer.Importer.import(html, "https://exemplo.pt/a/b")
        assertNotNull(s)
        assertTrue(s!!.content.startsWith("G      D\nlinha um"))
    }
}
