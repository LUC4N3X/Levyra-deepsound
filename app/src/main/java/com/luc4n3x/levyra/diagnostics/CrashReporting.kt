package com.luc4n3x.levyra.diagnostics

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.DeadSystemException
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import androidx.media3.common.util.UnstableApi
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.player.PlaybackDiagnosticHistory
import com.luc4n3x.levyra.player.redactDiagnosticText
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.exitProcess

@UnstableApi
internal object CrashReporting {
    @Volatile private var installed = false
    @Volatile private var currentContext = CrashContext(
        screen = "Application startup", presentation = CrashPresentation(language = java.util.Locale.getDefault().toLanguageTag())
    )
    val presentation: CrashPresentation get() = currentContext.presentation
    private val reportScreens = AtomicInteger()
    private val sequence = AtomicInteger(Process.myPid())
    private val memoryTimeline = MemoryTimeline(capacity = 30, intervalMs = 60_000L, clock = SystemClock::elapsedRealtime)
    private val trail = CrashTrail(capacity = 24, memory = ::sampleMemory, clock = SystemClock::elapsedRealtime)
    private val activities = mutableListOf<WeakReference<Activity>>()
    @Volatile private var appContext: Context? = null
    @Volatile private var environment: CrashEnvironment? = null
    private val sessionWritePending = AtomicBoolean()
    private val sessionWriter by lazy {
        Executors.newSingleThreadExecutor { task -> Thread(task, "levyra-crash-session").apply { isDaemon = true } }
    }

    fun store(context: Context): CrashReportStore = CrashReportStore(File(context.filesDir, "crash-reports"))

    fun isDiagnosticsProcess(context: Context): Boolean {
        val name = if (Build.VERSION.SDK_INT >= 28) {
            android.app.Application.getProcessName()
        } else {
            context.getSystemService(android.app.ActivityManager::class.java).runningAppProcesses
                ?.firstOrNull { it.pid == Process.myPid() }?.processName
        }
        return name == "${context.packageName}:diagnostics"
    }

