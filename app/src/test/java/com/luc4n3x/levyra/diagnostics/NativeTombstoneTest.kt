package com.luc4n3x.levyra.diagnostics

import com.luc4n3x.levyra.player.redactDiagnosticText
import com.luc4n3x.levyra.player.sabr.ProtoWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeTombstoneTest {
    private fun frame(relPc: Long, function: String, offset: Long, file: String) =
        ProtoWriter().varint(1, relPc).string(4, function).varint(5, offset).string(6, file).string(8, "b1d")

    private fun thread(id: Int, name: String, vararg frames: ProtoWriter) =
        ProtoWriter().varint(1, id.toLong()).string(2, name).also { writer -> frames.forEach { writer.message(4, it) } }

    private fun entry(id: Int, thread: ProtoWriter) = ProtoWriter().varint(1, id.toLong()).message(2, thread)

    private val tombstone = ProtoWriter()
        .string(2, "tecno/kl4/kl4:14/UP1A/1:user/release-keys")
        .varint(5, 4321)
        .varint(6, 4400)
        .message(10, ProtoWriter().varint(1, 11).string(2, "SIGSEGV").varint(3, 1).string(4, "SEGV_MAPERR").varint(8, 1).varint(9, 0x18))
        .string(14, "renderer lost")
        .message(15, ProtoWriter().string(1, "null pointer dereference"))
        .message(16, entry(4321, thread(4321, "luc4n3x.levyra", frame(0x1234, "__epoll_pwait", 8, "/apex/com.android.runtime/lib64/bionic/libc.so"))))
        .message(16, entry(4400, thread(4400, "RenderThread",
            frame(0xabcde, "android::uirenderer::CanvasContext::draw", 12, "/system/lib64/libhwui.so"),
            frame(0x5f00, "", 0, "/data/app/~~secret==/com.luc4n3x.levyra-xyz==/lib/arm64/libvlc.so"))))
        .toByteArray()

    @Test fun crashingThreadSignalAndAbortMessageAreDecoded() {
        val text = formatNativeTombstone(tombstone)!!
        assertTrue(text.startsWith("Signal: 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x18\n"))
        assertTrue(text.contains("Abort message: 'renderer lost'"))
        assertTrue(text.contains("Cause: null pointer dereference"))
        assertTrue(text.contains("Crashing thread: \"RenderThread\" tid=4400\n  #00 pc 00000000000abcde  /system/lib64/libhwui.so (android::uirenderer::CanvasContext::draw+12) (BuildId: b1d)"))
        assertTrue(text.contains("  #01 pc 0000000000005f00  libvlc.so (BuildId: b1d)"))
        assertTrue(text.contains("Main thread: \"luc4n3x.levyra\" tid=4321"))
        assertFalse(text.contains("secret"))
        assertTrue(text.endsWith("[Native tombstone: 2 threads]"))
        assertTrue(text.indexOf("Crashing thread") < text.indexOf("Main thread"))
    }

    @Test fun truncatedTombstoneKeepsWhatWasRead() {
        val text = formatNativeTombstone(tombstone.copyOf(tombstone.size - 20))!!
        assertTrue(text.contains("Signal: 11 (SIGSEGV)"))
        assertTrue(text.contains("Main thread: \"luc4n3x.levyra\" tid=4321"))
        assertTrue(text.endsWith(", truncated]"))
    }

    @Test fun unreadableDataIsNotReportedAsATrace() {
        assertNull(formatNativeTombstone(ByteArray(0)))
        assertNull(formatNativeTombstone("not a tombstone".toByteArray()))
    }

    @Test fun nativeCrashReportCarriesTheDecodedTombstone() {
        val environment = CrashEnvironment("3.2.8", "3020800, release", "14", 34, "TECNO", "KL4")
        val body = createSystemExitReport("1700000000000-11", 1_700_000_000_000, "NativeCrash", "crash",
            formatNativeTombstone(tombstone)!!, environment, CrashContext(), ::redactDiagnosticText).body
        assertTrue(body.contains("Signal: 11 (SIGSEGV)"))
        assertTrue(body.contains("CanvasContext::draw+12"))
        assertFalse(body.contains("Android did not keep a trace for this exit."))
        assertEquals(1, Regex("Crashing thread:").findAll(body).count())
    }
}
