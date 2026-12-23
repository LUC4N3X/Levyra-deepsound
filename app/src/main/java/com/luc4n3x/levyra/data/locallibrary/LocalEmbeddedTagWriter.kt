package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.player.offline.tagging.LevyraM4aTagEdits
import com.luc4n3x.levyra.player.offline.tagging.LevyraM4aTagWriter
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.Locale

internal enum class LocalEditableTagFormat { M4a, Mp3, Flac, Unsupported }

internal data class LocalEmbeddedTagWriteResult(
    val success: Boolean,
    val reason: String = ""
)

internal sealed interface LocalArtworkWrite {
    data object Keep : LocalArtworkWrite
    data object Remove : LocalArtworkWrite
    class Embed(val bytes: ByteArray, val mimeType: String, val width: Int, val height: Int) : LocalArtworkWrite
}

internal object LocalEmbeddedTagWriter {
    const val MAX_INPUT_BYTES: Long = LevyraM4aTagWriter.MAX_INPUT_BYTES

    fun formatOf(mimeType: String, displayName: String): LocalEditableTagFormat {
        val mime = mimeType.lowercase(Locale.ROOT)
        val name = displayName.lowercase(Locale.ROOT)
        return when {
            mime.contains("mp4") || mime.contains("m4a") || name.endsWith(".m4a") || name.endsWith(".mp4") ->
                LocalEditableTagFormat.M4a
            mime.contains("mpeg") || mime.contains("mp3") || name.endsWith(".mp3") ->
                LocalEditableTagFormat.Mp3
            mime.contains("flac") || name.endsWith(".flac") ->
                LocalEditableTagFormat.Flac
            else -> LocalEditableTagFormat.Unsupported
        }
    }

    fun write(
        input: File,
        output: File,
        format: LocalEditableTagFormat,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite = LocalArtworkWrite.Keep,
        loaded: LocalTagEdits? = null
    ): LocalEmbeddedTagWriteResult {
        if (!input.isFile || input.length() <= 0L) return LocalEmbeddedTagWriteResult(false, "input_missing")
        if (input.length() > MAX_INPUT_BYTES) return LocalEmbeddedTagWriteResult(false, "input_too_large")
        if (artwork is LocalArtworkWrite.Embed && imageMimeType(artwork.bytes) == null) {
            return LocalEmbeddedTagWriteResult(false, "unsupported_artwork")
        }
        return when (format) {
            LocalEditableTagFormat.M4a -> {
                val result = LevyraM4aTagWriter.writeTags(
                    input = input,
                    output = output,
                    edits = LevyraM4aTagEdits(
                        title = edits.title.trim(),
                        artist = edits.artist.trim(),
                        album = edits.album.trim(),
                        albumArtist = edits.albumArtist.trim(),
                        genre = edits.genre.trim(),
                        year = edits.year.trim(),
                        trackNumber = edits.trackNumber.trim().toIntOrNull()?.coerceIn(0, 9_999) ?: 0,
                        discNumber = edits.discNumber.trim().toIntOrNull()?.coerceIn(0, 999) ?: 0,
                        composer = edits.composer.trim(),
                        lyricist = edits.lyricist.trim(),
                        comment = edits.comment.trim(),
                        copyright = edits.copyright.trim(),
                        lyrics = edits.lyrics?.let(::cleanLyrics),
                        artworkData = (artwork as? LocalArtworkWrite.Embed)?.bytes,
                        removeArtwork = artwork == LocalArtworkWrite.Remove
                    )
                )
                LocalEmbeddedTagWriteResult(result.success, result.reason)
            }
            LocalEditableTagFormat.Mp3 -> writeMp3(input, output, edits, artwork, unchangedFields(edits, loaded))
            LocalEditableTagFormat.Flac -> writeFlac(input, output, edits, artwork, unchangedFields(edits, loaded))
            LocalEditableTagFormat.Unsupported -> LocalEmbeddedTagWriteResult(false, "unsupported_format")
        }
    }

    private fun unchangedFields(edits: LocalTagEdits, loaded: LocalTagEdits?): Set<TagField> =
        if (loaded == null) {
            emptySet()
        } else {
            TagField.entries.filterTo(hashSetOf()) { it.value(edits).trim() == it.value(loaded).trim() }
        }

