package com.rhmvo.office

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.rhmvo.office.data.FirebaseRestException
import com.rhmvo.office.data.RestErrorFormatter
import com.rhmvo.office.util.ImageEncodeResult
import com.rhmvo.office.util.ImageFailureStage
import com.rhmvo.office.util.ImageProcessor
import com.rhmvo.office.util.MediaLimits
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageSendPipelineUnitTest {

    @Test
    fun `progressive long side steps match 1024 800 640 480`() {
        assertArrayEquals(
            intArrayOf(1024, 800, 640, 480),
            MediaLimits.IMAGE_PROGRESSIVE_LONG_SIDES
        )
    }

    @Test
    fun `encodePickedImage reads single-stream uri once into temp file and cleans up temp file`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val sourceBitmap = createHighDetailTestBitmap(1600, 1200)
        val jpegBytes = ByteArrayOutputStream().use { out ->
            sourceBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            sourceBitmap.recycle()
            out.toByteArray()
        }

        val authority = "com.rhmvo.office.test.singlestream"
        OneShotStreamProvider.payloadBytes = jpegBytes
        OneShotStreamProvider.openAttempts.set(0)
        Robolectric.buildContentProvider(OneShotStreamProvider::class.java).create(authority)

        val uri = Uri.parse("content://$authority/photo.jpg")
        val beforeTempFiles = context.cacheDir.listFiles { _, name ->
            name.startsWith("rhmvo_img_")
        }?.size ?: 0

        val result = ImageProcessor.encodePickedImage(context, uri)

        assertTrue("Expected Success from single-stream provider, got $result", result is ImageEncodeResult.Success)
        val success = result as ImageEncodeResult.Success
        assertTrue(success.base64.isNotBlank())
        assertTrue(success.base64.length < MediaLimits.MAX_IMAGE_BASE64_BYTES)
        assertEquals(1, OneShotStreamProvider.openAttempts.get())

        val afterTempFiles = context.cacheDir.listFiles { _, name ->
            name.startsWith("rhmvo_img_")
        }?.size ?: 0
        assertEquals(beforeTempFiles, afterTempFiles)

        success.previewBitmap.recycle()
    }

    @Test
    fun `encodePickedImage and helpers distinguish read decode and compress failure stages`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()

        val missingUri = Uri.parse("content://com.rhmvo.office.test.nonexistent/missing.jpg")
        val readResult = ImageProcessor.encodePickedImage(context, missingUri)
        assertEquals(ImageEncodeResult.Failed(ImageFailureStage.READ), readResult)

        // Empty temp file cannot be decoded -> decode returns null
        val emptyFile = File.createTempFile("empty_test_", ".jpg", context.cacheDir)
        try {
            assertEquals(null, ImageProcessor.decodeOrientedBitmapFromFile(emptyFile, 1024))
        } finally {
            emptyFile.delete()
        }

        // Recycled bitmap cannot be compressed -> COMPRESS stage failure
        val recycled = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        recycled.recycle()
        val compressFailResult = ImageProcessor.encodeBitmapProgressive(
            oriented = recycled,
            longSides = MediaLimits.IMAGE_PROGRESSIVE_LONG_SIDES,
            maxBase64Bytes = MediaLimits.MAX_IMAGE_BASE64_BYTES
        )
        assertEquals(ImageEncodeResult.Failed(ImageFailureStage.COMPRESS), compressFailResult)
    }

    @Test
    fun `encodeBitmapProgressive steps down to 480 when larger sizes exceed limit and returns TooLarge only if 480 fails`() {
        val bitmap = createHighDetailTestBitmap(1400, 1050)

        // Measure lowest-quality (q=15) size at 1024 vs 480 so the test threshold sits strictly between them
        val at1024 = ImageProcessor.encodeBitmapProgressive(
            oriented = bitmap.copy(Bitmap.Config.ARGB_8888, false),
            longSides = intArrayOf(1024),
            maxBase64Bytes = Int.MAX_VALUE
        ) as ImageEncodeResult.Success
        // Wait: at1024 picked q=85 (first quality step). Force lowest quality at 1024 and at 480 by probing:
        val scaled1024 = Bitmap.createScaledBitmap(bitmap, 1024, 768, true)
        val q15At1024Len = ByteArrayOutputStream().use { baos ->
            scaled1024.compress(Bitmap.CompressFormat.JPEG, 15, baos)
            scaled1024.recycle()
            android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP).length
        }
        val scaled480 = Bitmap.createScaledBitmap(bitmap, 480, 360, true)
        val q15At480Len = ByteArrayOutputStream().use { baos ->
            scaled480.compress(Bitmap.CompressFormat.JPEG, 15, baos)
            scaled480.recycle()
            android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP).length
        }
        at1024.previewBitmap.recycle()

        // Ensure 480@q15 is strictly smaller than 1024@q15 and pick ceiling just above 480@q15
        assertTrue("Expected 480@q15 ($q15At480Len) < 1024@q15 ($q15At1024Len)", q15At480Len < q15At1024Len)
        val ceilingOnlySmallerFits = q15At480Len + ((q15At1024Len - q15At480Len) / 2).coerceAtLeast(1)

        val steppedResult = ImageProcessor.encodeBitmapProgressive(
            oriented = bitmap.copy(Bitmap.Config.ARGB_8888, false),
            longSides = MediaLimits.IMAGE_PROGRESSIVE_LONG_SIDES,
            maxBase64Bytes = ceilingOnlySmallerFits
        )
        assertTrue("Expected progressive downscale to succeed, got $steppedResult", steppedResult is ImageEncodeResult.Success)
        val success = steppedResult as ImageEncodeResult.Success
        assertTrue(success.base64.length < ceilingOnlySmallerFits)
        assertTrue(maxOf(success.previewBitmap.width, success.previewBitmap.height) <= 800)
        success.previewBitmap.recycle()

        // Impossible ceiling (e.g. 200 bytes) must return TooLarge only after trying down to 480
        val tooLargeResult = ImageProcessor.encodeBitmapProgressive(
            oriented = bitmap,
            longSides = MediaLimits.IMAGE_PROGRESSIVE_LONG_SIDES,
            maxBase64Bytes = 200
        )
        assertEquals(ImageEncodeResult.TooLarge, tooLargeResult)
    }

    @Test
    fun `send failure formatter includes HTTP status code even when wrapped`() {
        val wrapped = RuntimeException(
            "outer wrapper",
            FirebaseRestException(400, "INVALID_ARGUMENT: Document field malformed")
        )
        val formatted = RestErrorFormatter.formatArabicRestError(wrapped, "تعذر إرسال الصورة")
        assertTrue(formatted.contains("HTTP 400"))
        assertTrue(formatted.contains("تعذر إرسال الصورة"))
    }

    @Test
    fun `encodePickedImage returns Timeout when contentResolver stream hangs and cleans up temp file`() = runBlocking {
        assertEquals(20_000L, MediaLimits.URI_READ_TIMEOUT_MS)

        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertEquals("تعذر قراءة الصورة: انتهت المهلة", context.getString(R.string.chat_error_image_timeout))
        assertEquals("لم يتم اختيار صورة", context.getString(R.string.chat_error_image_not_selected))
        assertEquals("جارٍ تجهيز الصورة…", context.getString(R.string.chat_image_processing_label))

        val latch = CountDownLatch(1)
        val closed = AtomicBoolean(false)
        val blockingStream = object : InputStream() {
            override fun read(): Int {
                try {
                    latch.await()
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                return -1
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int = read()

            override fun close() {
                closed.set(true)
                latch.countDown()
            }
        }

        val hungUri = Uri.parse("content://com.rhmvo.office.test.hungstream/hung.jpg")
        Shadows.shadowOf(context.contentResolver).registerInputStream(hungUri, blockingStream)

        val beforeTempFiles = context.cacheDir.listFiles { _, name ->
            name.startsWith("rhmvo_img_")
        }?.size ?: 0

        try {
            val result = ImageProcessor.encodePickedImage(
                context = context,
                uri = hungUri,
                readTimeoutMs = 250L
            )
            assertEquals(ImageEncodeResult.Timeout, result)
            assertTrue("Expected timed-out InputStream to be closed", closed.get())

            val afterTempFiles = context.cacheDir.listFiles { _, name ->
                name.startsWith("rhmvo_img_")
            }?.size ?: 0
            assertEquals(beforeTempFiles, afterTempFiles)
        } finally {
            latch.countDown()
        }
    }

    private fun createHighDetailTestBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(25, 45, 75))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 40) {
            paint.color = Color.rgb((i * 37) % 255, (i * 73) % 255, (i * 19) % 255)
            canvas.drawCircle(
                ((i * 97) % width).toFloat(),
                ((i * 131) % height).toFloat(),
                (width * 0.08f),
                paint
            )
        }
        return bitmap
    }

    class OneShotStreamProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val attempt = openAttempts.incrementAndGet()
            if (attempt > 1) {
                throw FileNotFoundException("Provider only allows one stream open per Uri")
            }
            val cacheDir = context?.cacheDir ?: throw FileNotFoundException("No cacheDir")
            val backing = File.createTempFile("provider_src_", ".jpg", cacheDir)
            backing.writeBytes(payloadBytes)
            backing.deleteOnExit()
            return ParcelFileDescriptor.open(backing, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? = null

        override fun getType(uri: Uri): String = "image/jpeg"
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int = 0

        companion object {
            var payloadBytes: ByteArray = ByteArray(0)
            val openAttempts = AtomicInteger(0)
        }
    }
}
