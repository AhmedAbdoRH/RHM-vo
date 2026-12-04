package com.rhmvo.office.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rhmvo.office.R
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.ReactionType
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.ui.components.EmployeePersonaAvatar
import com.rhmvo.office.ui.components.UserAvatar
import com.rhmvo.office.ui.theme.LinkOnBubbleDark
import com.rhmvo.office.ui.theme.LinkOnBubbleLight
import com.rhmvo.office.ui.theme.MentionAccentOnMyBubble
import com.rhmvo.office.ui.theme.MentionAccentOnMyBubbleDark
import com.rhmvo.office.ui.theme.MentionAccentOnOtherBubbleDark
import com.rhmvo.office.ui.theme.MentionAccentOnOtherBubbleLight
import com.rhmvo.office.ui.theme.MyBubbleDark
import com.rhmvo.office.ui.theme.MyBubbleLight
import com.rhmvo.office.ui.theme.MyBubbleTextDark
import com.rhmvo.office.ui.theme.MyBubbleTextLight
import com.rhmvo.office.ui.theme.OtherBubbleDark
import com.rhmvo.office.ui.theme.OtherBubbleLight
import com.rhmvo.office.ui.theme.OtherBubbleTextDark
import com.rhmvo.office.ui.theme.OtherBubbleTextLight
import com.rhmvo.office.ui.theme.TealPrimary
import com.rhmvo.office.ui.theme.WhatsAppActionGreen
import com.rhmvo.office.ui.theme.WhatsAppDeliveryTickDark
import com.rhmvo.office.ui.theme.WhatsAppDeliveryTickLight
import com.rhmvo.office.util.ChatInteractionHelper
import com.rhmvo.office.util.ChatLinkParser
import com.rhmvo.office.util.TimestampUtils
import com.rhmvo.office.util.VoicePlaybackState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private val BUBBLE_TAIL_WIDTH = 8.dp

