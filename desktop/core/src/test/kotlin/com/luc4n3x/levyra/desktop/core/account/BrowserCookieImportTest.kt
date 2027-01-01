package com.luc4n3x.levyra.desktop.core.account

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.sql.DriverManager
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BrowserCookieImportTest {
    private val home: Path = Files.createTempDirectory("levyra-home")
    private val now = System.currentTimeMillis() / 1_000

    @After
    fun tearDown() {
        Files.walk(home).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists) }
    }

    private fun linux() = BrowserCookieImport(home, { null }, windows = false, keyringPassword = { null })

    private fun firefoxProfile(rows: List<List<Any>>, containers: Boolean = true, root: Path = home.resolve(".mozilla/firefox")) {
        Files.createDirectories(root)
        Files.writeString(
            root.resolve("profiles.ini"),
            "[General]\nStartWithLastProfile=1\n\n[Profile0]\nName=default-release\nIsRelative=1\nPath=abc.default-release\n"
        )
        val directory = Files.createDirectories(root.resolve("abc.default-release"))
        DriverManager.getConnection("jdbc:sqlite:${directory.resolve("cookies.sqlite")}").use { connection ->
            val extra = if (containers) ", originAttributes TEXT" else ""
            connection.createStatement().use { it.execute("CREATE TABLE moz_cookies (host TEXT, name TEXT, value TEXT, path TEXT, expiry INTEGER$extra)") }
            rows.forEach { row ->
                val values = if (containers) row else row.take(5)
                val marks = values.joinToString(", ") { "?" }
                connection.prepareStatement("INSERT INTO moz_cookies VALUES ($marks)").use { statement ->
                    values.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                    statement.executeUpdate()
                }
            }
        }
    }

    @Test
    fun firefoxSignInBecomesACookieHeader() = runBlocking {
        firefoxProfile(listOf(
            listOf(".youtube.com", "SAPISID", "sap", "/", now + 3_600, ""),
            listOf(".youtube.com", "SID", "sid", "/", (now + 3_600) * 1_000, ""),
            listOf(".youtube.com", "OLD", "gone", "/", now - 10, ""),
            listOf(".youtube.com", "SID", "container", "/", now + 3_600, "^userContextId=2"),
            listOf("www.youtube.com", "PREF", "www-only", "/", now + 3_600, ""),
            listOf(".google.com", "NID", "google", "/", now + 3_600, "")
        ))
        val import = linux()
        val profile = import.profiles().single()
        assertEquals(BrowserKind.Firefox, profile.kind)
        assertEquals("default-release", profile.name)
        assertEquals("SAPISID=sap; SID=sid", import.cookieHeader(profile))
    }

    @Test
    fun signedOutFirefoxIsReported() = runBlocking {
        firefoxProfile(listOf(listOf(".youtube.com", "PREF", "f6=1", "/", now + 3_600, "")), containers = false)
        val import = linux()
        try {
            import.cookieHeader(import.profiles().single())
            fail("signed-out profile imported")
        } catch (error: BrowserImportException) {
            assertEquals(BrowserImportFailure.NotSignedIn, error.failure)
        }
    }

    @Test
    fun profilesIniKeepsRelativeAndAbsolutePaths() {
        val parsed = parseProfilesIni(
            listOf("[Install4F96]", "Default=x", "[Profile1]", "Name=Work", "IsRelative=0", "Path=/data/work", "[Profile0]", "Path=abc.default")
        )
        assertEquals(listOf(Triple("Work", false, "/data/work"), Triple("abc.default", true, "abc.default")), parsed)
    }

    @Test
    fun chromiumValuesDecryptForEveryKeyVersion() {
        assertEquals("plain", decryptChromium(chromiumEncrypt("v10", "peanuts", "plain".toByteArray()), ".youtube.com", 23) { null })
        val hashed = MessageDigest.getInstance("SHA-256").digest(".youtube.com".toByteArray()) + "hashed".toByteArray()
        assertEquals("hashed", decryptChromium(chromiumEncrypt("v10", "peanuts", hashed), ".youtube.com", 24) { null })
        assertEquals("keyring", decryptChromium(chromiumEncrypt("v11", "secret", "keyring".toByteArray()), ".youtube.com", 23) { "secret".toByteArray() })
        try {
            decryptChromium(chromiumEncrypt("v11", "secret", "keyring".toByteArray()), ".youtube.com", 23) { null }
            fail("v11 decrypted without its key")
        } catch (error: BrowserImportException) {
            assertEquals(BrowserImportFailure.KeyUnavailable, error.failure)
        }
    }

    @Test
    fun chromiumOnMacUsesTheKeychainPassword() {
        val sealed = chromiumEncrypt("v10", "keychain", "mac".toByteArray(), iterations = 1_003)
        assertEquals("mac", decryptChromium(sealed, ".youtube.com", 23, mac = true) { "keychain".toByteArray() })
        try {
            decryptChromium(sealed, ".youtube.com", 23, mac = true) { null }
            fail("decrypted without the Keychain password")
        } catch (error: BrowserImportException) {
            assertEquals(BrowserImportFailure.KeyUnavailable, error.failure)
        }
    }

    @Test
    fun macBrowsersAreFoundInApplicationSupport() = runBlocking {
        val support = home.resolve("Library/Application Support")
        Files.write(Files.createDirectories(support.resolve("Google/Chrome/Default")).resolve("Cookies"), byteArrayOf(0))
        firefoxProfile(listOf(listOf(".youtube.com", "SAPISID", "sap", "/", now + 3_600, "")), root = support.resolve("Firefox"))
        val import = BrowserCookieImport(home, { null }, windows = false, mac = true, keyringPassword = { null })
        val profiles = import.profiles()
        assertEquals(listOf(BrowserKind.Firefox, BrowserKind.Chrome), profiles.map { it.kind })
        assertEquals(listOf(BrowserProfileStatus.Ready, BrowserProfileStatus.Ready), profiles.map { it.status })
        assertEquals("SAPISID=sap", import.cookieHeader(profiles.first()))
    }

    @Test
    fun chromiumOnWindowsIsListedAsProtected() = runBlocking {
        val network = Files.createDirectories(home.resolve("AppData/Local/Google/Chrome/User Data/Default/Network"))
        Files.write(network.resolve("Cookies"), byteArrayOf(0))
        val import = BrowserCookieImport(home, { null }, windows = true, keyringPassword = { null })
        val chrome = import.profiles().single()
        assertEquals(BrowserKind.Chrome, chrome.kind)
        assertEquals(BrowserProfileStatus.ProtectedOnWindows, chrome.status)
    }

    @Test
    fun installedChromiumOnWindowsSignsInThroughItsOwnWindow() = runBlocking {
        val edge = Files.createDirectories(home.resolve("AppData/Local/Microsoft/Edge/Application")).resolve("msedge.exe")
        Files.write(edge, byteArrayOf(0))
        Files.write(Files.createDirectories(home.resolve("AppData/Local/Microsoft/Edge/User Data/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        Files.write(Files.createDirectories(home.resolve("AppData/Local/Google/Chrome/User Data/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        val profiles = BrowserCookieImport(home, { null }, windows = true, keyringPassword = { null }).profiles()
        assertEquals(listOf(BrowserKind.Edge, BrowserKind.Chrome), profiles.map { it.kind })
        assertEquals(listOf(BrowserProfileStatus.SignInWindow, BrowserProfileStatus.ProtectedOnWindows), profiles.map { it.status })
        assertEquals(edge, profiles.first().path)
    }

    @Test
    fun devToolsCookiesBecomeTheSameHeader() {
        val cookies = JSONArray(
            """[
                {"domain": ".youtube.com", "name": "SAPISID", "value": "sap", "path": "/", "expires": ${now + 3_600}.5, "session": false},
                {"domain": "music.youtube.com", "name": "PREF", "value": "music", "path": "/", "expires": -1, "session": true},
                {"domain": ".youtube.com", "name": "PREF", "value": "global", "path": "/", "expires": -1, "session": true},
                {"domain": ".youtube.com", "name": "OLD", "value": "gone", "path": "/", "expires": ${now - 10}, "session": false},
                {"domain": ".google.com", "name": "SID", "value": "google", "path": "/", "expires": -1, "session": true}
            ]"""
        )
        assertEquals("PREF=music; SAPISID=sap", youtubeCookieHeader(devToolsCookies(cookies), now))
    }

    @Test
    fun devToolsEndpointWaitsForTheWholePortFile() {
        assertEquals("ws://127.0.0.1:53121/devtools/browser/4b1c", devToolsEndpoint("53121\n/devtools/browser/4b1c\n"))
        assertNull(devToolsEndpoint("53121"))
        assertNull(devToolsEndpoint("0\n/devtools/browser/4b1c"))
        assertNull(devToolsEndpoint("53121\n/json/list"))
    }

    @Test
    fun abandonedProfileSweepStopsOnlyTheBrowserItStarted() = runBlocking {
        val java = ProcessHandle.current().info().command().get()
        val sleeper = home.resolve("Sleep.java")
        Files.writeString(sleeper, "class Sleep { public static void main(String[] a) throws Exception { Thread.sleep(60000); } }")
        val browser = ProcessBuilder(java, sleeper.toString()).start()
        try {
            val started = browser.info().startInstant().get()
            val reusedPid = Files.createTempDirectory(home, "levyra-sign-in")
            Files.writeString(reusedPid.resolve("levyra-browser"), "${browser.pid()}\n${started.minusSeconds(1)}\n$java")
            deleteAbandonedSignInProfiles(home)
            assertTrue(browser.isAlive)
            assertFalse(Files.exists(reusedPid))

            val abandoned = Files.createTempDirectory(home, "levyra-sign-in")
            Files.writeString(abandoned.resolve("levyra-browser"), "${browser.pid()}\n$started\n$java")
            deleteAbandonedSignInProfiles(home)
            assertTrue(browser.waitFor(5, TimeUnit.SECONDS))
            assertFalse(Files.exists(abandoned))
        } finally {
            browser.destroyForcibly()
        }
    }

    @Test
    fun chromiumInsideFlatpakReadsTheHostConfigDirectory() = runBlocking {
        val hostConfig = Files.createDirectories(home.resolve("host-config"))
        Files.write(Files.createDirectories(hostConfig.resolve("google-chrome/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        val sandboxConfig = Files.createDirectories(home.resolve(".var/app/io.github.LUC4N3X.Levyra/config"))
        Files.write(Files.createDirectories(sandboxConfig.resolve("chromium/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        val environment = mapOf(
            "FLATPAK_ID" to "io.github.LUC4N3X.Levyra",
            "HOST_XDG_CONFIG_HOME" to hostConfig.toString(),
            "XDG_CONFIG_HOME" to sandboxConfig.toString()
        )
        val chrome = BrowserCookieImport(home, environment::get, windows = false, keyringPassword = { null }).profiles().single()
        assertEquals(BrowserKind.Chrome, chrome.kind)
        assertEquals(BrowserProfileStatus.Ready, chrome.status)
    }

    @Test
    fun chromiumInsideFlatpakFallsBackToTheHostDotConfig() = runBlocking {
        Files.write(Files.createDirectories(home.resolve(".config/google-chrome/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        val sandboxConfig = Files.createDirectories(home.resolve(".var/app/io.github.LUC4N3X.Levyra/config"))
        Files.write(Files.createDirectories(sandboxConfig.resolve("chromium/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        val environment = mapOf("FLATPAK_ID" to "io.github.LUC4N3X.Levyra", "XDG_CONFIG_HOME" to sandboxConfig.toString())
        val chrome = BrowserCookieImport(home, environment::get, windows = false, keyringPassword = { null }).profiles().single()
        assertEquals(BrowserKind.Chrome, chrome.kind)
    }

    @Test
    fun chromiumInstalledAsFlatpakIsFound() = runBlocking {
        Files.write(Files.createDirectories(home.resolve(".var/app/com.brave.Browser/config/BraveSoftware/Brave-Browser/Default/Network")).resolve("Cookies"), byteArrayOf(0))
        val brave = BrowserCookieImport(home, emptyMap<String, String>()::get, windows = false, keyringPassword = { null }).profiles().single()
        assertEquals(BrowserKind.Brave, brave.kind)
    }

    @Test
    fun cookieHeaderPrefersTheMusicHostAndDropsUnsafeValues() {
        val header = youtubeCookieHeader(listOf(
            BrowserCookie(".youtube.com", "PREF", "global", "/", 0),
            BrowserCookie("music.youtube.com", "PREF", "music", "/", 0),
            BrowserCookie(".youtube.com", "BAD", "a;b", "/", 0),
            BrowserCookie(".youtube.com", "DEEP", "x", "/watch", 0)
        ), now)
        assertEquals("PREF=music", header)
        assertEquals(0L, chromiumExpiry(0))
        assertEquals(1_700_000_000L, chromiumExpiry((1_700_000_000L + 11_644_473_600L) * 1_000_000L))
    }

    private fun chromiumEncrypt(prefix: String, password: String, plain: ByteArray, iterations: Int = 1): ByteArray {
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(password.toCharArray(), "saltysalt".toByteArray(), iterations, 128)).encoded
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ByteArray(16) { ' '.code.toByte() }))
        return prefix.toByteArray() + cipher.doFinal(plain)
    }
}
