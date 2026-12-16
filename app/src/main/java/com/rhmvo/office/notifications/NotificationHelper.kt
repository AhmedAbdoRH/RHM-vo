package com.rhmvo.office.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rhmvo.office.MainActivity
import com.rhmvo.office.R
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.ui.theme.TealPrimary
import com.rhmvo.office.util.ImageProcessor
import com.rhmvo.office.util.MediaLimits

object NotificationHelper {
    const val CHANNEL_SYNC_STATUS = "rhmvo_sync_status"
    const val CHANNEL_NEW_MESSAGES = "rhmvo_new_messages"
    const val CHANNEL_MENTIONS = "rhmvo_mentions"
    const val CHANNEL_TASK_REMINDERS = "rhmvo_task_reminders"
    const val SYNC_NOTIFICATION_ID = 100
    const val GROUP_CHAT_NOTIFICATION_ID = 2001
    const val TASK_REMINDER_NOTIFICATION_ID = 3001
    internal const val ALERT_COOLDOWN_MS = 10_000L
    private const val MAX_INBOX_LINES = 5

    private val stateLock = Any()
    private var unreadCount: Int = 0
    private var lastAlertAtMillis: Long = 0L
    private val recentMessageLines = ArrayDeque<Pair<String, String>>(MAX_INBOX_LINES)
    private val notifiedMessageIds = LinkedHashSet<String>()

    internal data class NotificationSnapshotState(
        val unreadCount: Int,
        val onlyAlertOnce: Boolean,
        val lines: List<Pair<String, String>>
    )

    internal fun recordIncomingForNotification(
        messageId: String,
        senderName: String,
        summaryText: String,
        isMention: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): NotificationSnapshotState = synchronized(stateLock) {
        if (notifiedMessageIds.add(messageId)) {
            unreadCount += 1
            if (notifiedMessageIds.size > 100) {
                val oldest = notifiedMessageIds.firstOrNull()
                if (oldest != null) notifiedMessageIds.remove(oldest)
            }
            if (recentMessageLines.size >= MAX_INBOX_LINES) {
                recentMessageLines.removeFirst()
            }
            recentMessageLines.addLast(senderName to summaryText)
        }

        val isFirstUnread = unreadCount <= 1
        val cooldownElapsed = (nowMillis - lastAlertAtMillis) >= ALERT_COOLDOWN_MS
        val shouldAlert = isFirstUnread || isMention || cooldownElapsed
        if (shouldAlert) {
            lastAlertAtMillis = nowMillis
        }

        NotificationSnapshotState(
            unreadCount = unreadCount.coerceAtLeast(1),
            onlyAlertOnce = !shouldAlert,
            lines = recentMessageLines.toList()
        )
    }

    internal fun resetUnreadState() {
        synchronized(stateLock) {
            unreadCount = 0
            lastAlertAtMillis = 0L
            recentMessageLines.clear()
            notifiedMessageIds.clear()
        }
    }

