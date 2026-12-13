package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModeCopyTest {

    @Test
    fun copyCoversEveryCatalogLanguage() {
        val catalog = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()
        assertEquals(catalog, localModeLocalizationCodes())
        catalog.forEach { code ->
            val copy = localModeCopy(code)
            listOf(
                copy.title,
                copy.subtitle,
                copy.activeBannerTitle,
                copy.activeBannerSubtitle,
                copy.homeTitle,
                copy.formatTrackCount(1),
                copy.formatTrackCount(5),
                copy.formatAlbumCount(1),
                copy.formatAlbumCount(3),
                copy.formatArtistCount(1),
                copy.formatArtistCount(4),
                copy.permissionTitle,
                copy.permissionBody,
                copy.openAppSettings,
                copy.emptyTitle,
                copy.emptyBody,
                copy.exitAction,
                copy.searchPlaceholder,
                copy.searchEmptyTitle,
                copy.searchEmptyBody,
                copy.formatNoResults("jazz"),
                copy.recentlyAdded,
                copy.noPlaylists,
                copy.noFavorites,
                copy.sortTitle,
                copy.formatHiddenFolders(1),
                copy.formatHiddenFolders(2),
                copy.restoreFolders,
                copy.allResults
            ).forEach { value ->
                assertTrue("$code has blank local mode copy", value.isNotBlank())
            }
        }
    }
}
