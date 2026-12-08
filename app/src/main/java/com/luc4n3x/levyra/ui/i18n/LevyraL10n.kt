package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

internal class LevyraL10nPack internal constructor(
    val code: String,
    private val namespace: LevyraL10nNamespace,
    private val primary: LevyraBinaryLocaleData,
    private val regionalBase: LevyraBinaryLocaleData?,
    private val fallback: LevyraBinaryLocaleData
) {
    private val memoCache = ConcurrentHashMap<String, Any>()

    operator fun get(key: String): String = string(key)

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> memo(name: String, build: (LevyraL10nPack) -> T): T {
        memoCache[name]?.let { return it as T }
        val built = build(this)
        return (memoCache.putIfAbsent(name, built) ?: built) as T
    }

    fun list(prefix: String): List<String> {
        val out = ArrayList<String>()
        while (true) {
            out.add(stringOrNull("${prefix}_${out.size}") ?: break)
        }
        return out
    }

    fun withCount(key: String, count: Int): String =
        string(key).replace(COUNT_PLACEHOLDER, count.toString())

    fun withCountOneOther(key: String, count: Int): String =
        string(if (count == 1) "${key}_one" else key).replace(COUNT_PLACEHOLDER, count.toString())

    fun withText(key: String, text: String): String =
        string(key).replace(TEXT_PLACEHOLDER, text)

    fun fill(key: String, vararg args: Any): String {
        val template = string(key)
        val out = StringBuilder(template.length + 16)
        var index = 0
        while (index < template.length) {
            val ch = template[index]
            if (ch == '%' && index + 1 < template.length) {
                val next = template[index + 1]
                if (next == '%') {
                    out.append('%')
                    index += 2
                    continue
                }
                if (next in '1'..'9' && index + 3 < template.length && template[index + 2] == '$' && template[index + 3] in "ds") {
                    val arg = args.getOrNull(next - '1')
                    if (arg != null) {
                        out.append(arg.toString())
                        index += 4
                        continue
                    }
                }
            }
            out.append(ch)
            index++
        }
        return out.toString()
    }

    fun string(key: String): String {
        val id = namespace.stringId(key)
            ?: error("Unknown localization key '$key' in namespace '${namespace.name}'")
        return primary.strings[id]
            ?: regionalBase?.strings?.get(id)?.let { base ->
                if (code == LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE) {
                    LevyraBrazilianPortuguese.adapt(base)
                } else {
                    base
                }
            }
            ?: fallback.strings[id]
            ?: error("Missing fallback value for key '$key' in namespace '${namespace.name}'")
    }

    fun stringOrNull(key: String): String? {
        val id = namespace.stringId(key) ?: return null
        return primary.strings[id]
            ?: regionalBase?.strings?.get(id)?.let { base ->
                if (code == LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE) {
                    LevyraBrazilianPortuguese.adapt(base)
                } else {
                    base
                }
            }
            ?: fallback.strings[id]
    }

    fun plural(key: String, count: Int): String {
        val id = namespace.pluralId(key)
            ?: error("Unknown plural key '$key' in namespace '${namespace.name}'")
        val primaryForms = primary.plurals[id]
        if (primaryForms != null) {
            resolvePlural(primaryForms, LevyraPluralRules.select(code, count), count)?.let { return it }
        }
        val regionalForms = regionalBase?.plurals?.get(id)
        if (regionalForms != null) {
            resolvePlural(regionalForms, LevyraPluralRules.select("pt", count), count)?.let { base ->
                return if (code == LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE) {
                    LevyraBrazilianPortuguese.adapt(base)
                } else {
                    base
                }
            }
        }
        return resolvePlural(fallback.plurals[id], LevyraPluralRules.select("en", count), count)
            ?: error("Missing fallback plural for key '$key' in namespace '${namespace.name}'")
    }

    fun allStrings(): Map<String, String> {
        val keys = namespace.stringKeys
        val result = LinkedHashMap<String, String>(keys.size * 2)
        for (i in keys.indices) {
            val value = primary.strings[i]
                ?: regionalBase?.strings?.get(i)?.let { base ->
                    if (code == LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE) {
                        LevyraBrazilianPortuguese.adapt(base)
                    } else {
                        base
                    }
                }
                ?: fallback.strings[i]
                ?: continue
            result[keys[i]] = value
        }
        return result
    }

    private companion object {
        const val COUNT_PLACEHOLDER = "%1\$d"
        const val TEXT_PLACEHOLDER = "%1\$s"
    }

    private fun resolvePlural(forms: Array<String?>?, quantity: Int, count: Int): String? {
        if (forms == null) return null
        if (count == 0) {
            forms[LevyraPluralRules.ZERO]?.let { return it }
        }
        forms[quantity]?.let { return it }
        return forms[LevyraPluralRules.OTHER] ?: forms.firstOrNull { it != null }
    }
}