private class WhatsAppBubbleShape(
    private val isMine: Boolean,
    private val showTail: Boolean,
    private val cornerRadiusDp: Dp = 12.dp,
    private val tailWidthDp: Dp = BUBBLE_TAIL_WIDTH
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val tailPx = with(density) { tailWidthDp.toPx() }.coerceAtMost(w * 0.25f)
        val r = with(density) { cornerRadiusDp.toPx() }
            .coerceAtMost(min((w - tailPx) / 2f, h / 2f))
            .coerceAtLeast(0f)
        val tailDrop = with(density) { 11.dp.toPx() }.coerceAtMost(h * 0.55f)
        val tipCurve = with(density) { 1.5.dp.toPx() }.coerceAtMost(tailPx * 0.35f)

        val tailOnLeft = (layoutDirection == LayoutDirection.Rtl && isMine) ||
            (layoutDirection == LayoutDirection.Ltr && !isMine)

        val bodyLeft = if (tailOnLeft) tailPx else 0f
        val bodyRight = if (tailOnLeft) w else (w - tailPx)

        val path = Path().apply {
            if (!showTail) {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = bodyLeft,
                        top = 0f,
                        right = bodyRight,
                        bottom = h,
                        radiusX = r,
                        radiusY = r
                    )
                )
            } else if (tailOnLeft) {
                moveTo(bodyRight - r, 0f)
                arcTo(
                    rect = Rect(bodyRight - 2f * r, 0f, bodyRight, 2f * r),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(bodyRight, h - r)
                arcTo(
                    rect = Rect(bodyRight - 2f * r, h - 2f * r, bodyRight, h),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(bodyLeft + r, h)
                arcTo(
                    rect = Rect(bodyLeft, h - 2f * r, bodyLeft + 2f * r, h),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(bodyLeft, tailDrop)
                quadraticTo(
                    bodyLeft - tailPx * 0.6f,
                    tailDrop * 0.38f,
                    tipCurve,
                    tipCurve
                )
                quadraticTo(
                    0f,
                    0f,
                    tipCurve * 1.4f,
                    0f
                )
                close()
            } else {
                moveTo(bodyLeft + r, 0f)
                lineTo(w - tipCurve * 1.4f, 0f)
                quadraticTo(
                    w,
                    0f,
                    w - tipCurve,
                    tipCurve
                )
                quadraticTo(
                    bodyRight + tailPx * 0.6f,
                    tailDrop * 0.38f,
                    bodyRight,
                    tailDrop
                )
                lineTo(bodyRight, h - r)
                arcTo(
                    rect = Rect(bodyRight - 2f * r, h - 2f * r, bodyRight, h),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(bodyLeft + r, h)
                arcTo(
                    rect = Rect(bodyLeft, h - 2f * r, bodyLeft + 2f * r, h),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(bodyLeft, r)
                arcTo(
                    rect = Rect(bodyLeft, 0f, bodyLeft + 2f * r, 2f * r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                close()
            }
        }
        return Outline.Generic(path)
    }
}

@Composable
internal fun DaySeparatorChip(
    label: String,
    dayKey: Long
) {
    val dark = isSystemInDarkTheme()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("day_separator_$dayKey"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (dark) {
                Color(0xFF182229).copy(alpha = 0.94f)
            } else {
                Color(0xFFFFFFFF).copy(alpha = 0.92f)
            },
            shadowElevation = 0.8.dp,
            border = BorderStroke(
                width = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (dark) Color(0xFF9EB0BA) else Color(0xFF54656F),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun MessageBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isSameSenderAsPrev: Boolean,
    isSameSenderAsNext: Boolean,
    currentUsername: String,
    isHighlighted: Boolean,
    profiles: Map<String, UserProfile>,
    tracks: List<TaskTrack> = emptyList(),
    resolvedEmployeeTrack: String? = null,
    quotedMessage: ChatMessage? = null,
    quotedResolvedTrack: String? = null,
    playbackState: VoicePlaybackState,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onQuoteClick: (String) -> Unit,
    onReactionChipClick: (ReactionType) -> Unit,
    onImageClick: (String) -> Unit,
    onVoiceToggle: () -> Unit,
    onLoadMedia: (String) -> Unit = {}
) {
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxSwipePx = with(density) { 68.dp.toPx() }
    val swipeTriggerPx = with(density) { 42.dp.toPx() }
    var dragOffsetPx by remember(message.id) { mutableFloatStateOf(0f) }
    var swipeThresholdHapticFired by remember(message.id) { mutableStateOf(false) }
    val latestOnSwipeReply by rememberUpdatedState(onSwipeReply)

    val baseBubbleColor = when {
        isMine && dark -> MyBubbleDark
        isMine -> MyBubbleLight
        dark -> OtherBubbleDark
        else -> OtherBubbleLight
    }
    val bubbleColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            if (isMine) {
                lerp(baseBubbleColor, WhatsAppActionGreen, 0.25f)
            } else {
                lerp(baseBubbleColor, WhatsAppActionGreen, 0.18f)
            }
        } else {
            baseBubbleColor
        },
        animationSpec = tween(durationMillis = 240),
        label = "bubble_highlight_color"
    )
    val textColor = when {
        isMine && dark -> MyBubbleTextDark
        isMine -> MyBubbleTextLight
        dark -> OtherBubbleTextDark
        else -> OtherBubbleTextLight
    }
    val metaTextColor = when {
        isMine && dark -> Color(0xFFA6C8C0)
        isMine -> Color(0xFF54656F)
        dark -> Color(0xFF8696A0)
        else -> Color(0xFF667781)
    }
    val tickTint = if (dark) WhatsAppDeliveryTickDark else WhatsAppDeliveryTickLight

    val employeePersona = remember(message.sender, message.track, message.text, tracks, resolvedEmployeeTrack) {
        EmployeePersonaHelper.resolveEmployeePersona(
            message = message,
            tracks = tracks,
            resolvedTrackOverride = resolvedEmployeeTrack
        )
    }
    val trackBadge = remember(message.track, message.text, tracks, employeePersona) {
        if (employeePersona != null) null
        else EmployeePersonaHelper.resolveTrackBadge(message, tracks)
    }
    val displayText = remember(message.text, employeePersona?.trackName, trackBadge?.trackName) {
        EmployeePersonaHelper.formatDisplayBodyText(
            rawText = message.text,
            trackName = employeePersona?.trackName ?: trackBadge?.trackName
        )
    }
    val senderMember = OfficeDirectory.findMember(message.sender)
    val senderName = employeePersona?.displayName
        ?: ProfileCache.resolveDisplayName(message.sender, profiles)
    val senderPhotoBase64 = if (employeePersona != null) {
        null
    } else {
        ProfileCache.resolvePhotoBase64(message.sender, profiles)
    }
    val rawSenderColor = employeePersona?.color ?: senderMember?.badgeColor ?: TealPrimary
    val senderNameColor = if (dark) lerp(rawSenderColor, Color.White, 0.56f) else rawSenderColor
    val formattedTime = TimestampUtils.formatLocalTime(message.createdAtMillis)
    val reactionChips = remember(message.reactions, currentUsername) {
        ChatInteractionHelper.aggregateReactions(message.reactions, currentUsername)
    }

    val hasReply = !message.replyToId.isNullOrBlank()
    val hasVisualImage = !message.imageBase64.isNullOrBlank() || message.hasImage
    val hasVoice = !message.audioBase64.isNullOrBlank() || message.hasAudio
    val hasText = displayText.isNotBlank()
    val isImageOnly = hasVisualImage && !hasText && !hasVoice && !hasReply

    // Own bubbles aligned to End, others aligned to Start (WhatsApp layout)
    val horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    val bubbleColumnAlignment = if (isMine) Alignment.End else Alignment.Start
    val showTail = !isSameSenderAsPrev
    val bubbleShape = remember(isMine, showTail) {
        WhatsAppBubbleShape(isMine = isMine, showTail = showTail)
    }

    val highlightBorder = if (isHighlighted) {
        BorderStroke(1.5.dp, WhatsAppActionGreen)
    } else if (!dark) {
        BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.06f))
    } else {
        null
    }

    val topGap = if (isSameSenderAsPrev) 3.dp else 8.dp
    val bottomExtra = if (!isSameSenderAsNext) 2.dp else 0.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topGap, bottom = bottomExtra)
    ) {
        val swipeProgress = (abs(dragOffsetPx) / swipeTriggerPx).coerceIn(0f, 1f)
        if (swipeProgress > 0.08f) {
            Box(
                modifier = Modifier
                    .align(
                        if (dragOffsetPx >= 0f) {
                            AbsoluteAlignment.CenterLeft
                        } else {
                            AbsoluteAlignment.CenterRight
                        }
                    )
                    .padding(horizontal = 10.dp)
                    .size(34.dp)
                    .alpha(swipeProgress)
                    .clip(CircleShape)
                    .background(
                        if (dark) Color(0xFF1F2C34) else Color.White.copy(alpha = 0.92f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = null,
                    tint = WhatsAppActionGreen,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .absoluteOffset { IntOffset(dragOffsetPx.roundToInt(), 0) },
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = Alignment.Top
        ) {
            if (!isMine) {
                if (!isSameSenderAsPrev) {
                    if (employeePersona != null) {
                        EmployeePersonaAvatar(
                            shirtColor = employeePersona.color,
                            hairIndex = employeePersona.hairIndex,
                            size = 32.dp,
                            contentDescription = senderName
                        )
                    } else {
                        UserAvatar(
                            displayName = senderName,
                            photoBase64 = senderPhotoBase64,
                            badgeColor = rawSenderColor,
                            size = 32.dp,
                            username = message.sender
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(32.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            Column(
                horizontalAlignment = bubbleColumnAlignment,
                modifier = Modifier
                    .widthIn(max = 304.dp)
                    .pointerInput(message.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { swipeThresholdHapticFired = false },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val nextOffset = (dragOffsetPx + dragAmount).coerceIn(-maxSwipePx, maxSwipePx)
                                dragOffsetPx = nextOffset
                                if (!swipeThresholdHapticFired && abs(nextOffset) >= swipeTriggerPx) {
                                    swipeThresholdHapticFired = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragEnd = {
                                val shouldReply = abs(dragOffsetPx) >= swipeTriggerPx
                                dragOffsetPx = 0f
                                swipeThresholdHapticFired = false
                                if (shouldReply) {
                                    latestOnSwipeReply()
                                }
                            },
                            onDragCancel = {
                                dragOffsetPx = 0f
                                swipeThresholdHapticFired = false
                            }
                        )
                    }
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(
                            min = if (hasVisualImage || hasVoice || hasReply) 224.dp else 88.dp,
                            max = 298.dp
                        )
                        .clip(bubbleShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPress()
                            }
                        )
                        .testTag("message_bubble_${message.id}"),
                    shape = bubbleShape,
                    color = bubbleColor,
                    tonalElevation = 0.dp,
                    shadowElevation = if (isHighlighted) 5.dp else 1.2.dp,
                    border = highlightBorder
                ) {
                    val baseHorizontal = if (isImageOnly && isMine) 5.dp else 11.dp
                    val startPad = baseHorizontal + if (!isMine) BUBBLE_TAIL_WIDTH else 0.dp
                    val endPad = baseHorizontal + if (isMine) BUBBLE_TAIL_WIDTH else 0.dp
                    val topPad = if (isImageOnly && isMine) 5.dp else 7.dp
                    val bottomPad = if (isImageOnly && isMine) 5.dp else 6.dp

                    Column(
                        modifier = Modifier.padding(
                            start = startPad,
                            end = endPad,
                            top = topPad,
                            bottom = bottomPad
                        )
                    ) {
                        if (!isMine && !isSameSenderAsPrev) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(
                                    bottom = if (hasReply || hasVisualImage || hasVoice || hasText) 4.dp else 2.dp
                                )
                            ) {
                                Text(
                                    text = senderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = senderNameColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (employeePersona != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = rawSenderColor.copy(alpha = if (dark) 0.28f else 0.14f)
                                    ) {
                                        Text(
                                            text = "Ai",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = senderNameColor,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (trackBadge != null) {
                            val badgeContentColor = if (dark) {
                                lerp(trackBadge.color, Color.White, 0.62f)
                            } else {
                                lerp(trackBadge.color, Color.Black, 0.15f)
                            }
                            val badgeBgColor = when {
                                isMine && dark -> Color(0xFF0A2A24).copy(alpha = 0.90f)
                                isMine -> Color.White.copy(alpha = 0.88f)
                                dark -> lerp(trackBadge.color, Color(0xFF101920), 0.72f)
                                else -> trackBadge.color.copy(alpha = 0.12f)
                            }
                            val badgeBorderColor = if (dark) {
                                lerp(trackBadge.color, Color.White, 0.38f).copy(alpha = 0.65f)
                            } else {
                                trackBadge.color.copy(alpha = 0.45f)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = badgeBgColor,
                                border = BorderStroke(0.9.dp, badgeBorderColor),
                                modifier = Modifier.padding(
                                    bottom = if (hasReply || hasVisualImage || hasVoice || hasText) 6.dp else 2.dp
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(start = 6.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    EmployeePersonaAvatar(
                                        shirtColor = trackBadge.color,
                                        hairIndex = trackBadge.hairIndex,
                                        size = 18.dp
                                    )
                                    Text(
                                        text = trackBadge.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = badgeContentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        val replyId = message.replyToId
                        if (!replyId.isNullOrBlank()) {
                            val quotedSenderName = if (quotedMessage != null) {
                                EmployeePersonaHelper.resolveSenderDisplayName(
                                    message = quotedMessage,
                                    tracks = tracks,
                                    profiles = profiles,
                                    resolvedTrackOverride = quotedResolvedTrack
                                )
                            } else {
                                ProfileCache.resolveDisplayName(
                                    username = message.replyToSender.orEmpty(),
                                    map = profiles
                                )
                            }
                            val quotedPreview = message.replyToPreview.orEmpty()
                                .ifBlank { stringResource(R.string.chat_reply_photo_label) }
                            val quoteCardColor = when {
                                isMine && dark -> Color.Black.copy(alpha = 0.24f)
                                isMine -> Color(0xFFCCEBC6)
                                dark -> Color.Black.copy(alpha = 0.22f)
                                else -> Color(0xFFF0F2F5)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = quoteCardColor,
                                modifier = Modifier
                                    .widthIn(min = 190.dp, max = 264.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onQuoteClick(replyId) }
                                    .testTag("reply_quote_${message.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .widthIn(min = 190.dp, max = 264.dp)
                                        .height(IntrinsicSize.Min)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.5.dp)
                                            .fillMaxHeight()
                                            .background(
                                                if (isMine) WhatsAppActionGreen else senderNameColor
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = quotedSenderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isMine) {
                                                if (dark) MentionAccentOnMyBubbleDark else MentionAccentOnMyBubble
                                            } else {
                                                senderNameColor
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = quotedPreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textColor.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (hasVisualImage || hasVoice || hasText) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        if (hasVisualImage) {
                            val showOverlayOnImage = isImageOnly || (!hasText && !hasVoice)
                            ChatInlineImage(
                                messageId = message.id,
                                imagePayload = message.imageBase64,
                                hasImage = message.hasImage,
                                isMine = isMine,
                                formattedTime = formattedTime,
                                showTimeOverlay = showOverlayOnImage,
                                onImageClick = onImageClick,
                                onLoadMedia = onLoadMedia
                            )
                            if (hasVoice || hasText) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        val voiceAudioBase64 = message.audioBase64
                        if (!voiceAudioBase64.isNullOrBlank()) {
                            VoiceMessagePlayerRow(
                                messageId = message.id,
                                audioBase64 = voiceAudioBase64,
                                durationSec = message.audioDurationSec ?: 0,
                                isMine = isMine,
                                textColor = textColor,
                                playbackState = playbackState,
                                onToggle = onVoiceToggle
                            )
                        } else if (message.hasAudio) {
                            val durText = message.audioDurationSec?.let { dur ->
                                val m = dur / 60
                                val s = dur % 60
                                String.format(Locale.US, "%d:%02d", m, s)
                            }
                            val label = if (durText != null) {
                                stringResource(R.string.chat_voice_placeholder_with_dur_label, durText)
                            } else {
                                stringResource(R.string.chat_voice_placeholder_label)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isMine && dark) {
                                    Color.Black.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                },
                                modifier = Modifier
                                    .width(220.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onLoadMedia(message.id) }
                                    .testTag("message_voice_placeholder_${message.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = WhatsAppActionGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = textColor
                                    )
                                }
                            }
                        }

                        if (hasText) {
                            if (hasVoice) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            val context = LocalContext.current
                            val mentionAccentColor = when {
                                isMine && dark -> MentionAccentOnMyBubbleDark
                                isMine -> MentionAccentOnMyBubble
                                dark -> MentionAccentOnOtherBubbleDark
                                else -> MentionAccentOnOtherBubbleLight
                            }
                            val linkColor = if (dark) LinkOnBubbleDark else LinkOnBubbleLight
                            val linkStyles = remember(linkColor) {
                                TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkColor,
                                        textDecoration = TextDecoration.Underline
                                    ),
                                    pressedStyle = SpanStyle(
                                        color = linkColor,
                                        background = linkColor.copy(alpha = 0.16f),
                                        textDecoration = TextDecoration.Underline
                                    )
                                )
                            }
                            val linkInteractionListener = remember(context) {
                                LinkInteractionListener { link ->
                                    val targetUrl = (link as? LinkAnnotation.Url)?.url ?: return@LinkInteractionListener
                                    openExternalUrl(context, targetUrl)
                                }
                            }
                            val formattedBody = remember(
                                displayText,
                                profiles,
                                mentionAccentColor,
                                linkStyles,
                                linkInteractionListener
                            ) {
                                ChatLinkParser.buildMessageAnnotatedString(
                                    text = displayText,
                                    profiles = profiles,
                                    mentionAccentColor = mentionAccentColor,
                                    linkStyles = linkStyles,
                                    linkInteractionListener = linkInteractionListener
                                )
                            }
                            if (formattedBody != null) {
                                Text(
                                    text = formattedBody,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp
                                    ),
                                    color = textColor
                                )
                            } else {
                                Text(
                                    text = displayText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp
                                    ),
                                    color = textColor
                                )
                            }
                        }

                        val showedImageOverlay = hasVisualImage && (isImageOnly || (!hasText && !hasVoice))
                        if (!showedImageOverlay && (formattedTime.isNotBlank() || isMine)) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.align(Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (formattedTime.isNotBlank()) {
                                    Text(
                                        text = formattedTime,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = metaTextColor
                                    )
                                }
                                if (isMine) {
                                    if (message.sendState == "sending") {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = metaTextColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    } else {
                                        val abol3zmSeenAt = com.rhmvo.office.data.ChatReadState.abol3zmSeenAtMs
                                            .collectAsState().value
                                        val seenByAbol3zm = message.createdAtMillis > 0L &&
                                            abol3zmSeenAt >= message.createdAtMillis
                                        Icon(
                                            imageVector = Icons.Rounded.DoneAll,
                                            contentDescription = stringResource(R.string.chat_delivered_cd),
                                            tint = if (seenByAbol3zm) tickTint else metaTextColor,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (reactionChips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = BUBBLE_TAIL_WIDTH + 2.dp)
                    ) {
                        reactionChips.forEach { chip ->
                            val chipCd = stringResource(
                                when (chip.type) {
                                    ReactionType.LIKE -> R.string.chat_reaction_like_cd
                                    ReactionType.YELLOW_HEART -> R.string.chat_reaction_yellow_heart_cd
                                    ReactionType.LAUGH -> R.string.chat_reaction_laugh_cd
                                }
                            )
                            Surface(
                                onClick = { onReactionChipClick(chip.type) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (chip.isSelectedByMe) {
                                    if (dark) Color(0xFF005C4B) else Color(0xFFD9FDD3)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (chip.isSelectedByMe) 1.5.dp else 1.dp,
                                    color = if (chip.isSelectedByMe) {
                                        WhatsAppActionGreen
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { contentDescription = "$chipCd ${chip.count}" }
                                    .testTag("reaction_chip_${message.id}_${chip.type.key}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = chip.type.emoji,
                                        fontSize = 13.5.sp
                                    )
                                    Text(
                                        text = chip.count.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (chip.isSelectedByMe) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Medium
                                        },
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MessageActionDialog(
    message: ChatMessage,
    currentUsername: String,
    onToggleReaction: (ReactionType) -> Unit,
    onReply: () -> Unit,
    onDismiss: () -> Unit
) {
    val myReactionKey = message.reactions[currentUsername]
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .widthIn(min = 240.dp, max = 300.dp)
                .testTag("message_action_dialog")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReactionType.entries.forEach { reactionType ->
                        val isSelected = myReactionKey == reactionType.key
                        val cd = stringResource(
                            when (reactionType) {
                                ReactionType.LIKE -> R.string.chat_reaction_like_cd
                                ReactionType.YELLOW_HEART -> R.string.chat_reaction_yellow_heart_cd
                                ReactionType.LAUGH -> R.string.chat_reaction_laugh_cd
                            }
                        )
                        Surface(
                            onClick = { onToggleReaction(reactionType) },
                            shape = CircleShape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = if (isSelected) {
                                BorderStroke(1.5.dp, WhatsAppActionGreen)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .semantics { contentDescription = cd }
                                .testTag("reaction_btn_${reactionType.key}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = reactionType.emoji,
                                    fontSize = 24.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    onClick = onReply,
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reply_menu_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = WhatsAppActionGreen
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.chat_reply_action),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            var current: Context? = context
            while (current is ContextWrapper && current !is Activity) {
                current = current.baseContext
            }
            if (current !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
    }
}

