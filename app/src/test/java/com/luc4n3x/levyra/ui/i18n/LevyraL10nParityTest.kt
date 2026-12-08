package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class LevyraL10nParityTest {
    private val placeholder = Regex("""%\d+\$,?[sd]|%[sd]|\{[A-Za-z0-9_]+}""")
    private val validPluralQuantities = setOf("zero", "one", "two", "few", "many", "other")
    private val numberFreePluralQuantities = setOf("zero", "one", "two")

    private data class ParsedXml(
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>
    )

    private fun l10nRoot(): File =
        listOf(File("../l10n"), File("l10n")).first { it.isDirectory }

    private fun parse(file: File): ParsedXml {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = LinkedHashMap<String, String>()
        val plurals = LinkedHashMap<String, Map<String, String>>()
        val nodes = doc.documentElement.childNodes
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            val name = element.getAttribute("name")
            when (element.tagName) {
                "string" -> {
                    assertTrue("duplicate $name in ${file.path}", strings.put(name, element.textContent) == null)
                }
                "plurals" -> {
                    val items = LinkedHashMap<String, String>()
                    val itemNodes = element.childNodes
                    for (itemIndex in 0 until itemNodes.length) {
                        val item = itemNodes.item(itemIndex) as? Element ?: continue
                        if (item.tagName != "item") continue
                        val quantity = item.getAttribute("quantity").trim()
                        assertTrue("invalid plural quantity '$quantity' for $name in ${file.path}", quantity in validPluralQuantities)
                        assertTrue("duplicate plural quantity '$quantity' for $name in ${file.path}", items.put(quantity, item.textContent) == null)
                    }
                    assertTrue("empty plurals $name in ${file.path}", items.isNotEmpty())
                    assertTrue("duplicate plurals $name in ${file.path}", plurals.put(name, items) == null)
                }
            }
        }
        return ParsedXml(strings, plurals)
    }

    private fun placeholdersOf(value: String): List<String> =
        placeholder.findAll(value).map { it.value }.sorted().toList()

    private fun namespaceDirs(namespace: String): Pair<File, List<File>> {
        val base = File(l10nRoot(), namespace)
        val dirs = base.listFiles { file -> file.isDirectory && file.name.startsWith("values-") }.orEmpty().sortedBy { it.name }
        return File(base, "values") to dirs
    }

    @Test
    fun everySelectableLanguageHasATranslationDirectoryInBothNamespaces() {
        val expected = LevyraLanguageCatalog.selectableLanguages.size - 1
        listOf("app", "desktop").forEach { namespace ->
            assertEquals(namespace, expected, namespaceDirs(namespace).second.size)
        }
        assertEquals(
            LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet(),
            LevyraL10n.appLocales()
        )
    }

    @Test
    fun translationsOnlyUseSourceKeysAndKeepSourcePlaceholders() {
        listOf("app", "desktop").forEach { namespace ->
            val (sourceDir, localeDirs) = namespaceDirs(namespace)
            val sourceFiles = sourceDir.listFiles { file -> file.extension == "xml" }.orEmpty().sortedBy { it.name }
            assertTrue("$namespace has no source files", sourceFiles.isNotEmpty())
            val sources = sourceFiles.associate { it.name to parse(it) }
            localeDirs.forEach { dir ->
                dir.listFiles { file -> file.extension == "xml" }.orEmpty().forEach { file ->
                    val source = sources[file.name]
                    assertTrue("${file.path} has no source file", source != null)
                    val parsed = parse(file)
                    parsed.strings.forEach { (key, value) ->
                        val english = source!!.strings[key]
                        assertTrue("${file.path}: unknown key $key", english != null)
                        if (!key.endsWith("_one")) {
                            assertEquals(
                                "${file.path}: placeholders of $key",
                                placeholdersOf(english!!),
                                placeholdersOf(value)
                            )
                        }
                    }
                    parsed.plurals.forEach { (name, items) ->
                        val englishItems = source!!.plurals[name]
                        assertTrue("${file.path}: unknown plurals $name", englishItems != null)
                        val expectedOther = placeholdersOf(englishItems!!.getValue("other"))
                        items.forEach { (quantity, value) ->
                            assertTrue("${file.path}: empty plural $name[$quantity]", value.isNotBlank())
                            val actual = placeholdersOf(value)
                            if (quantity in numberFreePluralQuantities && actual.isEmpty()) {
                                return@forEach
                            }
                            assertEquals(
                                "${file.path}: placeholders of plural $name[$quantity]",
                                expectedOther,
                                actual
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun everyLocaleResolvesEverySourceKey() {
        val keys = namespaceDirs("app").first.listFiles { file -> file.extension == "xml" }.orEmpty()
            .flatMap { parse(it).strings.keys }
        LevyraLanguageCatalog.selectableLanguages.forEach { language ->
            val pack = LevyraL10n.app(language.code)
            keys.forEach { key ->
                assertTrue("${language.code} $key", pack[key].isNotEmpty())
            }
        }
    }

    @Test
    fun everyLocaleFormatsPluralCountLabelsWithoutLeakingPlaceholders() {
        val sampleCounts = listOf(0, 1, 2, 5, 11, 21)
        LevyraLanguageCatalog.selectableLanguages.forEach { language ->
            val strings = LevyraStrings.forCode(language.code)
            sampleCounts.forEach { count ->
                listOf(
                    "trackCount" to strings.formatTrackCount(count),
                    "downloadedTrackCount" to strings.formatDownloadedTrackCount(count),
                    "savedTrackCount" to strings.formatSavedTrackCount(count),
                    "searchResults" to strings.formatSearchResults(count)
                ).forEach { (label, rendered) ->
                    assertTrue("${language.code} $label($count) blank", rendered.isNotBlank())
                    assertFalse(
                        "${language.code} $label($count) leaked placeholder: $rendered",
                        placeholder.containsMatchIn(rendered)
                    )
                }
            }
        }
    }

    @Test
    fun preloadPopulatesCacheBeforeLookup() {
        val preloaded = LevyraStrings.preload("ja")
        assertTrue(LevyraStrings.isLoaded("ja"))
        assertNotNull(LevyraStrings.cachedOrNull("ja"))
        assertEquals(preloaded.code, LevyraStrings.cachedOrNull("ja")?.code)
    }
}