internal class LevyraBinaryLocaleData(
    val strings: Array<String?>,
    val plurals: Array<Array<String?>?>
)

internal class LevyraL10nNamespace(val name: String) {
    private val keyIndex: KeyIndex by lazy(LazyThreadSafetyMode.PUBLICATION) { loadKeyIndex() }
    private val availableLocales: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { loadLocales() }
    private val binaryCache = ConcurrentHashMap<String, LevyraBinaryLocaleData>()
    private val packCache = ConcurrentHashMap<String, LevyraL10nPack>()

    val stringKeys: Array<String> get() = keyIndex.stringKeys

    fun stringId(key: String): Int? = keyIndex.stringIds[key]

    fun pluralId(key: String): Int? = keyIndex.pluralIds[key]

    fun locales(): Set<String> = availableLocales

    fun isLoaded(code: String): Boolean = packCache.containsKey(LevyraLanguageCatalog.normalize(code))

    fun pack(code: String): LevyraL10nPack {
        val normalized = LevyraLanguageCatalog.normalize(code)
        packCache[normalized]?.let { return it }
        val fallback = loadBinary("en")
        val primary = if (normalized in availableLocales) loadBinary(normalized) else fallback
        val regionalBase = if (normalized == LevyraLanguageCatalog.BRAZILIAN_PORTUGUESE && "pt" in availableLocales) {
            loadBinary("pt")
        } else {
            null
        }
        val built = LevyraL10nPack(normalized, this, primary, regionalBase, fallback)
        return packCache.putIfAbsent(normalized, built) ?: built
    }

    private fun loadBinary(locale: String): LevyraBinaryLocaleData {
        binaryCache[locale]?.let { return it }
        val idx = keyIndex
        val strings = arrayOfNulls<String>(idx.stringKeys.size)
        val plurals = arrayOfNulls<Array<String?>>(idx.pluralKeys.size)
        openResource("levyra-l10n/$name/$locale.l10n").use { stream ->
            DataInputStream(BufferedInputStream(stream)).use { input ->
                val magic = ByteArray(4)
                input.readFully(magic)
                require(String(magic, StandardCharsets.US_ASCII) == "LVLP") {
                    "Invalid localization pack header for $name/$locale"
                }
                val version = input.readInt()
                require(version == 1) { "Unsupported localization pack version $version" }
                val stringCount = input.readInt()
                repeat(stringCount) {
                    val id = input.readInt()
                    val text = readUtf8(input)
                    if (id in strings.indices) {
                        strings[id] = text
                    }
                }
                val pluralCount = input.readInt()
                repeat(pluralCount) {
                    val id = input.readInt()
                    val quantityCount = input.readUnsignedByte()
                    val forms = arrayOfNulls<String>(6)
                    repeat(quantityCount) {
                        val quantityCode = input.readUnsignedByte()
                        val text = readUtf8(input)
                        if (quantityCode in forms.indices) {
                            forms[quantityCode] = text
                        }
                    }
                    if (id in plurals.indices) {
                        plurals[id] = forms
                    }
                }
            }
        }
        val loaded = LevyraBinaryLocaleData(strings, plurals)
        return binaryCache.putIfAbsent(locale, loaded) ?: loaded
    }

