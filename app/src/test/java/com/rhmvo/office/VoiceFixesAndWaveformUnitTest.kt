package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.data.FirebaseRestException
import com.rhmvo.office.data.NetworkErrorKind
import com.rhmvo.office.data.PayloadTooLargeException
import com.rhmvo.office.data.RestErrorFormatter
import com.rhmvo.office.util.MediaLimits
import com.rhmvo.office.util.VoiceWaveformExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceFixesAndWaveformUnitTest {

    @Test
    fun `voice limit is 2 minutes and 480 KB base64 passes document and rules budgets`() {
        assertEquals(120, MediaLimits.MAX_AUDIO_DURATION_SEC)
        assertEquals("2:00", MediaLimits.formatDurationSeconds(MediaLimits.MAX_AUDIO_DURATION_SEC))

        val typicalTwoMinAudioBase64 = "A".repeat(480 * 1024) // ~491,520 chars
        assertTrue(typicalTwoMinAudioBase64.length < MediaLimits.MAX_AUDIO_BASE64_BYTES)
        assertTrue(typicalTwoMinAudioBase64.length < 900_000)

        val estimatedDocBytes = MediaLimits.estimateFirestoreDocBytes(
            roomId = "group",
            sender = "ahmed",
            text = "",
            audioBase64 = typicalTwoMinAudioBase64
        )
        assertTrue(estimatedDocBytes < MediaLimits.MAX_FIRESTORE_DOCUMENT_BYTES)
    }

    @Test
    fun `okhttp client configures 15s connect and 60s read and write timeouts`() {
        assertEquals(15L, FirebaseRestClient.CONNECT_TIMEOUT_SEC)
        assertEquals(60L, FirebaseRestClient.READ_TIMEOUT_SEC)
        assertEquals(60L, FirebaseRestClient.WRITE_TIMEOUT_SEC)

        val client = FirebaseRestClient.defaultHttpClient()
        assertEquals(15_000, client.connectTimeoutMillis)
        assertEquals(60_000, client.readTimeoutMillis)
        assertEquals(60_000, client.writeTimeoutMillis)
    }

    @Test
    fun `error formatter distinguishes unknown host timeout connectivity and HTTP status codes`() {
        val unknownHostMsg = RestErrorFormatter.formatArabicRestError(
            FirebaseRestException(-1, "Unable to resolve host", NetworkErrorKind.UNKNOWN_HOST),
            "تعذر إرسال الرسالة الصوتية"
        )
        assertTrue(unknownHostMsg.contains("اسم النطاق") || unknownHostMsg.contains("DNS"))
        assertFalse(unknownHostMsg.contains("HTTP"))

        val timeoutMsg = RestErrorFormatter.formatArabicRestError(
            FirebaseRestException(-1, "Read timed out", NetworkErrorKind.TIMEOUT),
            "تعذر إرسال الرسالة الصوتية"
        )
        assertTrue(timeoutMsg.contains("مهلة") && timeoutMsg.contains("Timeout"))
        assertFalse(timeoutMsg.contains("HTTP"))

        val offlineMsg = RestErrorFormatter.formatArabicRestError(
            FirebaseRestException(-1, "Software caused connection abort", NetworkErrorKind.CONNECTIVITY),
            "تعذر إرسال الرسالة الصوتية"
        )
        assertTrue(offlineMsg.contains("الاتصال") || offlineMsg.contains("الشبكة"))
        assertFalse(offlineMsg.contains("HTTP"))

        val forbiddenMsg = RestErrorFormatter.formatArabicRestError(
            FirebaseRestException(403, "PERMISSION_DENIED: Missing or insufficient permissions."),
            "تعذر إرسال الرسالة الصوتية"
        )
        assertTrue(forbiddenMsg.contains("403"))
        assertTrue(forbiddenMsg.contains("الصلاحية"))
        assertTrue(forbiddenMsg.contains("PERMISSION_DENIED"))

        val payload413Msg = RestErrorFormatter.formatArabicRestError(
            FirebaseRestException(413, "Request entity too large"),
            "تعذر إرسال الرسالة الصوتية"
        )
        assertTrue(payload413Msg.contains("413"))
        assertTrue(payload413Msg.contains("كبير"))

        val localTooLargeMsg = RestErrorFormatter.formatArabicRestError(
            PayloadTooLargeException(),
            "تعذر إرسال الرسالة الصوتية"
        )
        assertTrue(localTooLargeMsg.contains("1 ميجابايت"))
    }

    @Test
    fun `deterministic waveform produces 30 bounded bars matching payload dynamics`() {
        assertEquals(30, VoiceWaveformExtractor.DEFAULT_BAR_COUNT)

        val quietAndLoudBytes = ByteArray(4096) { idx ->
            if (idx < 1024) 128.toByte()
            else ((idx * 37) and 0xFF).toByte()
        }
        val bars1 = VoiceWaveformExtractor.computeDeterministicWaveform(quietAndLoudBytes)
        val bars2 = VoiceWaveformExtractor.computeDeterministicWaveform(quietAndLoudBytes)
        assertEquals(30, bars1.size)
        assertEquals(bars1, bars2)
        assertTrue(bars1.all { it in 0.16f..1.0f })

        val otherBytes = ByteArray(4096) { idx ->
            if (idx > 3000) 128.toByte()
            else ((idx * 13 + 7) and 0xFF).toByte()
        }
        val barsOther = VoiceWaveformExtractor.computeDeterministicWaveform(otherBytes)
        assertEquals(30, barsOther.size)
        assertNotEquals(bars1, barsOther)

        val emptyFallback = VoiceWaveformExtractor.computeDeterministicWaveform(ByteArray(0))
        assertEquals(30, emptyFallback.size)
        assertTrue(emptyFallback.all { it in 0.16f..1.0f })
    }

    @Test
    fun `pcm amplitude normalizer maps raw rms sequence into 30 normalized bars`() {
        val samples = List(90) { idx ->
            when {
                idx < 30 -> 0.02f
                idx < 60 -> 0.45f
                else -> 0.15f
            }
        }
        val bars = VoiceWaveformExtractor.normalizeAmplitudesToBars(samples, barCount = 30)
        assertEquals(30, bars.size)
        assertTrue(bars.all { it in 0.16f..1.0f })
        assertTrue(bars[15] > bars[2])
        assertTrue(bars[15] >= bars[25])
    }
}