    private fun writeMp3(
        input: File,
        output: File,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite,
        unchanged: Set<TagField>
    ): LocalEmbeddedTagWriteResult {
        val size = input.length()
        val (head, tail) = try {
            RandomAccessFile(input, "r").use { file ->
                val header = file.readAt(0L, minOf(size, 10L).toInt())
                val headSize = if (isId3Header(header)) minOf(size, 10L + syncSafeInt(header, 6)) else header.size.toLong()
                file.readAt(0L, headSize.toInt()) to if (size >= 128L) file.readAt(size - 128L, 128) else ByteArray(0)
            }
        } catch (error: IOException) {
            return LocalEmbeddedTagWriteResult(false, "read_failed")
        }
        return when (val preparation = prepareMp3(head, size, tail, editedId3Frames(edits, artwork), unchanged)) {
            is Mp3Preparation.Failed ->
                LocalEmbeddedTagWriteResult(false, preparation.reason)

            is Mp3Preparation.Ready -> {
                val tag = buildId3Tag(preparation, edits, artwork)
                val id3v1 = if (preparation.hasId3v1) rewriteId3v1(tail, edits, unchanged) else ByteArray(0)
                output.parentFile?.mkdirs()
                output.outputStream().buffered().use { out ->
                    out.write(tag)
                    copyRange(input, preparation.oldTagEnd.toLong(), preparation.audioEnd, out)
                    out.write(id3v1)
                }
                LocalEmbeddedTagWriteResult(output.isFile && output.length() > 0L, "ok")
            }
        }
    }

    private fun editedId3Frames(edits: LocalTagEdits, artwork: LocalArtworkWrite): Set<String> = buildSet {
        TagField.entries.forEach { addAll(it.id3Frames) }
        if (edits.lyrics != null) add("USLT")
        if (artwork != LocalArtworkWrite.Keep) add("APIC")
    }

    private fun isId3Header(header: ByteArray): Boolean =
        header.size >= 10 && header.copyOfRange(0, 3).contentEquals("ID3".toByteArray(StandardCharsets.ISO_8859_1))

    private fun prepareMp3(
        source: ByteArray,
        fileSize: Long,
        tail: ByteArray,
        editedFrames: Set<String>,
        unchanged: Set<TagField>
    ): Mp3Preparation {
        if (fileSize < 4L) return Mp3Preparation.Failed("invalid_mp3")

        val hasId3 = isId3Header(source)
        val version = if (hasId3) source[3].toInt() and 0xFF else 4
        if (version !in 3..4) return Mp3Preparation.Failed("unsupported_id3_version")

        val flags = if (hasId3) source[5].toInt() and 0xFF else 0
        if (flags and 0xD0 != 0) return Mp3Preparation.Failed("unsupported_id3_flags")

        val oldTagEnd = existingId3End(source, hasId3)
            ?: return Mp3Preparation.Failed("invalid_id3")
        val frames = if (hasId3) {
            parseId3Frames(source, 10, oldTagEnd, version) ?: return Mp3Preparation.Failed("invalid_id3")
        } else {
            emptyList()
        }
        val keptFields = unchanged.filterTo(hashSetOf()) { field -> frames.any { it.id in field.id3Frames } }
        val keptFrames = keptFields.flatMapTo(hashSetOf()) { it.id3Frames }
        val hasId3v1 = hasId3v1(tail)
        val audioEnd = if (hasId3v1) fileSize - 128L else fileSize
        if (oldTagEnd > audioEnd) return Mp3Preparation.Failed("invalid_mp3")

        return Mp3Preparation.Ready(
            version = version,
            oldTagEnd = oldTagEnd,
            audioEnd = audioEnd,
            hasId3v1 = hasId3v1,
            preservedFrames = frames.filter { it.id !in editedFrames || it.id in keptFrames }.map { it.bytes },
            keptFields = keptFields
        )
    }

    private fun existingId3End(source: ByteArray, hasId3: Boolean): Int? {
        if (!hasId3) return 0
        val payloadSize = syncSafeInt(source, 6)
        return (10L + payloadSize.toLong())
            .takeIf { it <= source.size }
            ?.toInt()
    }

