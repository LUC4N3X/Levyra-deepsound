package com.luc4n3x.levyra.automix.render

import com.luc4n3x.levyra.automix.dsp.StereoBiquad
import com.luc4n3x.levyra.automix.dsp.periodicHann
import com.luc4n3x.levyra.automix.plan.DeckAutomation
import com.luc4n3x.levyra.automix.plan.TransitionPlan
import java.util.Arrays
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

class PcmRegion(val samples: ShortArray, val frames: Int, val sampleRate: Int, val startSeconds: Double, val gain: Float = 1f) {
    init {
        require(frames >= 0 && samples.size >= frames * 2 && gain >= 0f)
    }
}

internal interface FrameSource {
    fun left(frame: Long): Float
    fun right(frame: Long): Float
    fun available(frame: Long): Boolean
}

internal class Grain(sampleRate: Int) {
    val size: Int = Integer.highestOneBit((sampleRate * 0.045).toInt()).coerceIn(512, 4096)
    val hop: Int = size / 2
    val search: Int = (sampleRate * 0.012).toInt()
    val window: FloatArray = periodicHann(size)
}

internal class WsolaDeck(
    private val grain: Grain,
    private val source: FrameSource,
    private val sourceFrameAt: (Long) -> Double,
    private val rateAt: (Long) -> Double
) {
    private val size = grain.size
    private val hop = grain.hop
    private val search = grain.search
    private val ola = FloatArray(size * 2)
    private val pending = FloatArray(hop * 2)
    private var pendingRead = hop
    private var outputFrame = 0L
    private var previousStart = Long.MIN_VALUE
    private val reference = FloatArray(hop)
    private val candidates = FloatArray(hop + 2 * search)

    var driftFrames: Double = 0.0
        private set

    fun read(output: FloatArray, offset: Int, frames: Int): Int {
        var written = 0
        while (written < frames) {
            if (pendingRead >= hop && !synthesize()) break
            val take = min(frames - written, hop - pendingRead)
            System.arraycopy(pending, pendingRead * 2, output, (offset + written) * 2, take * 2)
            pendingRead += take
            written += take
        }
        return written
    }

    private fun synthesize(): Boolean {
        val target = sourceFrameAt(outputFrame + hop) - hop
        if (previousStart == Long.MIN_VALUE) {
            val first = floor(sourceFrameAt(0)).toLong() - hop
            if (!source.available(max(first + size, floor(target).toLong() + search + size))) return false
            addGrain(first)
            previousStart = first
            shift()
        } else if (!source.available(floor(target).toLong() + search + size)) {
            return false
        }
        val natural = previousStart + hop
        val start = if (abs(rateAt(outputFrame + hop) - 1.0) < RATE_EPSILON && abs(target - natural) <= search) {
            natural
        } else {
            align(target.roundToLong(), natural)
        }
        addGrain(start)
        previousStart = start
        driftFrames = start - target
        System.arraycopy(ola, 0, pending, 0, hop * 2)
        shift()
        pendingRead = 0
        outputFrame += hop
        return true
    }

    private fun shift() {
        System.arraycopy(ola, hop * 2, ola, 0, hop * 2)
        Arrays.fill(ola, hop * 2, size * 2, 0f)
    }

    private fun addGrain(start: Long) {
        for (index in 0 until size) {
            val weight = grain.window[index]
            ola[index * 2] += source.left(start + index) * weight
            ola[index * 2 + 1] += source.right(start + index) * weight
        }
    }

    private fun align(target: Long, natural: Long): Long {
        for (index in 0 until hop) reference[index] = source.left(natural + index) + source.right(natural + index)
        val base = target - search
        for (index in candidates.indices) candidates[index] = source.left(base + index) + source.right(base + index)
        var coarse = search
        var coarseScore = Double.NEGATIVE_INFINITY
        var offset = 0
        while (offset <= 2 * search) {
            val score = score(offset, COARSE_STRIDE)
            if (score > coarseScore) {
                coarseScore = score
                coarse = offset
            }
            offset += COARSE_STRIDE
        }
        var best = coarse
        var bestScore = score(coarse, 1)
        for (fine in max(0, coarse - COARSE_STRIDE + 1)..min(2 * search, coarse + COARSE_STRIDE - 1)) {
            val score = score(fine, 1)
            if (score > bestScore) {
                bestScore = score
                best = fine
            }
        }
        return base + best
    }

    private fun score(offset: Int, stride: Int): Double {
        var correlation = 0.0
        var energy = 1e-9
        var index = 0
        while (index < hop) {
            val candidate = candidates[offset + index]
            correlation += candidate * reference[index]
            energy += candidate * candidate
            index += stride
        }
        return correlation / sqrt(energy)
    }

    private companion object {
        const val COARSE_STRIDE = 4
        const val RATE_EPSILON = 1e-4
    }
}

