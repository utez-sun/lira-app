package com.lira.tracker.data.repository

import com.lira.tracker.data.db.ArtistDao
import com.lira.tracker.data.db.ListenerDao
import com.lira.tracker.data.model.ArtistEntity
import com.lira.tracker.data.model.ListenerRecord
import com.lira.tracker.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

data class ArtistSnapshot(
    val listeners: Long,
    val likes: Long = 0L,
    val lastReleaseId: String = "",
    val lastReleaseTitle: String = ""
)

data class SyncResult(
    val artistId: String,
    val artistName: String,
    val record: ListenerRecord,
    val isAddedOrUpdated: Boolean,
    val hasNewRelease: Boolean = false,
    val newReleaseTitle: String = "",
    val message: String
)

class ArtistRepository(
    private val dao: ListenerDao,
    private val artistDao: ArtistDao,
    private val preferences: AppPreferences
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    val allArtists: Flow<List<ArtistEntity>> = artistDao.getAllArtists()

    fun getRecordsAscForArtist(artistId: String): Flow<List<ListenerRecord>> =
        dao.getAllAscendingForArtist(artistId)

    fun getRecordsDescForArtist(artistId: String): Flow<List<ListenerRecord>> =
        dao.getAllDescendingForArtist(artistId)

    suspend fun ensureDefaultArtistExists() = withContext(Dispatchers.IO) {
        val existing = artistDao.getAllArtistsSync()
        val currentPrefId = preferences.artistId
        if (existing.isEmpty()) {
            val name = if (currentPrefId == AppPreferences.DEFAULT_ARTIST_ID) {
                AppPreferences.DEFAULT_ARTIST_NAME
            } else {
                "Артист $currentPrefId"
            }
            artistDao.insert(ArtistEntity(artistId = currentPrefId, name = name))
        } else if (existing.none { it.artistId == currentPrefId }) {
            artistDao.insert(ArtistEntity(artistId = currentPrefId, name = "Артист $currentPrefId"))
        }
    }

    suspend fun addArtist(artistId: String, name: String) = withContext(Dispatchers.IO) {
        val cleanId = artistId.trim()
        val cleanName = name.trim().ifEmpty { "Артист $cleanId" }
        artistDao.insert(ArtistEntity(artistId = cleanId, name = cleanName))
    }

    suspend fun renameArtist(artistId: String, newName: String) = withContext(Dispatchers.IO) {
        val cleanName = newName.trim()
        if (cleanName.isNotEmpty()) {
            artistDao.updateName(artistId, cleanName)
        }
    }

    suspend fun deleteArtist(artist: ArtistEntity) = withContext(Dispatchers.IO) {
        dao.clearForArtist(artist.artistId)
        artistDao.delete(artist)
    }

    suspend fun clearHistoryForArtist(artistId: String) = withContext(Dispatchers.IO) {
        dao.clearForArtist(artistId)
    }

    suspend fun fetchArtistSnapshot(artistId: String): Result<ArtistSnapshot> = withContext(Dispatchers.IO) {
        try {
            // 1. Попытка через handler API Яндекс Музыки
            val handlerUrl = "https://music.yandex.ru/handlers/artist.jsx?artist=$artistId"
            val apiRequest = Request.Builder()
                .url(handlerUrl)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", "https://music.yandex.ru/artist/$artistId")
                .build()

            client.newCall(apiRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    if (!bodyString.isNullOrEmpty()) {
                        val snapshot = parseSnapshotFromJson(bodyString)
                        if (snapshot != null && snapshot.listeners > 0) {
                            return@withContext Result.success(snapshot)
                        }
                    }
                }
            }

            // 2. Если API не вернул, парсим веб-страницу артиста
            val pageUrl = "https://music.yandex.ru/artist/$artistId"
            val pageRequest = Request.Builder()
                .url(pageUrl)
                .header("User-Agent", userAgent)
                .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()

            client.newCall(pageRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val html = response.body?.string() ?: ""
                    val snapshot = parseSnapshotFromHtml(html)
                    if (snapshot != null && snapshot.listeners > 0) {
                        return@withContext Result.success(snapshot)
                    }
                }
            }

            Result.failure(Exception("Не удалось обнаружить число слушателей на странице артиста."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSnapshotFromJson(jsonString: String): ArtistSnapshot? {
        return try {
            val root = JSONObject(jsonString)
            val artist = root.optJSONObject("artist")
            val stats = artist?.optJSONObject("stats") ?: root.optJSONObject("stats")
            val counts = artist?.optJSONObject("counts") ?: root.optJSONObject("counts")

            val listeners = listOf(
                stats?.optLong("lastMonthListeners", -1L) ?: -1L,
                stats?.optLong("monthlyListeners", -1L) ?: -1L,
                counts?.optLong("listeners", -1L) ?: -1L,
                artist?.optLong("listeners", -1L) ?: -1L
            ).firstOrNull { it > 0 } ?: return null

            val likes = listOf(
                artist?.optLong("likesCount", -1L) ?: -1L,
                counts?.optLong("likes", -1L) ?: -1L,
                stats?.optLong("likes", -1L) ?: -1L,
                root.optLong("likesCount", -1L)
            ).firstOrNull { it >= 0 } ?: 0L

            var releaseId = ""
            var releaseTitle = ""
            val albums = root.optJSONArray("albums") ?: artist?.optJSONArray("albums")
            if (albums != null && albums.length() > 0) {
                val firstAlbum = albums.optJSONObject(0)
                if (firstAlbum != null) {
                    releaseId = firstAlbum.optString("id", "")
                    releaseTitle = firstAlbum.optString("title", "")
                }
            }

            ArtistSnapshot(
                listeners = listeners,
                likes = likes,
                lastReleaseId = releaseId,
                lastReleaseTitle = releaseTitle
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun parseSnapshotFromHtml(html: String): ArtistSnapshot? {
        try {
            var listeners: Long? = null

            val jsonPattern = Pattern.compile("\"(?:lastMonthListeners|listeners|monthlyListeners)\"\\s*:\\s*(\\d+)")
            val jsonMatcher = jsonPattern.matcher(html)
            if (jsonMatcher.find()) {
                listeners = jsonMatcher.group(1)?.toLongOrNull()
            }

            if (listeners == null) {
                val textPattern = Pattern.compile("([\\d\\s\\u00a0]+)\\s*слушател[яейь]\\s*(?:за|в)\\s*месяц", Pattern.CASE_INSENSITIVE)
                val textMatcher = textPattern.matcher(html)
                if (textMatcher.find()) {
                    listeners = textMatcher.group(1)?.replace("[\\s\\u00a0]".toRegex(), "")?.toLongOrNull()
                }
            }

            if (listeners == null) {
                val altPattern = Pattern.compile("слушател[яейь]\\s*(?:за|в)\\s*месяц[^\\d]*([\\d\\s\\u00a0]+)", Pattern.CASE_INSENSITIVE)
                val altMatcher = altPattern.matcher(html)
                if (altMatcher.find()) {
                    listeners = altMatcher.group(1)?.replace("[\\s\\u00a0]".toRegex(), "")?.toLongOrNull()
                }
            }

            if (listeners == null || listeners <= 0) return null

            var likes = 0L
            val likesMatcher = Pattern.compile("\"(?:likesCount|likes)\"\\s*:\\s*(\\d+)").matcher(html)
            if (likesMatcher.find()) {
                likes = likesMatcher.group(1)?.toLongOrNull() ?: 0L
            }

            var releaseId = ""
            var releaseTitle = ""
            val albumMatcher = Pattern.compile("\"albums\"\\s*:\\s*\\[\\s*\\{[^}]*\"id\"\\s*:\\s*(\\d+)[^}]*\"title\"\\s*:\\s*\"([^\"]+)\"").matcher(html)
            if (albumMatcher.find()) {
                releaseId = albumMatcher.group(1) ?: ""
                releaseTitle = albumMatcher.group(2) ?: ""
            }

            return ArtistSnapshot(
                listeners = listeners,
                likes = likes,
                lastReleaseId = releaseId,
                lastReleaseTitle = releaseTitle
            )
        } catch (e: Exception) {
            return null
        }
    }

    suspend fun syncArtist(artistId: String, artistName: String): Result<SyncResult> = withContext(Dispatchers.IO) {
        val fetchResult = fetchArtistSnapshot(artistId)

        if (fetchResult.isFailure) {
            val error = fetchResult.exceptionOrNull() ?: Exception("Неизвестная ошибка загрузки")
            preferences.lastSyncStatus = "Ошибка: ${error.localizedMessage}"
            return@withContext Result.failure(error)
        }

        val snapshot = fetchResult.getOrThrow()
        val currentCount = snapshot.listeners
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        val todayStr = dateFormat.format(Date(now))

        val storedArtist = artistDao.getById(artistId)
        val hasNewRelease = snapshot.lastReleaseId.isNotEmpty() &&
            storedArtist != null &&
            storedArtist.lastReleaseId.isNotEmpty() &&
            snapshot.lastReleaseId != storedArtist.lastReleaseId

        val finalLikes = if (snapshot.likes > 0) snapshot.likes else (storedArtist?.likes ?: 0L)
        val finalReleaseId = snapshot.lastReleaseId.ifEmpty { storedArtist?.lastReleaseId ?: "" }
        val finalReleaseTitle = snapshot.lastReleaseTitle.ifEmpty { storedArtist?.lastReleaseTitle ?: "" }

        artistDao.updateMetadata(
            artistId = artistId,
            likes = finalLikes,
            releaseTitle = finalReleaseTitle,
            releaseId = finalReleaseId
        )

        val countFormatted = NumberFormat.getNumberInstance(Locale.FRANCE).format(currentCount)
        val todayRecord = dao.getByDateForArtist(artistId, todayStr)

        if (todayRecord != null) {
            if (todayRecord.listeners == currentCount) {
                preferences.lastSyncTimestamp = now
                preferences.lastSyncStatus = "Данные не изменились ($countFormatted)"
                val msg = if (hasNewRelease) {
                    "$artistName: новый релиз «$finalReleaseTitle»!"
                } else {
                    "Данные за сегодня не изменились ($countFormatted сл.)"
                }
                return@withContext Result.success(
                    SyncResult(
                        artistId = artistId,
                        artistName = artistName,
                        record = todayRecord,
                        isAddedOrUpdated = false,
                        hasNewRelease = hasNewRelease,
                        newReleaseTitle = if (hasNewRelease) finalReleaseTitle else "",
                        message = msg
                    )
                )
            } else {
                val prevDayRecord = dao.getLatestBeforeDateForArtist(artistId, todayStr)
                val delta = if (prevDayRecord != null) {
                    currentCount - prevDayRecord.listeners
                } else {
                    currentCount - todayRecord.listeners
                }

                val updatedRecord = todayRecord.copy(
                    timestamp = now,
                    listeners = currentCount,
                    delta = delta
                )
                dao.update(updatedRecord)

                preferences.lastSyncTimestamp = now
                preferences.lastSyncStatus = "Обновлено за сегодня: $countFormatted"

                val deltaStr = formatDelta(delta)
                return@withContext Result.success(
                    SyncResult(
                        artistId = artistId,
                        artistName = artistName,
                        record = updatedRecord,
                        isAddedOrUpdated = true,
                        hasNewRelease = hasNewRelease,
                        newReleaseTitle = if (hasNewRelease) finalReleaseTitle else "",
                        message = "$artistName: обновлено $countFormatted ($deltaStr)"
                    )
                )
            }
        }

        val latestRecord = dao.getLatestForArtist(artistId)
        val delta = if (latestRecord != null) {
            currentCount - latestRecord.listeners
        } else {
            0L
        }

        val newRecord = ListenerRecord(
            artistId = artistId,
            dateString = todayStr,
            timestamp = now,
            listeners = currentCount,
            delta = delta
        )

        val insertedId = dao.insert(newRecord)
        val savedRecord = newRecord.copy(id = insertedId)
        preferences.lastSyncTimestamp = now
        preferences.lastSyncStatus = "Зафиксировано: $countFormatted"

        val deltaStr = formatDelta(delta)
        Result.success(
            SyncResult(
                artistId = artistId,
                artistName = artistName,
                record = savedRecord,
                isAddedOrUpdated = true,
                hasNewRelease = hasNewRelease,
                newReleaseTitle = if (hasNewRelease) finalReleaseTitle else "",
                message = "$artistName: зафиксировано $countFormatted ($deltaStr)"
            )
        )
    }

    suspend fun syncCurrentArtist(): Result<SyncResult> = withContext(Dispatchers.IO) {
        ensureDefaultArtistExists()
        val activeId = preferences.artistId
        val artist = artistDao.getById(activeId)
        val name = artist?.name ?: "Артист $activeId"
        syncArtist(activeId, name)
    }

    suspend fun syncAllArtists(): List<Result<SyncResult>> = withContext(Dispatchers.IO) {
        ensureDefaultArtistExists()
        val artists = artistDao.getAllArtistsSync()
        artists.map { artist ->
            syncArtist(artist.artistId, artist.name)
        }
    }

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        ensureDefaultArtistExists()
        val artists = artistDao.getAllArtistsSync()
        val records = dao.getAllRecordsSync()

        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("activeArtistId", preferences.artistId)

        val artistsArr = JSONArray()
        for (a in artists) {
            artistsArr.put(JSONObject().apply {
                put("artistId", a.artistId)
                put("name", a.name)
                put("createdAt", a.createdAt)
                put("likes", a.likes)
                put("lastReleaseTitle", a.lastReleaseTitle)
                put("lastReleaseId", a.lastReleaseId)
            })
        }
        root.put("artists", artistsArr)

        val recordsArr = JSONArray()
        for (r in records) {
            recordsArr.put(JSONObject().apply {
                put("artistId", r.artistId)
                put("dateString", r.dateString)
                put("timestamp", r.timestamp)
                put("listeners", r.listeners)
                put("delta", r.delta)
            })
        }
        root.put("records", recordsArr)

        root.toString(2)
    }

    suspend fun importFromJson(jsonString: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonString)
            val artistsArr = root.optJSONArray("artists")
            if (artistsArr != null) {
                val importedArtists = mutableListOf<ArtistEntity>()
                for (i in 0 until artistsArr.length()) {
                    val obj = artistsArr.getJSONObject(i)
                    val id = obj.getString("artistId")
                    val name = obj.optString("name", "Артист $id")
                    val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    val likes = obj.optLong("likes", 0L)
                    val relTitle = obj.optString("lastReleaseTitle", "")
                    val relId = obj.optString("lastReleaseId", "")
                    importedArtists.add(
                        ArtistEntity(
                            artistId = id,
                            name = name,
                            createdAt = createdAt,
                            likes = likes,
                            lastReleaseTitle = relTitle,
                            lastReleaseId = relId
                        )
                    )
                }
                if (importedArtists.isNotEmpty()) {
                    artistDao.insertAllIgnore(importedArtists)
                }
            }

            val recordsArr = root.optJSONArray("records")
            var importedCount = 0
            if (recordsArr != null) {
                for (i in 0 until recordsArr.length()) {
                    val obj = recordsArr.getJSONObject(i)
                    val artistId = obj.optString("artistId", preferences.artistId)
                    val dateString = obj.getString("dateString")
                    val timestamp = obj.getLong("timestamp")
                    val listeners = obj.getLong("listeners")
                    val delta = obj.optLong("delta", 0L)

                    val existing = dao.getByDateForArtist(artistId, dateString)
                    if (existing == null) {
                        dao.insert(
                            ListenerRecord(
                                artistId = artistId,
                                dateString = dateString,
                                timestamp = timestamp,
                                listeners = listeners,
                                delta = delta
                            )
                        )
                        importedCount++
                    }
                }
            }

            val activeId = root.optString("activeArtistId", "")
            if (activeId.isNotEmpty()) {
                preferences.artistId = activeId
            }

            Result.success(importedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun formatDelta(delta: Long): String {
        return when {
            delta > 0 -> "+${NumberFormat.getNumberInstance(Locale.FRANCE).format(delta)}"
            delta < 0 -> "-${NumberFormat.getNumberInstance(Locale.FRANCE).format(kotlin.math.abs(delta))}"
            else -> "0"
        }
    }
}