    private fun buildId3Tag(
        preparation: Mp3Preparation.Ready,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite
    ): ByteArray {
        val version = preparation.version
        val frames = ByteArrayOutputStream()
        preparation.preservedFrames.forEach { frames.write(it) }
        buildId3EditFrames(edits, version, preparation.keptFields).forEach { frames.write(it) }
        edits.lyrics?.let(::cleanLyrics)?.takeIf { it.isNotEmpty() }?.let { frames.write(id3LyricsFrame(it, version)) }
        if (artwork is LocalArtworkWrite.Embed) frames.write(id3PictureFrame(artwork, version))
        val frameBytes = frames.toByteArray()
        return ByteArrayOutputStream(frameBytes.size + 10).apply {
            write("ID3".toByteArray(StandardCharsets.ISO_8859_1))
            write(version)
            write(0)
            write(0)
            write(syncSafe(frameBytes.size))
            write(frameBytes)
        }.toByteArray()
    }

    private fun parseId3Frames(source: ByteArray, start: Int, end: Int, version: Int): List<Id3Frame>? {
        val frames = ArrayList<Id3Frame>()
        var cursor = start
        while (cursor + 10 <= end) {
            if (source.copyOfRange(cursor, minOf(cursor + 4, end)).all { it == 0.toByte() }) break
            val id = String(source, cursor, 4, StandardCharsets.ISO_8859_1)
            if (!validFrameId(id)) break
            val frameSize = if (version == 4) id3v24FrameSize(source, cursor, end) else int32be(source, cursor + 4)
            if (frameSize < 0 || cursor + 10L + frameSize > end) return null
            val frameEnd = cursor + 10 + frameSize
            val bytes = source.copyOfRange(cursor, frameEnd)
            if (version == 4) syncSafe(frameSize).copyInto(bytes, destinationOffset = 4)
            frames += Id3Frame(id, bytes)
            cursor = frameEnd
        }
        return frames
    }

    private fun buildId3EditFrames(edits: LocalTagEdits, version: Int, kept: Set<TagField>): List<ByteArray> =
        (TagField.entries - kept).mapNotNull { field ->
            val value = field.value(edits)
            when (field) {
                TagField.Comment -> value.cleanMultilineTag()?.let { id3CommentFrame(it, version) }
                TagField.Year -> value.cleanTag()?.let { id3TextFrame(if (version == 4) "TDRC" else "TYER", it, version) }
                else -> value.cleanTag()?.let { id3TextFrame(field.id3Frames.first(), it, version) }
            }
        }

    private fun id3TextFrame(id: String, value: String, version: Int): ByteArray {
        val encoding = if (version == 4) 3 else 1
        val charset = if (version == 4) StandardCharsets.UTF_8 else StandardCharsets.UTF_16
        return id3Frame(id, byteArrayOf(encoding.toByte()) + value.toByteArray(charset), version)
    }

    private fun id3CommentFrame(value: String, version: Int): ByteArray {
        val payload = if (version == 4) {
            byteArrayOf(3) +
                "eng".toByteArray(StandardCharsets.ISO_8859_1) +
                byteArrayOf(0) +
                value.toByteArray(StandardCharsets.UTF_8)
        } else {
            byteArrayOf(1) +
                "eng".toByteArray(StandardCharsets.ISO_8859_1) +
                byteArrayOf(0xFE.toByte(), 0xFF.toByte(), 0, 0) +
                value.toByteArray(StandardCharsets.UTF_16BE)
        }
        return id3Frame("COMM", payload, version)
    }