    fun clearGroupChatNotifications(context: Context) {
        resetUnreadState()
        runCatching {
            NotificationManagerCompat.from(context).cancel(GROUP_CHAT_NOTIFICATION_ID)
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val syncChannel = NotificationChannel(
            CHANNEL_SYNC_STATUS,
            context.getString(R.string.notif_channel_sync_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_sync_desc)
            setShowBadge(false)
        }

        val messagesChannel = NotificationChannel(
            CHANNEL_NEW_MESSAGES,
            context.getString(R.string.notif_channel_messages_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_messages_desc)
            enableVibration(true)
        }

        val mentionsChannel = NotificationChannel(
            CHANNEL_MENTIONS,
            context.getString(R.string.notif_channel_mentions_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_mentions_desc)
            enableVibration(true)
            setShowBadge(true)
        }

        val taskRemindersChannel = NotificationChannel(
            CHANNEL_TASK_REMINDERS,
            "تذكير المهام اليومي",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تذكير يومي بالمهام المعلّمة بنجمة"
            enableVibration(true)
        }

        manager.createNotificationChannel(syncChannel)
        manager.createNotificationChannel(messagesChannel)
        manager.createNotificationChannel(mentionsChannel)
        manager.createNotificationChannel(taskRemindersChannel)
    }

    /**
     * One daily notification listing the starred tasks. Sent from ReminderWorker at the
     * reminder time configured on this device (10:00 by default).
     */
    fun notifyTaskReminder(context: Context, taskLines: List<String>) {
        if (taskLines.isEmpty()) return
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val tapIntent = buildOpenGroupPendingIntent(context)
        val bigText = taskLines.joinToString("\n") { "• $it" }
        val builder = NotificationCompat.Builder(context, CHANNEL_TASK_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_rhm_vo)
            .setContentTitle("تذكير المهام اليومي")
            .setContentText(taskLines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        if (taskLines.size > 1) {
            builder.setSubText(taskLines.size.toString() + " مهام")
        }
        if (tapIntent != null) {
            builder.setContentIntent(tapIntent)
        }
        NotificationManagerCompat.from(context)
            .notify(TASK_REMINDER_NOTIFICATION_ID, builder.build())
    }

    fun buildForegroundSyncNotification(context: Context): Notification {
        ensureChannels(context)
        val tapIntent = buildOpenGroupPendingIntent(context)
        return NotificationCompat.Builder(context, CHANNEL_SYNC_STATUS)
            .setSmallIcon(R.drawable.ic_stat_rhm_vo)
            .setContentTitle(context.getString(R.string.notif_sync_title))
            .setContentText(context.getString(R.string.notif_sync_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(tapIntent)
            .build()
    }

    fun showGroupMessageNotification(
        context: Context,
        message: ChatMessage,
        isMention: Boolean = false
    ) {
        if (QuietHours.isQuietNow()) return
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val personaTrack = if (message.sender.equals(OfficeDirectory.ASSISTANT_USERNAME, ignoreCase = true)) {
            EmployeePersonaHelper.extractTrackName(message)
        } else {
            null
        }
        val senderName = if (personaTrack != null) {
            EmployeePersonaHelper.formatPersonaDisplayName(personaTrack)
        } else {
            ProfileCache.resolveDisplayName(message.sender)
        }
        val avatarBitmap = loadSenderAvatar(context, message.sender, senderName, personaTrack)
        val latestSummary = formatNotificationSummary(context, message)
        val snapshot = recordIncomingForNotification(
            messageId = message.id,
            senderName = senderName,
            summaryText = latestSummary,
            isMention = isMention
        )

        val title = when {
            snapshot.unreadCount == 1 && isMention ->
                context.getString(R.string.notif_mention_title, senderName)
            snapshot.unreadCount == 1 ->
                senderName
            snapshot.unreadCount == 2 ->
                context.getString(R.string.notif_group_unread_two_title, OfficeDirectory.GROUP_ROOM_TITLE)
            else ->
                context.getString(
                    R.string.notif_group_unread_title,
                    OfficeDirectory.GROUP_ROOM_TITLE,
                    snapshot.unreadCount
                )
        }

        val contentText = if (snapshot.unreadCount == 1) {
            latestSummary
        } else {
            context.getString(R.string.notif_message_line, senderName, latestSummary)
        }

        val style: NotificationCompat.Style = if (snapshot.unreadCount == 1) {
            NotificationCompat.BigTextStyle().bigText(latestSummary)
        } else {
            val inbox = NotificationCompat.InboxStyle()
            snapshot.lines.forEach { (lineSender, lineText) ->
                inbox.addLine(context.getString(R.string.notif_message_line, lineSender, lineText))
            }
            inbox.setSummaryText(
                context.getString(R.string.notif_group_unread_summary, snapshot.unreadCount)
            )
            inbox
        }

        val channelId = if (isMention) CHANNEL_MENTIONS else CHANNEL_NEW_MESSAGES
        val priority = if (isMention) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH
        val tapIntent = buildOpenGroupPendingIntent(context)

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_rhm_vo)
            .setLargeIcon(avatarBitmap)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(style)
            .setNumber(snapshot.unreadCount)
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setOnlyAlertOnce(snapshot.onlyAlertOnce)
            .setAutoCancel(true)
            .setContentIntent(tapIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(GROUP_CHAT_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Ignored when notification permission is revoked at runtime
        }
    }

    fun showNewMessageNotification(context: Context, message: ChatMessage) {
        showGroupMessageNotification(context = context, message = message, isMention = false)
    }

    fun showMentionNotification(context: Context, message: ChatMessage) {
        showGroupMessageNotification(context = context, message = message, isMention = true)
    }

    private fun loadSenderAvatar(
        context: Context,
        sender: String,
        senderName: String,
        personaTrack: String? = null
    ) =
        ImageProcessor.createRoundNotificationAvatar(
            displayName = senderName,
            badgeColorArgb = if (personaTrack != null) {
                EmployeePersonaHelper.resolveColorForTrackName(personaTrack, emptyList()).first.toArgb()
            } else {
                (OfficeDirectory.findMember(sender)?.badgeColor ?: TealPrimary).toArgb()
            },
            photoBase64 = if (personaTrack != null) null else ProfileCache.resolvePhotoBase64(sender),
            username = if (personaTrack != null) null else sender
        )

    fun formatNotificationSummary(context: Context, message: ChatMessage): String {
        return when {
            (!message.imageBase64.isNullOrBlank() || message.hasImage) && message.text.isNotBlank() ->
                context.getString(R.string.notif_photo_with_caption, message.text)
            !message.imageBase64.isNullOrBlank() || message.hasImage ->
                context.getString(R.string.notif_photo_label)
            !message.audioBase64.isNullOrBlank() || message.hasAudio -> {
                val dur = MediaLimits.formatDurationSeconds(message.audioDurationSec ?: 0)
                context.getString(R.string.notif_voice_label, dur)
            }
            else -> message.text
        }
    }

    private fun buildOpenGroupPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_GROUP_ROOM, OfficeDirectory.GROUP_ROOM_ID)
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    const val EXTRA_OPEN_GROUP_ROOM = "extra_open_group_room"
}
