package com.rhmvo.office.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object MediaLimits {
    const val MAX_IMAGE_LONG_SIDE_PX = 1024
    val IMAGE_PROGRESSIVE_LONG_SIDES = intArrayOf(1024, 800, 640, 480)
    const val MAX_IMAGE_BASE64_BYTES = 600 * 1024
    const val URI_READ_TIMEOUT_MS = 20_000L
    const val PROFILE_PHOTO_SIZE_PX = 256
    const val MAX_PROFILE_PHOTO_BASE64_BYTES = 60 * 1024
    const val MAX_AUDIO_BASE64_BYTES = 700 * 1024
    const val MAX_AUDIO_DURATION_SEC = 120
    const val MAX_FIRESTORE_DOCUMENT_BYTES = 1_000_000

    fun computeInSampleSize(width: Int, height: Int, maxLongSide: Int = MAX_IMAGE_LONG_SIDE_PX): Int {
        var inSampleSize = 1
        val longSide = max(width, height)
        if (longSide > maxLongSide) {
            val halfLong = longSide / 2
            while (halfLong / inSampleSize > maxLongSide) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    fun computeScaledDimensions(
        width: Int,
        height: Int,
        maxLongSide: Int = MAX_IMAGE_LONG_SIDE_PX
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 0 to 0
        val longSide = max(width, height)
        if (longSide <= maxLongSide) return width to height
        val scale = maxLongSide.toFloat() / longSide.toFloat()
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        return targetWidth to targetHeight
    }

    fun estimateFirestoreDocBytes(
        roomId: String,
        sender: String,
        text: String,
        imageBase64: String? = null,
        audioBase64: String? = null,
        mentions: List<String> = emptyList(),
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToPreview: String? = null
    ): Int {
        val textBytes = roomId.toByteArray(Charsets.UTF_8).size +
            sender.toByteArray(Charsets.UTF_8).size +
            text.toByteArray(Charsets.UTF_8).size
        val mentionsBytes = mentions.sumOf { it.toByteArray(Charsets.UTF_8).size + 24 }
        val replyBytes = (replyToId?.length ?: 0) +
            (replyToSender?.length ?: 0) +
            (replyToPreview?.toByteArray(Charsets.UTF_8)?.size ?: 0) + 64
        val imageBytes = imageBase64?.length ?: 0
        val audioBytes = audioBase64?.length ?: 0
        return textBytes + mentionsBytes + replyBytes + imageBytes + audioBytes + 512
    }

    fun formatDurationSeconds(seconds: Int): String {
        val safeSec = seconds.coerceAtLeast(0)
        val mins = safeSec / 60
        val secs = safeSec % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

enum class ImageFailureStage {
    READ,
    DECODE,
    COMPRESS
}

sealed class ImageEncodeResult {
    data class Success(val base64: String, val previewBitmap: Bitmap) : ImageEncodeResult()
    data object TooLarge : ImageEncodeResult()
    data object Timeout : ImageEncodeResult()
    data class Failed(val stage: ImageFailureStage = ImageFailureStage.DECODE) : ImageEncodeResult()
}

object ImageProcessor {
    private val qualitySteps = intArrayOf(85, 75, 65, 55, 45, 35, 25, 15)
    private const val MAX_CACHED_BITMAPS = 64
    private const val MAX_DISPLAY_IMAGE_DIMENSION_PX = 2048
    private val decodedBitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val cacheInsertionOrder = ConcurrentLinkedQueue<String>()
    private val uriReadExecutor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "rhmvo-uri-reader").apply { isDaemon = true }
    }

    private enum class CopyOutcome {
        SUCCESS,
        READ_FAILED,
        TIMEOUT
    }

    private data class TempFileCopyResult(
        val file: File?,
        val outcome: CopyOutcome
    )

    suspend fun encodePickedImage(
        context: Context,
        uri: Uri,
        readTimeoutMs: Long = MediaLimits.URI_READ_TIMEOUT_MS
    ): ImageEncodeResult =
        withContext(Dispatchers.IO) {
            val copyResult = copyUriToTempFileWithTimeout(context, uri, readTimeoutMs)
            val tempFile = copyResult.file ?: return@withContext when (copyResult.outcome) {
                CopyOutcome.TIMEOUT -> ImageEncodeResult.Timeout
                CopyOutcome.READ_FAILED, CopyOutcome.SUCCESS -> ImageEncodeResult.Failed(ImageFailureStage.READ)
            }
            try {
                val oriented = decodeOrientedBitmapFromFile(
                    file = tempFile,
                    targetMaxLongSide = MediaLimits.MAX_IMAGE_LONG_SIDE_PX
                ) ?: return@withContext ImageEncodeResult.Failed(ImageFailureStage.DECODE)

                encodeBitmapProgressive(
                    oriented = oriented,
                    longSides = MediaLimits.IMAGE_PROGRESSIVE_LONG_SIDES,
                    maxBase64Bytes = MediaLimits.MAX_IMAGE_BASE64_BYTES
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                ImageEncodeResult.Failed(ImageFailureStage.COMPRESS)
            } finally {
                tempFile.delete()
            }
        }

    suspend fun encodeProfilePhoto(
        context: Context,
        uri: Uri,
        readTimeoutMs: Long = MediaLimits.URI_READ_TIMEOUT_MS
    ): ImageEncodeResult =
        withContext(Dispatchers.IO) {
            val copyResult = copyUriToTempFileWithTimeout(context, uri, readTimeoutMs)
            val tempFile = copyResult.file ?: return@withContext when (copyResult.outcome) {
                CopyOutcome.TIMEOUT -> ImageEncodeResult.Timeout
                CopyOutcome.READ_FAILED, CopyOutcome.SUCCESS -> ImageEncodeResult.Failed(ImageFailureStage.READ)
            }
            try {
                val oriented = decodeOrientedBitmapFromFile(
                    file = tempFile,
                    targetMaxLongSide = MediaLimits.PROFILE_PHOTO_SIZE_PX * 2
                ) ?: return@withContext ImageEncodeResult.Failed(ImageFailureStage.DECODE)

                val squareSize = min(oriented.width, oriented.height).coerceAtLeast(1)
                val left = (oriented.width - squareSize) / 2
                val top = (oriented.height - squareSize) / 2
                val cropped = if (oriented.width != squareSize || oriented.height != squareSize) {
                    Bitmap.createBitmap(oriented, left, top, squareSize, squareSize).also {
                        oriented.recycle()
                    }
                } else {
                    oriented
                }

                val targetSize = MediaLimits.PROFILE_PHOTO_SIZE_PX
                val scaled = if (cropped.width != targetSize || cropped.height != targetSize) {
                    Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true).also {
                        cropped.recycle()
                    }
                } else {
                    cropped
                }

                compressJpegUnderLimit(
                    bitmap = scaled,
                    maxBase64Bytes = MediaLimits.MAX_PROFILE_PHOTO_BASE64_BYTES
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                ImageEncodeResult.Failed(ImageFailureStage.COMPRESS)
            } finally {
                tempFile.delete()
            }
        }

    private suspend fun copyUriToTempFileWithTimeout(
        context: Context,
        uri: Uri,
        timeoutMs: Long = MediaLimits.URI_READ_TIMEOUT_MS
    ): TempFileCopyResult {
        val tempDir = context.cacheDir ?: return TempFileCopyResult(null, CopyOutcome.READ_FAILED)
        val tempFile = runCatching {
            File.createTempFile("rhmvo_img_", ".tmp", tempDir)
        }.getOrNull() ?: return TempFileCopyResult(null, CopyOutcome.READ_FAILED)

        val activeStream = AtomicReference<InputStream?>(null)
        return try {
            withTimeout(timeoutMs) {
                val copied = suspendCancellableCoroutine<Boolean> { cont ->
                    val worker = uriReadExecutor.submit {
                        var stream: InputStream? = null
                        val ok = try {
                            stream = context.contentResolver.openInputStream(uri)
                            activeStream.set(stream)
                            if (stream == null || !cont.isActive) {
                                false
                            } else {
                                FileOutputStream(tempFile).use { output ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    var total = 0L
                                    while (cont.isActive && !Thread.currentThread().isInterrupted) {
                                        val read = stream.read(buffer)
                                        if (read < 0) break
                                        output.write(buffer, 0, read)
                                        total += read
                                    }
                                    output.flush()
                                    cont.isActive && total > 0L && tempFile.length() > 0L
                                }
                            }
                        } catch (_: Throwable) {
                            false
                        } finally {
                            activeStream.compareAndSet(stream, null)
                            runCatching { stream?.close() }
                        }
                        if (cont.isActive) {
                            cont.resume(ok)
                        }
                    }
                    cont.invokeOnCancellation {
                        runCatching { activeStream.getAndSet(null)?.close() }
                        worker.cancel(true)
                    }
                }
                if (copied) {
                    TempFileCopyResult(tempFile, CopyOutcome.SUCCESS)
                } else {
                    tempFile.delete()
                    TempFileCopyResult(null, CopyOutcome.READ_FAILED)
                }
            }
        } catch (_: TimeoutCancellationException) {
            runCatching { activeStream.getAndSet(null)?.close() }
            tempFile.delete()
            TempFileCopyResult(null, CopyOutcome.TIMEOUT)
        } catch (e: CancellationException) {
            runCatching { activeStream.getAndSet(null)?.close() }
            tempFile.delete()
            throw e
        } catch (_: Throwable) {
            runCatching { activeStream.getAndSet(null)?.close() }
            tempFile.delete()
            TempFileCopyResult(null, CopyOutcome.READ_FAILED)
        }
    }

    internal fun decodeOrientedBitmapFromFile(
        file: File,
        targetMaxLongSide: Int
    ): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        }
        val hasValidBounds = boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0
        val initialSampleSize = if (hasValidBounds) {
            MediaLimits.computeInSampleSize(
                boundsOpts.outWidth,
                boundsOpts.outHeight,
                targetMaxLongSide
            )
        } else {
            1
        }

        var decoded: Bitmap? = null
        var exifAlreadyApplied = false

        // 1. Primary decode via BitmapFactory from temp file
        decoded = tryBitmapFactoryDecode(file, initialSampleSize)

        // 2. Fallback to ImageDecoder on API 28+ (handles HEIF/HEIC/WebP and applies EXIF)
        if (decoded == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decoded = decodeWithImageDecoder(file, targetMaxLongSide)
            if (decoded != null) {
                exifAlreadyApplied = true
            }
        }

        // 3. Retry BitmapFactory with smaller inSampleSize steps down to 1 (and 2 if 1 failed)
        if (decoded == null) {
            var nextSample = initialSampleSize / 2
            while (decoded == null && nextSample >= 1) {
                decoded = tryBitmapFactoryDecode(file, nextSample)
                nextSample /= 2
            }
            if (decoded == null && initialSampleSize == 1) {
                decoded = tryBitmapFactoryDecode(file, 2)
            }
        }

        val nonNullDecoded = decoded ?: return null

        val softwareBitmap = if (nonNullDecoded.config != Bitmap.Config.ARGB_8888) {
            runCatching {
                nonNullDecoded.copy(Bitmap.Config.ARGB_8888, false)
            }.getOrNull()?.also {
                nonNullDecoded.recycle()
            } ?: nonNullDecoded
        } else {
            nonNullDecoded
        }

        if (exifAlreadyApplied) {
            return softwareBitmap
        }

        val exifOrientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val oriented = runCatching {
            applyExifOrientation(softwareBitmap, exifOrientation)
        }.getOrDefault(softwareBitmap)
        if (oriented !== softwareBitmap) {
            softwareBitmap.recycle()
        }
        return oriented
    }

    private fun tryBitmapFactoryDecode(file: File, sampleSize: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.takeIf {
                it.width > 0 && it.height > 0
            }
        } catch (_: Throwable) {
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(file: File, targetMaxLongSide: Int): Bitmap? {
        return try {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val srcW = info.size.width
                val srcH = info.size.height
                if (srcW > 0 && srcH > 0) {
                    val (targetW, targetH) = MediaLimits.computeScaledDimensions(
                        srcW,
                        srcH,
                        targetMaxLongSide
                    )
                    if (targetW > 0 && targetH > 0) {
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            }.takeIf { it.width > 0 && it.height > 0 }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun encodeBitmapProgressive(
        oriented: Bitmap,
        longSides: IntArray = MediaLimits.IMAGE_PROGRESSIVE_LONG_SIDES,
        maxBase64Bytes: Int = MediaLimits.MAX_IMAGE_BASE64_BYTES
    ): ImageEncodeResult {
        if (oriented.isRecycled) {
            return ImageEncodeResult.Failed(ImageFailureStage.COMPRESS)
        }
        val baos = ByteArrayOutputStream()
        var anyCompressSucceeded = false
        var lastAttemptedSize: Pair<Int, Int>? = null

        try {
            for (maxLongSide in longSides) {
                val (targetW, targetH) = MediaLimits.computeScaledDimensions(
                    oriented.width,
                    oriented.height,
                    maxLongSide
                )
                if (targetW <= 0 || targetH <= 0) continue
                val dims = targetW to targetH
                if (dims == lastAttemptedSize) continue
                lastAttemptedSize = dims

                val candidate = if (targetW != oriented.width || targetH != oriented.height) {
                    Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
                } else {
                    oriented
                }

                var matchedBase64: String? = null
                for (quality in qualitySteps) {
                    baos.reset()
                    val compressed = runCatching {
                        candidate.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    }.getOrDefault(false)
                    if (compressed) {
                        val bytes = baos.toByteArray()
                        if (bytes.isNotEmpty()) {
                            anyCompressSucceeded = true
                            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                            if (encoded.length < maxBase64Bytes) {
                                matchedBase64 = encoded
                                break
                            }
                        }
                    }
                }

                if (matchedBase64 != null) {
                    if (candidate !== oriented && !oriented.isRecycled) {
                        oriented.recycle()
                    }
                    return ImageEncodeResult.Success(
                        base64 = matchedBase64,
                        previewBitmap = candidate
                    )
                }

                if (candidate !== oriented && !candidate.isRecycled) {
                    candidate.recycle()
                }
            }
        } catch (_: Throwable) {
            if (!oriented.isRecycled) oriented.recycle()
            return ImageEncodeResult.Failed(ImageFailureStage.COMPRESS)
        }

        if (!oriented.isRecycled) {
            oriented.recycle()
        }
        return if (!anyCompressSucceeded) {
            ImageEncodeResult.Failed(ImageFailureStage.COMPRESS)
        } else {
            ImageEncodeResult.TooLarge
        }
    }

    private fun compressJpegUnderLimit(
        bitmap: Bitmap,
        maxBase64Bytes: Int
    ): ImageEncodeResult {
        val baos = ByteArrayOutputStream()
        var chosenBase64: String? = null
        var anyCompressSucceeded = false
        for (quality in qualitySteps) {
            baos.reset()
            val compressed = runCatching {
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            }.getOrDefault(false)
            if (compressed) {
                val bytes = baos.toByteArray()
                if (bytes.isNotEmpty()) {
                    anyCompressSucceeded = true
                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    if (encoded.length < maxBase64Bytes) {
                        chosenBase64 = encoded
                        break
                    }
                }
            }
        }
        return when {
            chosenBase64 != null -> ImageEncodeResult.Success(base64 = chosenBase64, previewBitmap = bitmap)
            !anyCompressSucceeded -> {
                if (!bitmap.isRecycled) bitmap.recycle()
                ImageEncodeResult.Failed(ImageFailureStage.COMPRESS)
            }
            else -> {
                if (!bitmap.isRecycled) bitmap.recycle()
                ImageEncodeResult.TooLarge
            }
        }
    }

    fun isHttpUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    fun decodeBase64Bytes(raw: String): ByteArray? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || isHttpUrl(trimmed)) return null

        val payload = if (trimmed.startsWith("data:", ignoreCase = true)) {
            val markerIdx = trimmed.indexOf(";base64,", ignoreCase = true)
            if (markerIdx < 0) return null
            trimmed.substring(markerIdx + ";base64,".length)
        } else {
            trimmed
        }

        val normalized = buildString(payload.length) {
            for (ch in payload) {
                when (ch) {
                    '-' -> append('+')
                    '_' -> append('/')
                    '\r', '\n', ' ', '\t' -> Unit
                    else -> append(ch)
                }
            }
        }
        if (normalized.isEmpty()) return null
        val mod = normalized.length % 4
        val padded = when (mod) {
            0 -> normalized
            2 -> "$normalized=="
            3 -> "$normalized="
            else -> normalized
        }

        return runCatching {
            Base64.decode(padded, Base64.DEFAULT)
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun decodeBase64Bitmap(
        base64: String,
        maxDimensionPx: Int = MAX_DISPLAY_IMAGE_DIMENSION_PX
    ): Bitmap? {
        val key = "$maxDimensionPx:${base64.length}:${base64.hashCode()}"
        decodedBitmapCache[key]?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val bytes = decodeBase64Bytes(base64) ?: return null
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val sampleSize = if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                MediaLimits.computeInSampleSize(
                    boundsOpts.outWidth,
                    boundsOpts.outHeight,
                    maxDimensionPx
                )
            } else {
                1
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.also { bmp ->
                cacheBitmap(key, bmp)
            }
        }.getOrNull()
    }

    suspend fun decodeBase64BitmapAsync(
        base64: String,
        maxDimensionPx: Int = MAX_DISPLAY_IMAGE_DIMENSION_PX
    ): Bitmap? = withContext(Dispatchers.Default) {
        decodeBase64Bitmap(base64, maxDimensionPx)
    }

    private fun cacheBitmap(key: String, bitmap: Bitmap) {
        if (decodedBitmapCache.putIfAbsent(key, bitmap) == null) {
            cacheInsertionOrder.offer(key)
        } else {
            decodedBitmapCache[key] = bitmap
        }
        while (decodedBitmapCache.size > MAX_CACHED_BITMAPS) {
            val oldest = cacheInsertionOrder.poll() ?: break
            decodedBitmapCache.remove(oldest)
        }
    }

    fun createRoundNotificationAvatar(
        displayName: String,
        badgeColorArgb: Int,
        photoBase64: String?,
        sizePx: Int = 128,
        username: String? = null
    ): Bitmap {
        val cacheKey = "notif:$sizePx:$badgeColorArgb:${username.orEmpty()}:$displayName:${photoBase64?.hashCode() ?: 0}"
        decodedBitmapCache[cacheKey]?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val uploadedBitmap = photoBase64?.takeIf { it.isNotBlank() }?.let { decodeBase64Bitmap(it) }
        val pixelBitmap = if (uploadedBitmap == null && !username.isNullOrBlank()) {
            com.rhmvo.office.ui.components.PixelArtAvatars.createAndroidBitmap(username, sizePx)
        } else {
            null
        }
        val sourceBitmap = uploadedBitmap ?: pixelBitmap

        if (sourceBitmap != null) {
            val scaled = if (sourceBitmap.width == sizePx && sourceBitmap.height == sizePx) {
                sourceBitmap
            } else {
                Bitmap.createScaledBitmap(sourceBitmap, sizePx, sizePx, uploadedBitmap != null)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                isFilterBitmap = uploadedBitmap != null
            }
            val radius = sizePx / 2f
            canvas.drawCircle(radius, radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            if (scaled !== sourceBitmap) scaled.recycle()
            pixelBitmap?.let { if (!it.isRecycled) it.recycle() }
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = badgeColorArgb
            }
            val radius = sizePx / 2f
            canvas.drawCircle(radius, radius, radius, bgPaint)

            val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "؟"
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = sizePx * 0.44f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val bounds = Rect()
            textPaint.getTextBounds(initial, 0, initial.length, bounds)
            val yPos = radius - (bounds.top + bounds.bottom) / 2f
            canvas.drawText(initial, radius, yPos, textPaint)
        }

        decodedBitmapCache[cacheKey] = output
        return output
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
