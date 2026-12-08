package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class LevyraL10nParityTest {
    private val placeholder = Regex("""%\d+\$,?[sd]|%[sd]|\{[A-Za-z0-9_]+}""")

    private fun l10nRoot(): File =
        listOf(File("../l10n"), File("l10n")).first { it.isDirectory }

    private fun parse(file: File): Pair<Map<String, String>, Set<String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = LinkedHashMap<String, String>()
        val plurals = LinkedHashSet<String>()
        val nodes = doc.documentElement.childNodes
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            val name = element.getAttribute("name")
            when (element.tagName) {
                "string" -> {
                    assertTrue("duplicate $name in ${file.path}", strings.put(name, element.textContent) == null)
                }
                "plurals" -> {
                    assertTrue("duplicate plurals $name in ${file.path}", plurals.add(name))
                }
            }
        }
        return strings to plurals
    }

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
                    val (strings, plurals) = parse(file)
                    strings.forEach { (key, value) ->
                        val english = source!!.first[key]
                        assertTrue("${file.path}: unknown key $key", english != null)
                        if (!key.endsWith("_one")) {
                            assertEquals(
                                "${file.path}: placeholders of $key",
                                placeholder.findAll(english!!).map { it.value }.sorted().toList(),
                                placeholder.findAll(value).map { it.value }.sorted().toList()
                            )
                        }
                    }
                    plurals.forEach { name ->
                        assertTrue("${file.path}: unknown plurals $name", name in source!!.second)
                    }
                }
            }
        }
    }

    @Test
    fun everyLocaleResolvesEverySourceKey() {
        val keys = namespaceDirs("app").first.listFiles { file -> file.extension == "xml" }.orEmpty()
            .flatMap { parse(it).first.keys }
        LevyraLanguageCatalog.selectableLanguages.forEach { language ->
            val pack = LevyraL10n.app(language.code)
            keys.forEach { key ->
                assertTrue("${language.code} $key", pack[key].isNotEmpty())
            }
        }
    }
}
