package com.luc4n3x.levyra.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackStartTimelineTest {
    private var nowMs = 0L
    private val lines = mutableListOf<String>()
    private val timeline = PlaybackStartTimeline({ nowMs * 1_000_000L }, sink = lines::add)

    @Test
    fun disabledTimelineRecordsNothing() {
        val disabled = PlaybackStartTimeline({ nowMs * 1_000_000L }, enabled = { false }, sink = lines::add)
        disabled.begin("abc", "play")
        disabled.mark("vm.resolve.start")
        disabled.finish("audio")
        assertNull(disabled.last)
        assertEquals(0, lines.size)
    }

    @Test
    fun recordsStagesRelativeToBeginAndPublishesOnFinish() {
        nowMs = 1_000L
        timeline.begin("abc", "play")
        nowMs = 1_250L
        timeline.mark("vm.resolve.start")
        timeline.markOnce("ds.first.byte")
        nowMs = 1_400L
        timeline.markOnce("ds.first.byte")
        nowMs = 1_900L
        timeline.finish("audio")

        val snapshot = timeline.last!!
        assertEquals(900L, snapshot.totalMs)
        assertEquals(250L, snapshot.stageMs("ds.first.byte"))
        assertEquals(2, snapshot.stages.size)
        assertEquals("id=abc origin=play outcome=audio totalMs=900 | vm.resolve.start+250 ds.first.byte+250", lines.single())
    }

    @Test
    fun ignoresMarksWithoutActiveSessionAndAfterFinish() {
        timeline.mark("orphan")
        timeline.finish("audio")
        assertNull(timeline.last)
        assertEquals(0, lines.size)

        timeline.begin("abc", "play")
        timeline.finish("audio")
        timeline.mark("late")
        timeline.finish("audio")
        assertEquals(1, lines.size)
        assertEquals(0, timeline.last!!.stages.size)
    }

    @Test
    fun newBeginSupersedesUnfinishedSession() {
        timeline.begin("first", "play")
        timeline.mark("vm.resolve.start")
        timeline.begin("second", "play")
        assertEquals("superseded", timeline.last!!.outcome)
        assertEquals("first", timeline.last!!.trackId)
    }

    @Test
    fun sessionExpiresInsteadOfRecordingStaleStages() {
        timeline.begin("abc", "play")
        nowMs = 31_000L
        timeline.mark("player.ready")
        assertEquals("expired", timeline.last!!.outcome)
        assertEquals(0, timeline.last!!.stages.size)
    }
}
