package com.cp1975.acordes.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

/** Cópia de segurança da biblioteca inteira num ficheiro JSON. */
object Backup {

    data class Result(val songs: Int, val setlists: Int)

    suspend fun export(db: AppDatabase): String {
        val root = JSONObject()
        root.put("app", "musician-helper")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("songs", JSONArray().apply {
            db.songs().getAll().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("artist", s.artist)
                    putOpt("songKey", s.songKey)
                    put("content", s.content)
                    put("transpose", s.transpose)
                    put("capo", s.capo)
                    putOpt("tempo", s.tempo)
                    putOpt("timeSig", s.timeSig)
                    putOpt("notes", s.notes)
                    putOpt("scrollSeconds", s.scrollSeconds)
                    putOpt("midiProgram", s.midiProgram)
                    putOpt("midiBankMsb", s.midiBankMsb)
                    putOpt("midiBankLsb", s.midiBankLsb)
                    putOpt("tags", s.tags)
                    putOpt("sourceUrl", s.sourceUrl)
                    put("createdAt", s.createdAt)
                    put("updatedAt", s.updatedAt)
                })
            }
        })
        root.put("bands", JSONArray().apply {
            db.setlists().getBands().forEach { b -> put(JSONObject().put("id", b.id).put("name", b.name)) }
        })
        root.put("setlists", JSONArray().apply {
            db.setlists().getSetlists().forEach { s ->
                put(JSONObject().put("id", s.id).put("name", s.name).putOpt("bandId", s.bandId))
            }
        })
        root.put("entries", JSONArray().apply {
            db.setlists().getEntries().forEach { e ->
                put(JSONObject().put("setlistId", e.setlistId).put("songId", e.songId).put("position", e.position))
            }
        })
        root.put("sites", JSONArray().apply {
            db.sites().getAll().forEach { s ->
                put(JSONObject().put("name", s.name).put("url", s.url).putOpt("selector", s.selector).putOpt("searchUrl", s.searchUrl))
            }
        })
        return root.toString(2)
    }

    /**
     * Junta o conteúdo da cópia à biblioteca atual, sem apagar nada.
     * Músicas iguais (mesmo título, artista e cifra) não são duplicadas; bandas com o mesmo nome são reutilizadas.
     */
    suspend fun restore(db: AppDatabase, json: String): Result {
        val root = JSONObject(json)
        require(root.optString("app") == "musician-helper") { "not a backup" }
        var songCount = 0
        var setlistCount = 0
        db.withTransaction {
            val existingSongs = db.songs().getAll()
            val songMap = HashMap<Long, Long>()
            root.optJSONArray("songs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val title = o.optString("title")
                    val artist = o.optString("artist")
                    val content = o.optString("content")
                    val same = existingSongs.firstOrNull { it.title == title && it.artist == artist && it.content == content }
                    val newId = same?.id ?: db.songs().insert(
                        Song(
                            title = title,
                            artist = artist,
                            songKey = o.optStringOrNull("songKey"),
                            content = content,
                            transpose = o.optInt("transpose", 0),
                            capo = o.optInt("capo", 0),
                            tempo = o.optIntOrNull("tempo"),
                            timeSig = o.optStringOrNull("timeSig"),
                            notes = o.optStringOrNull("notes"),
                            scrollSeconds = o.optIntOrNull("scrollSeconds"),
                            midiProgram = o.optIntOrNull("midiProgram"),
                            midiBankMsb = o.optIntOrNull("midiBankMsb"),
                            midiBankLsb = o.optIntOrNull("midiBankLsb"),
                            tags = o.optStringOrNull("tags"),
                            sourceUrl = o.optStringOrNull("sourceUrl"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        ),
                    ).also { songCount++ }
                    songMap[o.optLong("id")] = newId
                }
            }

            val bandsByName = db.setlists().getBands().associateBy { it.name }.toMutableMap()
            val bandMap = HashMap<Long, Long>()
            root.optJSONArray("bands")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val name = o.optString("name")
                    val id = bandsByName[name]?.id ?: db.setlists().insertBand(Band(name = name)).also {
                        bandsByName[name] = Band(it, name)
                    }
                    bandMap[o.optLong("id")] = id
                }
            }

            val setlistMap = HashMap<Long, Long>()
            root.optJSONArray("setlists")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val band = o.optLongOrNull("bandId")?.let { bandMap[it] }
                    setlistMap[o.optLong("id")] = db.setlists().insertSetlist(Setlist(name = o.optString("name"), bandId = band))
                    setlistCount++
                }
            }

            root.optJSONArray("entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val sl = setlistMap[o.optLong("setlistId")] ?: continue
                    val song = songMap[o.optLong("songId")] ?: continue
                    db.setlists().insertEntry(SetlistSong(setlistId = sl, songId = song, position = o.optInt("position")))
                }
            }

            val urls = db.sites().getAll().map { it.url }.toMutableSet()
            root.optJSONArray("sites")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val url = o.optString("url")
                    if (url.isNotBlank() && urls.add(url)) {
                        db.sites().insert(
                            Site(
                                name = o.optString("name"),
                                url = url,
                                selector = o.optStringOrNull("selector"),
                                searchUrl = o.optStringOrNull("searchUrl"),
                            ),
                        )
                    }
                }
            }
        }
        return Result(songCount, setlistCount)
    }

    private fun JSONObject.optStringOrNull(k: String): String? =
        if (has(k) && !isNull(k)) optString(k).takeIf { it.isNotEmpty() } else null

    private fun JSONObject.optIntOrNull(k: String): Int? = if (has(k) && !isNull(k)) optInt(k) else null

    private fun JSONObject.optLongOrNull(k: String): Long? = if (has(k) && !isNull(k)) optLong(k) else null
}
