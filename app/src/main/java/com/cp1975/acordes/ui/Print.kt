package com.cp1975.acordes.ui

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.cp1975.acordes.data.Song
import com.cp1975.acordes.music.Chords

/** Mantém o WebView vivo até o Android terminar de preparar a impressão. */
private var printWebView: WebView? = null

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

/** HTML de uma ou mais músicas (cada uma numa página), com os acordes já transpostos e a negrito. */
fun songsHtml(title: String, songs: List<Song>, notation: Chords.Notation): String {
    val sb = StringBuilder()
    sb.append("<!DOCTYPE html><html><head><meta charset='utf-8'><title>").append(esc(title)).append("</title><style>")
    sb.append("body{font-family:sans-serif;margin:24px}h1{font-size:20px;margin:0}h2{font-size:14px;color:#555;margin:2px 0 12px}")
    sb.append("pre{font-family:monospace;font-size:12px;line-height:1.35;white-space:pre}b{color:#1a5c46}")
    sb.append(".song{page-break-after:always}.song:last-child{page-break-after:auto}ol{font-size:14px}")
    sb.append("</style></head><body>")
    if (songs.size > 1) {
        sb.append("<div class='song'><h1>").append(esc(title)).append("</h1><ol>")
        songs.forEach { s ->
            val key = Chords.transposeKey(s.songKey ?: Chords.detectKey(s.content), s.transpose)
            sb.append("<li>").append(esc(s.title))
            if (s.artist.isNotBlank()) sb.append(" — ").append(esc(s.artist))
            if (key != null) sb.append(" (").append(esc(Chords.displayChord(key, notation))).append(")")
            sb.append("</li>")
        }
        sb.append("</ol></div>")
    }
    for (s in songs) {
        val base = s.songKey ?: Chords.detectKey(s.content)
        val shift = s.transpose - s.capo
        val text = Chords.transposeText(s.content, shift, Chords.shouldUseFlats(base, shift))
        val key = Chords.transposeKey(base, s.transpose)
        val info = listOfNotNull(
            s.artist.ifBlank { null },
            key?.let { Chords.displayChord(it, notation) },
            if (s.capo > 0) "Capo ${s.capo}" else null,
            s.tempo?.let { "$it BPM" },
        ).joinToString(" · ")
        sb.append("<div class='song'><h1>").append(esc(s.title)).append("</h1>")
        if (info.isNotBlank()) sb.append("<h2>").append(esc(info)).append("</h2>")
        if (!s.notes.isNullOrBlank()) sb.append("<p><i>").append(esc(s.notes)).append("</i></p>")
        sb.append("<pre>")
        text.lines().forEach { line ->
            val chord = Chords.isChordLine(line)
            val shown = esc(Chords.displayLine(line, chord, notation))
            sb.append(if (chord) "<b>$shown</b>" else shown).append('\n')
        }
        sb.append("</pre></div>")
    }
    sb.append("</body></html>")
    return sb.toString()
}

/** Abre o diálogo de impressão do Android (onde também se pode "Guardar como PDF"). */
fun printSongs(context: Context, title: String, songs: List<Song>, notation: Chords.Notation) {
    if (songs.isEmpty()) return
    val wv = WebView(context)
    printWebView = wv
    wv.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
            val job = title.ifBlank { "Musician Helper" }
            runCatching {
                pm.print(job, wv.createPrintDocumentAdapter(job), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
            }
        }
    }
    wv.loadDataWithBaseURL(null, songsHtml(title, songs, notation), "text/html", "UTF-8", null)
}
