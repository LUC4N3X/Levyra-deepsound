package com.luc4n3x.levyra.ui.i18n

internal val playlistImportHubKeys = listOf(
    "title", "heroTitle", "heroSubtitle", "inputPlaceholder", "paste", "chooseFile", "start", "detected",
    "supportedTitle", "shareHint", "unsupportedNote", "resumeTitle", "resume", "discard", "resumeProgress",
    "preferenceTitle", "prefSmart", "prefLocal", "prefOnline", "prefSmartHint", "reading", "fetched",
    "fetchedUnknown", "matching", "checking", "preparing", "cancel", "hide", "incompleteTitle", "incompleteBody",
    "incompleteBodyUnknown", "incompleteHint", "importPartial", "reviewTitle", "matchPercent", "filterAll",
    "filterMatched", "filterReview", "filterMissing", "filterRepeats", "statusMatched", "statusReview",
    "statusMissing", "statusSkipped", "confExact", "confExcellent", "confGood", "confReview", "confUnresolved",
    "local", "online", "repeatedNote", "collisionNote", "readyAttention", "importAction", "acceptSuggestions",
    "mergedNote", "playlistName", "importIntoExisting", "existingTarget", "changeTarget", "importDuplicatesAdd", "existingPickerTitle", "summaryDuplicates", "sheetSource", "sheetSelected", "sheetAlternatives", "useMatch",
    "searchManually", "searchLocal", "searchOnline", "searchPlaceholder", "skipTrack", "restoreAuto",
    "noResults", "whyTitle", "rTitleExact", "rTitleClose", "rTitleWeak", "rArtistExact", "rArtistPartial",
    "rArtistFeatured", "rArtistMismatch", "rAlbumSame", "rAlbumDifferent", "rDuration", "rDurationUnknown",
    "rVersionMatch", "rVersionConflict", "rExplicit", "rIsrc", "rDirect", "rSong", "rVideo", "rUnavailable",
    "summaryTitle", "summaryUpdated", "summaryImported", "summarySkipped", "summaryUnresolved", "summaryReview",
    "summaryManual", "viewPlaylist", "fixMissing", "retryUnresolved", "copyReport", "reportCopied", "done",
    "failureTitle", "retry", "back", "fUnsupported", "fAuth", "fNotPlaylist", "fRateLimited", "fMalformed",
    "fNoTracks", "changeMatch", "changeMatchConflict", "statusDescription", "importAnother", "statusError"
)

internal fun playlistImportHubLocalizationCodes(): Set<String> = supportedLocalizationCodes()

internal fun playlistImportHubLocalizationEntries(code: String): Map<String, String> {
    val pack = LevyraL10n.app(code)
    return buildMap(playlistImportHubKeys.size) {
        for (key in playlistImportHubKeys) {
            put(key, pack[LevyraL10n.camelToXmlKey("playlist_import_hub", key)])
        }
    }
}

class PlaylistImportHubCopy internal constructor(private val entries: Map<String, String>) {
    operator fun get(key: String): String = entries[key].orEmpty()

    fun format(key: String, vararg values: Pair<String, Any>): String =
        values.fold(get(key)) { text, (name, value) -> text.replace("{$name}", value.toString()) }

    val changeMatchConflict: String
        get() = get("changeMatchConflict")
}

private val playlistImportHubCache = java.util.concurrent.ConcurrentHashMap<String, PlaylistImportHubCopy>()

fun playlistImportHubCopy(code: String): PlaylistImportHubCopy =
    playlistImportHubCache.getOrPut(code) { PlaylistImportHubCopy(playlistImportHubLocalizationEntries(code)) }
