package com.luc4n3x.levyra.player.automix

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.luc4n3x.levyra.automix.render.MixRenderer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToLong

enum class AutoMixRenderStatus { ARMED, MIXING, DRAINED, REJECTED, CANCELLED }

class AutoMixRenderSession(val renderer: MixRenderer, val generation: Long) {
    private val state = AtomicReference(AutoMixRenderStatus.ARMED)

    val status: AutoMixRenderStatus get() = state.get()

    @Volatile
    var renderedMixSeconds: Double = 0.0
        internal set

    @Volatile
    var peakLevel: Float = 0f
        internal set

    val plan get() = renderer.plan

    val active: Boolean
        get() = status == AutoMixRenderStatus.ARMED || status == AutoMixRenderStatus.MIXING

    internal fun move(from: AutoMixRenderStatus, to: AutoMixRenderStatus): Boolean = state.compareAndSet(from, to)

    internal fun stop() {
        state.updateAndGet { if (it == AutoMixRenderStatus.REJECTED) it else AutoMixRenderStatus.CANCELLED }
    }
}

@UnstableApi
class AutoMixAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var enabled: Boolean = false

    @Volatile
    var configuredSampleRate: Int = 0
        private set

    private val pending = AtomicReference<AutoMixRenderSession?>(null)
    private var session: AutoMixRenderSession? = null
    private var trackFrame = 0L
    private var bytesPerFrame = 4
    private var floatInput = FloatArray(0)
    private val renderBuffer = FloatArray(RENDER_FRAMES * 2)

    fun arm(next: AutoMixRenderSession): Boolean {
        if (!enabled || configuredSampleRate != next.renderer.sampleRate) {
            next.move(AutoMixRenderStatus.ARMED, AutoMixRenderStatus.REJECTED)
            return false
        }
        pending.getAndSet(next)?.stop()
        return true
    }

    fun cancel(target: AutoMixRenderSession) {
        pending.compareAndSet(target, null)
        target.stop()
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        configuredSampleRate = 0
        if (!enabled) return AudioFormat.NOT_SET
        val supported = inputAudioFormat.channelCount == 2 &&
            (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT)
        if (!supported) return AudioFormat.NOT_SET
        bytesPerFrame = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 8 else 4
        configuredSampleRate = inputAudioFormat.sampleRate
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val frames = inputBuffer.remaining() / bytesPerFrame
        if (frames == 0) return
        val current = adoptSession()
        if (current == null) {
            passThrough(inputBuffer, frames)
            trackFrame += frames
            return
        }
        val renderer = current.renderer
        val start = inputBuffer.position()
        if (current.status == AutoMixRenderStatus.ARMED) {
            val captureNeeded = trackFrame + frames > renderer.captureStartFrame
            if (captureNeeded) capture(inputBuffer, start, frames, renderer)
            val cueOffset = renderer.cueFrame - trackFrame
            if (cueOffset < frames && current.move(AutoMixRenderStatus.ARMED, AutoMixRenderStatus.MIXING)) {
                val passFrames = cueOffset.coerceAtLeast(0L).toInt()
                if (passFrames > 0) {
                    inputBuffer.limit(start + passFrames * bytesPerFrame)
                    passThrough(inputBuffer, passFrames)
                }
                inputBuffer.limit(start + frames * bytesPerFrame)
            } else {
                passThrough(inputBuffer, frames)
            }
        } else {
            if (current.status == AutoMixRenderStatus.MIXING && renderer.wantsOutgoing()) {
                capture(inputBuffer, start, frames, renderer)
            }
        }
        inputBuffer.position(start + frames * bytesPerFrame)
        trackFrame += frames
    }

    override fun getOutput(): ByteBuffer {
        val current = session
        if (current != null && current.status == AutoMixRenderStatus.MIXING && !hasPendingOutput()) render(current)
        return super.getOutput()
    }

    override fun isEnded(): Boolean {
        val current = session
        if (current != null && current.status == AutoMixRenderStatus.MIXING) return false
        return super.isEnded()
    }

    override fun onQueueEndOfStream() {
        val current = session ?: return
        when (current.status) {
            AutoMixRenderStatus.MIXING -> current.renderer.endOutgoing()
            AutoMixRenderStatus.ARMED -> {
                current.stop()
                session = null
            }
            else -> Unit
        }
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        val rate = inputAudioFormat.sampleRate
        trackFrame = if (rate > 0) (streamMetadata.positionOffsetUs * rate / 1_000_000.0).roundToLong() else 0L
        dropSessions()
    }

    override fun onReset() {
        dropSessions()
        trackFrame = 0L
        configuredSampleRate = 0
        floatInput = FloatArray(0)
    }

    private fun dropSessions() {
        session?.stop()
        session = null
        pending.getAndSet(null)?.stop()
    }

    private fun adoptSession(): AutoMixRenderSession? {
        val current = session
        if (current != null && current.status != AutoMixRenderStatus.CANCELLED) return current
        session = null
        val next = pending.getAndSet(null) ?: return null
        if (next.status != AutoMixRenderStatus.ARMED || next.renderer.sampleRate != inputAudioFormat.sampleRate || trackFrame > next.renderer.captureStartFrame) {
            next.move(AutoMixRenderStatus.ARMED, AutoMixRenderStatus.REJECTED)
            return null
        }
        session = next
        return next
    }

    private fun capture(input: ByteBuffer, start: Int, frames: Int, renderer: MixRenderer) {
        if (floatInput.size < frames * 2) floatInput = FloatArray(frames * 2)
        val order = input.order(ByteOrder.nativeOrder())
        if (bytesPerFrame == 8) {
            for (index in 0 until frames * 2) floatInput[index] = order.getFloat(start + index * 4)
        } else {
            for (index in 0 until frames * 2) floatInput[index] = order.getShort(start + index * 2) / 32768f
        }
        renderer.pushOutgoing(trackFrame, floatInput, frames)
    }

    private fun passThrough(input: ByteBuffer, frames: Int) {
        val output = replaceOutputBuffer(frames * bytesPerFrame)
        output.put(input)
        output.flip()
    }

    private fun render(current: AutoMixRenderSession) {
        val renderer = current.renderer
        if (renderer.regionExhausted || renderer.mixSeconds > renderer.plan.handoverMixSeconds + DRAIN_GRACE_SECONDS) {
            current.move(AutoMixRenderStatus.MIXING, AutoMixRenderStatus.DRAINED)
            return
        }
        val frames = renderer.render(renderBuffer, RENDER_FRAMES)
        current.renderedMixSeconds = renderer.mixSeconds
        current.peakLevel = renderer.peakLevel
        if (frames == 0) return
        val output = replaceOutputBuffer(frames * bytesPerFrame).order(ByteOrder.nativeOrder())
        if (bytesPerFrame == 8) {
            for (index in 0 until frames * 2) output.putFloat(renderBuffer[index])
        } else {
            for (index in 0 until frames * 2) {
                output.putShort((renderBuffer[index] * 32767f).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        output.flip()
    }

    private companion object {
        const val RENDER_FRAMES = 1024
        const val DRAIN_GRACE_SECONDS = 8.0
    }
}