internal class DeckChannel(private val sampleRate: Int, private val automation: DeckAutomation) {
    private val bass = StereoBiquad()
    private val highPass = StereoBiquad()
    private val lowPass = StereoBiquad()
    private var lastBass = Float.NaN
    private var lastHighPass = Float.NaN
    private var lastLowPass = Float.NaN

    fun process(buffer: FloatArray, frames: Int, startSeconds: Double, endSeconds: Double) {
        val middle = (startSeconds + endSeconds) / 2
        val bassDb = automation.bassDb.at(middle)
        if (bassDb != lastBass) {
            if (bassDb > -0.05f) bass.bypass() else {
                if (bass.bypassed) bass.reset()
                bass.lowShelf(sampleRate, BASS_SHELF_HZ, bassDb.toDouble())
            }
            lastBass = bassDb
        }
        val highPassHz = automation.highPassHz.at(middle)
        if (highPassHz != lastHighPass) {
            if (highPassHz <= OPEN_HIGH_PASS_HZ) highPass.bypass() else {
                if (highPass.bypassed) highPass.reset()
                highPass.highPass(sampleRate, highPassHz.toDouble())
            }
            lastHighPass = highPassHz
        }
        val lowPassHz = automation.lowPassHz.at(middle)
        if (lowPassHz != lastLowPass) {
            if (lowPassHz >= min(OPEN_LOW_PASS_HZ, sampleRate * 0.45f)) lowPass.bypass() else {
                if (lowPass.bypassed) lowPass.reset()
                lowPass.lowPass(sampleRate, lowPassHz.toDouble())
            }
            lastLowPass = lowPassHz
        }
        bass.process(buffer, 0, frames)
        highPass.process(buffer, 0, frames)
        lowPass.process(buffer, 0, frames)
        val startGain = equalPower(automation.fader.at(startSeconds))
        val endGain = equalPower(automation.fader.at(endSeconds))
        for (frame in 0 until frames) {
            val gain = startGain + (endGain - startGain) * frame / frames
            buffer[frame * 2] *= gain
            buffer[frame * 2 + 1] *= gain
        }
    }

    private fun equalPower(position: Float): Float = sin(position.coerceIn(0f, 1f) * (PI.toFloat() / 2f))

    private companion object {
        const val BASS_SHELF_HZ = 180.0
        const val OPEN_HIGH_PASS_HZ = 25f
        const val OPEN_LOW_PASS_HZ = 19_000f
    }
}

class MixRenderer(val plan: TransitionPlan, val sampleRate: Int, private val incoming: PcmRegion) {
    private val grain = Grain(sampleRate)
    private val loopStartFrame = plan.loop?.let { frameOf(it.startSeconds) }
    private val loopEndFrame = plan.loop?.let { frameOf(it.endSeconds) }
    private val seamFrames = max(1, (sampleRate * SEAM_SECONDS).toInt())
    private val regionStartFrame = frameOf(incoming.startSeconds)
    private val incomingScale = incoming.gain / 32768f
    private val incomingStartMixFrame = frameOf(plan.inStartMixSeconds)

    val cueFrame: Long = frameOf(plan.outCueSeconds)
    val captureStartFrame: Long = cueFrame - grain.size
    val captureEndFrame: Long = loopEndFrame?.plus(grain.size)
        ?: (floor(plan.outMapping.trackTime(plan.outEndMixSeconds + END_MARGIN_SECONDS) * sampleRate).toLong() + grain.size + grain.search)

