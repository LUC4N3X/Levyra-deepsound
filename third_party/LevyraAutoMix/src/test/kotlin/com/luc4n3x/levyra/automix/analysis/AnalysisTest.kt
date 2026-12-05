package com.luc4n3x.levyra.automix.analysis

import com.luc4n3x.levyra.automix.Fixtures
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnalysisTest {
    private fun phaseError(beats: DoubleArray, truth: DoubleArray): Double {
        val errors = beats.filter { it > truth.first() + 1.0 && it < truth.last() - 1.0 }.map { beat ->
            truth.minOf { abs(it - beat) }
        }.sorted()
        return errors[errors.size / 2]
    }

    @Test
    fun dspTrackerFindsTempoAndPhaseOfSteadyBeat() {
        for (bpm in listOf(92.0, 124.0, 128.0, 140.0)) {
            val audio = Fixtures.beatTrack(bpm, 40.0, firstBeat = 0.31)
            val grid = assertNotNull(DspBeatTracker.track(Fixtures.features(audio), 0.0), "bpm $bpm")
            assertTrue(abs(grid.bpm - bpm) < 1.0, "expected $bpm got ${grid.bpm}")
            val error = phaseError(grid.beats, Fixtures.truthBeats(bpm, 0.31, 0.0, 40.0))
            assertTrue(error < 0.02, "phase error $error at $bpm")
            assertEquals(GridSource.DSP, grid.source)
        }
    }

    @Test
    fun fastTempoResolvesToTheSameOctaveFamily() {
        val audio = Fixtures.beatTrack(174.0, 40.0, firstBeat = 0.31)
        val grid = assertNotNull(DspBeatTracker.track(Fixtures.features(audio), 0.0))
        assertTrue(abs(grid.bpm - 174.0) < 1.0 || abs(grid.bpm - 87.0) < 0.5, "got ${grid.bpm}")
        assertTrue(phaseError(grid.beats, Fixtures.truthBeats(174.0, 0.31, 0.0, 40.0)) < 0.02)
    }

    @Test
    fun dspTrackerFindsDownbeatsFromAccents() {
        val bpm = 120.0
        val audio = Fixtures.beatTrack(bpm, 40.0, firstBeat = 0.5)
        val grid = assertNotNull(DspBeatTracker.track(Fixtures.features(audio), 0.0))
        assertEquals(4, grid.beatsPerBar)
        val bars = Fixtures.truthBeats(bpm / 4, 0.5, 0.0, 40.0)
        val matched = grid.downbeats.count { downbeat -> bars.any { abs(it - downbeat) < 0.05 } }
        assertTrue(matched >= grid.downbeats.size * 0.8, "downbeats ${grid.downbeats.toList()}")
    }

    @Test
    fun windowOffsetIsAppliedToBeatTimes() {
        val audio = Fixtures.beatTrack(126.0, 30.0, firstBeat = 0.25, trackOffset = 100.0)
        val window = TrackAnalyzer.analyzeWindow(Fixtures.features(audio), 100.0, null).analysis
        val grid = assertNotNull(window.grid)
        assertTrue(grid.beats.first() >= 100.0 && grid.beats.last() <= 130.0)
        val truth = Fixtures.truthBeats(126.0, 0.25, 100.0, 130.0)
        assertTrue(phaseError(grid.beats, truth) < 0.02)
    }

    @Test
    fun neuralActivationsBuildGrid() {
        val frames = 1500
        val beat = FloatArray(frames) { -6f }
        val downbeat = FloatArray(frames) { -6f }
        var frame = 10
        var count = 0
        while (frame < frames) {
            beat[frame] = 4f
            if (count % 4 == 0) downbeat[frame] = 4f
            frame += 25
            count++
        }
        val grid = assertNotNull(GridFitter.fromNeural(beat, downbeat, 0.0, FloatArray(0)))
        assertEquals(GridSource.NEURAL, grid.source)
        assertTrue(abs(grid.bpm - 120.0) < 0.5, "bpm ${grid.bpm}")
        assertEquals(4, grid.beatsPerBar)
    }

    @Test
    fun runnerChunksLongInputsAndKeepsFrameOrder() {
        val audio = Fixtures.beatTrack(120.0, 70.0)
        val features = Fixtures.features(audio)
        var calls = 0
        val model = BeatActivationModel { logMel, chunkFrames, beatLogits, downbeatLogits ->
            calls++
            for (index in 0 until chunkFrames) {
                var sum = 0f
                for (bin in 0 until WindowFeatures.MEL_BINS) sum += logMel[index * WindowFeatures.MEL_BINS + bin]
                beatLogits[index] = sum
                downbeatLogits[index] = -sum
            }
            true
        }
        val (beat, _) = assertNotNull(BeatThisRunner.activations(model, features))
        assertTrue(calls >= 3)
        assertEquals(features.frames, beat.size)
        for (index in 0 until features.frames) {
            var sum = 0f
            for (bin in 0 until WindowFeatures.MEL_BINS) sum += features.logMel[index * WindowFeatures.MEL_BINS + bin]
            assertEquals(sum, beat[index], 1e-3f, "frame $index")
        }
    }

    @Test
    fun camelotWheelMatchesStandardNotation() {
        assertEquals("8B", MusicalKey(0, false, 1f).camelot)
        assertEquals("8A", MusicalKey(9, true, 1f).camelot)
        assertEquals("9B", MusicalKey(7, false, 1f).camelot)
        assertEquals("9A", MusicalKey(4, true, 1f).camelot)
        assertEquals("2B", MusicalKey(6, false, 1f).camelot)
        assertEquals(0, MusicalKey(0, false, 1f).distanceTo(MusicalKey(0, false, 0.5f)))
        assertEquals(1, MusicalKey(0, false, 1f).distanceTo(MusicalKey(9, true, 1f)))
        assertEquals(1, MusicalKey(0, false, 1f).distanceTo(MusicalKey(7, false, 1f)))
        assertEquals(6, MusicalKey(0, false, 1f).distanceTo(MusicalKey(6, false, 1f)))
    }

    @Test
    fun keyDetectorFindsTriadKey() {
        val aMinor = Fixtures.chordTrack(listOf(57, 60, 64, 69), 20.0)
        val key = assertNotNull(KeyDetector.detect(KeyDetector.profile(Fixtures.features(aMinor))))
        assertEquals(8, key.camelotNumber, "detected ${key.label}")
        val gMajor = Fixtures.chordTrack(listOf(55, 59, 62, 67), 20.0)
        val second = assertNotNull(KeyDetector.detect(KeyDetector.profile(Fixtures.features(gMajor))))
        assertEquals(9, second.camelotNumber, "detected ${second.label}")
    }

    @Test
    fun analysisSurvivesCacheRoundTrip() {
        val head = TrackAnalyzer.analyzeWindow(Fixtures.features(Fixtures.beatTrack(124.0, 30.0)), 0.0, null)
        val tail = TrackAnalyzer.analyzeWindow(Fixtures.features(Fixtures.beatTrack(124.0, 30.0, trackOffset = 170.0)), 170.0, null)
        val analysis = TrackAnalyzer.combine("track:1", 200.0, head, tail, 1234L)
        val decoded = assertNotNull(AnalysisCodec.decode(AnalysisCodec.encode(analysis)))
        assertEquals(analysis.trackKey, decoded.trackKey)
        assertEquals(analysis.bpm, decoded.bpm, 1e-9)
        assertEquals(analysis.head!!.grid!!.beats.toList(), decoded.head!!.grid!!.beats.toList())
        assertEquals(analysis.tail!!.sections.size, decoded.tail!!.sections.size)
        assertEquals(analysis.key, decoded.key)
        assertEquals(analysis.head!!.waveform.toList(), decoded.head!!.waveform.toList())

        val directory = Files.createTempDirectory("automix-cache").toFile()
        try {
            val cache = AnalysisCache(directory, maxEntries = 2)
            cache.put(analysis)
            assertEquals(analysis.bpm, assertNotNull(cache.get("track:1")).bpm, 1e-9)
            assertNull(cache.get("track:2"))
            directory.listFiles()!!.first().writeBytes(byteArrayOf(1, 2, 3))
            assertNull(cache.get("track:1"))
            assertEquals(0, cache.count())
            repeat(4) { cache.put(TrackAnalyzer.combine("track:$it", 200.0, head, tail, it.toLong())) }
            assertEquals(2, cache.count())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun decoderRejectsTruncatedData() {
        val head = TrackAnalyzer.analyzeWindow(Fixtures.features(Fixtures.beatTrack(124.0, 20.0)), 0.0, null)
        val bytes = AnalysisCodec.encode(TrackAnalyzer.combine("x", 100.0, head, null, 0L))
        assertNull(AnalysisCodec.decode(bytes.copyOf(bytes.size / 2)))
        assertNull(AnalysisCodec.decode(ByteArray(0)))
    }
}
