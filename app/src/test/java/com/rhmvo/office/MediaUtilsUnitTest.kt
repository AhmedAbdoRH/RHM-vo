package com.rhmvo.office

import com.rhmvo.office.util.ImageProcessor
import com.rhmvo.office.util.MediaLimits
import com.rhmvo.office.util.TimestampUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaUtilsUnitTest {

    @Test
    fun `scaled dimensions cap longest side at 1024 preserving aspect ratio`() {
        val (w1, h1) = MediaLimits.computeScaledDimensions(4000, 2000)
        assertEquals(1024, w1)
        assertEquals(512, h1)

        val (w2, h2) = MediaLimits.computeScaledDimensions(1500, 3000)
        assertEquals(512, w2)
        assertEquals(1024, h2)

        val (w3, h3) = MediaLimits.computeScaledDimensions(800, 600)
        assertEquals(800, w3)
        assertEquals(600, h3)
    }

    @Test
    fun `inSampleSize picks power of two for oversized images`() {
        assertEquals(1, MediaLimits.computeInSampleSize(1024, 768))
        assertEquals(2, MediaLimits.computeInSampleSize(4096, 3072))
        assertEquals(4, MediaLimits.computeInSampleSize(8192, 6144))
    }

    @Test
    fun `duration formatting formats minutes and two-digit seconds`() {
        assertEquals("0:00", MediaLimits.formatDurationSeconds(0))
        assertEquals("0:09", MediaLimits.formatDurationSeconds(9))
        assertEquals("0:59", MediaLimits.formatDurationSeconds(59))
        assertEquals("1:00", MediaLimits.formatDurationSeconds(60))
        assertEquals("2:00", MediaLimits.formatDurationSeconds(120))
    }

    @Test
    fun `firestore payload estimate stays under 1 MiB for valid attachments and flags oversized`() {
        val validImageEstimate = MediaLimits.estimateFirestoreDocBytes(
            roomId = "group",
            sender = "ahmed",
            text = "صورة",
            imageBase64 = "A".repeat(MediaLimits.MAX_IMAGE_BASE64_BYTES - 1)
        )
        assertTrue(validImageEstimate < MediaLimits.MAX_FIRESTORE_DOCUMENT_BYTES)

        val validAudioEstimate = MediaLimits.estimateFirestoreDocBytes(
            roomId = "dm_ahmed_shawkat",
            sender = "shawkat",
            text = "",
            audioBase64 = "B".repeat(MediaLimits.MAX_AUDIO_BASE64_BYTES - 1)
        )
        assertTrue(validAudioEstimate < MediaLimits.MAX_FIRESTORE_DOCUMENT_BYTES)

        val oversizedEstimate = MediaLimits.estimateFirestoreDocBytes(
            roomId = "group",
            sender = "ahmed",
            text = "",
            imageBase64 = "A".repeat(1_000_000)
        )
        assertTrue(oversizedEstimate >= MediaLimits.MAX_FIRESTORE_DOCUMENT_BYTES)
    }

    @Test
    fun `profile photo constants enforce 256px target and 60 KB base64 ceiling`() {
        assertEquals(256, MediaLimits.PROFILE_PHOTO_SIZE_PX)
        assertEquals(60 * 1024, MediaLimits.MAX_PROFILE_PHOTO_BASE64_BYTES)
        val sampleSize = MediaLimits.computeInSampleSize(
            width = 2048,
            height = 2048,
            maxLongSide = MediaLimits.PROFILE_PHOTO_SIZE_PX * 2
        )
        assertEquals(2, sampleSize)
    }

    @Test
    fun `isHttpUrl distinguishes remote urls from base64 and data uris`() {
        assertTrue(ImageProcessor.isHttpUrl("https://example.com/photo.jpg"))
        assertTrue(ImageProcessor.isHttpUrl("  HTTP://cdn.example.com/a.png "))
        assertFalse(ImageProcessor.isHttpUrl("data:image/jpeg;base64,/9j/4AAQ"))
        assertFalse(ImageProcessor.isHttpUrl("/9j/4AAQSkZJRgABAQAAAQABAAD"))
        assertFalse(ImageProcessor.isHttpUrl(null))
    }

    @Test
    fun `timestamp dayKey and formatArabicDayLabel group messages by calendar day`() {
        val dayMs = 24L * 60L * 60L * 1000L
        val now = 1_760_000_000_000L
        val yesterday = now - dayMs
        val threeDaysAgo = now - (3L * dayMs)

        assertEquals(TimestampUtils.dayKey(now), TimestampUtils.dayKey(now))
        assertNotEquals(TimestampUtils.dayKey(now), TimestampUtils.dayKey(yesterday))
        assertEquals("اليوم", TimestampUtils.formatArabicDayLabel(now, "اليوم", "أمس", now))
        assertEquals("أمس", TimestampUtils.formatArabicDayLabel(yesterday, "اليوم", "أمس", now))
        val olderLabel = TimestampUtils.formatArabicDayLabel(threeDaysAgo, "اليوم", "أمس", now)
        assertTrue(olderLabel.isNotBlank() && olderLabel != "اليوم" && olderLabel != "أمس")
    }

    @Test
    fun `voice ceiling fits base64 limit and Firestore document with AAC 20 kbps`() {
        val rawCapBytes = 650_000
        val base64Chars = ((rawCapBytes + 2) / 3) * 4
        assertTrue(base64Chars <= MediaLimits.MAX_AUDIO_BASE64_BYTES)
        assertEquals(900_000, MediaLimits.MAX_AUDIO_BASE64_BYTES)
        assertTrue(MediaLimits.MAX_AUDIO_BASE64_BYTES < MediaLimits.MAX_FIRESTORE_DOCUMENT_BYTES)
        val maxSeconds = rawCapBytes / (20_000 / 8)
        assertTrue(maxSeconds >= 240)
    }
}
