package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.PlaylistHit

internal fun AlbumHit.collectionMotionKey(): String = "album:" + browseId.ifBlank { title + "|" + artist }
internal fun PlaylistHit.collectionMotionKey(): String = "playlist:" + playlistId.ifBlank { browseId.ifBlank { title + "|" + author } }
