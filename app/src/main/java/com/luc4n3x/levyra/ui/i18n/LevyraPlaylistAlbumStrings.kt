package com.luc4n3x.levyra.ui.i18n

data class PlaylistAlbumCopy(
    val addAlbumToPlaylist: String,
    val albumLabel: String,
    val openAlbum: String,
    val playAlbum: String,
    val removeAlbum: String,
    val alreadyInPlaylist: String,
    val addFailed: String,
    val albumUnavailable: String,
    val inPlaylist: String,
    private val addedToTemplate: String,
    private val oneAlbum: String,
    private val manyAlbums: String
) {
    fun addedTo(playlistName: String): String = addedToTemplate.replace("%s", playlistName.ifBlank { "Playlist" })

    fun albumCount(count: Int): String = if (count == 1) oneAlbum else manyAlbums.replace("%d", count.toString())
}

fun LevyraStrings.playlistAlbumCopy(): PlaylistAlbumCopy = playlistAlbumCopy(code)

fun playlistAlbumCopy(code: String): PlaylistAlbumCopy =
    LevyraL10n.app(code).memo("playlist_album") { p ->
        PlaylistAlbumCopy(
            addAlbumToPlaylist = p["playlist_album_add_album_to_playlist"],
            albumLabel = p["playlist_album_album_label"],
            openAlbum = p["playlist_album_open_album"],
            playAlbum = p["playlist_album_play_album"],
            removeAlbum = p["playlist_album_remove_album"],
            alreadyInPlaylist = p["playlist_album_already_in_playlist"],
            addFailed = p["playlist_album_add_failed"],
            albumUnavailable = p["playlist_album_album_unavailable"],
            inPlaylist = p["playlist_album_in_playlist"],
            addedToTemplate = p["playlist_album_added_to_template"],
            oneAlbum = p["playlist_album_one_album"],
            manyAlbums = p["playlist_album_many_albums"]
        )
    }