    @Synchronized
    fun install(context: Context) {
        if (installed) return
        appContext = context.applicationContext
        val storage = store(context)
        val environment = CrashEnvironment(
            version = BuildConfig.VERSION_NAME,
            build = "${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TYPE}",
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL
        )
        this.environment = environment
        val handler = FatalCrashHandler(
            previous = Thread.getDefaultUncaughtExceptionHandler(),
            capture = { thread, error ->
                if (!error.isSystemServerDeath() &&
                    !(reportScreens.get() > 0 && thread === android.os.Looper.getMainLooper().thread)
                ) {
                    val now = System.currentTimeMillis()
                    storage.save(createCrashReport(
                        id = "$now-${sequence.incrementAndGet()}",
                        timestampMs = now,
                        thread = thread,
                        error = error,
                        environment = environment,
                        context = currentContext.copy(
                            playback = PlaybackDiagnosticHistory.snapshot(),
                            trail = trail.format(),
                            runtime = runtimeSnapshot()
                        ),
                        redact = ::redactDiagnosticText
                    ))
                }
            },
            terminate = {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        )
        Thread.setDefaultUncaughtExceptionHandler(handler)
        installed = true
    }

    fun captureSystemExits(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val environment = environment ?: return
        val directory = File(context.filesDir, "crash-reports")
        val marker = File(directory, "system-exit-seen")
        val seen = runCatching { marker.readText().trim().toLong() }.getOrNull()
        val exits = runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, 16)
                .filter { it.processName == context.packageName }
        }.getOrNull().orEmpty()
        val newest = exits.maxOfOrNull { it.timestamp } ?: return
        val since = seen ?: (System.currentTimeMillis() - FIRST_EXIT_SCAN_WINDOW_MS)
        val exit = exits
            .filter { it.timestamp > since && it.reason in reportedExitReasons }
            .maxByOrNull { it.timestamp }
        val acknowledge = {
            directory.mkdirs()
            marker.writeText(newest.toString())
        }
        if (exit == null) {
            acknowledge()
            return
        }
        val anr = exit.reason == ApplicationExitInfo.REASON_ANR
        val trace = when {
            anr -> runCatching { exit.traceInputStream?.use { it.readLimited(MAX_EXIT_TRACE_BYTES).toString(Charsets.UTF_8) } }
                .getOrNull().orEmpty()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> runCatching {
                exit.traceInputStream?.use { formatNativeTombstone(it.readLimited(MAX_TOMBSTONE_BYTES)) }
            }.getOrNull().orEmpty()
            else -> ""
        }
        store(context).save(
            createSystemExitReport(
                id = "${exit.timestamp}-${sequence.incrementAndGet()}",
                timestampMs = exit.timestamp,
                kind = if (anr) "ANR" else "NativeCrash",
                description = exit.description,
                trace = trace,
                environment = environment,
                context = sessionContext(context, exit),
                redact = ::redactDiagnosticText
            )
        )
        acknowledge()
    }

    fun updateContext(screen: String, skin: String, presentation: CrashPresentation? = null) {
        val previous = currentContext
        if (previous.screen != screen) trail.record("screen ${previous.screen} -> $screen")
        if (previous.skin != skin && previous.skin != CrashContext().skin) trail.record("skin ${previous.skin} -> $skin")
        currentContext = CrashContext(screen, skin, presentation = presentation ?: previous.presentation)
        persistSession()
    }

    fun record(event: String) {
        trail.record(event)
        persistSession()
    }

    private fun sessionDirectory(context: Context) = File(context.filesDir, "crash-reports/sessions")

    private fun persistSession() {
        val context = appContext ?: return
        if (!sessionWritePending.compareAndSet(false, true)) return
        runCatching {
            sessionWriter.execute {
                sessionWritePending.set(false)
                val snapshot = currentContext
                runCatching {
                    CrashSession.write(
                        sessionDirectory(context),
                        Process.myPid(),
                        CrashSession(
                            System.currentTimeMillis(),
                            snapshot.screen,
                            snapshot.skin,
                            trail.format() + memoryTimeline.format()?.let { "\nmemory_timeline:\n$it" }.orEmpty(),
                            PlaybackDiagnosticHistory.snapshot()
                        )
                    )
                }
            }
        }.onFailure { sessionWritePending.set(false) }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun sessionContext(context: Context, exit: ApplicationExitInfo): CrashContext {
        val runtime = "configuration: ${describe(context.resources.configuration)}\n" +
            "memory: ${formatExitMemory(exit.pss, exit.rss)}"
        return CrashSession.readFor(sessionDirectory(context), exit.pid, exit.timestamp)
            ?.toContext(exit.timestamp, currentContext.presentation, runtime)
            ?: CrashContext(presentation = currentContext.presentation, runtime = runtime)
    }

    fun recordActivityCreated(activity: Activity, restored: Boolean) {
        synchronized(activities) {
            activities.removeAll { it.get() == null }
            activities += WeakReference(activity)
        }
        record(if (restored) "activity recreated from saved state" else "activity created")
    }

    private fun sampleMemory(): String? = runCatching {
        val runtime = Runtime.getRuntime()
        formatMemorySample(runtime.totalMemory() - runtime.freeMemory(), Debug.getNativeHeapAllocatedSize())
    }.getOrNull()?.also(memoryTimeline::offer)

    fun describe(configuration: Configuration): String {
        val orientation = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
        val night = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        return "font_scale ${configuration.fontScale}, ${configuration.screenWidthDp}x${configuration.screenHeightDp}dp, " +
            "sw${configuration.smallestScreenWidthDp}dp, $orientation, ${if (night) "dark" else "light"}, " +
            "locale ${configuration.locales[0].toLanguageTag()}"
    }

    private fun runtimeSnapshot(): String = buildString {
        appendLine("process_uptime: ${formatCrashAge(SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())}")
        val context = appContext ?: return@buildString
        appendLine("configuration: ${describe(context.resources.configuration)}")
        memorySnapshot(context)?.let { appendLine("memory: $it") }
        memoryOwners(context)?.let { appendLine("memory_owners: $it") }
        memoryTimeline.format()?.let { appendLine("memory_timeline:\n$it") }
        previousProcessExit(context)?.let { appendLine("previous_process_exit: $it") }
    }.trimEnd()

    private fun memorySnapshot(context: Context): String? = runCatching {
        val runtime = Runtime.getRuntime()
        val manager = context.getSystemService(ActivityManager::class.java)
        val device = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
        formatMemorySnapshot(
            javaUsedBytes = runtime.totalMemory() - runtime.freeMemory(),
            javaMaxBytes = runtime.maxMemory(),
            nativeBytes = android.os.Debug.getNativeHeapAllocatedSize(),
            deviceAvailBytes = device.availMem,
            deviceTotalBytes = device.totalMem,
            deviceLow = device.lowMemory,
            memoryClassMb = manager.memoryClass,
            lowRamDevice = manager.isLowRamDevice
        )
    }.getOrNull()

    private fun memoryOwners(context: Context): String? = runCatching {
        val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        val pss = pssSummaryStats.mapNotNull { (key, label) ->
            info.getMemoryStat(key)?.toLongOrNull()?.let { label to it }
        }
        val imageCache = runCatching { coil3.SingletonImageLoader.get(context).memoryCache }.getOrNull()
        val tracked = synchronized(activities) { activities.mapNotNull { it.get() } }
        formatMemoryOwners(
            MemoryOwners(
                pssKb = pss,
                threads = File("/proc/self/task").list()?.size,
                imageCacheBytes = imageCache?.size,
                imageCacheMaxBytes = imageCache?.maxSize,
                liveActivities = tracked.count { !it.isDestroyed },
                destroyedActivities = tracked.count { it.isDestroyed }
            )
        )
    }.getOrNull()

    private fun previousProcessExit(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val currentProcess = android.app.Application.getProcessName()
        val exit = runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, 8)
                .firstOrNull { it.processName == currentProcess }
        }.getOrNull() ?: return null
        val reason = exitReasonNames[exit.reason] ?: "reason ${exit.reason}"
        return "$reason in ${exit.processName}, ${formatCrashAge(System.currentTimeMillis() - exit.timestamp)} ago"
    }

    private val pssSummaryStats = listOf(
        "summary.java-heap" to "java",
        "summary.native-heap" to "native",
        "summary.graphics" to "graphics",
        "summary.code" to "code",
        "summary.stack" to "stack",
        "summary.private-other" to "other",
        "summary.total-pss" to "total"
    )

    private const val FIRST_EXIT_SCAN_WINDOW_MS = 3L * 24L * 60L * 60L * 1000L
    private const val MAX_EXIT_TRACE_BYTES = 262_144
    private val reportedExitReasons = setOf(ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_CRASH_NATIVE)

    private val exitReasonNames = mapOf(
        0 to "UNKNOWN", 1 to "EXIT_SELF", 2 to "SIGNALED", 3 to "LOW_MEMORY", 4 to "CRASH", 5 to "CRASH_NATIVE",
        6 to "ANR", 7 to "INITIALIZATION_FAILURE", 8 to "PERMISSION_CHANGE", 9 to "EXCESSIVE_RESOURCE_USAGE",
        10 to "USER_REQUESTED", 11 to "USER_STOPPED", 12 to "DEPENDENCY_DIED", 13 to "OTHER", 14 to "FREEZER",
        15 to "PACKAGE_STATE_CHANGE", 16 to "PACKAGE_UPDATED"
    )

    fun reportScreenOpened() { reportScreens.incrementAndGet() }
    fun reportScreenClosed() { reportScreens.decrementAndGet() }
}

internal fun Throwable.isSystemServerDeath(): Boolean =
    generateSequence(this) { it.cause }
        .take(MAX_CAUSE_DEPTH)
        .any { it is DeadSystemException }

private const val MAX_CAUSE_DEPTH = 16

private fun java.io.InputStream.readLimited(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8_192)
    var total = 0
    while (total < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - total))
        if (read < 0) break
        out.write(buffer, 0, read)
        total += read
    }
    return out.toByteArray()
}
