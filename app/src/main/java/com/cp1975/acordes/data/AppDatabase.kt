package com.cp1975.acordes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Song::class, Band::class, Setlist::class, SetlistSong::class, Site::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songs(): SongDao
    abstract fun setlists(): SetlistDao
    abstract fun sites(): SiteDao

    companion object {
        private val DEFAULT_SITES = listOf(
            "Cifra Club" to "https://www.cifraclub.com.br/",
            "Ultimate Guitar" to "https://www.ultimate-guitar.com/",
            "Cifras.com.br" to "https://www.cifras.com.br/",
        )

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "acordes.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        for ((name, url) in DEFAULT_SITES) {
                            db.execSQL("INSERT INTO sites (name, url, selector) VALUES (?, ?, NULL)", arrayOf<Any?>(name, url))
                        }
                    }
                })
                .build()
    }
}
