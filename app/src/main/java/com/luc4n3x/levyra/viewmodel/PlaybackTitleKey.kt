package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.nexus.identity.MusicIdentityText

private val PLAYBACK_TITLE_PRODUCTION_MARKER = Regex(
    """[(\[][^)\]]*\b(official|ufficiale|oficial|lyric|lyrics|testo|audio|video|visualizer|visualiser|clip)\b[^)\]]*[)\]]""",
    RegexOption.IGNORE_CASE
)
private val PLAYBACK_TITLE_FEATURE_GROUP = Regex(
    """[(\[]\s*(feat|ft|featuring|con|with)\b\.?[^)\]]*[)\]]""",
    RegexOption.IGNORE_CASE
)
private val PLAYBACK_TITLE_FEATURE_TAIL = Regex(
    """\s(feat|ft|featuring)\b\.?\s.*$""",
    RegexOption.IGNORE_CASE
)
private val PLAYBACK_TITLE_TRAILING_MARKER = Regex(
    """\s[-–|]\s(official\s+)?(music\s+)?(video|audio|lyrics?\s+video)\s*$""",
    RegexOption.IGNORE_CASE
)

internal fun playbackTitleKey(title: String): String {
    val core = title
        .replace(PLAYBACK_TITLE_PRODUCTION_MARKER, " ")
        .replace(PLAYBACK_TITLE_FEATURE_GROUP, " ")
        .replace(PLAYBACK_TITLE_FEATURE_TAIL, " ")
        .replace(PLAYBACK_TITLE_TRAILING_MARKER, " ")
    return playbackTextKey(core).ifBlank { playbackTextKey(title) }
}

internal fun playbackTextKey(value: String): String = MusicIdentityText.normalize(value)
