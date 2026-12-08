package com.luc4n3x.levyra.ui.i18n

internal data class YoutubeMusicCopy(
    val connect: String, val introduction: String, val library: String, val accounts: String,
    val addAccount: String, val logout: String, val logoutAll: String, val selected: String,
    val playlists: String, val likes: String, val albums: String, val artists: String,
    val refresh: String, val more: String, val import: String, val importDescription: String,
    val imported: String, val empty: String, val networkError: String, val signInError: String,
    val protocolError: String, val storageError: String, val limitError: String,
    val retry: String, val back: String, val login: String, val checking: String, val play: String,
    val importSong: String, val disconnectTitle: String, val disconnectMessage: String,
    val cancel: String, val optional: String, val reconnect: String,
    val upToDate: String, val playlistOnly: String
)

internal fun youtubeMusicCopyLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun youtubeMusicCopyCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun youtubeMusicCopy(code: String): YoutubeMusicCopy =
    LevyraL10n.app(code).memo("youtube_music") { p ->
        YoutubeMusicCopy(
            connect = p["youtube_music_connect"],
            introduction = p["youtube_music_introduction"],
            library = p["youtube_music_library"],
            accounts = p["youtube_music_accounts"],
            addAccount = p["youtube_music_add_account"],
            logout = p["youtube_music_logout"],
            logoutAll = p["youtube_music_logout_all"],
            selected = p["youtube_music_selected"],
            playlists = p["youtube_music_playlists"],
            likes = p["youtube_music_likes"],
            albums = p["youtube_music_albums"],
            artists = p["youtube_music_artists"],
            refresh = p["youtube_music_refresh"],
            more = p["youtube_music_more"],
            import = p["youtube_music_import"],
            importDescription = p["youtube_music_import_description"],
            imported = p["youtube_music_imported"],
            empty = p["youtube_music_empty"],
            networkError = p["youtube_music_network_error"],
            signInError = p["youtube_music_sign_in_error"],
            protocolError = p["youtube_music_protocol_error"],
            storageError = p["youtube_music_storage_error"],
            limitError = p["youtube_music_limit_error"],
            retry = p["youtube_music_retry"],
            back = p["youtube_music_back"],
            login = p["youtube_music_login"],
            checking = p["youtube_music_checking"],
            play = p["youtube_music_play"],
            importSong = p["youtube_music_import_song"],
            disconnectTitle = p["youtube_music_disconnect_title"],
            disconnectMessage = p["youtube_music_disconnect_message"],
            cancel = p["youtube_music_cancel"],
            optional = p["youtube_music_optional"],
            reconnect = p["youtube_music_reconnect"],
            upToDate = p["youtube_music_up_to_date"],
            playlistOnly = p["youtube_music_playlist_only"]
        )
    }
