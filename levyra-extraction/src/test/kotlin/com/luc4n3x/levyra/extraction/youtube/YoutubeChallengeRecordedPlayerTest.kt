package com.luc4n3x.levyra.extraction.youtube

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.system.measureNanoTime

class YoutubeChallengeRecordedPlayerTest {
    @Test fun secondRecordedPlayerVersion() = runBlocking {
        val path = System.getenv("LEVYRA_SECOND_RECORDED_PLAYER").orEmpty()
        assumeTrue("Set LEVYRA_SECOND_RECORDED_PLAYER to a recorded 907ce1cd main player", path.isNotBlank())
        val runtime = YoutubeChallengeRuntime.create(File(path).readText())
        try {
            assertEquals("9KH_qoCyDcUT2aK", runtime.decodeBatch(emptyList(), listOf("rYKKd90cGmViBQaX")).nParameters["rYKKd90cGmViBQaX"])
        } finally { runtime.close() }
    }

    @Test fun recordedPlayerVectorAndWarmCache() = runBlocking {
        val path = System.getenv("LEVYRA_RECORDED_PLAYER").orEmpty()
        assumeTrue("Set LEVYRA_RECORDED_PLAYER to a recorded f9c6b6bd main player", path.isNotBlank())
        val source = File(path).readText()
        var analysis: YoutubePlayerAnalysis? = null
        val analysisCpu = cpuNanos()
        val analysisNs = measureNanoTime { analysis = YoutubePlayerAnalyzer.analyze(source) }
        val analysisCpuMs = (cpuNanos() - analysisCpu) / 1_000_000.0
        val baselinePath = System.getenv("LEVYRA_BASELINE_EXTRACTION_JAR").orEmpty()
        if (baselinePath.isNotBlank()) {
            val loader = object : java.net.URLClassLoader(arrayOf(File(baselinePath).toURI().toURL()), javaClass.classLoader) {
                override fun loadClass(name: String, resolve: Boolean): Class<*> = synchronized(getClassLoadingLock(name)) {
                    val loaded = findLoadedClass(name) ?: if (name.startsWith("com.luc4n3x.levyra.extraction.youtube.")) findClass(name) else super.loadClass(name, false)
                    if (resolve) resolveClass(loaded)
                    loaded
                }
            }
            loader.use {
                val type = it.loadClass("com.luc4n3x.levyra.extraction.youtube.YoutubePlayerAnalyzer")
                val instance = type.getField("INSTANCE").get(null)
                val method = type.getMethod("analyze", String::class.java)
                val oldCpu = cpuNanos()
                val oldNs = measureNanoTime { method.invoke(instance, source) }
                println("BASELINE_ANALYZER ms=${oldNs / 1_000_000.0} cpuMs=${(cpuNanos() - oldCpu) / 1_000_000.0}")
            }
        }
        val started = System.nanoTime()
        val runtimeCpu = cpuNanos()
        val rssBefore = rssKiB()
        val runtime = YoutubeChallengeRuntime.create(source)
        try {
            assertEquals("FGCrdHZnN1fPu", runtime.decodeBatch(emptyList(), listOf("rYKKd90cGmViBQaX")).nParameters["rYKKd90cGmViBQaX"])
            val coldMs = (System.nanoTime() - started) / 1_000_000.0
            val runtimeCpuMs = (cpuNanos() - runtimeCpu) / 1_000_000.0
            val rssAfter = rssKiB()
            val warmNs = measureNanoTime {
                repeat(100) {
                    assertEquals("FGCrdHZnN1fPu", runtime.decodeBatch(emptyList(), listOf("rYKKd90cGmViBQaX")).nParameters["rYKKd90cGmViBQaX"])
                }
            }
            val count = (analysis as? YoutubePlayerAnalysis.Candidates)?.transforms?.size ?: 0
            println("RECORDED_PLAYER chars=${source.length} analyzerMs=${analysisNs / 1_000_000.0} analyzerCpuMs=$analysisCpuMs candidates=$count coldMs=$coldMs runtimeCpuMs=$runtimeCpuMs warmMeanMs=${warmNs / 100_000_000.0} nativeBytes=${runtime.memoryUsedBytes} rssBeforeKiB=$rssBefore rssAfterKiB=$rssAfter")
        } finally { runtime.close() }
    }

    private fun cpuNanos(): Long = (java.lang.management.ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean).processCpuTime

    private fun rssKiB(): Long = File("/proc/self/status").takeIf { it.isFile }?.readLines()
        ?.firstOrNull { it.startsWith("VmRSS:") }?.filter(Char::isDigit)?.toLongOrNull() ?: 0L
}
