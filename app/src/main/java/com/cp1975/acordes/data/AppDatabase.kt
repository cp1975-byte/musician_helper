package com.cp1975.acordes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Song::class, Band::class, Setlist::class, SetlistSong::class, Site::class],
    version = 3,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN capo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE songs ADD COLUMN tempo INTEGER")
                db.execSQL("ALTER TABLE songs ADD COLUMN timeSig TEXT")
                db.execSQL("ALTER TABLE songs ADD COLUMN notes TEXT")
                db.execSQL("ALTER TABLE songs ADD COLUMN scrollSeconds INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN midiProgram INTEGER")
                db.execSQL("ALTER TABLE songs ADD COLUMN midiBankMsb INTEGER")
                db.execSQL("ALTER TABLE songs ADD COLUMN midiBankLsb INTEGER")
                db.execSQL("ALTER TABLE songs ADD COLUMN audioUri TEXT")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "acordes.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        for ((name, url) in DEFAULT_SITES) {
                            db.execSQL("INSERT INTO sites (name, url, selector) VALUES (?, ?, NULL)", arrayOf<Any?>(name, url))
                        }
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