    private val capture = ShortArray((min(captureEndFrame - captureStartFrame, sampleRate.toLong() * MAX_CAPTURE_SECONDS).coerceAtLeast(0L) * 2).toInt())
    private val captureLimitFrame = captureStartFrame + capture.size / 2
    private var capturedUntil = captureStartFrame
    private var outgoingEnded = false

    private val outgoingSource = object : FrameSource {
        override fun left(frame: Long): Float = outgoingSample(frame, 0)
        override fun right(frame: Long): Float = outgoingSample(frame, 1)
        override fun available(frame: Long): Boolean {
            val needed = if (loopEndFrame != null) min(frame, loopEndFrame) else frame
            return outgoingEnded || needed < capturedUntil || capturedUntil >= captureLimitFrame
        }
    }

    private val incomingSource = object : FrameSource {
        override fun left(frame: Long): Float = regionSample(frame, 0)
        override fun right(frame: Long): Float = regionSample(frame, 1)
        override fun available(frame: Long): Boolean = true
    }

    private val outgoingDeck = WsolaDeck(
        grain,
        outgoingSource,
        { mixFrame -> plan.outMapping.trackTime(mixFrame.toDouble() / sampleRate) * sampleRate },
        { mixFrame -> plan.outMapping.rateAt(mixFrame.toDouble() / sampleRate) }
    )
    private val incomingDeck = WsolaDeck(
        grain,
        incomingSource,
        { deckFrame -> plan.inMapping.trackTime((deckFrame + incomingStartMixFrame).toDouble() / sampleRate) * sampleRate },
        { deckFrame -> plan.inMapping.rateAt((deckFrame + incomingStartMixFrame).toDouble() / sampleRate) }
    )
    private val outChannel = DeckChannel(sampleRate, plan.out)
    private val inChannel = DeckChannel(sampleRate, plan.incoming)
    private val outBuffer = FloatArray(BLOCK * 2)
    private val inBuffer = FloatArray(BLOCK * 2)

    var mixFrame: Long = 0L
        private set
    var peakLevel: Float = 0f
        private set
    var regionExhausted: Boolean = false
        private set

    @Volatile
    var incomingDriftSeconds: Double = 0.0
        private set

    val mixSeconds: Double get() = mixFrame.toDouble() / sampleRate
    val pastHandover: Boolean get() = mixSeconds >= plan.handoverMixSeconds

    fun incomingReferenceSeconds(mixSeconds: Double): Double = plan.incomingAtUnitRate(mixSeconds) + incomingDriftSeconds

    fun outgoingTrackSecondsAt(mixSeconds: Double): Double {
        val unwrapped = plan.outMapping.trackTime(mixSeconds)
        return plan.loop?.wrap(unwrapped) ?: unwrapped
    }

    fun wantsOutgoing(): Boolean = !outgoingEnded && capturedUntil < captureLimitFrame

    fun pushOutgoing(trackFrame: Long, interleavedStereo: FloatArray, frames: Int) {
        if (outgoingEnded) return
        val first = max(trackFrame, max(captureStartFrame, capturedUntil))
        val last = min(trackFrame + frames, captureLimitFrame)
        if (first >= last) return
        if (first > capturedUntil) {
            Arrays.fill(capture, ((capturedUntil - captureStartFrame) * 2).toInt(), ((first - captureStartFrame) * 2).toInt(), 0)
        }
        var frame = first
        while (frame < last) {
            val source = ((frame - trackFrame) * 2).toInt()
            val target = ((frame - captureStartFrame) * 2).toInt()
            capture[target] = toShort(interleavedStereo[source])
            capture[target + 1] = toShort(interleavedStereo[source + 1])
            frame++
        }
        capturedUntil = last
    }

    fun endOutgoing() {
        outgoingEnded = true
    }

