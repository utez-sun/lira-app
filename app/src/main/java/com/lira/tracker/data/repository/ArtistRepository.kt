package com.lira.tracker.data.repository

import com.lira.tracker.data.db.ArtistDao
import com.lira.tracker.data.db.ListenerDao
import com.lira.tracker.data.model.ArtistEntity
import com.lira.tracker.data.model.ListenerRecord
import com.lira.tracker.data.model.TopTrack
import com.lira.tracker.data.model.parseTopTracksJson
import com.lira.tracker.data.model.serializeTopTracks
import com.lira.tracker.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

data class ArtistSearchResult(
    val artistId: String,
    val name: String,
    val genre: String,
    val avatarUrl: String
)

data class ArtistSnapshot(
    val listeners: Long,
    val likes: Long = 0L,
    val lastReleaseId: String = "",
    val lastReleaseTitle: String = "",
    val lastReleaseCoverUrl: String = "",
    val topTracks: List<TopTrack> = emptyList(),
    val avatarUrl: String = "",
    val alsoAlbumsCount: Int = 0,
    val chartPosition: Int = 0,
    val genresText: String = "",
    val concertInfo: String = "",
    val linksJson: String = "[]"
)

data class SyncResult(
    val artistId: String,
    val artistName: String,
    val record: ListenerRecord,
    val isAddedOrUpdated: Boolean,
    val hasNewRelease: Boolean = false,
    val newReleaseTitle: String = "",
    val hasNewFeat: Boolean = false,
    val chartPosition: Int = 0,
    val enteredChart: Boolean = false,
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

    private fun Request.Builder.withAuthHeader(): Request.Builder {
        val token = preferences.yandexToken.trim()
        if (token.isNotEmpty()) {
            header("Authorization", "OAuth $token")
        }
        return this
    }

    private fun formatCoverUrl(rawUri: String?): String {
        if (rawUri.isNullOrBlank()) return ""
        val clean = rawUri.replace("%%", "200x200")
        return if (clean.startsWith("http")) clean else "https://$clean"
    }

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

    suspend fun addArtist(artistId: String, name: String, avatarUrl: String = "") = withContext(Dispatchers.IO) {
        val cleanId = artistId.trim()
        val cleanName = name.trim().ifEmpty { "Артист $cleanId" }
        artistDao.insert(ArtistEntity(artistId = cleanId, name = cleanName, avatarUrl = avatarUrl))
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

    suspend fun searchArtistsByName(query: String): Result<List<ArtistSearchResult>> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://api.music.yandex.net/search?text=$encoded&page=0&type=artist&nococrrect=false"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .withAuthHeader()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Ошибка поиска: HTTP ${resp.code}"))
                }
                val body = resp.body?.string() ?: ""
                val root = JSONObject(body)
                val resultObj = root.optJSONObject("result")
                val artistsObj = resultObj?.optJSONObject("artists")
                val items = artistsObj?.optJSONArray("results")
                val out = mutableListOf<ArtistSearchResult>()
                if (items != null) {
                    val limit = minOf(8, items.length())
                    for (i in 0 until limit) {
                        val item = items.optJSONObject(i) ?: continue
                        val id = item.optString("id", "")
                        val name = item.optString("name", "")
                        if (id.isNotEmpty() && name.isNotEmpty()) {
                            val genresArr = item.optJSONArray("genres")
                            val genres = mutableListOf<String>()
                            if (genresArr != null) {
                                for (g in 0 until minOf(2, genresArr.length())) {
                                    genres.add(genresArr.optString(g, ""))
                                }
                            }
                            val coverUri = item.optJSONObject("cover")?.optString("uri", "")
                            out.add(
                                ArtistSearchResult(
                                    artistId = id,
                                    name = name,
                                    genre = genres.filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { "артист" },
                                    avatarUrl = formatCoverUrl(coverUri)
                                )
                            )
                        }
                    }
                }
                Result.success(out)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchArtistSnapshot(artistId: String): Result<ArtistSnapshot> = withContext(Dispatchers.IO) {
        try {
            var listeners = -1L
            var likes = -1L
            var releaseId = ""
            var releaseTitle = ""
            var releaseCoverUrl = ""
            var topTracks: List<TopTrack> = emptyList()
            var avatarUrl = ""
            var alsoAlbumsCount = 0
            var genresText = ""
            var concertInfo = ""
            var linksJson = "[]"

            fun mergeSnapshot(s: ArtistSnapshot?) {
                if (s == null) return
                if (listeners <= 0 && s.listeners > 0) listeners = s.listeners
                if (likes < 0 && s.likes >= 0) likes = s.likes
                if (releaseTitle.isEmpty() && s.lastReleaseTitle.isNotEmpty()) {
                    releaseId = s.lastReleaseId
                    releaseTitle = s.lastReleaseTitle
                }
                if (releaseCoverUrl.isEmpty() && s.lastReleaseCoverUrl.isNotEmpty()) {
                    releaseCoverUrl = s.lastReleaseCoverUrl
                }
                if (topTracks.isEmpty() && s.topTracks.isNotEmpty()) {
                    topTracks = s.topTracks
                }
                if (avatarUrl.isEmpty() && s.avatarUrl.isNotEmpty()) avatarUrl = s.avatarUrl
                if (alsoAlbumsCount == 0 && s.alsoAlbumsCount > 0) alsoAlbumsCount = s.alsoAlbumsCount
                if (genresText.isEmpty() && s.genresText.isNotEmpty()) genresText = s.genresText
                if (concertInfo.isEmpty() && s.concertInfo.isNotEmpty()) concertInfo = s.concertInfo
                if (linksJson == "[]" && s.linksJson != "[]") linksJson = s.linksJson
            }

            // 1. Публичный REST API brief-info
            try {
                val briefReq = Request.Builder()
                    .url("https://api.music.yandex.net/artists/$artistId/brief-info")
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json")
                    .withAuthHeader()
                    .build()
                client.newCall(briefReq).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (!body.isNullOrEmpty()) {
                            val root = JSONObject(body)
                            val payload = root.optJSONObject("result") ?: root
                            mergeSnapshot(parseSnapshotFromJsonObject(payload))
                        }
                    }
                }
            } catch (_: Exception) { }

            // 2. Handler API (основная сводка)
            if (listeners <= 0 || likes < 0 || releaseTitle.isEmpty() || topTracks.isEmpty()) {
                try {
                    val apiRequest = Request.Builder()
                        .url("https://music.yandex.ru/handlers/artist.jsx?artist=$artistId")
                        .header("User-Agent", userAgent)
                        .header("Accept", "application/json, text/javascript, */*; q=0.01")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Referer", "https://music.yandex.ru/artist/$artistId")
                        .withAuthHeader()
                        .build()
                    client.newCall(apiRequest).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrEmpty()) {
                                mergeSnapshot(parseSnapshotFromJson(body))
                            }
                        }
                    }
                } catch (_: Exception) { }
            }

            // 3. Handler API: альбомы и синглы
            if (releaseTitle.isEmpty() || likes < 0) {
                try {
                    val albumsReq = Request.Builder()
                        .url("https://music.yandex.ru/handlers/artist.jsx?artist=$artistId&what=albums")
                        .header("User-Agent", userAgent)
                        .header("Accept", "application/json, text/javascript, */*; q=0.01")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Referer", "https://music.yandex.ru/artist/$artistId/albums")
                        .withAuthHeader()
                        .build()
                    client.newCall(albumsReq).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrEmpty()) {
                                mergeSnapshot(parseSnapshotFromJson(body))
                            }
                        }
                    }
                } catch (_: Exception) { }
            }

            // 4. Handler API: топ-треки
            if (topTracks.isEmpty()) {
                try {
                    val tracksReq = Request.Builder()
                        .url("https://music.yandex.ru/handlers/artist.jsx?artist=$artistId&what=tracks")
                        .header("User-Agent", userAgent)
                        .header("Accept", "application/json, text/javascript, */*; q=0.01")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Referer", "https://music.yandex.ru/artist/$artistId/tracks")
                        .withAuthHeader()
                        .build()
                    client.newCall(tracksReq).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrEmpty()) {
                                mergeSnapshot(parseSnapshotFromJson(body))
                            }
                        }
                    }
                } catch (_: Exception) { }
            }

            // 5. Запасной вариант: HTML-страница артиста и __NEXT_DATA__
            if (listeners <= 0 || likes < 0 || releaseTitle.isEmpty()) {
                try {
                    val pageRequest = Request.Builder()
                        .url("https://music.yandex.ru/artist/$artistId")
                        .header("User-Agent", userAgent)
                        .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8,en;q=0.7")
                        .withAuthHeader()
                        .build()
                    client.newCall(pageRequest).execute().use { response ->
                        if (response.isSuccessful) {
                            val html = response.body?.string() ?: ""
                            mergeSnapshot(parseSnapshotFromHtml(html))
                        }
                    }
                } catch (_: Exception) { }
            }

            // 6. Проверка позиции артиста в Топ-100 чарта Яндекс Музыки
            val chartPos = fetchArtistChartPosition(artistId)

            if (listeners > 0) {
                Result.success(
                    ArtistSnapshot(
                        listeners = listeners,
                        likes = if (likes >= 0) likes else 0L,
                        lastReleaseId = releaseId,
                        lastReleaseTitle = releaseTitle,
                        lastReleaseCoverUrl = releaseCoverUrl,
                        topTracks = topTracks,
                        avatarUrl = avatarUrl,
                        alsoAlbumsCount = alsoAlbumsCount,
                        chartPosition = chartPos,
                        genresText = genresText,
                        concertInfo = concertInfo,
                        linksJson = linksJson
                    )
                )
            } else {
                Result.failure(Exception("Не удалось обнаружить число слушателей на странице артиста."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchArtistChartPosition(artistId: String): Int {
        return try {
            val req = Request.Builder()
                .url("https://api.music.yandex.net/landing3/chart")
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .withAuthHeader()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return 0
                val body = resp.body?.string() ?: return 0
                val root = JSONObject(body)
                val resultObj = root.optJSONObject("result") ?: root
                val chartObj = resultObj.optJSONObject("chart")
                val tracks = chartObj?.optJSONArray("tracks") ?: return 0
                for (i in 0 until tracks.length()) {
                    val item = tracks.optJSONObject(i) ?: continue
                    val track = item.optJSONObject("track") ?: item
                    val artists = track.optJSONArray("artists") ?: continue
                    for (a in 0 until artists.length()) {
                        if (artists.optJSONObject(a)?.optString("id", "") == artistId) {
                            val chartInfo = item.optJSONObject("chart")
                            return chartInfo?.optInt("position", i + 1) ?: (i + 1)
                        }
                    }
                }
                0
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun parseSnapshotFromJson(jsonString: String): ArtistSnapshot? {
        return try {
            parseSnapshotFromJsonObject(JSONObject(jsonString))
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSnapshotFromJsonObject(root: JSONObject): ArtistSnapshot {
        val artist = root.optJSONObject("artist")
        val stats = artist?.optJSONObject("stats") ?: root.optJSONObject("stats")
        val counts = artist?.optJSONObject("counts") ?: root.optJSONObject("counts")

        val listeners = listOf(
            stats?.optLong("lastMonthListeners", -1L) ?: -1L,
            stats?.optLong("monthlyListeners", -1L) ?: -1L,
            counts?.optLong("listeners", -1L) ?: -1L,
            artist?.optLong("listeners", -1L) ?: -1L
        ).firstOrNull { it > 0 } ?: -1L

        val likes = listOf(
            artist?.optLong("likesCount", -1L) ?: -1L,
            counts?.optLong("likes", -1L) ?: -1L,
            stats?.optLong("likes", -1L) ?: -1L,
            root.optLong("likesCount", -1L)
        ).firstOrNull { it >= 0 } ?: -1L

        val coverUri = artist?.optJSONObject("cover")?.optString("uri", "")
            ?: root.optJSONObject("cover")?.optString("uri", "")
        val avatarUrl = formatCoverUrl(coverUri)

        val alsoAlbumsCount = counts?.optInt("alsoAlbums", 0) ?: 0

        val genresArr = artist?.optJSONArray("genres") ?: root.optJSONArray("genres")
        val genresList = mutableListOf<String>()
        if (genresArr != null) {
            for (i in 0 until minOf(4, genresArr.length())) {
                val g = genresArr.optString(i, "")
                if (g.isNotEmpty()) genresList.add(g)
            }
        }
        val genresText = genresList.joinToString(", ")

        var concertInfo = ""
        val concertsArr = root.optJSONArray("concerts") ?: artist?.optJSONArray("concerts")
        if (concertsArr != null && concertsArr.length() > 0) {
            val c = concertsArr.optJSONObject(0)
            if (c != null) {
                val city = c.optString("city", "")
                val place = c.optString("place", "")
                concertInfo = listOf(city, place).filter { it.isNotEmpty() }.joinToString(" • ")
            }
        }

        val linksArr = artist?.optJSONArray("links") ?: root.optJSONArray("links")
        val linksOut = JSONArray()
        if (linksArr != null) {
            for (i in 0 until minOf(4, linksArr.length())) {
                val l = linksArr.optJSONObject(i) ?: continue
                val href = l.optString("href", "")
                val title = l.optString("title", "Ссылка")
                if (href.isNotEmpty()) {
                    linksOut.put(JSONObject().apply {
                        put("title", title)
                        put("url", href)
                    })
                }
            }
        }

        var releaseId = ""
        var releaseTitle = ""
        var releaseCoverUrl = ""

        val candidateArrays = listOfNotNull(
            root.optJSONArray("albums"),
            root.optJSONArray("singles"),
            artist?.optJSONArray("albums"),
            artist?.optJSONArray("singles")
        )
        for (arr in candidateArrays) {
            if (arr.length() > 0) {
                val item = arr.optJSONObject(0)
                if (item != null) {
                    val t = item.optString("title", "")
                    if (t.isNotEmpty()) {
                        releaseId = item.optString("id", "")
                        releaseTitle = t
                        releaseCoverUrl = formatCoverUrl(item.optString("coverUri", ""))
                        break
                    }
                }
            }
        }

        val parsedTracks = mutableListOf<TopTrack>()
        val tracksArr = root.optJSONArray("popularTracks")
            ?: root.optJSONArray("tracks")
            ?: root.optJSONArray("songs")
            ?: artist?.optJSONArray("popularTracks")

        if (tracksArr != null) {
            val limit = minOf(5, tracksArr.length())
            for (i in 0 until limit) {
                val tr = tracksArr.optJSONObject(i) ?: continue
                val title = tr.optString("title", "")
                val id = tr.optString("id", "")
                val trCover = formatCoverUrl(
                    tr.optString("coverUri", "")
                        .ifEmpty { tr.optJSONArray("albums")?.optJSONObject(0)?.optString("coverUri", "") ?: "" }
                )
                if (title.isNotEmpty()) {
                    parsedTracks.add(TopTrack(id = id, title = title, shift = 0, coverUrl = trCover))
                }
                if (i == 0 && releaseTitle.isEmpty()) {
                    val trackAlbums = tr.optJSONArray("albums")
                    if (trackAlbums != null && trackAlbums.length() > 0) {
                        val alb = trackAlbums.optJSONObject(0)
                        releaseId = alb?.optString("id", "") ?: ""
                        releaseTitle = alb?.optString("title", "") ?: ""
                        releaseCoverUrl = formatCoverUrl(alb?.optString("coverUri", "") ?: trCover)
                    }
                    if (releaseTitle.isEmpty()) {
                        releaseTitle = title
                        releaseCoverUrl = trCover
                    }
                }
            }
        }

        return ArtistSnapshot(
            listeners = listeners,
            likes = likes,
            lastReleaseId = releaseId,
            lastReleaseTitle = releaseTitle,
            lastReleaseCoverUrl = releaseCoverUrl,
            topTracks = parsedTracks,
            avatarUrl = avatarUrl,
            alsoAlbumsCount = alsoAlbumsCount,
            genresText = genresText,
            concertInfo = concertInfo,
            linksJson = linksOut.toString()
        )
    }

    private fun parseSnapshotFromHtml(html: String): ArtistSnapshot? {
        try {
            var listeners = -1L
            var likes = -1L
            var releaseId = ""
            var releaseTitle = ""

            val nextDataMatcher = Pattern.compile("<script[^>]*id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>", Pattern.DOTALL).matcher(html)
            if (nextDataMatcher.find()) {
                val jsonText = nextDataMatcher.group(1)
                if (!jsonText.isNullOrBlank()) {
                    val listenersMatch = Pattern.compile("\"(?:lastMonthListeners|monthlyListeners)\"\\s*:\\s*(\\d+)").matcher(jsonText)
                    if (listenersMatch.find()) {
                        listeners = listenersMatch.group(1)?.toLongOrNull() ?: -1L
                    }
                    val likesMatch = Pattern.compile("\"(?:likesCount|likes)\"\\s*:\\s*(\\d+)").matcher(jsonText)
                    if (likesMatch.find()) {
                        likes = likesMatch.group(1)?.toLongOrNull() ?: -1L
                    }
                }
            }

            if (listeners <= 0) {
                val jsonPattern = Pattern.compile("\"(?:lastMonthListeners|listeners|monthlyListeners)\"\\s*:\\s*(\\d+)")
                val jsonMatcher = jsonPattern.matcher(html)
                if (jsonMatcher.find()) {
                    listeners = jsonMatcher.group(1)?.toLongOrNull() ?: -1L
                }
            }

            if (listeners <= 0) {
                val textPattern = Pattern.compile("([\\d\\s\\u00a0]+)\\s*слушател[яейь]\\s*(?:за|в)\\s*месяц", Pattern.CASE_INSENSITIVE)
                val textMatcher = textPattern.matcher(html)
                if (textMatcher.find()) {
                    listeners = textMatcher.group(1)?.replace("[\\s\\u00a0]".toRegex(), "")?.toLongOrNull() ?: -1L
                }
            }

            if (listeners <= 0) {
                val altPattern = Pattern.compile("слушател[яейь]\\s*(?:за|в)\\s*месяц[^\\d]*([\\d\\s\\u00a0]+)", Pattern.CASE_INSENSITIVE)
                val altMatcher = altPattern.matcher(html)
                if (altMatcher.find()) {
                    listeners = altMatcher.group(1)?.replace("[\\s\\u00a0]".toRegex(), "")?.toLongOrNull() ?: -1L
                }
            }

            if (likes < 0) {
                val likesMatcher = Pattern.compile("\"(?:likesCount|likes)\"\\s*:\\s*(\\d+)").matcher(html)
                if (likesMatcher.find()) {
                    likes = likesMatcher.group(1)?.toLongOrNull() ?: -1L
                }
            }

            if (releaseTitle.isEmpty()) {
                val albumMatcher = Pattern.compile("\"(?:albums|singles)\"\\s*:\\s*\\[\\s*\\{.*?\"id\"\\s*:\\s*(\\d+).*?\"title\"\\s*:\\s*\"([^\"]+)\"", Pattern.DOTALL).matcher(html)
                if (albumMatcher.find()) {
                    releaseId = albumMatcher.group(1) ?: ""
                    releaseTitle = albumMatcher.group(2) ?: ""
                }
            }

            return ArtistSnapshot(
                listeners = listeners,
                likes = likes,
                lastReleaseId = releaseId,
                lastReleaseTitle = releaseTitle
            )
        } catch (_: Exception) {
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

        val hasNewFeat = storedArtist != null &&
            storedArtist.alsoAlbumsCount > 0 &&
            snapshot.alsoAlbumsCount > storedArtist.alsoAlbumsCount

        val enteredChart = snapshot.chartPosition > 0 &&
            (storedArtist == null || storedArtist.chartPosition == 0)

        val finalLikes = if (snapshot.likes > 0) snapshot.likes else (storedArtist?.likes ?: 0L)
        val finalReleaseId = snapshot.lastReleaseId.ifEmpty { storedArtist?.lastReleaseId ?: "" }
        val finalReleaseTitle = snapshot.lastReleaseTitle.ifEmpty { storedArtist?.lastReleaseTitle ?: "" }
        val finalReleaseCoverUrl = snapshot.lastReleaseCoverUrl.ifEmpty { storedArtist?.lastReleaseCoverUrl ?: "" }
        val finalAvatarUrl = snapshot.avatarUrl.ifEmpty { storedArtist?.avatarUrl ?: "" }
        val finalAlsoAlbums = if (snapshot.alsoAlbumsCount > 0) snapshot.alsoAlbumsCount else (storedArtist?.alsoAlbumsCount ?: 0)
        val finalGenres = snapshot.genresText.ifEmpty { storedArtist?.genresText ?: "" }
        val finalConcert = snapshot.concertInfo.ifEmpty { storedArtist?.concertInfo ?: "" }
        val finalLinks = if (snapshot.linksJson != "[]") snapshot.linksJson else (storedArtist?.linksJson ?: "[]")

        val prevTracks = parseTopTracksJson(storedArtist?.topTracksJson ?: "[]")
        val finalTracksJson = if (snapshot.topTracks.isNotEmpty()) {
            val shifted = snapshot.topTracks.mapIndexed { newIdx, tr ->
                val oldIdx = prevTracks.indexOfFirst {
                    (tr.id.isNotEmpty() && it.id == tr.id) || it.title.equals(tr.title, ignoreCase = true)
                }
                val shift = if (oldIdx >= 0) (oldIdx - newIdx) else 0
                tr.copy(shift = shift)
            }
            serializeTopTracks(shifted)
        } else {
            storedArtist?.topTracksJson ?: "[]"
        }

        artistDao.updateMetadata(
            artistId = artistId,
            likes = finalLikes,
            releaseTitle = finalReleaseTitle,
            releaseId = finalReleaseId,
            releaseCoverUrl = finalReleaseCoverUrl,
            topTracksJson = finalTracksJson,
            avatarUrl = finalAvatarUrl,
            alsoAlbumsCount = finalAlsoAlbums,
            chartPosition = snapshot.chartPosition,
            genresText = finalGenres,
            concertInfo = finalConcert,
            linksJson = finalLinks
        )

        val countFormatted = NumberFormat.getNumberInstance(Locale.FRANCE).format(currentCount)
        val todayRecord = dao.getByDateForArtist(artistId, todayStr)

        if (todayRecord != null) {
            if (todayRecord.listeners == currentCount) {
                preferences.lastSyncTimestamp = now
                preferences.lastSyncStatus = "Данные не изменились ($countFormatted)"
                val msg = when {
                    hasNewRelease -> "$artistName: новый релиз «$finalReleaseTitle»!"
                    enteredChart -> "$artistName: вход в Топ-100 чарт (#${snapshot.chartPosition})!"
                    hasNewFeat -> "$artistName: новый фит / сборник!"
                    else -> "Данные за сегодня не изменились ($countFormatted сл.)"
                }
                return@withContext Result.success(
                    SyncResult(
                        artistId = artistId,
                        artistName = artistName,
                        record = todayRecord,
                        isAddedOrUpdated = false,
                        hasNewRelease = hasNewRelease,
                        newReleaseTitle = if (hasNewRelease) finalReleaseTitle else "",
                        hasNewFeat = hasNewFeat,
                        chartPosition = snapshot.chartPosition,
                        enteredChart = enteredChart,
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
                        hasNewFeat = hasNewFeat,
                        chartPosition = snapshot.chartPosition,
                        enteredChart = enteredChart,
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
                hasNewFeat = hasNewFeat,
                chartPosition = snapshot.chartPosition,
                enteredChart = enteredChart,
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
        root.put("version", 5)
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
                put("topTracksJson", a.topTracksJson)
                put("avatarUrl", a.avatarUrl)
                put("alsoAlbumsCount", a.alsoAlbumsCount)
                put("chartPosition", a.chartPosition)
                put("genresText", a.genresText)
                put("concertInfo", a.concertInfo)
                put("linksJson", a.linksJson)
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
                    importedArtists.add(
                        ArtistEntity(
                            artistId = id,
                            name = obj.optString("name", "Артист $id"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            likes = obj.optLong("likes", 0L),
                            lastReleaseTitle = obj.optString("lastReleaseTitle", ""),
                            lastReleaseId = obj.optString("lastReleaseId", ""),
                            topTracksJson = obj.optString("topTracksJson", "[]"),
                            avatarUrl = obj.optString("avatarUrl", ""),
                            alsoAlbumsCount = obj.optInt("alsoAlbumsCount", 0),
                            chartPosition = obj.optInt("chartPosition", 0),
                            genresText = obj.optString("genresText", ""),
                            concertInfo = obj.optString("concertInfo", ""),
                            linksJson = obj.optString("linksJson", "[]")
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
