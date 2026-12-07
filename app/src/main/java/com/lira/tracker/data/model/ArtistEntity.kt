package com.lira.tracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey
    val artistId: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val likes: Long = 0L,
    val lastReleaseTitle: String = "",
    val lastReleaseId: String = "",
    val lastReleaseCoverUrl: String = "",
    val topTracksJson: String = "[]",
    val avatarUrl: String = "",
    val alsoAlbumsCount: Int = 0,
    val chartPosition: Int = 0,
    val genresText: String = "",
    val concertInfo: String = "",
    val linksJson: String = "[]"
)
