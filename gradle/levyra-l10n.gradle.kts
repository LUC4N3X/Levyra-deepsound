import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import javax.xml.XMLConstants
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
import org.w3c.dom.Node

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
        val ns = namespace.get().trim()
        if (ns.isEmpty() || !ns.matches(Regex("^[a-z0-9_-]+$"))) {
            throw GradleException("Invalid localization namespace: '$ns'")
        }
        val baseDir = File(root, "values")
        if (!baseDir.isDirectory) {
            throw GradleException("Missing base English values directory: ${baseDir.absolutePath}")
        }

        val outRoot = File(outputResourcesDir.get().asFile, "levyra-l10n/$ns")
        if (outRoot.exists()) {
            outRoot.deleteRecursively()
        }
        outRoot.mkdirs()

        val baseBundle = parseValuesDir(baseDir)
        if (baseBundle.strings.isEmpty() && baseBundle.plurals.isEmpty()) {
            throw GradleException("Base values directory has no string or plural resources: ${baseDir.absolutePath}")
        }

        val sortedStringKeys = baseBundle.strings.keys.sorted()
        val stringKeyIds = HashMap<String, Int>(sortedStringKeys.size * 2)
        sortedStringKeys.forEachIndexed { index, key -> stringKeyIds[key] = index }

        val sortedPluralKeys = baseBundle.plurals.keys.sorted()
        val pluralKeyIds = HashMap<String, Int>(sortedPluralKeys.size * 2)
        sortedPluralKeys.forEachIndexed { index, key -> pluralKeyIds[key] = index }

        writeKeyIndex(File(outRoot, "keys.idx"), sortedStringKeys, sortedPluralKeys)

        val localeBundles = sortedMapOf<String, ParsedXmlBundle>()
        localeBundles["en"] = baseBundle

        val localeDirs = (root.listFiles() ?: emptyArray())
            .filter { it.isDirectory && it.name.startsWith("values-") }
            .sortedBy { it.name }

        for (dir in localeDirs) {
            val xmlFiles = (dir.listFiles() ?: emptyArray()).filter { it.isFile && it.name.endsWith(".xml") }
            if (xmlFiles.isEmpty()) continue
            val localeCode = qualifierToLocaleCode(dir.name)
                ?: throw GradleException("Unsupported values directory qualifier: ${dir.name}")
            if (localeCode in localeBundles) {
                throw GradleException("Duplicate locale '$localeCode' mapped from ${dir.name}")
            }
            localeBundles[localeCode] = parseValuesDir(dir)
        }

        File(outRoot, "locales.txt").writeText(
            localeBundles.keys.joinToString("\n", postfix = "\n"),
            StandardCharsets.UTF_8
        )

        for ((localeCode, bundle) in localeBundles) {
            val packBundle = if (localeCode == "en" || localeCode == "pt-BR") {
                bundle
            } else {
                val trimmed = LinkedHashMap<String, String>(bundle.strings.size)
                for ((key, value) in bundle.strings) {
                    if (baseBundle.strings[key] != value) trimmed[key] = value
                }
                ParsedXmlBundle(trimmed, bundle.plurals)
            }
            writeLocalePack(
                target = File(outRoot, "$localeCode.l10n"),
                bundle = packBundle,
                stringKeyIds = stringKeyIds,
                pluralKeyIds = pluralKeyIds
            )
        }
    }

    private data class ParsedXmlBundle(
        val strings: LinkedHashMap<String, String>,
        val plurals: LinkedHashMap<String, LinkedHashMap<Int, String>>
    )

    private fun parseValuesDir(dir: File): ParsedXmlBundle {
        val strings = LinkedHashMap<String, String>()
        val plurals = LinkedHashMap<String, LinkedHashMap<Int, String>>()
        val xmlFiles = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && it.name.endsWith(".xml") }
            .sortedBy { it.name }

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        val builder = factory.newDocumentBuilder()

        for (file in xmlFiles) {
            val doc = try {
                builder.parse(file)
            } catch (ex: Exception) {
                throw GradleException("Invalid Android XML file ${file.absolutePath}: ${ex.message}", ex)
            }
            val root = doc.documentElement
            if (root == null || root.tagName != "resources") {
                throw GradleException("Expected <resources> root in ${file.absolutePath}")
            }
            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node.nodeType != Node.ELEMENT_NODE) continue
                val element = node as Element
                when (element.tagName) {
                    "string" -> {
                        val name = element.getAttribute("name").trim()
                        if (name.isEmpty()) {
                            throw GradleException("Missing string name attribute in ${file.absolutePath}")
                        }
                        if (name in strings) {
                            throw GradleException("Duplicate string resource '$name' in ${dir.name}")
                        }
                        strings[name] = unescapeAndroidString(element.textContent)
                    }
                    "plurals" -> {
                        val name = element.getAttribute("name").trim()
                        if (name.isEmpty()) {
                            throw GradleException("Missing plurals name attribute in ${file.absolutePath}")
                        }
                        if (name in plurals) {
                            throw GradleException("Duplicate plurals resource '$name' in ${dir.name}")
                        }
                        val items = LinkedHashMap<Int, String>()
                        val itemNodes = element.childNodes
                        for (j in 0 until itemNodes.length) {
                            val itemNode = itemNodes.item(j)
                            if (itemNode.nodeType != Node.ELEMENT_NODE) continue
                            val itemElement = itemNode as Element
                            if (itemElement.tagName != "item") continue
                            val quantity = itemElement.getAttribute("quantity").trim()
                            val quantityCode = quantityToCode(quantity)
                                ?: throw GradleException("Unknown plural quantity '$quantity' for '$name' in ${file.absolutePath}")
                            items[quantityCode] = unescapeAndroidString(itemElement.textContent)
                        }
                        if (items.isNotEmpty()) {
                            plurals[name] = items
                        }
                    }
                }
            }
        }
        return ParsedXmlBundle(strings, plurals)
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
                val sortedItems = items.entries.sortedBy { it.key }
                out.writeByte(sortedItems.size)
                for ((quantityCode, value) in sortedItems) {
                    out.writeByte(quantityCode)
                    writeUtf8(out, value)
                }
            }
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

    private fun unescapeAndroidString(raw: String): String {
        val out = StringBuilder(raw.length)
        var inQuotes = false
        var pendingSpace = false
        var hasWritten = false
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                if (pendingSpace && hasWritten) {
                    out.append(' ')
                }
                pendingSpace = false
                hasWritten = true
                i += 1
                when (val escaped = raw[i]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    'r' -> out.append('\r')
                    '\'' -> out.append('\'')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    '@' -> out.append('@')
                    '?' -> out.append('?')
                    'u' -> {
                        if (i + 4 < raw.length) {
                            val hex = raw.substring(i + 1, i + 5)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                out.append(code.toChar())
                                i += 4
                            } else {
                                out.append('u')
                            }
                        } else {
                            out.append('u')
                        }
                    }
                    else -> out.append(escaped)
                }
                i += 1
                continue
            }
            if (c == '"') {
                if (!inQuotes && pendingSpace && hasWritten) {
                    out.append(' ')
                }
                pendingSpace = false
                inQuotes = !inQuotes
                hasWritten = true
                i += 1
                continue
            }
            if (!inQuotes && (c == ' ' || c == '\t' || c == '\n' || c == '\r')) {
                if (hasWritten) {
                    pendingSpace = true
                }
                i += 1
                continue
            }
            if (pendingSpace && hasWritten) {
                out.append(' ')
                pendingSpace = false
            }
            out.append(c)
            hasWritten = true
            i += 1
        }
        return out.toString()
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
