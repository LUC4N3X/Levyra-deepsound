package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.domain.MAX_PLAYLIST_TRACK_SORTS
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal fun decodePlaylistTrackSorts(raw: String): Map<String, String> {
    if (raw.isBlank()) return emptyMap()
    val array = try {
        JSONArray(raw)
    } catch (_: JSONException) {
        return emptyMap()
    }
    val sorts = LinkedHashMap<String, String>()
    val first = (array.length() - MAX_PLAYLIST_TRACK_SORTS).coerceAtLeast(0)
    for (index in first until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val id = item.optString("id")
        val sort = item.optString("sort")
        if (id.isNotBlank() && sort.isNotBlank()) {
            sorts.remove(id)
            sorts[id] = sort
        }
    }
    return sorts
}

internal fun encodePlaylistTrackSorts(sorts: Map<String, String>): String =
    JSONArray().apply {
        sorts.forEach { (id, sort) -> put(JSONObject().put("id", id).put("sort", sort)) }
    }.toString()
