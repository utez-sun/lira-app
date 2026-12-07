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

data class SyncResult(
    val artistId: String,
    val artistName: String,
    val record: ListenerRecord,
    val isAddedOrUpdated: Boolean,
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

    suspend fun fetchCurrentListeners(artistId: String): Result<Long> = withContext(Dispatchers.IO) {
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
                        val count = parseListenersFromJson(bodyString)
                        if (count != null && count > 0) {
                            return@withContext Result.success(count)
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
                    val count = parseListenersFromHtml(html)
                    if (count != null && count > 0) {
                        return@withContext Result.success(count)
                    }
                }
            }

            Result.failure(Exception("Не удалось обнаружить число слушателей на странице артиста."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseListenersFromJson(jsonString: String): Long? {
        return try {
            val root = JSONObject(jsonString)
            val artist = root.optJSONObject("artist")
            val stats = artist?.optJSONObject("stats") ?: root.optJSONObject("stats")
            val counts = artist?.optJSONObject("counts") ?: root.optJSONObject("counts")

            val value = stats?.optLong("lastMonthListeners", -1L) ?: -1L
            if (value > 0) return value

            val monthly = stats?.optLong("monthlyListeners", -1L) ?: -1L
            if (monthly > 0) return monthly

            val countListeners = counts?.optLong("listeners", -1L) ?: -1L
            if (countListeners > 0) return countListeners

            val directListeners = artist?.optLong("listeners", -1L) ?: -1L
            if (directListeners > 0) return directListeners

            null
        } catch (e: Exception) {
            null
        }
    }

    private fun parseListenersFromHtml(html: String): Long? {
        try {
            val jsonPattern = Pattern.compile("\"(?:lastMonthListeners|listeners|monthlyListeners)\"\\s*:\\s*(\\d+)")
            val jsonMatcher = jsonPattern.matcher(html)
            if (jsonMatcher.find()) {
                return jsonMatcher.group(1)?.toLongOrNull()
            }

            val textPattern = Pattern.compile("([\\d\\s\\u00a0]+)\\s*слушател[яейь]\\s*(?:за|в)\\s*месяц", Pattern.CASE_INSENSITIVE)
            val textMatcher = textPattern.matcher(html)
            if (textMatcher.find()) {
                val raw = textMatcher.group(1)?.replace("[\\s\\u00a0]".toRegex(), "")
                val parsed = raw?.toLongOrNull()
                if (parsed != null) return parsed
            }

            val altPattern = Pattern.compile("слушател[яейь]\\s*(?:за|в)\\s*месяц[^\\d]*([\\d\\s\\u00a0]+)", Pattern.CASE_INSENSITIVE)
            val altMatcher = altPattern.matcher(html)
            if (altMatcher.find()) {
                val raw = altMatcher.group(1)?.replace("[\\s\\u00a0]".toRegex(), "")
                val parsed = raw?.toLongOrNull()
                if (parsed != null) return parsed
            }
        } catch (e: Exception) {
            // Игнорируем ошибку парсинга
        }
        return null
    }

    suspend fun syncArtist(artistId: String, artistName: String): Result<SyncResult> = withContext(Dispatchers.IO) {
        val fetchResult = fetchCurrentListeners(artistId)

        if (fetchResult.isFailure) {
            val error = fetchResult.exceptionOrNull() ?: Exception("Неизвестная ошибка загрузки")
            preferences.lastSyncStatus = "Ошибка: ${error.localizedMessage}"
            return@withContext Result.failure(error)
        }

        val currentCount = fetchResult.getOrThrow()
        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        val todayStr = dateFormat.format(Date(now))

        val countFormatted = NumberFormat.getNumberInstance(Locale.FRANCE).format(currentCount)

        // Проверяем, есть ли уже запись за сегодня для этого артиста
        val todayRecord = dao.getByDateForArtist(artistId, todayStr)

        if (todayRecord != null) {
            // Если в текущий день данные уже получались и не отличаются — НЕ добавляем новую точку на график
            if (todayRecord.listeners == currentCount) {
                preferences.lastSyncTimestamp = now
                preferences.lastSyncStatus = "Данные не изменились ($countFormatted)"
                return@withContext Result.success(
                    SyncResult(
                        artistId = artistId,
                        artistName = artistName,
                        record = todayRecord,
                        isAddedOrUpdated = false,
                        message = "Данные за сегодня не изменились ($countFormatted сл.)"
                    )
                )
            } else {
                // Если за сегодня число изменилось, обновляем запись сегодняшнего дня и считаем дельту от предыдущего дня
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
                        message = "$artistName: обновлено $countFormatted ($deltaStr)"
                    )
                )
            }
        }

        // Если за сегодня записей ещё нет — создаём новую запись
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
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("activeArtistId", preferences.artistId)

        val artistsArr = JSONArray()
        for (a in artists) {
            artistsArr.put(JSONObject().apply {
                put("artistId", a.artistId)
                put("name", a.name)
                put("createdAt", a.createdAt)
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
                    importedArtists.add(ArtistEntity(artistId = id, name = name, createdAt = createdAt))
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