    private fun loadKeyIndex(): KeyIndex {
        openResource("levyra-l10n/$name/keys.idx").use { stream ->
            DataInputStream(BufferedInputStream(stream)).use { input ->
                val magic = ByteArray(4)
                input.readFully(magic)
                require(String(magic, StandardCharsets.US_ASCII) == "LVKI") {
                    "Invalid localization key index header for $name"
                }
                val version = input.readInt()
                require(version == 1) { "Unsupported localization key index version $version" }
                val stringCount = input.readInt()
                val stringKeys = Array(stringCount) { readUtf8(input) }
                val stringIds = HashMap<String, Int>(stringCount * 2)
                for (i in stringKeys.indices) {
                    stringIds[stringKeys[i]] = i
                }
                val pluralCount = input.readInt()
                val pluralKeys = Array(pluralCount) { readUtf8(input) }
                val pluralIds = HashMap<String, Int>(pluralCount * 2)
                for (i in pluralKeys.indices) {
                    pluralIds[pluralKeys[i]] = i
                }
                return KeyIndex(stringKeys, stringIds, pluralKeys, pluralIds)
            }
        }
    }

    private fun loadLocales(): Set<String> {
        openResource("levyra-l10n/$name/locales.txt").use { stream ->
            return stream.bufferedReader(StandardCharsets.UTF_8)
                .readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toCollection(LinkedHashSet())
        }
    }

    private fun openResource(path: String): InputStream {
        val loader = LevyraL10nNamespace::class.java.classLoader
            ?: Thread.currentThread().contextClassLoader
        return loader?.getResourceAsStream(path)
            ?: LevyraL10nNamespace::class.java.getResourceAsStream("/$path")
            ?: error("Compiled localization resource not found: $path")
    }

    private fun readUtf8(input: DataInputStream): String {
        val length = input.readInt()
        if (length <= 0) return ""
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private class KeyIndex(
        val stringKeys: Array<String>,
        val stringIds: Map<String, Int>,
        val pluralKeys: Array<String>,
        val pluralIds: Map<String, Int>
    )
}

internal object LevyraL10n {
    private val appNamespace = LevyraL10nNamespace("app")
    private val desktopNamespace = LevyraL10nNamespace("desktop")

    fun app(code: String): LevyraL10nPack = appNamespace.pack(code)

    fun desktop(code: String): LevyraL10nPack = desktopNamespace.pack(code)

    fun isAppLoaded(code: String): Boolean = appNamespace.isLoaded(code)

    fun isDesktopLoaded(code: String): Boolean = desktopNamespace.isLoaded(code)

    fun preloadApp(code: String): LevyraL10nPack = appNamespace.pack(code)

    fun preloadDesktop(code: String): LevyraL10nPack = desktopNamespace.pack(code)

    fun appLocales(): Set<String> = appNamespace.locales()

    fun desktopLocales(): Set<String> = desktopNamespace.locales()

    fun camelToXmlKey(prefix: String, key: String): String {
        val out = StringBuilder(prefix.length + key.length + 8)
        if (prefix.isNotEmpty()) {
            out.append(prefix)
            out.append('_')
        }
        for (i in key.indices) {
            val ch = key[i]
            if (ch.isUpperCase()) {
                if (i > 0 && key[i - 1] != '_' && (key[i - 1].isLowerCase() || key[i - 1].isDigit() || (i + 1 < key.length && key[i + 1].isLowerCase()))) {
                    out.append('_')
                }
                out.append(ch.lowercaseChar())
            } else if (ch == '-' || ch == '.' || ch == ' ') {
                out.append('_')
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }
}
