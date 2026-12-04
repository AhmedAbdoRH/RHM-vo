package com.rhmvo.office.util

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object VoiceWaveformExtractor {
    const val DEFAULT_BAR_COUNT = 30
    private const val MIN_BAR_AMPLITUDE = 0.16f
    private const val MAX_DECODE_TIME_MS = 650L
    private const val MAX_DECODED_CHUNKS = 320

    private val waveformCache = ConcurrentHashMap<String, List<Float>>()

    suspend fun extractWaveform(
        context: Context,
        audioBase64: String,
        barCount: Int = DEFAULT_BAR_COUNT
    ): List<Float> = withContext(Dispatchers.IO) {
        if (audioBase64.isBlank()) {
            return@withContext defaultFlatWaveform(barCount)
        }
        val cacheKey = "${barCount}:${audioBase64.length}:${audioBase64.hashCode()}"
        waveformCache[cacheKey]?.let { return@withContext it }

        val bytes = runCatching {
            Base64.decode(audioBase64, Base64.DEFAULT)
        }.getOrNull() ?: return@withContext defaultFlatWaveform(barCount)

        val decodedAmplitudes = decodeAudioPcmAmplitudes(
            context = context,
            audioBytes = bytes,
            barCount = barCount
        )
        val bars = decodedAmplitudes ?: computeDeterministicWaveform(
            bytes = bytes,
            barCount = barCount
        )

        if (waveformCache.size > 80) {
            waveformCache.clear()
        }
        waveformCache[cacheKey] = bars
        bars
    }

    private fun decodeAudioPcmAmplitudes(
        context: Context,
        audioBytes: ByteArray,
        barCount: Int
    ): List<Float>? {
        if (audioBytes.size < 64 || barCount <= 0) return null
        var tempFile: File? = null
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        return try {
            tempFile = File.createTempFile("rhmvo_wf_", ".m4a", context.cacheDir).apply {
                writeBytes(audioBytes)
            }
            val mediaExtractor = MediaExtractor().also {
                extractor = it
                it.setDataSource(tempFile.absolutePath)
            }
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until mediaExtractor.trackCount) {
                val fmt = mediaExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME)
                if (mime != null && mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            val selectedFormat = audioFormat ?: return null
            val mime = selectedFormat.getString(MediaFormat.KEY_MIME) ?: return null
            mediaExtractor.selectTrack(audioTrackIndex)

            val decoder = MediaCodec.createDecoderByType(mime).also { codec = it }
            decoder.configure(selectedFormat, null, null, 0)
            decoder.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val frameEnergies = ArrayList<Float>(128)
            var inputDone = false
            var outputDone = false
            val startedMs = System.currentTimeMillis()

            while (!outputDone &&
                frameEnergies.size < MAX_DECODED_CHUNKS &&
                (System.currentTimeMillis() - startedMs) < MAX_DECODE_TIME_MS
            ) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuffer = decoder.getInputBuffer(inIdx)
                        if (inBuffer != null) {
                            val sampleSize = mediaExtractor.readSampleData(inBuffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(
                                    inIdx,
                                    0,
                                    sampleSize,
                                    mediaExtractor.sampleTime,
                                    0
                                )
                                mediaExtractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(bufferInfo, 5_000L)
                if (outIdx >= 0) {
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 1) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val sampleCount = shortBuf.remaining()
                        if (sampleCount > 0) {
                            var sumSq = 0.0
                            val step = (sampleCount / 64).coerceAtLeast(1)
                            var measured = 0
                            var idx = 0
                            while (idx < sampleCount) {
                                val normalized = shortBuf.get(idx) / 32768.0
                                sumSq += normalized * normalized
                                measured++
                                idx += step
                            }
                            if (measured > 0) {
                                frameEnergies.add(sqrt(sumSq / measured).toFloat())
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            if (frameEnergies.size < 4) {
                null
            } else {
                normalizeAmplitudesToBars(frameEnergies, barCount)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
            runCatching { tempFile?.delete() }
        }
    }

    fun computeDeterministicWaveform(
        bytes: ByteArray,
        barCount: Int = DEFAULT_BAR_COUNT
    ): List<Float> {
        if (barCount <= 0) return emptyList()
        if (bytes.isEmpty()) return defaultFlatWaveform(barCount)

        // Skip leading container header when sufficient payload exists
        val headerOffset = if (bytes.size > 128) 48 else 0
        val usableLen = (bytes.size - headerOffset).coerceAtLeast(1)
        val rawBuckets = ArrayList<Float>(barCount)

        for (bar in 0 until barCount) {
            val start = headerOffset + (bar * usableLen) / barCount
            val end = (headerOffset + ((bar + 1) * usableLen) / barCount)
                .coerceAtLeast(start + 1)
                .coerceAtMost(bytes.size)

            var prev = bytes[start].toInt() and 0xFF
            var energySum = 0.0
            var count = 0
            val step = ((end - start) / 48).coerceAtLeast(1)
            var idx = start
            while (idx < end) {
                val cur = bytes[idx].toInt() and 0xFF
                val delta = abs(cur - prev)
                val centered = abs(cur - 128)
                energySum += (delta * 0.65 + centered * 0.35)
                prev = cur
                count++
                idx += step
            }
            val avg = if (count > 0) (energySum / count).toFloat() else 0.25f
            rawBuckets.add(avg)
        }

        // Mild smoothing so adjacent speech bars transition naturally
        val smoothed = ArrayList<Float>(barCount)
        for (i in 0 until barCount) {
            val left = rawBuckets[(i - 1).coerceAtLeast(0)]
            val center = rawBuckets[i]
            val right = rawBuckets[(i + 1).coerceAtMost(barCount - 1)]
            smoothed.add(left * 0.20f + center * 0.60f + right * 0.20f)
        }

        return normalizeAmplitudesToBars(smoothed, barCount)
    }

    internal fun normalizeAmplitudesToBars(
        samples: List<Float>,
        barCount: Int = DEFAULT_BAR_COUNT
    ): List<Float> {
        if (barCount <= 0) return emptyList()
        if (samples.isEmpty()) return defaultFlatWaveform(barCount)

        val bucketed = FloatArray(barCount)
        for (bar in 0 until barCount) {
            val start = (bar * samples.size) / barCount
            val end = (((bar + 1) * samples.size) / barCount)
                .coerceAtLeast(start + 1)
                .coerceAtMost(samples.size)
            var peak = 0f
            var sum = 0f
            var count = 0
            for (i in start until end) {
                val v = samples[i].coerceAtLeast(0f)
                sum += v
                if (v > peak) peak = v
                count++
            }
            val avg = if (count > 0) sum / count else 0f
            bucketed[bar] = avg * 0.55f + peak * 0.45f
        }

        var minVal = Float.MAX_VALUE
        var maxVal = 0f
        for (v in bucketed) {
            if (v < minVal) minVal = v
            if (v > maxVal) maxVal = v
        }
        val span = maxVal - minVal
        if (span <= 1e-5f) {
            return defaultFlatWaveform(barCount)
        }

        return List(barCount) { idx ->
            val normalized = ((bucketed[idx] - minVal) / span).coerceIn(0f, 1f)
            val curved = sqrt(normalized)
            (MIN_BAR_AMPLITUDE + curved * (1f - MIN_BAR_AMPLITUDE)).coerceIn(MIN_BAR_AMPLITUDE, 1f)
        }
    }

    internal fun defaultFlatWaveform(barCount: Int = DEFAULT_BAR_COUNT): List<Float> {
        if (barCount <= 0) return emptyList()
        val pattern = floatArrayOf(0.26f, 0.44f, 0.68f, 0.52f, 0.84f, 0.60f, 0.38f, 0.72f)
        return List(barCount) { idx ->
            max(MIN_BAR_AMPLITUDE, pattern[idx % pattern.size])
        }
    }
}
