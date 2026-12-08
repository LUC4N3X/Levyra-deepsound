package com.luc4n3x.levyra.ui.i18n

enum class PlaylistSyncText {
    MenuAction, Title,
    Intro,
    Ready, Unmatched,
    SignedOutTitle, SignedOutBody, SignIn,
    CreateNew, CreateNewBody, LinkExisting,
    Loading, NoPlaylists,
    AutoSync, AutoSyncBody,
    Linked, LastSynced, NotSynced,
    SyncNow, Syncing, Open,
    Unlink, UnlinkBody,
    Complete, UpToDate,
    KeptAlbums,
    Waiting,
    Rejected,
    ErrorSignIn,
    ErrorAccount,
    ErrorMissing,
    ErrorAlreadyLinked,
    ErrorNetwork, ErrorService,
    Retry, KeepSynced
}

class PlaylistSyncCopy internal constructor(private val texts: Map<PlaylistSyncText, String>) {
    operator fun get(key: PlaylistSyncText): String = texts.getValue(key)

    fun format(key: PlaylistSyncText, count: Int = 0, name: String = "", time: String = ""): String =
        get(key).replace("{count}", count.toString()).replace("{name}", name).replace("{time}", time)
}

internal val LevyraStrings.playlistSyncCopy: PlaylistSyncCopy
    get() = LevyraL10n.app(code).memo("playlist_sync") { p ->
        PlaylistSyncCopy(PlaylistSyncText.entries.associateWith { p[LevyraL10n.camelToXmlKey("playlist_sync", it.name)] })
    }

internal fun playlistSyncLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun playlistSyncCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()
