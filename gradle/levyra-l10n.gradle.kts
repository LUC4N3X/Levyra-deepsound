import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.SortedMap
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element

@CacheableTask
abstract class CompileLevyraL10nTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDir: DirectoryProperty

    @get:Input
    abstract val namespace: Property<String>

    @get:OutputDirectory
    abstract val outputResourcesDir: DirectoryProperty

    @TaskAction
    fun compile() {
        val root = sourceDir.get().asFile
        val ns = validatedNamespace()
        val baseDir = File(root, "values")
        if (!baseDir.isDirectory) {
            throw GradleException("Missing base English values directory: ${baseDir.absolutePath}")
        }

        val outRoot = prepareOutputRoot(ns)

        val baseBundle = parseValuesDir(baseDir)
        if (baseBundle.strings.isEmpty() && baseBundle.plurals.isEmpty()) {
            throw GradleException("Base values directory has no string or plural resources: ${baseDir.absolutePath}")
        }

        val sortedStringKeys = baseBundle.strings.keys.sorted()
        val sortedPluralKeys = baseBundle.plurals.keys.sorted()
        val stringKeyIds = keyIds(sortedStringKeys)
        val pluralKeyIds = keyIds(sortedPluralKeys)

        writeKeyIndex(File(outRoot, "keys.idx"), sortedStringKeys, sortedPluralKeys)

        val localeBundles = collectLocaleBundles(root, baseBundle)

        File(outRoot, "locales.txt").writeText(
            localeBundles.keys.joinToString("\n", postfix = "\n"),
            StandardCharsets.UTF_8
        )

        for ((localeCode, bundle) in localeBundles) {
            writeLocalePack(
                target = File(outRoot, "$localeCode.l10n"),
                bundle = packBundleFor(localeCode, bundle, baseBundle),
                stringKeyIds = stringKeyIds,
                pluralKeyIds = pluralKeyIds
            )
        }
    }

    private data class ParsedXmlBundle(
        val strings: LinkedHashMap<String, String>,
        val plurals: LinkedHashMap<String, LinkedHashMap<Int, String>>
    )

    private fun validatedNamespace(): String {
        val ns = namespace.get().trim()
        if (ns.isEmpty() || !ns.matches(Regex("^[a-z0-9_-]+$"))) {
            throw GradleException("Invalid localization namespace: '$ns'")
        }
        return ns
    }

    private fun prepareOutputRoot(ns: String): File {
        val outRoot = File(outputResourcesDir.get().asFile, "levyra-l10n/$ns")
        if (outRoot.exists()) {
            outRoot.deleteRecursively()
        }
        outRoot.mkdirs()
        return outRoot
    }

    private fun keyIds(sortedKeys: List<String>): Map<String, Int> {
        val ids = HashMap<String, Int>(sortedKeys.size * 2)
        sortedKeys.forEachIndexed { index, key -> ids[key] = index }
        return ids
    }

    private fun collectLocaleBundles(root: File, baseBundle: ParsedXmlBundle): SortedMap<String, ParsedXmlBundle> {
        val bundles = sortedMapOf<String, ParsedXmlBundle>()
        bundles["en"] = baseBundle

        val localeDirs = (root.listFiles() ?: emptyArray())
            .filter { it.isDirectory && it.name.startsWith("values-") }
            .sortedBy { it.name }

        for (dir in localeDirs) {
            if (xmlFilesIn(dir).isEmpty()) continue
            val localeCode = qualifierToLocaleCode(dir.name)
                ?: throw GradleException("Unsupported values directory qualifier: ${dir.name}")
            if (localeCode in bundles) {
                throw GradleException("Duplicate locale '$localeCode' mapped from ${dir.name}")
            }
            bundles[localeCode] = parseValuesDir(dir)
        }
        return bundles
    }

    private fun packBundleFor(localeCode: String, bundle: ParsedXmlBundle, baseBundle: ParsedXmlBundle): ParsedXmlBundle {
        if (localeCode == "en" || localeCode == "pt-BR") return bundle
        val trimmed = LinkedHashMap<String, String>(bundle.strings.size)
        for ((key, value) in bundle.strings) {
            if (baseBundle.strings[key] != value) trimmed[key] = value
        }
        return ParsedXmlBundle(trimmed, bundle.plurals)
    }

    private fun xmlFilesIn(dir: File): List<File> =
        (dir.listFiles() ?: emptyArray()).filter { it.isFile && it.name.endsWith(".xml") }

    private fun secureDocumentBuilder(): DocumentBuilder {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        return factory.newDocumentBuilder()
    }

    private fun parseValuesDir(dir: File): ParsedXmlBundle {
        val strings = LinkedHashMap<String, String>()
        val plurals = LinkedHashMap<String, LinkedHashMap<Int, String>>()
        val builder = secureDocumentBuilder()

        for (file in xmlFilesIn(dir).sortedBy { it.name }) {
            val children = parseResourcesRoot(builder, file).childNodes
            for (i in 0 until children.length) {
                val element = children.item(i) as? Element ?: continue
                when (element.tagName) {
                    "string" -> addString(element, file, dir, strings)
                    "plurals" -> addPlurals(element, file, dir, plurals)
                }
            }
        }
        return ParsedXmlBundle(strings, plurals)
    }

    private fun parseResourcesRoot(builder: DocumentBuilder, file: File): Element {
        val doc = try {
            builder.parse(file)
        } catch (ex: Exception) {
            throw GradleException("Invalid Android XML file ${file.absolutePath}: ${ex.message}", ex)
        }
        val root = doc.documentElement
        if (root == null || root.tagName != "resources") {
            throw GradleException("Expected <resources> root in ${file.absolutePath}")
        }
        return root
    }

    private fun requiredName(element: Element, kind: String, file: File): String {
        val name = element.getAttribute("name").trim()
        if (name.isEmpty()) {
            throw GradleException("Missing $kind name attribute in ${file.absolutePath}")
        }
        return name
    }

    private fun addString(element: Element, file: File, dir: File, strings: MutableMap<String, String>) {
        val name = requiredName(element, "string", file)
        if (name in strings) {
            throw GradleException("Duplicate string resource '$name' in ${dir.name}")
        }
        strings[name] = unescapeAndroidString(element.textContent)
    }

    private fun addPlurals(
        element: Element,
        file: File,
        dir: File,
        plurals: MutableMap<String, LinkedHashMap<Int, String>>
    ) {
        val name = requiredName(element, "plurals", file)
        if (name in plurals) {
            throw GradleException("Duplicate plurals resource '$name' in ${dir.name}")
        }
        val items = parsePluralItems(element, name, file)
        if (items.isNotEmpty()) {
            plurals[name] = items
        }
    }

    private fun parsePluralItems(element: Element, name: String, file: File): LinkedHashMap<Int, String> {
        val items = LinkedHashMap<Int, String>()
        val itemNodes = element.childNodes
        for (j in 0 until itemNodes.length) {
            val itemElement = itemNodes.item(j) as? Element ?: continue
            if (itemElement.tagName != "item") continue
            val quantity = itemElement.getAttribute("quantity").trim()
            val quantityCode = quantityToCode(quantity)
                ?: throw GradleException("Unknown plural quantity '$quantity' for '$name' in ${file.absolutePath}")
            items[quantityCode] = unescapeAndroidString(itemElement.textContent)
        }
        return items
    }

    private fun writeKeyIndex(target: File, stringKeys: List<String>, pluralKeys: List<String>) {
        DataOutputStream(BufferedOutputStream(target.outputStream())).use { out ->
            out.writeBytes("LVKI")
            out.writeInt(1)
            out.writeInt(stringKeys.size)
            for (key in stringKeys) {
                writeUtf8(out, key)
            }
            out.writeInt(pluralKeys.size)
            for (key in pluralKeys) {
                writeUtf8(out, key)
            }
        }
    }

    private fun writeLocalePack(
        target: File,
        bundle: ParsedXmlBundle,
        stringKeyIds: Map<String, Int>,
        pluralKeyIds: Map<String, Int>
    ) {
        val stringEntries = bundle.strings.entries
            .mapNotNull { (key, value) -> stringKeyIds[key]?.let { id -> id to value } }
            .sortedBy { it.first }
        val pluralEntries = bundle.plurals.entries
            .mapNotNull { (key, items) -> pluralKeyIds[key]?.let { id -> id to items } }
            .sortedBy { it.first }

        DataOutputStream(BufferedOutputStream(target.outputStream())).use { out ->
            out.writeBytes("LVLP")
            out.writeInt(1)
            out.writeInt(stringEntries.size)
            for ((id, value) in stringEntries) {
                out.writeInt(id)
                writeUtf8(out, value)
            }
            out.writeInt(pluralEntries.size)
            for ((id, items) in pluralEntries) {
                out.writeInt(id)
                writePluralItems(out, items)
            }
        }
    }

    private fun writePluralItems(out: DataOutputStream, items: Map<Int, String>) {
        val sortedItems = items.entries.sortedBy { it.key }
        out.writeByte(sortedItems.size)
        for ((quantityCode, value) in sortedItems) {
            out.writeByte(quantityCode)
            writeUtf8(out, value)
        }
    }

    private fun writeUtf8(out: DataOutputStream, text: String) {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    private fun quantityToCode(quantity: String): Int? = when (quantity) {
        "zero" -> 0
        "one" -> 1
        "two" -> 2
        "few" -> 3
        "many" -> 4
        "other" -> 5
        else -> null
    }

    private fun qualifierToLocaleCode(dirName: String): String? {
        val suffix = dirName.removePrefix("values-")
        if (suffix.isEmpty()) return null
        val tag = if (suffix.startsWith("b+")) {
            suffix.removePrefix("b+").replace('+', '-')
        } else {
            Regex("^([A-Za-z]{2,3})-r([A-Za-z]{2})$").replace(suffix, "$1-$2")
        }
        val parts = tag.split('-')
        val lang = when (parts[0].lowercase()) {
            "in" -> "id"
            "iw" -> "he"
            "tl" -> "fil"
            else -> parts[0].lowercase()
        }
        val rest = parts.drop(1)
        return when {
            lang == "zh" && rest.any { it.equals("Hant", true) || it.equals("TW", true) || it.equals("HK", true) || it.equals("MO", true) } -> "zh-Hant"
            lang == "zh" -> "zh"
            lang == "pt" && rest.any { it.equals("BR", true) } -> "pt-BR"
            lang == "pt" -> "pt"
            lang == "es" && rest.any { it.equals("ES", true) } -> "es"
            lang == "sv" && rest.any { it.equals("SE", true) } -> "sv"
            lang == "gu" && rest.any { it.equals("IN", true) } -> "gu"
            lang == "ur" && rest.any { it.equals("PK", true) } -> "ur"
            rest.isEmpty() -> lang
            else -> "$lang-${rest.joinToString("-")}"
        }
    }

    private fun unescapeAndroidString(raw: String): String = AndroidStringUnescaper(raw).unescape()

    private class AndroidStringUnescaper(private val raw: String) {
        private val out = StringBuilder(raw.length)
        private var inQuotes = false
        private var pendingSpace = false
        private var hasWritten = false
        private var index = 0

        fun unescape(): String {
            while (index < raw.length) {
                val c = raw[index]
                when {
                    c == '\\' && index + 1 < raw.length -> consumeEscape()
                    c == '"' -> consumeQuote()
                    !inQuotes && isWhitespace(c) -> consumeWhitespace()
                    else -> consumeLiteral(c)
                }
            }
            return out.toString()
        }

        private fun isWhitespace(c: Char): Boolean = c == ' ' || c == '\t' || c == '\n' || c == '\r'

        private fun flushPendingSpace() {
            if (pendingSpace && hasWritten) {
                out.append(' ')
            }
        }

        private fun consumeEscape() {
            flushPendingSpace()
            pendingSpace = false
            hasWritten = true
            index += 1
            when (val escaped = raw[index]) {
                'n' -> out.append('\n')
                't' -> out.append('\t')
                'r' -> out.append('\r')
                'u' -> appendUnicodeEscape()
                else -> out.append(escaped)
            }
            index += 1
        }

        private fun appendUnicodeEscape() {
            val code = if (index + 4 < raw.length) raw.substring(index + 1, index + 5).toIntOrNull(16) else null
            if (code == null) {
                out.append('u')
                return
            }
            out.append(code.toChar())
            index += 4
        }

        private fun consumeQuote() {
            if (!inQuotes) {
                flushPendingSpace()
            }
            pendingSpace = false
            inQuotes = !inQuotes
            hasWritten = true
            index += 1
        }

        private fun consumeWhitespace() {
            if (hasWritten) {
                pendingSpace = true
            }
            index += 1
        }

        private fun consumeLiteral(c: Char) {
            if (pendingSpace && hasWritten) {
                out.append(' ')
                pendingSpace = false
            }
            out.append(c)
            hasWritten = true
            index += 1
        }
    }
}

extra["registerLevyraL10nCompile"] = {
    taskName: String,
    l10nNamespace: String,
    sourceDirectory: File,
    outputDirectory: org.gradle.api.provider.Provider<org.gradle.api.file.Directory> ->
    tasks.register(taskName, CompileLevyraL10nTask::class.java) {
        group = "localization"
        description = "Compiles canonical Android XML translations for '$l10nNamespace' into binary runtime packs."
        namespace.set(l10nNamespace)
        sourceDir.set(sourceDirectory)
        outputResourcesDir.set(outputDirectory)
    }
}