    fun render(output: FloatArray, frames: Int): Int {
        var written = 0
        while (written < frames) {
            val block = min(BLOCK, frames - written)
            val startSeconds = mixFrame.toDouble() / sampleRate
            val outActive = startSeconds < plan.outEndMixSeconds + END_MARGIN_SECONDS
            val count = if (outActive) {
                outgoingDeck.read(outBuffer, 0, block)
            } else {
                Arrays.fill(outBuffer, 0, block * 2, 0f)
                block
            }
            if (count == 0) break
            val endSeconds = (mixFrame + count).toDouble() / sampleRate
            if (outActive) outChannel.process(outBuffer, count, startSeconds, endSeconds)
            renderIncoming(count, startSeconds, endSeconds)
            mixInto(output, written, count, startSeconds, endSeconds)
            written += count
            mixFrame += count
            if (count < block) break
        }
        return written
    }

    private fun renderIncoming(count: Int, startSeconds: Double, endSeconds: Double) {
        Arrays.fill(inBuffer, 0, count * 2, 0f)
        if (mixFrame + count <= incomingStartMixFrame) return
        val skip = (incomingStartMixFrame - mixFrame).coerceIn(0L, count.toLong()).toInt()
        incomingDeck.read(inBuffer, skip, count - skip)
        incomingDriftSeconds = incomingDeck.driftFrames / sampleRate
        inChannel.process(inBuffer, count, startSeconds, endSeconds)
    }

    private fun mixInto(output: FloatArray, offset: Int, count: Int, startSeconds: Double, endSeconds: Double) {
        val headStart = plan.headroom.at(startSeconds)
        val headEnd = plan.headroom.at(endSeconds)
        var peak = peakLevel
        for (frame in 0 until count) {
            val headroom = headStart + (headEnd - headStart) * frame / count
            val index = frame * 2
            val left = softClip((outBuffer[index] + inBuffer[index]) * headroom)
            val right = softClip((outBuffer[index + 1] + inBuffer[index + 1]) * headroom)
            output[(offset + frame) * 2] = left
            output[(offset + frame) * 2 + 1] = right
            peak = max(peak * PEAK_DECAY, max(abs(left), abs(right)))
        }
        peakLevel = peak
    }

    private fun outgoingSample(frame: Long, channel: Int): Float {
        val start = loopStartFrame
        val end = loopEndFrame
        if (start == null || end == null || end <= start) return capturedSample(frame, channel)
        val length = end - start
        val wrapped = if (frame < end) frame else start + (frame - start) % length
        val position = wrapped - (end - seamFrames)
        if (frame < end - seamFrames || position < 0) return capturedSample(wrapped, channel)
        val fraction = position.toFloat() / seamFrames
        return capturedSample(wrapped, channel) * (1f - fraction) + capturedSample(wrapped - length, channel) * fraction
    }

    private fun capturedSample(frame: Long, channel: Int): Float {
        if (frame < captureStartFrame || frame >= capturedUntil) return 0f
        return capture[((frame - captureStartFrame) * 2).toInt() + channel] / 32768f
    }

    private fun regionSample(frame: Long, channel: Int): Float {
        val local = frame - regionStartFrame
        if (local < 0) return 0f
        if (local >= incoming.frames) {
            regionExhausted = true
            return 0f
        }
        return incoming.samples[(local * 2).toInt() + channel] * incomingScale
    }

    private fun frameOf(seconds: Double): Long = (seconds * sampleRate).roundToLong()

    private fun softClip(value: Float): Float {
        val magnitude = abs(value)
        if (magnitude <= CLIP_KNEE) return value
        val shaped = CLIP_KNEE + (1f - CLIP_KNEE) * tanh((magnitude - CLIP_KNEE) / (1f - CLIP_KNEE))
        return if (value < 0f) -shaped else shaped
    }

    private fun toShort(value: Float): Short = (value * 32767f).toInt().coerceIn(-32768, 32767).toShort()

    private companion object {
        const val BLOCK = 256
        const val CLIP_KNEE = 0.92f
        const val PEAK_DECAY = 0.9995f
        const val MAX_CAPTURE_SECONDS = 90L
        const val SEAM_SECONDS = 0.006
        const val END_MARGIN_SECONDS = 0.05
    }
}
