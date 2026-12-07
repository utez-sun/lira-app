package com.lira.tracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lira.tracker.data.model.ArtistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ArtistDao {

    @Query("SELECT * FROM artists ORDER BY createdAt ASC")
    fun getAllArtists(): Flow<List<ArtistEntity>>

    @Query("SELECT * FROM artists ORDER BY createdAt ASC")
    suspend fun getAllArtistsSync(): List<ArtistEntity>

    @Query("SELECT * FROM artists WHERE artistId = :artistId LIMIT 1")
    suspend fun getById(artistId: String): ArtistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(artist: ArtistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(artists: List<ArtistEntity>)

    @Query("UPDATE artists SET name = :newName WHERE artistId = :artistId")
    suspend fun updateName(artistId: String, newName: String)

    @Query(
        "UPDATE artists SET likes = :likes, lastReleaseTitle = :releaseTitle, lastReleaseId = :releaseId, " +
            "lastReleaseCoverUrl = :releaseCoverUrl, topTracksJson = :topTracksJson, avatarUrl = :avatarUrl, alsoAlbumsCount = :alsoAlbumsCount, " +
            "chartPosition = :chartPosition, genresText = :genresText, concertInfo = :concertInfo, linksJson = :linksJson " +
            "WHERE artistId = :artistId"
    )
    suspend fun updateMetadata(
        artistId: String,
        likes: Long,
        releaseTitle: String,
        releaseId: String,
        releaseCoverUrl: String,
        topTracksJson: String,
        avatarUrl: String,
        alsoAlbumsCount: Int,
        chartPosition: Int,
        genresText: String,
        concertInfo: String,
        linksJson: String
    )

    @Delete
    suspend fun delete(artist: ArtistEntity)
}
