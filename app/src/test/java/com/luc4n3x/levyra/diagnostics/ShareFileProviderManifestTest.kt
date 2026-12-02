package com.luc4n3x.levyra.diagnostics

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareFileProviderManifestTest {
    @Test fun everyProviderHasItsOwnComponentClassSoShareUrisResolveToTheShareProvider() {
        val manifest = sequenceOf(Path.of("app/src/main/AndroidManifest.xml"), Path.of("src/main/AndroidManifest.xml"))
            .first(Files::isRegularFile).let(Files::readString)
        val providers = Regex("""<provider\b(.*?)>""", RegexOption.DOT_MATCHES_ALL).findAll(manifest).map { match ->
            val attributes = match.groupValues[1]
            fun attribute(name: String) = Regex("""android:$name="([^"]+)"""").find(attributes)!!.groupValues[1]
            attribute("authorities") to attribute("name")
        }.toList()
        val names = providers.map { it.second }
        assertEquals(names.distinct(), names)
        assertEquals(".diagnostics.ShareFileProvider", providers.single { it.first == "\${applicationId}.share-files" }.second)
    }
}
