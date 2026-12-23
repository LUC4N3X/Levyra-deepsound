package com.luc4n3x.levyra.data.locallibrary

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalEmbeddedTagWriterTest {

    @Test
    fun mp3EditPreservesArtworkLyricsAndCustomFrames() {
        val input = File.createTempFile("levyra-tag-input", ".mp3")
        val output = File.createTempFile("levyra-tag-output", ".mp3")
        try {
            val frames = concat(
                textFrame("TIT2", "Old title"),
                textFrame("TCOM", "Old composer"),
                frame("APIC", byteArrayOf(3) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) + byteArrayOf(1, 2, 3, 4)),
                frame("USLT", byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + "Keep these lyrics".toByteArray()),
                frame("TXXX", byteArrayOf(3) + "MOOD".toByteArray() + byteArrayOf(0) + "Night".toByteArray())
            )
            input.writeBytes(id3v24(frames) + byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64))

            val result = LocalEmbeddedTagWriter.write(
                input = input,
                output = output,
                format = LocalEditableTagFormat.Mp3,
                edits = edits(title = "New title", composer = "New composer")
            )

            val raw = output.readBytes().toString(StandardCharsets.ISO_8859_1)
            assertTrue(result.success)
            assertTrue(raw.contains("New title"))
            assertFalse(raw.contains("Old title"))
            assertTrue(raw.contains("APIC"))
            assertTrue(raw.contains("USLT"))
            assertTrue(raw.contains("Keep these lyrics"))
            assertTrue(raw.contains("MOOD"))
            assertTrue(raw.contains("Night"))
            assertTrue(LocalDeepTagReader.read(output).composer.contains("New composer"))
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun mp3V23EditWritesReadableUtf16Comments() {
        val input = File.createTempFile("levyra-v23-input", ".mp3")
        val output = File.createTempFile("levyra-v23-output", ".mp3")
        try {
            val oldFrame = v23Frame(
                "TIT2",
                byteArrayOf(1) + "Old title".toByteArray(StandardCharsets.UTF_16)
            )
            input.writeBytes(id3v23(oldFrame) + byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64))

            val result = LocalEmbeddedTagWriter.write(
                input = input,
                output = output,
                format = LocalEditableTagFormat.Mp3,
                edits = edits(title = "New title", composer = "Composer").copy(comment = "Commento UTF16")
            )

            assertTrue(result.success)
            val deep = LocalDeepTagReader.read(output)
            assertTrue(deep.comment.contains("Commento UTF16"))
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun flacEditPreservesReplayGainLyricsAndUnknownComments() {
        val input = File.createTempFile("levyra-tag-input", ".flac")
        val output = File.createTempFile("levyra-tag-output", ".flac")
        try {
            val comments = vorbisComment(
                "TITLE=Old title",
                "COMPOSER=Old composer",
                "REPLAYGAIN_TRACK_GAIN=-7.1 dB",
                "LYRICS=Keep these lyrics",
                "MOOD=Night"
            )
            input.writeBytes(
                "fLaC".toByteArray(StandardCharsets.ISO_8859_1) +
                    flacBlock(type = 0, last = false, payload = ByteArray(34)) +
                    flacBlock(type = 4, last = false, payload = comments) +
                    flacBlock(type = 6, last = true, payload = byteArrayOf(1, 2, 3, 4, 5)) +
                    ByteArray(64) { 0x55.toByte() }
            )

            val result = LocalEmbeddedTagWriter.write(
                input = input,
                output = output,
                format = LocalEditableTagFormat.Flac,
                edits = edits(title = "New title", composer = "New composer")
            )

            val raw = output.readBytes().toString(StandardCharsets.ISO_8859_1)
            assertTrue(result.success)
            assertTrue(raw.contains("TITLE=New title"))
            assertFalse(raw.contains("TITLE=Old title"))
            assertTrue(raw.contains("COMPOSER=New composer"))
            assertTrue(raw.contains("REPLAYGAIN_TRACK_GAIN=-7.1 dB"))
            assertTrue(raw.contains("LYRICS=Keep these lyrics"))
            assertTrue(raw.contains("MOOD=Night"))
            assertTrue(LocalDeepTagReader.read(output).composer.contains("New composer"))
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun flacRejectsOverflowingVorbisLengthsWithoutThrowing() {
        val input = File.createTempFile("levyra-overflow-input", ".flac")
        val output = File.createTempFile("levyra-overflow-output", ".flac")
        try {
            val malformedComment = byteArrayOf(
                0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x7F,
                0, 0, 0, 0
            )
            input.writeBytes(
                "fLaC".toByteArray(StandardCharsets.ISO_8859_1) +
                    flacBlock(type = 0, last = false, payload = ByteArray(34)) +
                    flacBlock(type = 4, last = true, payload = malformedComment) +
                    ByteArray(16)
            )

            val result = LocalEmbeddedTagWriter.write(
                input = input,
                output = output,
                format = LocalEditableTagFormat.Flac,
                edits = edits(title = "New title", composer = "Composer")
            )

            assertFalse(result.success)
            assertTrue(result.reason == "invalid_vorbis_comment")
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun flacTitleEditKeepsMultipleArtistsAndTheFullDate() {
        val loaded = edits(title = "Old title", composer = "").copy(artist = "First; Second", year = "2001", trackNumber = "3")
        val raw = rewriteFlac(
            listOf("TITLE=Old title", "ARTIST=First", "ARTIST=Second", "DATE=2001-05-17", "TRACKNUMBER=3/12"),
            loaded.copy(title = "New title"),
            loaded
        )

        assertTrue(raw.contains("TITLE=New title"))
        assertFalse(raw.contains("Old title"))
        assertTrue(raw.contains("ARTIST=First"))
        assertTrue(raw.contains("ARTIST=Second"))
        assertFalse(raw.contains("First; Second"))
        assertTrue(raw.contains("DATE=2001-05-17"))
        assertTrue(raw.contains("TRACKNUMBER=3/12"))
    }

    @Test
    fun flacTitleEditKeepsFieldsStoredUnderAlternateNames() {
        val loaded = edits(title = "Old title", composer = "").copy(comment = "Notes", year = "2001", albumArtist = "Band", lyricist = "Alice")
        val raw = rewriteFlac(
            listOf("TITLE=Old title", "DESCRIPTION=Notes", "YEAR=2001", "ALBUM ARTIST=Band", "WRITER=Alice"),
            loaded.copy(title = "New title"),
            loaded
        )

        assertTrue(raw.contains("TITLE=New title"))
        assertTrue(raw.contains("DESCRIPTION=Notes"))
        assertTrue(raw.contains("YEAR=2001"))
        assertTrue(raw.contains("ALBUM ARTIST=Band"))
        assertTrue(raw.contains("WRITER=Alice"))
    }

    @Test
    fun flacArtistEditReplacesEveryPreviousArtist() {
        val loaded = edits(title = "Title", composer = "").copy(artist = "First; Second")
        val raw = rewriteFlac(listOf("TITLE=Title", "ARTIST=First", "ARTIST=Second"), loaded.copy(artist = "First"), loaded)

        assertTrue(raw.contains("ARTIST=First"))
        assertFalse(raw.contains("Second"))
    }

    @Test
    fun mp3TitleEditKeepsUntouchedFramesUnchanged() {
        val input = File.createTempFile("levyra-tag-input", ".mp3")
        val output = File.createTempFile("levyra-tag-output", ".mp3")
        try {
            input.writeBytes(
                id3v24(concat(textFrame("TIT2", "Old title"), textFrame("TDRC", "2001-05-17"), textFrame("TRCK", "3/12"))) +
                    byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64)
            )
            val loaded = edits(title = "Old title", composer = "").copy(year = "2001", trackNumber = "3")
            val changed = loaded.copy(title = "New title")

            val result = LocalEmbeddedTagWriter.write(input, output, LocalEditableTagFormat.Mp3, changed, loaded = loaded)

            val raw = output.readBytes().toString(StandardCharsets.UTF_8)
            assertTrue(result.success)
            assertTrue(LocalEmbeddedTagWriter.verify(output, changed, source = input, loaded = loaded))
            assertTrue(raw.contains("New title"))
            assertTrue(raw.contains("2001-05-17"))
            assertTrue(raw.contains("3/12"))
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun mp3KeepsTheLegacyTagWhenItCannotHoldTheText() {
        val audio = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64)
        val legacy = legacyTag(title = "Old title", artist = "Artist", genre = 17)

        val cyrillic = rewriteMp3(audio + legacy, edits(title = "Обійми", composer = ""))
        val latin = rewriteMp3(audio + legacy, edits(title = "Café", composer = ""))

        val kept = cyrillic.takeLast(128).toByteArray()
        assertTrue(cyrillic.copyOfRange(cyrillic.size - 132, cyrillic.size - 128).contentEquals(audio))
        assertEquals("TAG", kept.copyOfRange(0, 3).toString(StandardCharsets.ISO_8859_1))
        assertTrue(kept.copyOfRange(3, 33).all { it == 0.toByte() })
        assertEquals("Artist", kept.copyOfRange(33, 63).toString(StandardCharsets.ISO_8859_1).trimEnd('\u0000'))
        assertEquals(17, kept[127].toInt())
        assertTrue(cyrillic.toString(StandardCharsets.UTF_8).contains("Обійми"))
        assertTrue(latin.takeLast(128).toByteArray().toString(StandardCharsets.ISO_8859_1).startsWith("TAGCafé"))
    }

    @Test
    fun mp3KeepsTheWholeLegacyCommentWhenTheTrackIsRemoved() {
        val audio = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64)
        val legacy = legacyTag(title = "Old", artist = "Artist", genre = 8, track = 5)
        val loaded = edits(title = "Old", composer = "").copy(trackNumber = "5")
        val comment = "123456789012345678901234567890"
        val input = File.createTempFile("levyra-tag-input", ".mp3")
        val output = File.createTempFile("levyra-tag-output", ".mp3")
        try {
            input.writeBytes(id3v23(textFrame("TRCK", "5")) + audio + legacy)
            val changed = loaded.copy(trackNumber = "", comment = comment)
            assertTrue(LocalEmbeddedTagWriter.write(input, output, LocalEditableTagFormat.Mp3, changed, loaded = loaded).success)
            val written = output.readBytes().takeLast(128).toByteArray()
            assertEquals(comment, written.copyOfRange(97, 127).toString(StandardCharsets.ISO_8859_1))
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun mp3LeavesUntouchedLegacyFieldsByteForByte() {
        val audio = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64)
        val legacy = legacyTag(title = "Old", artist = "A very long legacy artist nam", genre = 8, track = 5)
        val loaded = edits(title = "Old", composer = "").copy(artist = "A very long legacy artist name kept in v2", trackNumber = "5/12")
        val input = File.createTempFile("levyra-tag-input", ".mp3")
        val output = File.createTempFile("levyra-tag-output", ".mp3")
        try {
            input.writeBytes(id3v23(textFrame("TIT2", "Old")) + audio + legacy)
            val changed = loaded.copy(title = "New")
            assertTrue(LocalEmbeddedTagWriter.write(input, output, LocalEditableTagFormat.Mp3, changed, loaded = loaded).success)
            val written = output.readBytes().takeLast(128).toByteArray()
            assertTrue(written.copyOfRange(33, 63).contentEquals(legacy.copyOfRange(33, 63)))
            assertTrue(written.copyOfRange(97, 128).contentEquals(legacy.copyOfRange(97, 128)))
            assertEquals("New", written.copyOfRange(3, 33).toString(StandardCharsets.ISO_8859_1).trimEnd('\u0000'))
        } finally {
            input.delete()
            output.delete()
        }
    }

    @Test
    fun mp3V24WithPlainFrameSizesKeepsTheWholeCover() {
        val cover = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) + ByteArray(200_000) { (0x80 or (it and 0x7F)).toByte() }
        val apic = byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) + cover
        val plainApic = "APIC".toByteArray() + int32be(apic.size) + byteArrayOf(0, 0) + apic
        val audio = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64)

        val output = rewriteMp3(
            id3v24(concat(plainApic, textFrame("TPE1", "Kept artist"), textFrame("TIT2", "Old"))) + audio,
            edits(title = "New", composer = "").copy(artist = "Kept artist")
        )
        val file = File.createTempFile("levyra-tag-check", ".mp3")
        try {
            file.writeBytes(output)
            assertTrue(LocalDeepTagReader.readEmbeddedArtwork(file).contentEquals(cover))
            assertEquals("Kept artist", LocalDeepTagReader.readTagMap(file)["ARTIST"])
            assertTrue(output.takeLast(4).toByteArray().contentEquals(audio))
        } finally {
            file.delete()
        }
    }

    @Test
    fun mp3V24PlainSizeIsNotCutAtZerosInsideTheFrame() {
        val cover = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) +
            ByteArray(239) { if (it in 111..114) 0 else 0x41 }
        val apic = byteArrayOf(0) + "image/jpeg".toByteArray() + byteArrayOf(0, 3, 0) + cover
        val plainApic = "APIC".toByteArray() + int32be(apic.size) + byteArrayOf(0, 0) + apic
        val file = File.createTempFile("levyra-tag-check", ".mp3")
        try {
            file.writeBytes(
                id3v24(concat(plainApic, textFrame("TPE1", "Kept artist"))) +
                    byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64)
            )
            assertEquals(256, apic.size)
            assertTrue(LocalDeepTagReader.readEmbeddedArtwork(file).contentEquals(cover))
            assertEquals("Kept artist", LocalDeepTagReader.readTagMap(file)["ARTIST"])
        } finally {
            file.delete()
        }
    }

    @Test
    fun v24FramesWithLengthIndicatorAreRead() {
        val text = byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) + "Title".toByteArray(StandardCharsets.UTF_16LE)
        val stored = byteArrayOf(1, 0xFF.toByte(), 0x00, 0xFE.toByte()) + "Title".toByteArray(StandardCharsets.UTF_16LE)
        val payload = syncSafe(text.size) + stored
        val frame = "TIT2".toByteArray() + syncSafe(payload.size) + byteArrayOf(0, 3) + payload
        val file = File.createTempFile("levyra-tag-check", ".mp3")
        try {
            file.writeBytes(id3v24(frame) + byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64))
            assertTrue(LocalDeepTagReader.readTagMap(file)["TITLE"] == "Title")
        } finally {
            file.delete()
        }
    }

    @Test
    fun largeAudioIsCopiedByteForByteAroundRewrittenTags() {
        val audio = ByteArray(300_001) { (it * 31 + 7).toByte() }
        val legacy = "TAG".toByteArray(StandardCharsets.ISO_8859_1) + ByteArray(125)
        val mp3 = rewriteMp3(id3v24(textFrame("TIT2", "Old")) + audio + legacy, edits(title = "New", composer = ""))
        val tagEnd = 10 + (mp3[6].toInt() shl 21 or (mp3[7].toInt() shl 14) or (mp3[8].toInt() shl 7) or mp3[9].toInt())

        assertTrue(mp3.copyOfRange(tagEnd, tagEnd + audio.size).contentEquals(audio))
        assertEquals(tagEnd + audio.size + 128, mp3.size)

        val input = File.createTempFile("levyra-tag-input", ".flac")
        val output = File.createTempFile("levyra-tag-output", ".flac")
        try {
            input.writeBytes(
                "fLaC".toByteArray(StandardCharsets.ISO_8859_1) +
                    flacBlock(type = 0, last = false, payload = ByteArray(34)) +
                    flacBlock(type = 4, last = true, payload = vorbisComment("TITLE=Old")) +
                    audio
            )
            assertTrue(LocalEmbeddedTagWriter.write(input, output, LocalEditableTagFormat.Flac, edits(title = "New", composer = "")).success)
            val flac = output.readBytes()
            assertTrue(flac.copyOfRange(flac.size - audio.size, flac.size).contentEquals(audio))
            assertTrue(LocalDeepTagReader.readTagMap(output)["TITLE"] == "New")
        } finally {
            input.delete()
            output.delete()
        }
    }

    private fun legacyTag(title: String, artist: String, genre: Int, track: Int = 0): ByteArray {
        val tag = "TAG".toByteArray(StandardCharsets.ISO_8859_1) + ByteArray(125)
        title.toByteArray(StandardCharsets.ISO_8859_1).copyInto(tag, 3)
        artist.toByteArray(StandardCharsets.ISO_8859_1).copyInto(tag, 33)
        if (track > 0) tag[126] = track.toByte()
        tag[127] = genre.toByte()
        return tag
    }

    private fun rewriteMp3(source: ByteArray, changed: LocalTagEdits): ByteArray {
        val input = File.createTempFile("levyra-tag-input", ".mp3")
        val output = File.createTempFile("levyra-tag-output", ".mp3")
        return try {
            input.writeBytes(source)
            assertTrue(LocalEmbeddedTagWriter.write(input, output, LocalEditableTagFormat.Mp3, changed).success)
            output.readBytes()
        } finally {
            input.delete()
            output.delete()
        }
    }

    private fun rewriteFlac(comments: List<String>, changed: LocalTagEdits, loaded: LocalTagEdits): String {
        val input = File.createTempFile("levyra-tag-input", ".flac")
        val output = File.createTempFile("levyra-tag-output", ".flac")
        return try {
            input.writeBytes(
                "fLaC".toByteArray(StandardCharsets.ISO_8859_1) +
                    flacBlock(type = 0, last = false, payload = ByteArray(34)) +
                    flacBlock(type = 4, last = true, payload = vorbisComment(*comments.toTypedArray())) +
                    byteArrayOf(1, 2, 3, 4)
            )
            val result = LocalEmbeddedTagWriter.write(input, output, LocalEditableTagFormat.Flac, changed, loaded = loaded)
            assertTrue(result.success)
            assertTrue(LocalEmbeddedTagWriter.verify(output, changed, source = input, loaded = loaded))
            output.readBytes().toString(StandardCharsets.UTF_8)
        } finally {
            input.delete()
            output.delete()
        }
    }

    private fun edits(title: String, composer: String) = LocalTagEdits(
        title = title,
        artist = "Artist",
        album = "Album",
        albumArtist = "Album Artist",
        genre = "Ambient",
        year = "2026",
        trackNumber = "3",
        discNumber = "1",
        composer = composer,
        lyricist = "Lyricist",
        comment = "Comment",
        copyright = "2026 Example"
    )

    private fun id3v23(frames: ByteArray): ByteArray = concat(
        "ID3".toByteArray(StandardCharsets.ISO_8859_1),
        byteArrayOf(3, 0, 0),
        syncSafe(frames.size),
        frames
    )

    private fun v23Frame(id: String, payload: ByteArray): ByteArray = concat(
        id.toByteArray(StandardCharsets.ISO_8859_1),
        int32be(payload.size),
        byteArrayOf(0, 0),
        payload
    )

    private fun id3v24(frames: ByteArray): ByteArray = concat(
        "ID3".toByteArray(StandardCharsets.ISO_8859_1),
        byteArrayOf(4, 0, 0),
        syncSafe(frames.size),
        frames
    )

    private fun textFrame(id: String, value: String): ByteArray =
        frame(id, byteArrayOf(3) + value.toByteArray(StandardCharsets.UTF_8))

    private fun frame(id: String, payload: ByteArray): ByteArray = concat(
        id.toByteArray(StandardCharsets.ISO_8859_1),
        syncSafe(payload.size),
        byteArrayOf(0, 0),
        payload
    )

    private fun syncSafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun vorbisComment(vararg entries: String): ByteArray {
        val vendor = "Levyra Test".toByteArray(StandardCharsets.UTF_8)
        return ByteArrayOutputStream().apply {
            write(int32le(vendor.size))
            write(vendor)
            write(int32le(entries.size))
            entries.forEach { entry ->
                val bytes = entry.toByteArray(StandardCharsets.UTF_8)
                write(int32le(bytes.size))
                write(bytes)
            }
        }.toByteArray()
    }

    private fun flacBlock(type: Int, last: Boolean, payload: ByteArray): ByteArray =
        ByteArrayOutputStream().apply {
            write(type or if (last) 0x80 else 0)
            write((payload.size ushr 16) and 0xFF)
            write((payload.size ushr 8) and 0xFF)
            write(payload.size and 0xFF)
            write(payload)
        }.toByteArray()

    private fun int32be(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(),
        (value ushr 16).toByte(),
        (value ushr 8).toByte(),
        value.toByte()
    )

    private fun int32le(value: Int): ByteArray = byteArrayOf(
        value.toByte(),
        (value ushr 8).toByte(),
        (value ushr 16).toByte(),
        (value ushr 24).toByte()
    )

    private fun concat(vararg parts: ByteArray): ByteArray =
        ByteArrayOutputStream().apply { parts.forEach { write(it) } }.toByteArray()
}
