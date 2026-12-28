package com.luc4n3x.levyra.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject

internal data class YoutubePageChallenge(
    val interpreterUrl: HttpUrl,
    val program: String,
    val globalName: String,
    val eventId: String
)

private val PAGE_CHALLENGE = Regex("""ytAtN\(\{\s*['"]?R['"]?\s*:\s*(?=['"])""")
private val PAGE_EVENT_ID = Regex(""""EVENT_ID"\s*:\s*"([^"\\]+)"""")
private val CONTROL_ESCAPES = mapOf('b' to '\b', 'f' to '\u000C', 'n' to '\n', 'r' to '\r', 't' to '\t')

internal fun parseYoutubePageChallenge(page: String): YoutubePageChallenge {
    val start = checkNotNull(PAGE_CHALLENGE.find(page)) { "Page without a BotGuard challenge" }.range.last + 1
    val eventId = checkNotNull(PAGE_EVENT_ID.find(page)) { "Page without an event ID" }.groupValues[1]
    val challenge = JSONObject(readJavaScriptString(page, start)).getJSONObject("bgChallenge")
    val rawUrl = challenge.getJSONObject("interpreterUrl")
        .getString("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue")
    val interpreterUrl = (if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl).toHttpUrl()
    check(
        interpreterUrl.isHttps &&
            interpreterUrl.port == 443 &&
            interpreterUrl.host == "www.google.com" &&
            interpreterUrl.encodedPath.startsWith("/js/th/")
    ) { "Untrusted BotGuard interpreter" }
    return YoutubePageChallenge(
        interpreterUrl = interpreterUrl,
        program = challenge.getString("program"),
        globalName = challenge.getString("globalName"),
        eventId = eventId
    )
}

private fun readJavaScriptString(source: String, start: Int): String {
    val quote = source[start]
    val text = StringBuilder()
    var index = start + 1
    while (source[index] != quote) {
        if (source[index] != '\\') {
            text.append(source[index++])
            continue
        }
        val escape = source[index + 1]
        val digits = when (escape) {
            'x' -> 2
            'u' -> 4
            else -> 0
        }
        index += 2
        text.append(
            if (digits > 0) source.substring(index, index + digits).toInt(16).toChar()
            else CONTROL_ESCAPES[escape] ?: escape
        )
        index += digits
    }
    return text.toString()
}
