package com.cp1975.acordes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<Song>>

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observe(id: Long): Flow<Song?>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun get(id: Long): Song?

    @Query("SELECT * FROM songs")
    suspend fun getAll(): List<Song>

    @Query("SELECT * FROM songs WHERE sourceUrl = :url LIMIT 1")
    suspend fun findBySource(url: String): Song?

    @Insert
    suspend fun insert(song: Song): Long

    @Update
    suspend fun update(song: Song)

    @Delete
    suspend fun delete(song: Song)

    @Query("UPDATE songs SET transpose = :transpose WHERE id = :id")
    suspend fun setTranspose(id: Long, transpose: Int)
}

@Dao
abstract class SetlistDao {
    @Query("SELECT * FROM bands ORDER BY name COLLATE NOCASE")
    abstract fun observeBands(): Flow<List<Band>>

    @Insert
    abstract suspend fun insertBand(band: Band): Long

    @Query("SELECT * FROM bands")
    abstract suspend fun getBands(): List<Band>

    @Query("SELECT * FROM setlists")
    abstract suspend fun getSetlists(): List<Setlist>

    @Query("SELECT * FROM setlist_songs ORDER BY setlistId, position")
    abstract suspend fun getEntries(): List<SetlistSong>

    @Update
    abstract suspend fun updateBand(band: Band)

    @Delete
    abstract suspend fun deleteBand(band: Band)

    @Query(
        "SELECT setlists.*, (SELECT COUNT(*) FROM setlist_songs WHERE setlist_songs.setlistId = setlists.id) AS songCount " +
            "FROM setlists ORDER BY name COLLATE NOCASE",
    )
    abstract fun observeSetlists(): Flow<List<SetlistWithCount>>

    @Query("SELECT * FROM setlists WHERE id = :id")
    abstract fun observeSetlist(id: Long): Flow<Setlist?>

    @Insert
    abstract suspend fun insertSetlist(setlist: Setlist): Long

    @Update
    abstract suspend fun updateSetlist(setlist: Setlist)

    @Delete
    abstract suspend fun deleteSetlist(setlist: Setlist)

    @Query(
        "SELECT songs.*, setlist_songs.id AS entryId, setlist_songs.position AS position " +
            "FROM setlist_songs INNER JOIN songs ON songs.id = setlist_songs.songId " +
            "WHERE setlist_songs.setlistId = :setlistId ORDER BY setlist_songs.position",
    )
    abstract fun observeEntries(setlistId: Long): Flow<List<SetlistEntry>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM setlist_songs WHERE setlistId = :setlistId")
    abstract suspend fun maxPosition(setlistId: Long): Int

    @Insert
    abstract suspend fun insertEntry(entry: SetlistSong): Long

    @Query("SELECT COUNT(*) FROM setlist_songs WHERE setlistId = :setlistId AND songId = :songId")
    abstract suspend fun countEntries(setlistId: Long, songId: Long): Int

    @Query("SELECT * FROM setlists WHERE id = :id")
    abstract suspend fun getSetlist(id: Long): Setlist?

    @Query("DELETE FROM setlist_songs WHERE id = :entryId")
    abstract suspend fun deleteEntry(entryId: Long)

    @Query("UPDATE setlist_songs SET position = :position WHERE id = :entryId")
    abstract suspend fun setPosition(entryId: Long, position: Int)

    @Transaction
    open suspend fun reorder(entryIds: List<Long>) {
        entryIds.forEachIndexed { i, id -> setPosition(id, i) }
    }

    @Transaction
    open suspend fun addSongs(setlistId: Long, songIds: List<Long>) {
        var pos = maxPosition(setlistId)
        for (songId in songIds) {
            pos++
            insertEntry(SetlistSong(setlistId = setlistId, songId = songId, position = pos))
        }
    }
}

@Dao
interface SiteDao {
    @Query("SELECT * FROM sites ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Site>>

    @Query("SELECT * FROM sites")
    suspend fun getAll(): List<Site>

    @Query("SELECT * FROM sites WHERE id = :id")
    fun observe(id: Long): Flow<Site?>

    @Insert
    suspend fun insert(site: Site): Long

    @Update
    suspend fun update(site: Site)

    @Delete
    suspend fun delete(site: Site)
}
