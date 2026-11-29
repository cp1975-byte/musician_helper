package com.cp1975.acordes.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class Song(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val artist: String = "",
    val songKey: String? = null,
    val content: String = "",
    val transpose: Int = 0,
    val sourceUrl: String? = null,
    /** Capo na casa N: os acordes mostram-se como formas a tocar com o capo. */
    @ColumnInfo(defaultValue = "0") val capo: Int = 0,
    /** Batidas por minuto, para o metrónomo. */
    val tempo: Int? = null,
    /** Compasso, ex.: "4/4", "6/8". */
    val timeSig: String? = null,
    val notes: String? = null,
    /** Duração do autoscroll do início ao fim, em segundos. */
    val scrollSeconds: Int? = null,
    /** MIDI enviado ao abrir a música: Program Change (1–128) e Bank Select MSB/LSB (0–127). */
    val midiProgram: Int? = null,
    val midiBankMsb: Int? = null,
    val midiBankLsb: Int? = null,
    /** Faixa de acompanhamento (endereço content:// de um ficheiro de áudio no telemóvel). */
    val audioUri: String? = null,
    /** Etiquetas separadas por vírgulas (ex.: "rock, casamentos"). */
    val tags: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Pasta de uma banda; contém setlists. */
@Entity(tableName = "bands")
data class Band(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "setlists",
    foreignKeys = [
        ForeignKey(
            entity = Band::class,
            parentColumns = ["id"],
            childColumns = ["bandId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("bandId")],
)
data class Setlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bandId: Long? = null,
)

@Entity(
    tableName = "setlist_songs",
    foreignKeys = [
        ForeignKey(
            entity = Setlist::class,
            parentColumns = ["id"],
            childColumns = ["setlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Song::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setlistId"), Index("songId")],
)
data class SetlistSong(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val setlistId: Long,
    val songId: Long,
    val position: Int,
)

@Entity(tableName = "sites")
data class Site(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    /** Seletor CSS opcional para sites sem leitor próprio (ex.: "pre", ".letra"). */
    val selector: String? = null,
    /** Endereço de pesquisa com %s no lugar do termo; vazio = pesquisa no Google dentro do site. */
    val searchUrl: String? = null,
)

data class SetlistEntry(
    @Embedded val song: Song,
    val entryId: Long,
    val position: Int,
)

data class SetlistWithCount(
    @Embedded val setlist: Setlist,
    val songCount: Int,
)
