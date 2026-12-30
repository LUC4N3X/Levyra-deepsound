package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.data.apple.AppleMusicEditorialRepository
import com.luc4n3x.levyra.data.apple.AppleStorefronts
import com.luc4n3x.levyra.data.appleArtistBiography
import com.luc4n3x.levyra.data.lore.ArtistLoreRepository
import com.luc4n3x.levyra.data.shouldReplaceArtistBiography
import com.luc4n3x.levyra.domain.ArtistBiography
import com.luc4n3x.levyra.domain.ChartsCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull

class ArtistBiographyService(
    private val lore: ArtistLoreRepository,
    private val apple: AppleMusicEditorialRepository
) {
    suspend fun biography(
        artistName: String,
        browseId: String,
        languageCode: String,
        releases: List<String>
    ): ArtistBiography? = coroutineScope {
        val name = artistName.trim()
        if (name.length < 2) return@coroutineScope null
        val wikipedia = async { quietly { lore.observe(name, browseId.trim(), languageCode) { releases }.firstOrNull() } }
        val appleBiography = async { quietly { appleBiography(name, languageCode, releases) } }
        listOfNotNull(appleBiography.await(), wikipedia.await())
            .fold(null as ArtistBiography?) { best, candidate ->
                if (shouldReplaceArtistBiography(best, candidate, languageCode)) candidate else best
            }
    }

    private suspend fun appleBiography(name: String, languageCode: String, releases: List<String>): ArtistBiography? {
        val storefront = AppleStorefronts.normalize(ChartsCatalog.defaultRegionForLanguage(languageCode).country)
        return linkedSetOf(AppleStorefronts.language(languageCode), "en").firstNotNullOfOrNull { language ->
            apple.artistHeader(storefront, name, language) { releases }?.let { appleArtistBiography(it, storefront, language) }
        }
    }

    private suspend fun <T> quietly(block: suspend () -> T?): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
