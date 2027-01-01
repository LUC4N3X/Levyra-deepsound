package com.luc4n3x.levyra.desktop.core.account

import com.luc4n3x.levyra.data.youtubemusic.YoutubeMusicAuth
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import java.io.Closeable
import java.io.IOException
import java.io.UncheckedIOException
import java.net.Proxy
import java.nio.file.DirectoryIteratorException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

private const val POLL_MS = 500L
private const val STARTUP_TIMEOUT_MS = 20_000L
private const val CALL_TIMEOUT_MS = 10_000L
private const val SIGNED_IN_TITLE = "YouTube Music"
private const val PROFILE_PREFIX = "levyra-sign-in"
private const val BROWSER_FILE = "levyra-browser"

private val signInLog = System.getLogger("Levyra.Account")

private val devToolsClient = OkHttpClient.Builder().proxy(Proxy.NO_PROXY).build()

internal suspend fun signInThroughWindow(executable: Path): String {
    val profile = Files.createTempDirectory(PROFILE_PREFIX)
    try {
        val window = launchBrowser(executable, profile, "--new-window", YoutubeMusicAuth.LOGIN_URL)
        try {
            while (window.isAlive && windowTitles(window).none { SIGNED_IN_TITLE in it }) delay(POLL_MS)
        } finally {
            withContext(NonCancellable) { closeWindow(window) }
        }
        val reader = launchBrowser(executable, profile, "--headless=new", "--remote-debugging-port=0")
        try {
            val cookies = DevTools(awaitDevToolsEndpoint(profile, reader)).use { devTools ->
                devToolsCookies(devTools.call("Storage.getCookies").getJSONArray("cookies"))
            }
            val header = youtubeCookieHeader(cookies, System.currentTimeMillis() / 1_000)
            if (!isSignedIn(header)) throw BrowserImportException(BrowserImportFailure.WindowClosed)
            return header
        } finally {
            withContext(NonCancellable) { stopBrowser(reader.toHandle()) }
        }
    } catch (error: BrowserImportException) {
        throw error
    } catch (error: IOException) {
        throw BrowserImportException(BrowserImportFailure.Unreadable)
    } finally {
        withContext(NonCancellable) { deleteProfile(profile) }
    }
}

private fun launchBrowser(executable: Path, profile: Path, vararg arguments: String): Process {
    val browser = ProcessBuilder(
        listOf(
            executable.toString(),
            "--user-data-dir=$profile",
            "--no-first-run",
            "--no-default-browser-check",
            "--disable-features=DeviceBoundSessions"
        ) + arguments
    ).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    try {
        Files.writeString(profile.resolve(BROWSER_FILE), "${browser.pid()}\n${browser.info().startInstant().orElse(null)}\n$executable")
    } catch (error: IOException) {
        stopBrowser(browser.toHandle())
        throw error
    }
    return browser
}

private fun browserWindows(browser: Process): List<WinDef.HWND> {
    val windows = mutableListOf<WinDef.HWND>()
    User32.INSTANCE.EnumWindows({ window, _ ->
        val owner = IntByReference()
        User32.INSTANCE.GetWindowThreadProcessId(window, owner)
        if (owner.value.toLong() == browser.pid() && User32.INSTANCE.IsWindowVisible(window)) windows += window
        true
    }, null)
    return windows
}

private fun windowTitles(browser: Process): List<String> = browserWindows(browser).map { window ->
    val title = CharArray(512)
    String(title, 0, User32.INSTANCE.GetWindowText(window, title, title.size))
}

private fun closeWindow(browser: Process) {
    browserWindows(browser).forEach { User32.INSTANCE.PostMessage(it, WinUser.WM_CLOSE, WinDef.WPARAM(0), WinDef.LPARAM(0)) }
    if (!browser.waitFor(10, TimeUnit.SECONDS)) stopBrowser(browser.toHandle())
}

private fun stopBrowser(browser: ProcessHandle) {
    browser.descendants().forEach(ProcessHandle::destroy)
    browser.destroy()
    if (browser.onExit().completeOnTimeout(null, 5, TimeUnit.SECONDS).join() == null) browser.destroyForcibly()
}

