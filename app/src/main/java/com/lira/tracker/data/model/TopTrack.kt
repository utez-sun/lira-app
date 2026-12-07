package com.lira.tracker.data.model

import org.json.JSONArray
import org.json.JSONObject

data class TopTrack(
    val id: String,
    val title: String,
    val shift: Int = 0
)

fun parseTopTracksJson(json: String): List<TopTrack> {
    if (json.isBlank() || json == "[]") return emptyList()
    return try {
        val arr = JSONArray(json)
        val result = mutableListOf<TopTrack>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "")
            if (title.isNotEmpty()) {
                result.add(
                    TopTrack(
                        id = obj.optString("id", ""),
                        title = title,
                        shift = obj.optInt("shift", 0)
                    )
                )
            }
        }
        result
    } catch (_: Exception) {
        emptyList()
    }
}

fun serializeTopTracks(tracks: List<TopTrack>): String {
    val arr = JSONArray()
    tracks.forEach { t ->
        arr.put(JSONObject().apply {
            put("id", t.id)
            put("title", t.title)
            put("shift", t.shift)
        })
    }
    return arr.toString()
}
