package com.luc4n3x.levyra.diagnostics

import com.luc4n3x.levyra.player.sabr.PROTO_WIRE_LENGTH_DELIMITED
import com.luc4n3x.levyra.player.sabr.PROTO_WIRE_VARINT
import com.luc4n3x.levyra.player.sabr.ProtoReader

internal const val MAX_TOMBSTONE_BYTES = 4 * 1024 * 1024

private const val CRASHING_THREAD_FRAMES = 64
private const val MAIN_THREAD_FRAMES = 24

private data class TombstoneFrame(
    val relPc: Long,
    val functionName: String,
    val functionOffset: Long,
    val fileName: String,
    val buildId: String
)

private data class TombstoneThread(val id: Int, val name: String, val frames: List<TombstoneFrame>)

private class TombstoneData {
    var pid = 0
    var tid = 0
    var signal = ""
    var abortMessage = ""
    val causes = mutableListOf<String>()
    val threads = mutableListOf<TombstoneThread>()
    var complete = true
}

internal fun formatNativeTombstone(bytes: ByteArray): String? {
    val data = TombstoneData()
    runCatching { readTombstone(bytes, data) }.onFailure { data.complete = false }
    if (data.signal.isEmpty() && data.abortMessage.isEmpty() && data.threads.isEmpty()) return null
    val crashing = data.threads.firstOrNull { it.id == data.tid }
    val main = data.threads.firstOrNull { it.id == data.pid }?.takeIf { it !== crashing }
    return buildString {
        if (data.signal.isNotEmpty()) appendLine("Signal: ${data.signal}")
        if (data.abortMessage.isNotEmpty()) appendLine("Abort message: '${data.abortMessage}'")
        data.causes.forEach { appendLine("Cause: $it") }
        crashing?.let { appendThread("Crashing thread", it, CRASHING_THREAD_FRAMES) }
        main?.let { appendThread("Main thread", it, MAIN_THREAD_FRAMES) }
        append("[Native tombstone: ${data.threads.size} threads")
        if (!data.complete) append(", truncated")
        append("]")
    }
}

private fun StringBuilder.appendThread(label: String, thread: TombstoneThread, limit: Int) {
    appendLine()
    appendLine("$label: \"${thread.name}\" tid=${thread.id}")
    thread.frames.take(limit).forEachIndexed { index, frame ->
        append("  #").append(index.toString().padStart(2, '0'))
        append(" pc ").append(java.lang.Long.toHexString(frame.relPc).padStart(16, '0'))
        append("  ").append(frame.fileName)
        if (frame.functionName.isNotEmpty()) append(" (").append(frame.functionName).append('+').append(frame.functionOffset).append(')')
        if (frame.buildId.isNotEmpty()) append(" (BuildId: ").append(frame.buildId).append(')')
        appendLine()
    }
    if (thread.frames.size > limit) appendLine("  [${thread.frames.size - limit} more frames]")
}

private fun readTombstone(bytes: ByteArray, data: TombstoneData) {
    val reader = ProtoReader(bytes, 0, bytes.size)
    while (reader.next()) {
        when {
            reader.field == 5 && reader.wireType == PROTO_WIRE_VARINT -> data.pid = reader.readVarintValue().toInt()
            reader.field == 6 && reader.wireType == PROTO_WIRE_VARINT -> data.tid = reader.readVarintValue().toInt()
            reader.field == 10 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> data.signal = readSignal(reader.readBytesValue())
            reader.field == 14 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> data.abortMessage = reader.readStringValue()
            reader.field == 15 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> readCause(reader.readBytesValue())?.let(data.causes::add)
            reader.field == 16 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> readThreadEntry(reader.readBytesValue())?.let(data.threads::add)
            else -> reader.skipValue()
        }
    }
}

private fun readSignal(bytes: ByteArray): String {
    val reader = ProtoReader(bytes, 0, bytes.size)
    var number = 0L
    var name = ""
    var code = 0L
    var codeName = ""
    var hasFaultAddress = false
    var faultAddress = 0L
    while (reader.next()) {
        when {
            reader.field == 1 && reader.wireType == PROTO_WIRE_VARINT -> number = reader.readVarintValue()
            reader.field == 2 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> name = reader.readStringValue()
            reader.field == 3 && reader.wireType == PROTO_WIRE_VARINT -> code = reader.readVarintValue()
            reader.field == 4 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> codeName = reader.readStringValue()
            reader.field == 8 && reader.wireType == PROTO_WIRE_VARINT -> hasFaultAddress = reader.readVarintValue() != 0L
            reader.field == 9 && reader.wireType == PROTO_WIRE_VARINT -> faultAddress = reader.readVarintValue()
            else -> reader.skipValue()
        }
    }
    val fault = if (hasFaultAddress) ", fault addr 0x${java.lang.Long.toHexString(faultAddress)}" else ""
    return "$number ($name), code ${code.toInt()} ($codeName)$fault"
}

private fun readCause(bytes: ByteArray): String? {
    val reader = ProtoReader(bytes, 0, bytes.size)
    while (reader.next()) {
        if (reader.field == 1 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED) return reader.readStringValue()
        reader.skipValue()
    }
    return null
}

private fun readThreadEntry(bytes: ByteArray): TombstoneThread? {
    val reader = ProtoReader(bytes, 0, bytes.size)
    var thread: TombstoneThread? = null
    while (reader.next()) {
        if (reader.field == 2 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED) thread = readThread(reader.readBytesValue())
        else reader.skipValue()
    }
    return thread
}

private fun readThread(bytes: ByteArray): TombstoneThread {
    val reader = ProtoReader(bytes, 0, bytes.size)
    var id = 0
    var name = ""
    val frames = mutableListOf<TombstoneFrame>()
    while (reader.next()) {
        when {
            reader.field == 1 && reader.wireType == PROTO_WIRE_VARINT -> id = reader.readVarintValue().toInt()
            reader.field == 2 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> name = reader.readStringValue()
            reader.field == 4 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> frames += readFrame(reader.readBytesValue())
            else -> reader.skipValue()
        }
    }
    return TombstoneThread(id, name, frames)
}

private fun readFrame(bytes: ByteArray): TombstoneFrame {
    val reader = ProtoReader(bytes, 0, bytes.size)
    var relPc = 0L
    var functionName = ""
    var functionOffset = 0L
    var fileName = ""
    var buildId = ""
    while (reader.next()) {
        when {
            reader.field == 1 && reader.wireType == PROTO_WIRE_VARINT -> relPc = reader.readVarintValue()
            reader.field == 4 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> functionName = reader.readStringValue()
            reader.field == 5 && reader.wireType == PROTO_WIRE_VARINT -> functionOffset = reader.readVarintValue()
            reader.field == 6 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> fileName = reader.readStringValue()
            reader.field == 8 && reader.wireType == PROTO_WIRE_LENGTH_DELIMITED -> buildId = reader.readStringValue()
            else -> reader.skipValue()
        }
    }
    return TombstoneFrame(relPc, functionName, functionOffset, publicLibraryName(fileName), buildId)
}

private fun publicLibraryName(fileName: String): String =
    if (fileName.startsWith("/data/")) fileName.substringAfterLast('/') else fileName