private fun stopAbandonedBrowser(profile: Path) {
    val record = profile.resolve(BROWSER_FILE)
    if (Files.notExists(record)) return
    val (pid, started, executable) = Files.readAllLines(record).takeIf { it.size == 3 } ?: return
    val browser = pid.toLongOrNull()?.let { ProcessHandle.of(it).orElse(null) } ?: return
    val info = browser.info()
    val sameProcess = info.startInstant().map { it.toString() == started }.orElse(false)
    if (sameProcess && info.command().orElse("").equals(executable, ignoreCase = true)) stopBrowser(browser)
}

private suspend fun awaitDevToolsEndpoint(profile: Path, browser: Process): String {
    val portFile = profile.resolve("DevToolsActivePort")
    return withTimeoutOrNull(STARTUP_TIMEOUT_MS) {
        while (browser.isAlive) {
            if (Files.isRegularFile(portFile)) devToolsEndpoint(Files.readString(portFile))?.let { return@withTimeoutOrNull it }
            delay(100)
        }
        null
    } ?: throw BrowserImportException(BrowserImportFailure.Unreadable)
}

suspend fun deleteAbandonedSignInProfiles() {
    val temp = Path.of(System.getProperty("java.io.tmpdir"))
    val abandoned = try {
        Files.newDirectoryStream(temp, "$PROFILE_PREFIX*").use { it.toList() }
    } catch (error: IOException) {
        signInLog.log(System.Logger.Level.WARNING, "Could not list abandoned sign-in profiles in $temp", error)
        return
    } catch (error: DirectoryIteratorException) {
        signInLog.log(System.Logger.Level.WARNING, "Could not list abandoned sign-in profiles in $temp", error.cause)
        return
    }
    abandoned.forEach { profile ->
        try {
            stopAbandonedBrowser(profile)
        } catch (error: IOException) {
            signInLog.log(System.Logger.Level.WARNING, "Could not read the browser of sign-in profile $profile", error)
        }
        deleteProfile(profile)
    }
}

private suspend fun deleteProfile(profile: Path) {
    var failure: IOException? = null
    repeat(10) {
        if (Files.notExists(profile)) return
        try {
            Files.walk(profile).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists) }
            return
        } catch (error: UncheckedIOException) {
            failure = error.cause
        } catch (error: IOException) {
            failure = error
        }
        delay(300)
    }
    signInLog.log(System.Logger.Level.WARNING, "Could not delete the sign-in profile $profile", failure)
}

internal fun devToolsEndpoint(activePortFile: String): String? {
    val lines = activePortFile.lines()
    val port = lines.firstOrNull()?.trim()?.toIntOrNull()?.takeIf { it in 1..65_535 } ?: return null
    val path = lines.getOrNull(1)?.trim()?.takeIf { it.startsWith("/devtools/browser/") } ?: return null
    return "ws://127.0.0.1:$port$path"
}

internal fun devToolsCookies(cookies: JSONArray): List<BrowserCookie> = (0 until cookies.length()).map { index ->
    val cookie = cookies.getJSONObject(index)
    BrowserCookie(
        cookie.getString("domain"),
        cookie.getString("name"),
        cookie.getString("value"),
        cookie.optString("path"),
        if (cookie.optBoolean("session")) 0L else cookie.optDouble("expires", 0.0).toLong()
    )
}

private class DevTools(endpoint: String) : WebSocketListener(), Closeable {
    private val replies = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private val ids = AtomicInteger()
    private val socket = devToolsClient.newWebSocket(Request.Builder().url(endpoint).build(), this)

    suspend fun call(method: String): JSONObject {
        val id = ids.incrementAndGet()
        val reply = CompletableDeferred<JSONObject>()
        replies[id] = reply
        try {
            if (!socket.send(JSONObject().put("id", id).put("method", method).toString())) throw IOException("DevTools connection closed")
            val message = withTimeoutOrNull(CALL_TIMEOUT_MS) { reply.await() } ?: throw IOException("$method timed out")
            message.optJSONObject("error")?.let { throw IOException("$method failed: ${it.optString("message")}") }
            return message.getJSONObject("result")
        } finally {
            replies.remove(id)
        }
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        val message = JSONObject(text)
        if (message.has("id")) replies[message.getInt("id")]?.complete(message)
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = failAll(IOException("DevTools connection failed", t))

    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = failAll(IOException("DevTools connection closed"))

    private fun failAll(error: IOException) = replies.values.forEach { it.completeExceptionally(error) }

    override fun close() {
        socket.cancel()
    }
}
