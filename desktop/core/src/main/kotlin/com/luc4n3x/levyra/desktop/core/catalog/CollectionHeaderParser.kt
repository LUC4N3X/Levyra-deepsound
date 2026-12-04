package com.luc4n3x.levyra.desktop.core.catalog

import org.json.JSONArray
import org.json.JSONObject

data class CollectionHeader(
    val title: String = "",
    val subtitle: String = "",
    val metadata: String = "",
    val description: String = ""
)

object CollectionHeaderParser {
    private val headerKeys = listOf(
        "musicResponsiveHeaderRenderer",
        "musicDetailHeaderRenderer",
        "musicEditablePlaylistDetailHeaderRenderer"
    )

    fun parse(root: JSONObject): CollectionHeader? {
        val header = headerKeys.firstNotNullOfOrNull { key -> find(root, key) } ?: return null
        val description = header.optJSONObject("description")?.let { description ->
            description.optJSONObject("musicDescriptionShelfRenderer")?.optJSONObject("description")?.runs()
                ?: description.runs()
        }.orEmpty()
        return CollectionHeader(
            title = header.optJSONObject("title")?.runs().orEmpty(),
            subtitle = header.optJSONObject("subtitle")?.runs().orEmpty(),
            metadata = header.optJSONObject("secondSubtitle")?.runs().orEmpty(),
            description = description.trim()
        ).takeIf { it.title.isNotBlank() || it.description.isNotBlank() }
    }

    private fun JSONObject.runs(): String {
        val runs = optJSONArray("runs") ?: return optString("simpleText")
        return (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() }
    }

    private fun find(value: Any?, key: String): JSONObject? = when (value) {
        is JSONObject -> value.optJSONObject(key) ?: value.keys().asSequence().firstNotNullOfOrNull { find(value.opt(it), key) }
        is JSONArray -> (0 until value.length()).firstNotNullOfOrNull { find(value.opt(it), key) }
        else -> null
    }
}
