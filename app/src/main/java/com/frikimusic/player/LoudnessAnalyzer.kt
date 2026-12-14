/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.player

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.tan
import kotlin.math.PI

object LoudnessAnalyzer {
    private const val TAG = "Frikimusic"
    private const val DECODE_TIMEOUT_US = 10_000L

    fun measureIntegratedLufs(streamUrl: String): Double? = runCatching {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(streamUrl)
            val (trackIndex, format) = selectAudioTrack(extractor)
                ?: return null
            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)

            val declaredChannels = runCatching { format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }
                .getOrDefault(1)
                .coerceIn(1, 2)

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var meter = KWeightedMeter(sampleRate = sampleRate, channelCount = declaredChannels)
            try {
                decodeLoop(extractor, codec) { pcm, sampleCount, channelCount ->
                    if (channelCount != meter.channelCount) {

                        meter = KWeightedMeter(sampleRate = sampleRate, channelCount = channelCount.coerceIn(1, 2))
                    }
                    meter.process(pcm, sampleCount)
                }
            } finally {
                codec.stop()
                codec.release()
            }

            meter.integratedLoudness()
        } finally {
            extractor.release()
        }
    }.onFailure { Log.w(TAG, "No se pudo medir la sonoridad de $streamUrl", it) }.getOrNull()

    private fun selectAudioTrack(extractor: MediaExtractor): Pair<Int, MediaFormat>? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i to format
        }
        return null
    }

    private fun decodeLoop(
        extractor: MediaExtractor,
        codec: MediaCodec,
        onPcm: (pcm: ShortArray, sampleCount: Int, channelCount: Int) -> Unit,
    ) {
        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        while (!outputDone) {
            if (!inputDone) {
                val inputIndex = codec.dequeueInputBuffer(DECODE_TIMEOUT_US)
                if (inputIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inputIndex)
                    val sampleSize = inputBuffer?.let { extractor.readSampleData(it, 0) } ?: -1
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, sampleSize, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            val outputIndex = codec.dequeueOutputBuffer(bufferInfo, DECODE_TIMEOUT_US)
            when {
                outputIndex >= 0 -> {
                    if (bufferInfo.size > 0) {
                        val outputBuffer = codec.getOutputBuffer(outputIndex)
                        if (outputBuffer != null) {
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuffer = outputBuffer.order(ByteOrder.nativeOrder()).asShortBuffer()
                            val sampleCount = shortBuffer.remaining()
                            val pcm = ShortArray(sampleCount)
                            shortBuffer.get(pcm)
                            val channelCount = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            onPcm(pcm, sampleCount, channelCount)
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                }
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> if (inputDone) {

                }
            }
        }
    }
}

private class Biquad(private val b0: Double, private val b1: Double, private val b2: Double, private val a1: Double, private val a2: Double) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }
}

private class KWeightedMeter(sampleRate: Int, val channelCount: Int) {

    private val blockSize = (0.4 * sampleRate).toInt().coerceAtLeast(1)
    private val stepSize = (0.1 * sampleRate).toInt().coerceAtLeast(1)

    private val preFilters = Array(channelCount) { preFilterCoeffs(sampleRate) }
    private val rlbFilters = Array(channelCount) { rlbFilterCoeffs(sampleRate) }
    private val ringBuffers = Array(channelCount) { DoubleArray(blockSize) }
    private val sumSquares = DoubleArray(channelCount)
    private var ringPos = 0
    private var samplesSinceLastBlock = 0

    private val channelWeight = 1.0

    private val blockPowers = ArrayList<Double>()

    fun process(pcm: ShortArray, sampleCount: Int) {
        var i = 0
        while (i < sampleCount) {
            for (ch in 0 until channelCount) {
                val raw = pcm[i + ch] / 32768.0
                val filtered = rlbFilters[ch].process(preFilters[ch].process(raw))

                val old = ringBuffers[ch][ringPos]
                sumSquares[ch] -= old * old
                sumSquares[ch] += filtered * filtered
                ringBuffers[ch][ringPos] = filtered
            }
            ringPos = (ringPos + 1) % blockSize
            samplesSinceLastBlock++
            if (samplesSinceLastBlock >= stepSize) {
                samplesSinceLastBlock = 0
                blockPowers += currentBlockPower()
            }
            i += channelCount
        }
    }

    private fun currentBlockPower(): Double {
        var weighted = 0.0
        for (ch in 0 until channelCount) weighted += channelWeight * (sumSquares[ch] / blockSize)
        return weighted
    }

    fun integratedLoudness(): Double? {
        if (blockPowers.isEmpty()) return null
        val absoluteGated = blockPowers.filter { loudnessOf(it) > ABSOLUTE_GATE_LUFS }
        if (absoluteGated.isEmpty()) return null

        val relativeThreshold = loudnessOf(absoluteGated.average()) + RELATIVE_GATE_LU
        val relativeGated = absoluteGated.filter { loudnessOf(it) > relativeThreshold }
        val finalSet = relativeGated.ifEmpty { absoluteGated }
        return loudnessOf(finalSet.average())
    }

    private fun loudnessOf(power: Double) = -0.691 + 10.0 * log10(power.coerceAtLeast(MIN_POWER))

    private companion object {
        const val ABSOLUTE_GATE_LUFS = -70.0
        const val RELATIVE_GATE_LU = -10.0
        const val MIN_POWER = 1e-12
    }
}

private fun preFilterCoeffs(sampleRate: Int): Biquad {
    val f0 = 1681.9744509555319
    val gainDb = 3.99984385397
    val q = 0.7071752369554193

    val k = tan(PI * f0 / sampleRate)
    val vh = Math.pow(10.0, gainDb / 20.0)
    val vb = Math.pow(vh, 0.4996667741545416)

    val a0 = 1.0 + k / q + k * k
    val b0 = (vh + vb * k / q + k * k) / a0
    val b1 = 2.0 * (k * k - vh) / a0
    val b2 = (vh - vb * k / q + k * k) / a0
    val a1 = 2.0 * (k * k - 1.0) / a0
    val a2 = (1.0 - k / q + k * k) / a0
    return Biquad(b0, b1, b2, a1, a2)
}

private fun rlbFilterCoeffs(sampleRate: Int): Biquad {
    val f0 = 38.13547087602444
    val q = 0.5003270373238773
    val k = tan(PI * f0 / sampleRate)

    val a0 = 1.0 + k / q + k * k
    val b0 = 1.0
    val b1 = -2.0
    val b2 = 1.0
    val a1 = 2.0 * (k * k - 1.0) / a0
    val a2 = (1.0 - k / q + k * k) / a0
    return Biquad(b0 / a0, b1 / a0, b2 / a0, a1, a2)
}
