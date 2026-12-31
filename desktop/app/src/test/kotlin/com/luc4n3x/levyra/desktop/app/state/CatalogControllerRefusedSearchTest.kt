package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.app.ui.i18n.stringsFor
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.extractor.DesktopDownloader
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.storage.JsonFileStore
import com.luc4n3x.levyra.desktop.core.storage.LibraryData
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class CatalogControllerRefusedSearchTest {
    private val previousDownloader = NewPipe.getDownloader()
    private val previousLocalization = NewPipe.getPreferredLocalization()
    private val previousCountry = NewPipe.getPreferredContentCountry()

    @After fun restoreExtractor() {
        NewPipe.init(previousDownloader, previousLocalization, previousCountry)
    }

    @Test fun aSearchYouTubeRefusesIsMarkedAsRefused() {
        assertTrue(searchAnswered(403).refused)
        assertTrue(searchAnswered(429).refused)
    }

    @Test fun otherSearchFailuresAreNotMarkedAsRefused() = assertFalse(searchAnswered(500).refused)

    @Test fun everyLanguageHasAReadableRefusalMessage() {
        val english = stringsFor(AppLanguage.ENGLISH).searchRefused
        assertEquals("YouTube Music didn't accept the request. Try again later.", english)
        AppLanguage.entries.filter { it != AppLanguage.ENGLISH }
            .forEach { assertTrue(it.tag, stringsFor(it).searchRefused.let { text -> text.isNotBlank() && text != english }) }
    }

    private fun searchAnswered(status: Int): SearchUiState = runBlocking {
        val directory = Files.createTempDirectory("levyra-refused-search-test")
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val search = "/youtubei/v1/search" in chain.request().url.encodedPath
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (search) status else 200).message("")
                .body(SORRY_PAGE.toResponseBody("text/html; charset=UTF-8".toMediaType()))
                .build()
        }.build()
        NewPipe.init(DesktopDownloader(client), Localization.DEFAULT, ContentCountry.DEFAULT)
        try {
            val controller = CatalogController(
                scope,
                CatalogRepository(),
                LibraryStore(JsonFileStore(directory.resolve("library.json"), LibraryData.serializer(), ::LibraryData))
            )
            controller.submit("query")
            withTimeout(5_000) { controller.search.first { it.error.isNotBlank() } }
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
            directory.toFile().deleteRecursively()
        }
    }

    private companion object {
        val SORRY_PAGE = "<html><head><title>Sorry...</title></head><body>${"automated queries ".repeat(40)}</body></html>"
    }
}
