package com.cp1975.acordes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Song::class, Band::class, Setlist::class, SetlistSong::class, Site::class],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songs(): SongDao
    abstract fun setlists(): SetlistDao
    abstract fun sites(): SiteDao

    companion object {
        const val CIFRACLUB_SEARCH = "https://www.cifraclub.com.br/?q=%s"
        const val UG_SEARCH = "https://www.ultimate-guitar.com/search.php?search_type=title&value=%s"

        private val DEFAULT_SITES = listOf(
            Triple("Cifra Club", "https://www.cifraclub.com.br/", CIFRACLUB_SEARCH),
            Triple("Ultimate Guitar", "https://www.ultimate-guitar.com/", UG_SEARCH),
            Triple("Cifras.com.br", "https://www.cifras.com.br/", null),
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sites ADD COLUMN searchUrl TEXT")
                db.execSQL("UPDATE sites SET searchUrl = ? WHERE url LIKE '%cifraclub%'", arrayOf<Any?>(CIFRACLUB_SEARCH))
                db.execSQL("UPDATE sites SET searchUrl = ? WHERE url LIKE '%ultimate-guitar%'", arrayOf<Any?>(UG_SEARCH))
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN tags TEXT")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "acordes.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        for ((name, url, search) in DEFAULT_SITES) {
                            db.execSQL(
                                "INSERT INTO sites (name, url, selector, searchUrl) VALUES (?, ?, NULL, ?)",
                                arrayOf<Any?>(name, url, search),
                            )
                        }
                    }
                })
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
