package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        SearchHistoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: AuraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN lastPlayedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `search_history` (`query` TEXT NOT NULL, `searchedAt` INTEGER NOT NULL, PRIMARY KEY(`query`))"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_lastPlayedAt` ON `tracks` (`lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_localFilePath` ON `tracks` (`localFilePath`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_addedAt` ON `tracks` (`addedAt`)")
            }
        }

        fun getInstance(context: Context): AuraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AuraDatabase::class.java,
                    "auraplay_music.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object StarterCatalog {
    fun fullLengthMixes(): List<TrackEntity> {
        val baseTime = 1_700_000_000_000L
        return listOf(
            TrackEntity(
                id = "mix_aurora_1",
                title = "Aurora Drift (Full Mix)",
                artist = "SoundHelix Studio",
                album = "Liquid Horizons",
                genre = "Full Mixes",
                durationMs = 372_000L,
                streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                localArtworkKey = "aurora",
                sourceType = TrackSourceType.CATALOG,
                addedAt = baseTime + 10
            ),
            TrackEntity(
                id = "mix_solstice_2",
                title = "Solstice Prism (Full Mix)",
                artist = "SoundHelix Collective",
                album = "Amber Refractions",
                genre = "Full Mixes",
                durationMs = 425_000L,
                streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                localArtworkKey = "solstice",
                sourceType = TrackSourceType.CATALOG,
                addedAt = baseTime + 9
            ),
            TrackEntity(
                id = "mix_velvet_3",
                title = "Velvet Rain Echoes (Full Mix)",
                artist = "SoundHelix Ensemble",
                album = "Midnight Glass",
                genre = "Full Mixes",
                durationMs = 344_000L,
                streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                localArtworkKey = "velvet",
                sourceType = TrackSourceType.CATALOG,
                addedAt = baseTime + 8
            ),
            TrackEntity(
                id = "mix_horizon_4",
                title = "Horizon Orb (Full Mix)",
                artist = "SoundHelix Ambient",
                album = "Twilight Tides",
                genre = "Full Mixes",
                durationMs = 302_000L,
                streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                localArtworkKey = "horizon",
                sourceType = TrackSourceType.CATALOG,
                addedAt = baseTime + 7
            ),
            TrackEntity(
                id = "mix_aurora_8",
                title = "Glacial Pulse (Full Mix)",
                artist = "SoundHelix Synth",
                album = "Liquid Horizons",
                genre = "Full Mixes",
                durationMs = 325_000L,
                streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
                localArtworkKey = "aurora",
                sourceType = TrackSourceType.CATALOG,
                addedAt = baseTime + 6
            ),
            TrackEntity(
                id = "mix_solstice_10",
                title = "Golden Refraction (Full Mix)",
                artist = "SoundHelix Chill",
                album = "Amber Refractions",
                genre = "Full Mixes",
                durationMs = 527_000L,
                streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-10.mp3",
                localArtworkKey = "solstice",
                sourceType = TrackSourceType.CATALOG,
                addedAt = baseTime + 5
            )
        )
    }
}
