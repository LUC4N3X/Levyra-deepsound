package com.luc4n3x.levyra.diagnostics

import com.luc4n3x.levyra.player.redactDiagnosticText
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashReportingTest {
    @get:Rule val temporary = TemporaryFolder()
    private val environment = CrashEnvironment("3.0.7-debug", "3000700, debug", "9", 28, "Example", "Phone")

    private fun report(id: String = "1700000000000-1", error: Throwable = IllegalStateException("failure")) =
        createCrashReport(id, 1_700_000_000_000, Thread("test-worker"), error, environment,
            CrashContext("Player", "Default", "state=READY"), ::redactDiagnosticText)

    @Test fun systemExitReportCarriesTheAndroidTraceAndIsStoredLikeACrash() {
        val trace = "----- pid 123 at 2026-11-30 -----\n\"main\" prio=5 tid=1 Blocked\n  at com.luc4n3x.Example.run(Example.kt:1)\n"
        val exit = createSystemExitReport("1700000000000-7", 1_700_000_000_000, "ANR", "user request after error: Input dispatching timed out",
            trace, environment, CrashContext(), ::redactDiagnosticText)
        assertTrue(exit.title.startsWith("[Crash] ANR on Android 9"))
        assertTrue(exit.body.contains("Android recorded that Levyra stopped: ANR (user request after error: Input dispatching timed out)."))
        assertTrue(exit.body.contains("\"main\" prio=5 tid=1 Blocked"))
        assertTrue(exit.body.contains("Source: Android process exit record"))
        val storage = CrashReportStore(temporary.newFolder())
        storage.save(exit)
        assertEquals(exit, storage.claimPending())
    }

    @Test fun systemExitReportWithoutTraceSaysSoAndJavaCrashTextIsUnchanged() {
        val exit = createSystemExitReport("1700000000000-8", 1_700_000_000_000, "NativeCrash", null, "", environment,
            CrashContext(), ::redactDiagnosticText)
        assertTrue(exit.body.contains("Android did not keep a trace for this exit."))
        val crash = report()
        assertTrue(crash.body.contains("Levyra closed unexpectedly because of an uncaught IllegalStateException."))
        assertTrue(crash.body.contains("Thread: test-worker (id="))
        assertTrue(crash.body.contains("ANRs and native crashes are rebuilt from the Android exit record on the next launch; system kills are not captured."))
    }

    @Test fun reportSurvivesAStoreRestartAndIsOnlyOfferedOnce() {
        val directory = temporary.newFolder()
        val expected = report()
        CrashReportStore(directory).save(expected)
        val restarted = CrashReportStore(directory)
        assertEquals(expected, restarted.claimPending())
        assertNull(restarted.claimPending())
        assertEquals(listOf(expected), restarted.reports())
    }

    @Test fun retentionIsBoundedAndReportsCanBeDeleted() {
        val directory = temporary.newFolder()
        val storage = CrashReportStore(directory)
        repeat(9) { storage.save(report("${1_700_000_000_000 + it}-1")) }
        assertEquals(5, storage.reports().size)
        assertEquals("1700000000008-1", storage.reports().first().id)
        assertTrue(storage.delete(storage.reports().first().id))
        assertEquals(4, storage.reports().size)
        assertNull(storage.claimPending())
    }

    @Test fun malformedOrUntrustedReportIdsCannotEscapeTheStore() {
        val directory = temporary.newFolder()
        val storage = CrashReportStore(directory)
        assertNull(storage.read("../../private"))
        assertFalse(storage.delete("../private"))
        File(directory, "pending").writeText("../../private")
        assertNull(storage.claimPending())
        assertFalse(File(directory, "pending").exists())
        File(directory, "1700000000000-2.txt").writeText("invalid")
        assertTrue(storage.reports().isEmpty())
    }

    @Test fun stackTraceKeepsCausesSuppressedErrorsAndCircularReferences() {
        val first = IllegalStateException("outer")
        val second = IllegalArgumentException("inner", first)
        first.initCause(second)
        first.addSuppressed(UnsupportedOperationException("suppressed"))
        val body = report(error = first).body
        assertTrue(body.contains("Caused by: java.lang.IllegalArgumentException"))
        assertTrue(body.contains("Suppressed: java.lang.UnsupportedOperationException"))
        assertTrue(body.contains("CIRCULAR REFERENCE"))
        assertTrue(body.contains("CrashReportingTest"))
        assertTrue(body.contains("test-worker"))
        assertTrue(body.contains("API 28"))
    }

    @Test fun sensitiveTextIsRemovedWithoutFlatteningStackFrames() {
        val value = """
            Authorization: Bearer secret-bearer
            Cookie: user=alice; token=test-cookie; arbitrary_name=private-cookie-value
            {"access_token":"quoted secret with spaces"}
            failed https://example.test/private?password=example-url
            /storage/emulated/0/Music/private-song.mp3
            C:\Users\Alice\private.txt
            alice@example.test 192.168.1.20
            eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.signature
                at com.example.Player.next(Player.kt:42)
        """.trimIndent()
        val safe = redactDiagnosticText(value)
        listOf("secret-bearer", "test-cookie", "private-cookie-value", "quoted secret", "example-url", "private-song", "Alice", "alice@example", "192.168.1.20", "eyJhbGci").forEach {
            assertFalse("Sensitive data survived: $it", safe.contains(it))
        }
        assertTrue(safe.contains("at com.example.Player.next(Player.kt:42)"))
        assertTrue(safe.contains('\n'))
    }

    @Test fun githubDraftPrefillsTheStandardBodyWithCompleteLogsAndWarning() {
        val error = IllegalStateException("failure").apply {
            stackTrace = arrayOf(StackTraceElement("CrashReportingTest", "next", "Player.kt", 42))
        }
        val draft = crashIssueDraft(report(error = error))
        assertFalse(draft.needsPaste)
        val uri = URI(draft.url)
        assertEquals("github.com", uri.host)
        assertEquals("/LUC4N3X/Levyra-deepsound/issues/new", uri.path)
        val fields = uri.rawQuery.split('&').associate {
            val pair = it.split('=', limit = 2)
            pair[0] to URLDecoder.decode(pair[1], "UTF-8")
        }
        assertEquals("", fields["template"])
        assertTrue(fields["title"]!!.startsWith("[Crash] IllegalStateException on Android 9"))
        assertTrue(fields["body"]!!.contains("CrashReportingTest"))
        assertTrue(fields["body"]!!.contains("DO NOT DELETE THESE LOGS"))
        assertTrue(fields["body"]!!.contains("## Steps to reproduce"))
        assertEquals(draft.clipboard, fields["body"])
        assertFalse(fields.containsKey("logs"))
        assertFalse(fields.containsKey("preflight"))
        assertFalse(fields.containsKey("labels"))
    }

    @Test fun largeReportFallsBackToClipboardWithoutLosingTheTrace() {
        val original = report().copy(body = report().body + "\n" + "frame\n".repeat(5_000))
        val draft = crashIssueDraft(original)
        assertTrue(draft.needsPaste)
        assertTrue(draft.clipboard.endsWith(original.body))
        assertTrue(draft.url.length <= 6_000)
        val decoded = URLDecoder.decode(draft.url, "UTF-8")
        assertTrue(decoded.contains("complete copied report"))
        assertTrue(decoded.contains("IllegalStateException"))
        assertTrue(decoded.contains("DO NOT DELETE"))
    }

    @Test fun italianReportKeepsWarningAndUnicodeDiagnosticsInBoundedDraft() {
        val original = report().copy(
            body = "## Logs or error details\nIllegalStateException: inizio\n" + "音楽 🎵\n".repeat(5_000) + "Caused by: fine",
            presentation = CrashPresentation(language = "it")
        )
        val draft = crashIssueDraft(original)
        val decoded = URLDecoder.decode(URI(draft.url).rawQuery.substringAfter("&body="), "UTF-8")
        assertTrue(draft.needsPaste)
        assertTrue(draft.url.length <= 6_000)
        assertTrue(decoded.contains("NON CANCELLARLI"))
        assertTrue(decoded.contains("IllegalStateException: inizio"))
        assertTrue(decoded.contains("Caused by: fine"))
        assertFalse(decoded.contains('?'))
        assertTrue(draft.clipboard.endsWith(original.body))

        for (sample in listOf("🎵".repeat(1_000), "a" + "🎵".repeat(1_000), "🎵".repeat(1_000) + "a")) {
            val emojiDraft = crashIssueDraft(original.copy(body = "## Logs or error details\n$sample"))
            val emojiDecoded = URLDecoder.decode(URI(emojiDraft.url).rawQuery.substringAfter("&body="), "UTF-8")
            assertTrue(emojiDraft.needsPaste)
            assertTrue(emojiDraft.url.length <= 6_000)
            assertFalse(emojiDecoded.contains('?'))
            val marker = "\n[... truncated; full report copied ...]\n"
            assertTrue(emojiDecoded.contains(marker))
            val head = emojiDecoded.substringAfter("## Logs or error details\n````text\n").substringBefore(marker)
            val tail = emojiDecoded.substringAfter(marker).substringBefore("\n````\n")
            assertFalse(head.lastOrNull()?.isHighSurrogate() == true)
            assertFalse(tail.firstOrNull()?.isLowSurrogate() == true)
        }
    }

    @Test fun captureFailuresStillDelegateAndTerminate() {
        val calls = mutableListOf<String>()
        val handler = FatalCrashHandler(
            Thread.UncaughtExceptionHandler { _, _ -> calls += "previous" },
            capture = { _, _ -> calls += "save"; throw IllegalStateException("disk unavailable") },
            terminate = { calls += "terminate" }
        )
        handler.uncaughtException(Thread.currentThread(), IllegalStateException("fatal"))
        assertEquals(listOf("save", "previous", "terminate"), calls)
    }

    @Test fun systemServerDeathIsRecognisedThroughTheCauseChain() {
        val deadSystem = org.mockito.Mockito.mock(android.os.DeadSystemException::class.java)
        val serviceStart = RuntimeException("Unable to start service", RuntimeException("DeadSystemRuntimeException", deadSystem))
        assertTrue(serviceStart.isSystemServerDeath())
        assertFalse(RuntimeException("Unable to start service", IllegalStateException("fatal")).isSystemServerDeath())
        assertFalse(IllegalStateException("fatal").isSystemServerDeath())
    }

    @Test fun r8MapIdIsPrintedOnceAndFramesKeepRetraceableSourceFiles() {
        val mapId = "874b289e0104d571b1715c3a38366ba1a7ca9e64762cc653717d4d16b3d14fb5"
        val error = ClassCastException("pua cannot be cast to java.lang.String").apply {
            stackTrace = arrayOf(
                StackTraceElement("s8f", "s0", "r8-map-id-$mapId", 37),
                StackTraceElement("yt1", "h", "r8-map-id-$mapId", 81),
                StackTraceElement("android.view.Choreographer", "doFrame", "Choreographer.java", 1383)
            )
        }
        val body = report(error = error).body
        assertEquals(1, Regex(mapId).findAll(body).count())
        assertTrue(body.contains("R8 map id: $mapId"))
        assertTrue(body.contains("at s8f.s0(SourceFile:37)"))
        assertTrue(body.contains("at yt1.h(SourceFile:81)"))
        assertTrue(body.contains("at android.view.Choreographer.doFrame(Choreographer.java:1383)"))
    }

    @Test fun wrappedReleaseCrashPrintsTheMapIdOnce() {
        val mapId = "874b289e0104d571b1715c3a38366ba1a7ca9e64762cc653717d4d16b3d14fb5"
        val root = IllegalArgumentException("recycled").apply {
            stackTrace = arrayOf(StackTraceElement("c5", "b", "r8-map-id-$mapId", 49))
        }
        val error = RuntimeException("wrapper", root).apply {
            stackTrace = arrayOf(StackTraceElement("ct4", "run", "r8-map-id-$mapId", 178))
        }
        val body = report(error = error).body
        assertEquals(1, Regex(mapId).findAll(body).count())
        assertTrue(body.contains("Root cause: java.lang.IllegalArgumentException: recycled at c5.b(SourceFile:49)"))
    }

    @Test fun exitMemoryUsesOnlyTheExitRecord() {
        assertEquals("PSS 600 MB, RSS 854 MB at exit (heap breakdown and device memory not recorded)", formatExitMemory(614_400, 874_708))
        assertEquals("PSS not recorded, RSS not recorded at exit (heap breakdown and device memory not recorded)", formatExitMemory(0, 0))
    }

    @Test fun traceWithoutMapIdIsLeftUntouched() {
        val body = report().body
        assertFalse(body.contains("R8 map id:"))
        assertEquals("plain", compactR8MapId("plain").text)
    }

    @Test fun trailKeepsTheNewestEventsWithRelativeAges() {
        var now = 0L
        val trail = CrashTrail(capacity = 3) { now }
        assertEquals("None recorded", trail.format())
        listOf("screen Home -> Library", "app background", "activity recreated from saved state", "app foreground")
            .forEach { event -> trail.record(event); now += 15_000 }
        now += 3_600_000
        assertEquals(
            "-1h0m app background\n-1h0m activity recreated from saved state\n-1h0m app foreground",
            trail.format()
        )
        assertEquals("42s", formatCrashAge(42_999))
        assertEquals("2m5s", formatCrashAge(125_000))
    }

    @Test fun trailCollapsesRepeatedEventsAndKeepsTheLatestMemory() {
        var now = 0L
        var java = 100
        val trail = CrashTrail(capacity = 3, memory = { "java $java MB" }) { now }
        trail.record("screen Home -> Player")
        repeat(7) { trail.record("playback service start no action, ongoing=true"); java += 10; now += 100 }
        now += 2_000
        trail.record("screen Player -> Lyrics over Player")
        assertEquals(
            "-2s screen Home -> Player [java 100 MB]\n" +
                "-2s playback service start no action, ongoing=true (x7) [java 160 MB]\n" +
                "-0s screen Player -> Lyrics over Player [java 170 MB]",
            trail.format()
        )
    }

    @Test fun memoryTimelineKeepsTheSessionBaselineAndOneSamplePerInterval() {
        var now = 0L
        val timeline = MemoryTimeline(capacity = 3, intervalMs = 60_000) { now }
        assertNull(timeline.format())
        listOf(40, 41, 90, 150, 240).forEach { java ->
            timeline.offer("java $java MB")
            now += if (java == 40) 30_000 else 60_000
        }
        assertEquals("  -4m30s java 40 MB\n  -2m0s java 150 MB\n  -1m0s java 240 MB", timeline.format())
    }

    @Test fun memoryOwnersNameWhatHoldsMemory() {
        assertEquals(
            "pss java 254 MB, native 991 MB, graphics 40 MB; threads 143; image cache 120/256 MB; " +
                "main activity 1 live, 2 destroyed still referenced",
            formatMemoryOwners(
                MemoryOwners(
                    pssKb = listOf("java" to 260_096L, "native" to 1_014_784L, "graphics" to 40_960L),
                    threads = 143,
                    imageCacheBytes = 120L * 1024 * 1024,
                    imageCacheMaxBytes = 256L * 1024 * 1024,
                    liveActivities = 1,
                    destroyedActivities = 2
                )
            )
        )
        assertEquals(
            "main activity 0 live, 0 destroyed still referenced",
            formatMemoryOwners(MemoryOwners(emptyList(), null, null, null, 0, 0))
        )
        assertEquals("java 254 MB, native 991 MB", formatMemorySample(254L * 1024 * 1024, 991L * 1024 * 1024))
    }

    @Test fun wrappedCrashNamesTheRootCauseBeforeTheTrace() {
        val root = IllegalArgumentException("cannot use a recycled source in createBitmap")
        val body = report(error = RuntimeException("artwork failed", IllegalStateException("decode", root))).body
        val line = "Root cause: java.lang.IllegalArgumentException: cannot use a recycled source in createBitmap at "
        assertTrue(body.contains("Thread: test-worker (id="))
        assertTrue(body.contains(line))
        assertTrue(body.indexOf(line) < body.indexOf("````text"))
        assertFalse(report().body.contains("Root cause:"))
    }

    @Test fun memorySnapshotReportsHeapsAndDevicePressure() {
        val mb = 1024L * 1024L
        assertEquals(
            "java heap 250/256 MB, native heap 80 MB, device available 120/3800 MB (low), memory class 256 MB, low-RAM device",
            formatMemorySnapshot(250 * mb, 256 * mb, 80 * mb, 120 * mb, 3800 * mb, true, 256, true)
        )
        assertEquals(
            "java heap 10/512 MB, native heap 5 MB, device available 2000/8000 MB, memory class 256 MB",
            formatMemorySnapshot(10 * mb, 512 * mb, 5 * mb, 2000 * mb, 8000 * mb, false, 256, false)
        )
    }

    @Test fun reportCarriesRecentActivityAndRuntimeContext() {
        val body = createCrashReport("1700000000000-1", 1_700_000_000_000, Thread("main"), IllegalStateException("failure"),
            environment, CrashContext("Settings over Library", "Default", "state=READY", trail = "-3s screen Home -> Library",
                runtime = "process_uptime: 4m2s"), ::redactDiagnosticText).body
        assertTrue(body.contains("Last screen: Settings over Library"))
        assertTrue(body.contains("Recent activity:\n-3s screen Home -> Library"))
        assertTrue(body.contains("Runtime:\nprocess_uptime: 4m2s"))
        assertTrue(body.indexOf("Recent activity:") < body.indexOf("state=READY"))
    }

    @Test fun concurrentFatalErrorsOnlyPersistOneReportBeforeTermination() {
        val saved = AtomicInteger()
        val finished = CountDownLatch(1)
        val writing = CountDownLatch(1)
        val release = CountDownLatch(1)
        val earlyTerminations = AtomicInteger()
        val handler = FatalCrashHandler(null, { _, _ ->
            writing.countDown()
            assertTrue(release.await(1, TimeUnit.SECONDS))
            saved.incrementAndGet()
            finished.countDown()
        }, { if (finished.count > 0) earlyTerminations.incrementAndGet() })
        val first = Thread { handler.uncaughtException(Thread.currentThread(), Error("first")) }
        first.start()
        assertTrue(writing.await(1, TimeUnit.SECONDS))
        val second = Thread { handler.uncaughtException(Thread.currentThread(), Error("second")) }
        second.start()
        release.countDown()
        first.join(2_000)
        second.join(2_000)
        assertEquals(1, saved.get())
        assertEquals(0, earlyTerminations.get())
    }

    private val anrTrace = buildString {
        appendLine("Subject: executing service com.luc4n3x.levyra/.player.PlaybackService, waited 20002ms")
        appendLine("RssHwmKb: 874708")
        appendLine("RssKb: 606436")
        appendLine("--- CriticalEventLog ---")
        appendLine("capacity: 20")
        appendLine("----- pid 20570 at 2026-12-06 01:46:20 -----")
        appendLine("Cmd line: com.luc4n3x.levyra")
        appendLine("Build fingerprint: 'google/tegu/tegu:17/CP3A/1:user/release-keys'")
        appendLine("ABI: 'arm64'")
        appendLine("Debug Store: " + "ID:239,C:E,T:16140252||".repeat(400))
        appendLine("DALVIK THREADS (40):")
        appendLine("\"main\" prio=5 tid=1 Blocked")
        appendLine("  | group=\"main\" sCount=1 ucsCount=0 flags=1 obj=0x7 self=0xb4")
        appendLine("  native: #00 pc 000a1b2c /apex/com.android.runtime/lib64/bionic/libc.so (syscall+28)")
        appendLine("  at com.luc4n3x.levyra.player.PlaybackService.onStartCommand(SourceFile:12)")
        appendLine("  - waiting to lock <0x0d3a3e5f> (a java.lang.Object) held by thread 23")
        appendLine("  at android.app.ActivityThread.handleServiceArgs(ActivityThread.java:5100)")
        appendLine()
        repeat(30) { index ->
            appendLine("\"binder:20570_$index\" prio=5 tid=${100 + index} Native")
            appendLine("  at android.os.BinderProxy.transactNative(Native method)")
            appendLine()
        }
        appendLine("\"DefaultDispatcher-worker-3\" daemon prio=5 tid=23 Runnable")
        appendLine("  at com.luc4n3x.levyra.data.PlaybackResolver.resolve(SourceFile:88)")
        appendLine("  - locked <0x0d3a3e5f> (a java.lang.Object)")
        appendLine()
        appendLine("\"DefaultDispatcher-worker-5\" daemon prio=5 tid=31 Waiting")
        appendLine("  at s8f.a(SourceFile:4)")
        appendLine()
        appendLine("----- end 20570 -----")
    }

    @Test fun anrReportLeadsWithTheMainThreadAndTheLockHolder() {
        val body = createSystemExitReport("1700000000000-9", 1_700_000_000_000, "ANR", null, anrTrace, environment,
            CrashContext(), ::redactDiagnosticText).body
        assertTrue(body.contains("Main thread: \"main\" prio=5 tid=1 Blocked"))
        assertTrue(body.contains("Lock held by: \"DefaultDispatcher-worker-3\" daemon prio=5 tid=23 Runnable"))
        assertTrue(body.contains("at s8f.a(SourceFile:4)"))
        assertTrue(body.contains("binder:20570_7"))
        assertTrue(body.indexOf("Main thread:") < body.indexOf("Full Android trace:"))
        assertTrue(body.indexOf("Full Android trace:") < body.indexOf("RssHwmKb"))
        val draft = crashIssueDraft(CrashReport("1700000000000-9", "[Crash] ANR", body))
        val prefilled = URLDecoder.decode(URI(draft.url).rawQuery.substringAfter("&body="), "UTF-8")
        assertTrue(prefilled.contains("waited 20002ms"))
        assertTrue(prefilled.contains("PlaybackService.onStartCommand(SourceFile:12)"))
        assertTrue(prefilled.contains("held by thread 23"))
        assertTrue(prefilled.contains("PlaybackResolver.resolve(SourceFile:88)"))
    }

    private val renderAnrTrace = buildString {
        appendLine("Subject: Input dispatching timed out (d31a76b com.luc4n3x.levyra/com.luc4n3x.levyra.diagnostics.LevyraLauncherActivity (server) is not responding. Waited 5001ms for MotionEvent(deviceId=5, eventTime=296691768464000, source=TOUCHSCREEN, displayId=0, action=DOWN, pointers=[0: (693.1, 1848.1)]), policyFlags=0x62000000)")
        appendLine("RssKb: 583220")
        appendLine("DALVIK THREADS (161):")
        appendLine("\"main\" prio=5 tid=1 Native")
        appendLine("  | state=S schedstat=( 56235123342 2833222261 66909 ) utm=4754 stm=869 core=5 HZ=100")
        appendLine("  native: #03 pc 00297f90  /system/lib64/libhwui.so (android::uirenderer::renderthread::DrawFrameTask::drawFrame+368) (BuildId: c9c1aeff)")
        appendLine("  at android.graphics.HardwareRenderer.nSyncAndDrawFrame(Native method)")
        appendLine("  at android.view.ViewRootImpl.performDraw(ViewRootImpl.java:4912)")
        appendLine()
        repeat(150) { index ->
            appendLine("\"ThreadPoolForeg$index\" prio=5 (not attached)")
            appendLine("  native: #05 pc 036dd4d0  /data/app/~~Qx1==/com.google.android.gms-Zy9==/base.apk!libcronet.so (offset dd4000) (???) (BuildId: 36cac809)")
            appendLine()
        }
        appendLine("\"RenderThread\" daemon prio=7 tid=34 Native")
        appendLine("  | state=D schedstat=( 9123 456 7 ) utm=1 stm=2 core=2 HZ=100")
        appendLine("  native: #00 pc 000a1b2c  /vendor/lib64/egl/libGLES_mali.so (gles_fence_wait+44) (BuildId: 0a1b2c3d)")
        appendLine("  native: #01 pc 0012ab00  /system/lib64/libhwui.so (android::uirenderer::renderthread::CanvasContext::draw+120) (BuildId: c9c1aeff)")
        appendLine()
        appendLine("----- end 27654 -----")
    }

    @Test fun anrWaitingOnTheRenderThreadKeepsItsNativeStackInThePreview() {
        val body = createSystemExitReport("1700000000000-11", 1_700_000_000_000, "ANR", null, renderAnrTrace, environment,
            CrashContext(runtime = "memory: PSS 412 MB, RSS 583 MB at exit"), ::redactDiagnosticText).body
        assertTrue(body.contains("Main thread waits for: \"RenderThread\" daemon prio=7 tid=34 Native"))
        assertTrue(body.contains("  | state=D"))
        assertTrue(body.contains("  native /vendor/lib64/egl/libGLES_mali.so (gles_fence_wait+44)\n"))
        assertTrue(body.contains("com.google.android.gms/base.apk!libcronet.so (offset dd4000)"))
        assertFalse(body.contains("/data/app/"))
        assertEquals("libquickjs.so (offset 0) and [redacted]",
            redactDiagnosticText(compactAppPaths("/data/user/0/com.luc4n3x.levyra/code_cache/libquickjs.so (offset 0) and /data/user/0/com.luc4n3x.levyra/files/MySong.m4a")))
        val draft = crashIssueDraft(CrashReport("1700000000000-11", "[Crash] ANR", body))
        val prefilled = URLDecoder.decode(URI(draft.url).rawQuery.substringAfter("&body="), "UTF-8")
        assertTrue(draft.needsPaste)
        assertTrue(prefilled.contains("Waited 5001ms for MotionEvent"))
        assertTrue(prefilled.contains("HardwareRenderer.nSyncAndDrawFrame"))
        assertTrue(prefilled.contains("libGLES_mali.so (gles_fence_wait+44)"))
        assertTrue(prefilled.contains("CanvasContext::draw+120"))
        assertTrue(prefilled.contains("PSS 412 MB, RSS 583 MB at exit"))
    }

    private val nativeAnrTrace = buildString {
        appendLine("Subject: Input dispatching timed out (7885065 com.luc4n3x.levyra/com.luc4n3x.levyra.MainActivity is not responding. Waited 5001ms for MotionEvent).")
        appendLine("RssKb: 334252")
        appendLine()
        appendLine("----- dumping pid: 5105 at 120720351")
        appendLine("libdebuggerd_client: failed to read status response from tombstoned: timeout reached?")
        appendLine()
        appendLine("----- Waiting Channels: pid 5105 at 2026-12-09 19:28:09.196686042-0600 -----")
        appendLine("Cmd line: com.luc4n3x.levyra")
        appendLine()
        appendLine("sysTid=5105      binder_wait_for_work")
        repeat(120) { index -> appendLine("sysTid=${5200 + index}      futex_wait_queue_me") }
        appendLine()
        appendLine("----- end 5105 -----")
        appendLine()
        appendLine("----- pid 5105 at 2026-12-09 19:28:10 -----")
        appendLine("Cmd line: com.luc4n3x.levyra")
        appendLine()
        repeat(60) { index ->
            appendLine("\"DefaultDispatch\" sysTid=${6000 + index}")
            appendLine("    #00 pc 0000000000096b60  /apex/com.android.runtime/lib64/bionic/libc.so (syscall+32) (BuildId: 73ac144fe3a6742b82ed009972d0154b)")
            appendLine()
        }
        appendLine("\"uc4n3x.levyra\" sysTid=5105")
        appendLine("    #00 pc 00000000000a6c94  /apex/com.android.runtime/lib64/bionic/libc.so (__ioctl+4) (BuildId: 73ac144fe3a6742b82ed009972d0154b)")
        appendLine("    #01 pc 0000000000060b38  /system/lib64/libbinder.so (android::IPCThreadState::transact+1192) (BuildId: 5c1a2b3d)")
        appendLine("    #02 pc 0000000000211c60  /system/framework/arm64/boot-framework.oat (android.os.BinderProxy.transactNative+176) (BuildId: 9e8f7a6b)")
        appendLine()
        repeat(60) { index ->
            appendLine("\"GrallocUploadTh\" sysTid=${29198 + index}")
            appendLine("    #00 pc 0000000000096b60  /apex/com.android.runtime/lib64/bionic/libc.so (syscall+32) (BuildId: 73ac144fe3a6742b82ed009972d0154b)")
            appendLine()
        }
        appendLine("----- end 5105 -----")
    }

    @Test fun nativeOnlyAnrDumpStillLeadsWithTheMainThread() {
        val body = createSystemExitReport("1700000000000-12", 1_700_000_000_000, "ANR", null, nativeAnrTrace, environment,
            CrashContext(), ::redactDiagnosticText).body
        assertTrue(body.contains("Main thread: \"uc4n3x.levyra\" sysTid=5105\n  waiting channel: binder_wait_for_work\n"))
        assertTrue(body.contains("  native /system/lib64/libbinder.so (android::IPCThreadState::transact+1192)\n"))
        assertTrue(body.indexOf("Main thread:") < body.indexOf("Full Android trace:"))
        val draft = crashIssueDraft(CrashReport("1700000000000-12", "[Crash] ANR", body))
        val prefilled = URLDecoder.decode(URI(draft.url).rawQuery.substringAfter("&body="), "UTF-8")
        assertTrue(draft.needsPaste)
        assertTrue(prefilled.contains("waiting channel: binder_wait_for_work"))
        assertTrue(prefilled.contains("android.os.BinderProxy.transactNative+176"))
    }

    @Test fun nativeOnlyAnrDumpWithoutBacktracesKeepsTheMainWaitingChannel() {
        val summary = anrTraceWithSummary(
            "Subject: x\n----- Waiting Channels: pid 77 at now -----\nsysTid=77      binder_wait_for_work\nsysTid=78      futex_wait_queue_me\n"
        )
        assertTrue(summary!!.startsWith("Subject: x\nMain thread: sysTid=77\n  waiting channel: binder_wait_for_work\n"))
        val namedMain = anrTraceWithSummary(
            "----- pid 77 at now -----\n\"main\" sysTid=77\n    #00 pc 00000000000a6c94  /system/lib64/libbinder.so (android::IPCThreadState::transact+1192)\n"
        )
        assertTrue(namedMain!!.startsWith("Main thread: \"main\" sysTid=77\n  native /system/lib64/libbinder.so (android::IPCThreadState::transact+1192)\n"))
    }

    @Test fun anrTraceWithoutAMainThreadIsKeptVerbatim() {
        assertNull(anrTraceWithSummary("Subject: Input dispatching timed out\nno threads"))
        val body = createSystemExitReport("1700000000000-10", 1_700_000_000_000, "ANR", null, "Subject: x\nno threads", environment,
            CrashContext(), ::redactDiagnosticText).body
        assertTrue(body.contains("Subject: x\nno threads"))
    }

    @Test fun sessionSurvivesTheProcessAndIsMatchedToTheExitedPid() {
        val directory = temporary.newFolder()
        val session = CrashSession(1_700_000_000_000, "Player", "Default", "-2s app background\n-0s auto advance from ended", "state=BUFFERING\nplaying=false")
        CrashSession.write(directory, 20570, session)
        assertEquals(session, CrashSession.readFor(directory, 20570, 1_700_000_090_000))
        assertNull(CrashSession.readFor(directory, 31337, 1_700_000_090_000))
        assertNull(CrashSession.readFor(directory, 20570, 1_699_000_000_000))
        val context = session.toContext(1_700_000_090_000, CrashPresentation(), "configuration: portrait")
        assertEquals("Player", context.screen)
        assertEquals("Recorded 1m30s before the exit:\n-2s app background\n-0s auto advance from ended", context.trail)
        assertTrue(context.playback.endsWith("state=BUFFERING\nplaying=false"))
        assertNull(CrashSession.decode("garbage"))
    }

    @Test fun sessionFilesAreBounded() {
        val directory = temporary.newFolder()
        (1..7).forEach { pid ->
            CrashSession.write(directory, pid, CrashSession(pid.toLong(), "Home", "Default", "None recorded", "Unavailable"))
            CrashSession.file(directory, pid).setLastModified(pid * 10_000L)
        }
        CrashSession.write(directory, 8, CrashSession(8, "Home", "Default", "None recorded", "Unavailable"))
        val remaining = directory.listFiles().orEmpty().map { it.name }.toSet()
        assertEquals(4, remaining.size)
        assertTrue("session-8.txt" in remaining)
        assertTrue("session-7.txt" in remaining)
        assertFalse("session-1.txt" in remaining)
    }
}
