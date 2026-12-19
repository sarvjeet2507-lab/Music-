package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

object TrackSourceType {
    const val CATALOG = "CATALOG"
    const val LATEST_LIVE = "LATEST_LIVE"
    const val CATALOG_STREAM = "CATALOG_STREAM"
    const val SPOTIFY_CATALOG = "SPOTIFY_CATALOG"
    const val LOCAL_FILE = "LOCAL_FILE"
    const val CUSTOM_URL = "CUSTOM_URL"
}

@Entity(
    tableName = "tracks",
    indices = [
        Index("lastPlayedAt"),
        Index("localFilePath"),
        Index("addedAt")
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val streamUrl: String,
    val artworkUrl: String = "",
    val localArtworkKey: String = "aurora",
    val localFilePath: String? = null,
    val fileSizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val sourceType: String = TrackSourceType.CATALOG,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L
) {
    val isOfflineAvailable: Boolean
        get() = !localFilePath.isNullOrBlank()
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val accentKey: String = "aurora",
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val LIKED_SONGS_ID: Long = -101L
    }
}

@Entity(
    tableName = "playlist_track_cross_ref",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithTracks(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistTrackCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "trackId"
        )
    )
    val tracks: List<TrackEntity>
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)
