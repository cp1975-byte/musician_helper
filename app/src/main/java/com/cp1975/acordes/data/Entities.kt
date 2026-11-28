package com.cp1975.acordes.data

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
