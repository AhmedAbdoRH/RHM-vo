package com.rhmvo.office

import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.data.FirestoreBackoffTracker
import com.rhmvo.office.data.FirestoreRepository
import com.rhmvo.office.data.MessagesRepository
import com.rhmvo.office.data.PresenceThrottler
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.DisplayNameValidation
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.notifications.NotificationHelper
import com.rhmvo.office.ui.components.PixelArtAvatars
import com.rhmvo.office.util.TimestampUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficeDirectoryUnitTest {

    @After
    fun tearDown() {
        ProfileCache.clear()
    }

    @Test
    fun `allowed usernames enforce exact lowercase match`() {
        assertTrue(OfficeDirectory.isAllowedUsername("ahmed"))
        assertTrue(OfficeDirectory.isAllowedUsername("abol3zm"))
        assertTrue(OfficeDirectory.isAllowedUsername("assistant"))

        assertFalse(OfficeDirectory.isAllowedUsername("shawkat"))
        assertFalse(OfficeDirectory.isAllowedUsername("Ahmed"))
        assertFalse(OfficeDirectory.isAllowedUsername("AHMED"))
        assertFalse(OfficeDirectory.isAllowedUsername("unknown"))
        assertFalse(OfficeDirectory.isAllowedUsername(""))
    }

    @Test
    fun `group room id and preset display names are enforced`() {
        assertEquals("group", OfficeDirectory.GROUP_ROOM_ID)
        assertEquals("غرفة المكتب العامة", OfficeDirectory.GROUP_ROOM_TITLE)
        assertEquals("أحمد عبده", OfficeDirectory.displayNameFor("ahmed"))
        assertEquals("أحمد أبو العزم", OfficeDirectory.displayNameFor("abol3zm"))
        assertEquals("Bo7sen Ai", OfficeDirectory.displayNameFor("assistant"))
        assertEquals("shawkat", OfficeDirectory.displayNameFor("shawkat"))
    }

    @Test
    fun `preset users cannot edit display name and always resolve to exact Latin presets`() {
        assertFalse(OfficeDirectory.canEditDisplayName("assistant"))
        assertTrue(OfficeDirectory.canEditDisplayName("ahmed"))
        assertTrue(OfficeDirectory.canEditDisplayName("abol3zm"))

        assertEquals("Bo7sen Ai", OfficeDirectory.resolveDisplayName("assistant", "أي اسم آخر"))
        assertEquals("shawkat", OfficeDirectory.resolveDisplayName("shawkat", null))
        assertEquals("م. أحمد", OfficeDirectory.resolveDisplayName("ahmed", " م. أحمد "))
        assertEquals("أبو العزم", OfficeDirectory.resolveDisplayName("abol3zm", "أبو العزم"))
    }

    @Test
    fun `custom display name validation enforces required non-empty and max 30 chars`() {
        assertEquals(DisplayNameValidation.Empty, OfficeDirectory.validateCustomDisplayName("   "))
        assertEquals(
            DisplayNameValidation.Valid("أحمد عبده"),
            OfficeDirectory.validateCustomDisplayName("  أحمد عبده  ")
        )
        val thirtyChars = "أ".repeat(30)
        assertEquals(
            DisplayNameValidation.Valid(thirtyChars),
            OfficeDirectory.validateCustomDisplayName(thirtyChars)
        )
        val thirtyOneChars = "أ".repeat(31)
        assertEquals(
            DisplayNameValidation.TooLong,
            OfficeDirectory.validateCustomDisplayName(thirtyOneChars)
        )
    }

    @Test
    fun `profile cache stores photos and enforces preset names`() {
        ProfileCache.putAll(
            listOf(
                UserProfile(username = "ahmed", displayName = "أحمد الجديد", photoBase64 = "abc123"),
                UserProfile(username = "assistant", displayName = "OverrideAttempt", photoBase64 = "botphoto")
            )
        )

        assertEquals("أحمد الجديد", ProfileCache.resolveDisplayName("ahmed"))
        assertEquals("abc123", ProfileCache.resolvePhotoBase64("ahmed"))
        assertEquals("Bo7sen Ai", ProfileCache.resolveDisplayName("assistant"))
        assertEquals("botphoto", ProfileCache.resolvePhotoBase64("assistant"))
        assertNull(ProfileCache.resolvePhotoBase64("abol3zm"))
        assertEquals("shawkat", ProfileCache.resolveDisplayName("shawkat"))

        ProfileCache.clear()
        assertEquals("أحمد عبده", ProfileCache.resolveDisplayName("ahmed"))
        assertNull(ProfileCache.resolvePhotoBase64("ahmed"))
    }

    @Test
    fun `iso timestamp parsing preserves sub-second order`() {
        val t1 = TimestampUtils.parseIsoToMillis("2026-11-27T17:01:05.100Z")
        val t2 = TimestampUtils.parseIsoToMillis("2026-11-27T17:01:05.250000Z")
        assertTrue(t1 > 0L)
        assertTrue(t2 > t1)
    }

    @Test
    fun `firestore random id is 20 alphanumeric chars`() {
        val id1 = FirestoreRepository.generateRandomId()
        val id2 = FirestoreRepository.generateRandomId()
        assertEquals(20, id1.length)
        assertEquals(20, id2.length)
        assertTrue(id1.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' })
        assertNotEquals(id1, id2)
    }

    @Test
    fun `filterNewMessages returns only messages newer than cursor and handles timestamp ties`() {
        val oldMsg = ChatMessage(
            id = "m1",
            roomId = "group",
            sender = "shawkat",
            text = "قديم",
            createdAtIso = "2026-11-27T10:00:00Z",
            createdAtMillis = 1_000L
        )
        val sameTsNewMsg = ChatMessage(
            id = "m2",
            roomId = "group",
            sender = "abol3zm",
            text = "نفس الثانية",
            createdAtIso = "2026-11-27T10:00:00Z",
            createdAtMillis = 1_000L
        )
        val newerMsg = ChatMessage(
            id = "m3",
            roomId = "group",
            sender = "ahmed",
            text = "جديد",
            createdAtIso = "2026-11-27T10:00:05Z",
            createdAtMillis = 6_000L
        )

        val result = FirebaseRestClient.filterNewMessages(
            messages = listOf(newerMsg, oldMsg, sameTsNewMsg),
            lastSeenCreatedAtMillis = 1_000L,
            lastSeenMessageId = "m1"
        )
        assertEquals(listOf("m2", "m3"), result.map { it.id })
    }

    @Test
    fun `firestore spark quota safeguards enforce 30 limit, 60s backoff, and 5-minute presence throttle`() {
        assertEquals(30L, MessagesRepository.MESSAGES_LIMIT)
        assertTrue(FirestoreBackoffTracker.COOLDOWN_MS >= 60_000L)
        assertTrue(PresenceThrottler.THROTTLE_INTERVAL_MS >= 300_000L)
    }

    @Test
    fun `pixel art avatars define valid distinct 16x16 sprites for all 3 users`() {
        val users = listOf("ahmed", "abol3zm", "assistant")
        val pixelArrays = users.map { username ->
            assertTrue(PixelArtAvatars.hasAvatar(username))
            val sprite = PixelArtAvatars.getSprite(username)!!
            assertEquals(16, sprite.rows.size)
            sprite.rows.forEach { row ->
                assertEquals(16, row.length)
                row.forEach { ch ->
                    assertTrue(sprite.palette.containsKey(ch))
                }
            }
            sprite.toArgbPixels().toList()
        }
        assertEquals(3, pixelArrays.distinct().size)
        assertFalse(PixelArtAvatars.hasAvatar("shawkat"))
    }

    @Test
    fun `group chat notifications use fixed id and track unread count with sensible onlyAlertOnce`() {
        NotificationHelper.resetUnreadState()
        assertEquals(2001, NotificationHelper.GROUP_CHAT_NOTIFICATION_ID)

        val first = NotificationHelper.recordIncomingForNotification(
            messageId = "m1",
            senderName = "أحمد عبده",
            summaryText = "مرحبا",
            isMention = false,
            nowMillis = 10_000L
        )
        assertEquals(1, first.unreadCount)
        assertFalse(first.onlyAlertOnce)

        val burstSecond = NotificationHelper.recordIncomingForNotification(
            messageId = "m2",
            senderName = "Bo7sen Ai",
            summaryText = "رسالة ثانية",
            isMention = false,
            nowMillis = 12_000L
        )
        assertEquals(2, burstSecond.unreadCount)
        assertTrue(burstSecond.onlyAlertOnce)

        val mentionThird = NotificationHelper.recordIncomingForNotification(
            messageId = "m3",
            senderName = "Shawkat Ai",
            summaryText = "@أحمد تذكير",
            isMention = true,
            nowMillis = 13_000L
        )
        assertEquals(3, mentionThird.unreadCount)
        assertFalse(mentionThird.onlyAlertOnce)
        assertEquals(3, mentionThird.lines.size)

        NotificationHelper.resetUnreadState()
        val afterClear = NotificationHelper.recordIncomingForNotification(
            messageId = "m4",
            senderName = "أحمد أبو العزم",
            summaryText = "تمت المراجعة",
            isMention = false,
            nowMillis = 20_000L
        )
        assertEquals(1, afterClear.unreadCount)
        assertFalse(afterClear.onlyAlertOnce)
    }
}