    private fun id3LyricsFrame(value: String, version: Int): ByteArray {
        val language = "eng".toByteArray(StandardCharsets.ISO_8859_1)
        val payload = if (version == 4) {
            byteArrayOf(3) + language + byteArrayOf(0) + value.toByteArray(StandardCharsets.UTF_8)
        } else {
            byteArrayOf(1) + language + byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0, 0) +
                value.toByteArray(StandardCharsets.UTF_16)
        }
        return id3Frame("USLT", payload, version)
    }

    private fun id3PictureFrame(artwork: LocalArtworkWrite.Embed, version: Int): ByteArray {
        val payload = ByteArrayOutputStream(artwork.bytes.size + 32).apply {
            write(0)
            write(artwork.mimeType.toByteArray(StandardCharsets.ISO_8859_1))
            write(0)
            write(FRONT_COVER_PICTURE_TYPE)
            write(0)
            write(artwork.bytes)
        }.toByteArray()
        return id3Frame("APIC", payload, version)
    }

    private fun id3Frame(id: String, payload: ByteArray, version: Int): ByteArray = ByteArrayOutputStream().apply {
        write(id.toByteArray(StandardCharsets.ISO_8859_1))
        write(if (version == 4) syncSafe(payload.size) else int32(payload.size))
        write(byteArrayOf(0, 0))
        write(payload)
    }.toByteArray()

    private fun hasId3v1(bytes: ByteArray): Boolean {
        val start = bytes.size - 128
        return start >= 0 &&
            bytes[start] == 'T'.code.toByte() &&
            bytes[start + 1] == 'A'.code.toByte() &&
            bytes[start + 2] == 'G'.code.toByte()
    }

    private fun rewriteId3v1(original: ByteArray, edits: LocalTagEdits, unchanged: Set<TagField>): ByteArray {
        if (original.size != 128) return original
        val out = original.copyOf()
        val hadTrack = out[125] == 0.toByte() && out[126] != 0.toByte()
        val trackChanged = TagField.Track !in unchanged
        val track = edits.trackNumber.trim().substringBefore('/').trim().toIntOrNull()?.takeIf { it in 1..255 } ?: 0
        val hasTrack = if (trackChanged) track > 0 else hadTrack
        rewriteLegacyFields(out, edits, unchanged)
        if (TagField.Comment !in unchanged) writeLegacyText(out, 97, if (hasTrack) 28 else 30, edits.comment)
        if (trackChanged && hasTrack) {
            out[125] = 0
            out[126] = track.toByte()
        } else if (trackChanged && hadTrack && TagField.Comment in unchanged) {
            out[126] = 0
        }
        return out
    }

    private fun rewriteLegacyFields(target: ByteArray, edits: LocalTagEdits, unchanged: Set<TagField>) {
        if (TagField.Title !in unchanged) writeLegacyText(target, 3, 30, edits.title)
        if (TagField.Artist !in unchanged) writeLegacyText(target, 33, 30, edits.artist)
        if (TagField.Album !in unchanged) writeLegacyText(target, 63, 30, edits.album)
        if (TagField.Year !in unchanged) writeLegacyText(target, 93, 4, edits.year)
    }

    private fun writeLegacyText(target: ByteArray, offset: Int, length: Int, value: String) {
        if (StandardCharsets.ISO_8859_1.newEncoder().canEncode(value.trim())) {
            writeFixedLatin1(target, offset, length, value)
        } else {
            java.util.Arrays.fill(target, offset, offset + length, 0.toByte())
        }
    }

    private fun writeFixedLatin1(target: ByteArray, offset: Int, length: Int, value: String) {
        java.util.Arrays.fill(target, offset, offset + length, 0.toByte())
        val raw = value.trim().toByteArray(StandardCharsets.ISO_8859_1)
        System.arraycopy(raw, 0, target, offset, minOf(raw.size, length))
    }

    private fun writeFlac(
        input: File,
        output: File,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite,
        unchanged: Set<TagField>
    ): LocalEmbeddedTagWriteResult {
        val fileSize = input.length()
        val blocks = ArrayList<FlacBlock>()
        var cursor = 4L
        try {
            RandomAccessFile(input, "r").use { file ->
                if (fileSize < 8L || String(file.readAt(0L, 4), StandardCharsets.ISO_8859_1) != "fLaC") {
                    return LocalEmbeddedTagWriteResult(false, "invalid_flac")
                }
                var last = false
                while (!last) {
                    if (cursor + 4L > fileSize) return LocalEmbeddedTagWriteResult(false, "invalid_flac")
                    val blockHeader = file.readAt(cursor, 4)
                    val header = blockHeader[0].toInt() and 0xFF
                    last = header and 0x80 != 0
                    val type = header and 0x7F
                    val size = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                        ((blockHeader[2].toInt() and 0xFF) shl 8) or
                        (blockHeader[3].toInt() and 0xFF)
                    val payloadStart = cursor + 4L
                    val end = payloadStart + size
                    if (end > fileSize) return LocalEmbeddedTagWriteResult(false, "invalid_flac")
                    blocks += FlacBlock(type, file.readAt(payloadStart, size))
                    cursor = end
                    if (blocks.size > 256) return LocalEmbeddedTagWriteResult(false, "invalid_flac")
                }
            }
        } catch (error: IOException) {
            return LocalEmbeddedTagWriteResult(false, "read_failed")
        }
        if (blocks.firstOrNull()?.type != 0) return LocalEmbeddedTagWriteResult(false, "streaminfo_missing")

        val rewritten = rewriteFlacBlocks(blocks, edits, artwork, unchanged)
            ?: return LocalEmbeddedTagWriteResult(false, "invalid_vorbis_comment")

        if (rewritten.any { it.payload.size > 0xFF_FFFF }) {
            return LocalEmbeddedTagWriteResult(false, "flac_metadata_too_large")
        }
        output.parentFile?.mkdirs()
        output.outputStream().buffered().use { out ->
            out.write("fLaC".toByteArray(StandardCharsets.ISO_8859_1))
            rewritten.forEachIndexed { index, block ->
                val header = block.type or if (index == rewritten.lastIndex) 0x80 else 0
                out.write(header)
                out.write((block.payload.size ushr 16) and 0xFF)
                out.write((block.payload.size ushr 8) and 0xFF)
                out.write(block.payload.size and 0xFF)
                out.write(block.payload)
            }
            copyRange(input, cursor, fileSize, out)
        }
        return LocalEmbeddedTagWriteResult(output.isFile && output.length() > 0L, "ok")
    }

    private fun rewriteFlacBlocks(
        blocks: List<FlacBlock>,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite,
        unchanged: Set<TagField>
    ): List<FlacBlock>? {
        val editedKeys = editedVorbisKeys(edits, artwork)
        val dropPictures = artwork != LocalArtworkWrite.Keep
        val commentIndex = blocks.indexOfFirst { it.type == 4 }
        val rewritten = ArrayList<FlacBlock>(blocks.size + 2)
        blocks.forEachIndexed { index, block ->
            when {
                index == commentIndex -> rewritten += FlacBlock(
                    4,
                    rewriteVorbisComment(block.payload, edits, editedKeys, unchanged) ?: return null
                )
                block.type == 4 -> Unit
                dropPictures && block.type == FLAC_PICTURE_BLOCK -> Unit
                else -> rewritten += block
            }
        }
        if (commentIndex < 0) rewritten += FlacBlock(4, createVorbisComment(edits))
        if (artwork is LocalArtworkWrite.Embed) rewritten += FlacBlock(FLAC_PICTURE_BLOCK, flacPicture(artwork))
        return rewritten
    }

    private fun editedVorbisKeys(edits: LocalTagEdits, artwork: LocalArtworkWrite): Set<String> = buildSet {
        TagField.entries.forEach { addAll(it.vorbisKeys) }
        if (edits.lyrics != null) addAll(VORBIS_LYRICS_KEYS)
        if (artwork != LocalArtworkWrite.Keep) addAll(VORBIS_PICTURE_KEYS)
    }

    private fun flacPicture(artwork: LocalArtworkWrite.Embed): ByteArray {
        val mime = artwork.mimeType.toByteArray(StandardCharsets.US_ASCII)
        return ByteArrayOutputStream(artwork.bytes.size + mime.size + 32).apply {
            write(int32(FRONT_COVER_PICTURE_TYPE))
            write(int32(mime.size))
            write(mime)
            write(int32(0))
            write(int32(artwork.width.coerceAtLeast(0)))
            write(int32(artwork.height.coerceAtLeast(0)))
            write(int32(if (artwork.mimeType == "image/png") 32 else 24))
            write(int32(0))
            write(int32(artwork.bytes.size))
            write(artwork.bytes)
        }.toByteArray()
    }

    private fun rewriteVorbisComment(
        payload: ByteArray,
        edits: LocalTagEdits,
        editedKeys: Set<String>,
        unchanged: Set<TagField>
    ): ByteArray? {
        var cursor = 0
        if (payload.size < 8) return null
        val vendorSize = int32le(payload, cursor)
        cursor += 4
        if (vendorSize < 0 || vendorSize > payload.size - cursor) return null
        val vendor = payload.copyOfRange(cursor, cursor + vendorSize)
        cursor += vendorSize
        if (cursor + 4 > payload.size) return null
        val count = int32le(payload, cursor)
        cursor += 4
        if (count < 0 || count > 50_000) return null

        val entries = ArrayList<Pair<String, String>>()
        repeat(count) {
            if (cursor + 4 > payload.size) return null
            val size = int32le(payload, cursor)
            cursor += 4
            if (size < 0 || size > payload.size - cursor) return null
            val entry = String(payload, cursor, size, StandardCharsets.UTF_8)
            cursor += size
            val key = entry.substringBefore('=', "").trim().uppercase(Locale.ROOT)
            entries += key to entry
        }
        val keptFields = unchanged.filterTo(hashSetOf()) { field -> entries.any { it.first in field.vorbisKeys } }
        val keptKeys = keptFields.flatMapTo(hashSetOf()) { it.vorbisKeys }
        val preserved = entries.filter { (key, _) -> key !in editedKeys || key in keptKeys }.map { it.second }
        return encodeVorbisComment(vendor, preserved + vorbisEditEntries(edits, keptFields))
    }

    private fun createVorbisComment(edits: LocalTagEdits): ByteArray =
        encodeVorbisComment("Levyra".toByteArray(StandardCharsets.UTF_8), vorbisEditEntries(edits, emptySet()))

    private fun vorbisEditEntries(edits: LocalTagEdits, kept: Set<TagField>): List<String> = buildList {
        (TagField.entries - kept).forEach { field ->
            field.value(edits).cleanTag()?.let { add("${field.vorbisKeys.first()}=$it") }
        }
        edits.lyrics?.let(::cleanLyrics)?.takeIf { it.isNotEmpty() }?.let { add("LYRICS=$it") }
    }

    fun verify(
        output: File,
        edits: LocalTagEdits,
        artwork: LocalArtworkWrite = LocalArtworkWrite.Keep,
        source: File? = null,
        loaded: LocalTagEdits? = null
    ): Boolean {
        if (!output.isFile || output.length() <= 0L) return false
        val tags = LocalDeepTagReader.readTagMap(output)
        val sourceTags = source?.let(LocalDeepTagReader::readTagMap).orEmpty()
        val unchanged = unchangedFields(edits, loaded)
        val fieldsMatch = TagField.entries.all { field ->
            val key = field.vorbisKeys.first()
            val expected = field.value(edits)
            val kept = field in unchanged &&
                field.vorbisKeys.any { it in sourceTags } &&
                field.vorbisKeys.all { tags[it] == sourceTags[it] }
            kept || when (field) {
                TagField.Track -> numberMatches(tags[key], expected, MAX_TRACK_NUMBER)
                TagField.Disc -> numberMatches(tags[key], expected, MAX_DISC_NUMBER)
                else -> tagMatches(tags[key], expected)
            }
        }
        return fieldsMatch && lyricsMatch(output, edits.lyrics) && artworkMatches(output, tags, artwork)
    }

    private fun tagMatches(actual: String?, expected: String): Boolean {
        val wanted = expected.verificationForm()
        if (wanted.isEmpty()) return true
        val found = actual?.verificationForm() ?: return false
        return found == wanted || found.split("; ").any { it == wanted }
    }

    private fun numberMatches(actual: String?, expected: String, max: Int): Boolean {
        val wanted = expected.trim().toIntOrNull()?.takeIf { it in 1..max } ?: return true
        return actual?.substringBefore('/')?.trim()?.toIntOrNull() == wanted
    }

    private fun lyricsMatch(output: File, lyrics: String?): Boolean =
        lyrics == null || LocalDeepTagReader.readEmbeddedLyrics(output) == cleanLyrics(lyrics)

    private fun artworkMatches(
        output: File,
        tags: Map<String, String>,
        artwork: LocalArtworkWrite
    ): Boolean = when (artwork) {
        LocalArtworkWrite.Keep -> true
        LocalArtworkWrite.Remove ->
            tags.keys.none { it in VORBIS_PICTURE_KEYS } && !LocalDeepTagReader.hasEmbeddedArtwork(output)
        is LocalArtworkWrite.Embed -> LocalDeepTagReader.readEmbeddedArtwork(output)
            ?.let { embedded -> imageMimeType(embedded) != null && embedded.contentEquals(artwork.bytes) } == true
    }

    private fun String.verificationForm(): String = replace(VERIFY_WHITESPACE, " ").trim().take(VERIFIED_TAG_CHARS)

    fun imageMimeType(bytes: ByteArray): String? = when {
        bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "image/jpeg"
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> "image/png"
        else -> null
    }

    fun cleanLyrics(raw: String): String = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lineSequence()
        .map { it.trimEnd() }
        .joinToString("\n")
        .trim()
        .take(LocalDeepTagReader.MAX_LYRICS_CHARS)

    private fun encodeVorbisComment(vendor: ByteArray, entries: List<String>): ByteArray = ByteArrayOutputStream().apply {
        write(int32le(vendor.size))
        write(vendor)
        write(int32le(entries.size))
        entries.forEach { entry ->
            val raw = entry.toByteArray(StandardCharsets.UTF_8)
            write(int32le(raw.size))
            write(raw)
        }
    }.toByteArray()

    private fun String.cleanTag(maxLength: Int = 4_096): String? {
        val value = trim().replace(Regex("[ \\t]+"), " ").take(maxLength).trim()
        return value.takeIf { it.isNotBlank() }
    }

    private fun String.cleanMultilineTag(): String? {
        val value = lineSequence()
            .map { it.trim().replace(Regex("[ \\t]+"), " ") }
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .take(4_096)
            .trim()
        return value.takeIf { it.isNotBlank() }
    }

    private fun validFrameId(id: String): Boolean =
        id.length == 4 && id.all { it in 'A'..'Z' || it in '0'..'9' }

    private fun syncSafeInt(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return -1
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun syncSafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun int32be(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return -1
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun int32le(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return -1
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun int32(value: Int): ByteArray = byteArrayOf(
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

    private fun RandomAccessFile.readAt(position: Long, length: Int): ByteArray {
        seek(position)
        return ByteArray(length).also(::readFully)
    }

    private fun copyRange(input: File, from: Long, to: Long, out: OutputStream) {
        input.inputStream().use { stream ->
            var skipped = 0L
            while (skipped < from) {
                val step = stream.skip(from - skipped)
                if (step <= 0L) throw EOFException("copy_range_skip")
                skipped += step
            }
            var remaining = to - from
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
            while (remaining > 0L) {
                val read = stream.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (read < 0) throw EOFException("copy_range_read")
                out.write(buffer, 0, read)
                remaining -= read
            }
        }
    }

    private sealed interface Mp3Preparation {
        data class Ready(
            val version: Int,
            val oldTagEnd: Int,
            val audioEnd: Long,
            val hasId3v1: Boolean,
            val preservedFrames: List<ByteArray>,
            val keptFields: Set<TagField>
        ) : Mp3Preparation

        data class Failed(val reason: String) : Mp3Preparation
    }

    private data class FlacBlock(val type: Int, val payload: ByteArray)

    private class Id3Frame(val id: String, val bytes: ByteArray)

    private enum class TagField(
        val vorbisKeys: Set<String>,
        val id3Frames: Set<String>,
        val value: (LocalTagEdits) -> String
    ) {
        Title(setOf("TITLE"), setOf("TIT2"), LocalTagEdits::title),
        Artist(setOf("ARTIST"), setOf("TPE1"), LocalTagEdits::artist),
        Album(setOf("ALBUM"), setOf("TALB"), LocalTagEdits::album),
        AlbumArtist(setOf("ALBUMARTIST", "ALBUM ARTIST"), setOf("TPE2"), LocalTagEdits::albumArtist),
        Genre(setOf("GENRE"), setOf("TCON"), LocalTagEdits::genre),
        Year(setOf("DATE", "YEAR"), setOf("TDRC", "TYER"), LocalTagEdits::year),
        Track(setOf("TRACKNUMBER", "TRACK"), setOf("TRCK"), LocalTagEdits::trackNumber),
        Disc(setOf("DISCNUMBER", "DISC"), setOf("TPOS"), LocalTagEdits::discNumber),
        Composer(setOf("COMPOSER"), setOf("TCOM"), LocalTagEdits::composer),
        Lyricist(setOf("LYRICIST", "WRITER", "SONGWRITER"), setOf("TEXT"), LocalTagEdits::lyricist),
        Comment(setOf("COMMENT", "DESCRIPTION"), setOf("COMM"), LocalTagEdits::comment),
        Copyright(setOf("COPYRIGHT"), setOf("TCOP"), LocalTagEdits::copyright)
    }

    private const val FRONT_COVER_PICTURE_TYPE = 3
    private const val VERIFIED_TAG_CHARS = 1_024
    private const val MAX_TRACK_NUMBER = 9_999
    private const val MAX_DISC_NUMBER = 999
    private val VERIFY_WHITESPACE = Regex("\\s+")
    private const val FLAC_PICTURE_BLOCK = 6
    private val VORBIS_LYRICS_KEYS = setOf("LYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS")
    private val VORBIS_PICTURE_KEYS = setOf("METADATA_BLOCK_PICTURE", "COVERART", "COVERARTMIME")
}
