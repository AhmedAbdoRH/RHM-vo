package com.rhmvo.office.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.rhmvo.office.R
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.EmployeePersonaPalette
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.ui.components.EmployeePersonaAvatar
import com.rhmvo.office.ui.components.UserAvatar
import com.rhmvo.office.ui.theme.WhatsAppActionGreen
import com.rhmvo.office.ui.theme.WhatsAppComposerSurfaceDark
import com.rhmvo.office.ui.theme.WhatsAppComposerSurfaceLight
import com.rhmvo.office.util.ChatInteractionHelper
import com.rhmvo.office.util.MediaLimits
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.sp
import com.rhmvo.office.util.MentionCandidate
import com.rhmvo.office.util.MentionParser

@Composable
internal fun MessageInputBar(
    draftMessage: String,
    replyingTo: ChatMessage?,
    replyingToResolvedTrack: String? = null,
    profiles: Map<String, UserProfile>,
    tracks: List<TaskTrack> = emptyList(),
    targetEmployeeTrack: TaskTrack? = null,
    pendingImageBitmap: Bitmap?,
    isProcessingImage: Boolean,
    isRecordingVoice: Boolean,
    recordingElapsedSec: Int,
    isSending: Boolean,
    chatMode: String = ChatMessageMode.AI,
    onToggleChatMode: () -> Unit = {},
    onSelectTargetEmployee: (TaskTrack?) -> Unit = {},
    onClearTargetEmployee: () -> Unit = {},
    onDraftChange: (String) -> Unit,
    onClearReply: () -> Unit,
    onAttachImageClick: () -> Unit,
    onClearPendingImage: () -> Unit,
    onSend: () -> Unit,
    onMicPressDown: () -> Boolean,
    onMicHoldRelease: () -> Unit,
    onStopAndSendVoice: () -> Unit,
    onCancelVoice: () -> Unit,
    hasBottomNavBar: Boolean = false
) {
    val dark = isSystemInDarkTheme()
    val composerBg = if (dark) WhatsAppComposerSurfaceDark else WhatsAppComposerSurfaceLight
    val iconTint = if (dark) Color(0xFF8696A0) else Color(0xFF54656F)

    val latestOnMicPressDown by rememberUpdatedState(onMicPressDown)
    val latestOnMicHoldRelease by rememberUpdatedState(onMicHoldRelease)

    var draftFieldState by remember { mutableStateOf(TextFieldValue(draftMessage)) }
    val currentTextFieldValue = if (draftFieldState.text == draftMessage) {
        draftFieldState
    } else {
        TextFieldValue(
            text = draftMessage,
            selection = TextRange(draftMessage.length)
        )
    }

    val activeMentionQuery = remember(currentTextFieldValue.text, currentTextFieldValue.selection.end) {
        MentionParser.extractActiveMentionQuery(
            text = currentTextFieldValue.text,
            cursorIndex = currentTextFieldValue.selection.end
        )
    }
    val orderedTracks = remember(tracks) {
        EmployeePersonaHelper.orderedTracks(tracks)
    }
    val mentionSuggestions = remember(activeMentionQuery, profiles) {
        if (activeMentionQuery == null) {
            emptyList()
        } else {
            MentionParser.filterSuggestions(activeMentionQuery.query, profiles)
        }
    }
    val employeeMentionSuggestions = remember(activeMentionQuery, orderedTracks) {
        if (activeMentionQuery == null) {
            emptyList()
        } else {
            val q = activeMentionQuery.query.trim()
            if (q.isEmpty()) orderedTracks
            else orderedTracks.filter { track ->
                track.name.contains(q, ignoreCase = true) ||
                    "موظف ${track.name}".contains(q, ignoreCase = true)
            }
        }
    }

    Surface(
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (hasBottomNavBar) Modifier else Modifier.navigationBarsPadding())
                .imePadding()
        ) {
            AnimatedVisibility(
                visible = (mentionSuggestions.isNotEmpty() || employeeMentionSuggestions.isNotEmpty()) && !isRecordingVoice
            ) {
                MentionSuggestionsPopup(
                    suggestions = mentionSuggestions,
                    employeeTracks = employeeMentionSuggestions,
                    allOrderedTracks = orderedTracks,
                    onSelect = { candidate ->
                        val (updatedText, newCursor) = MentionParser.applyMentionSelection(
                            text = currentTextFieldValue.text,
                            cursorIndex = currentTextFieldValue.selection.end,
                            candidate = candidate
                        )
                        draftFieldState = TextFieldValue(
                            text = updatedText,
                            selection = TextRange(newCursor)
                        )
                        onDraftChange(updatedText)
                    },
                    onSelectEmployee = { track ->
                        val active = activeMentionQuery
                        val (updatedText, newCursor) = if (active != null) {
                            val before = currentTextFieldValue.text.substring(0, active.atIndex)
                            val after = currentTextFieldValue.text.substring(
                                currentTextFieldValue.selection.end.coerceIn(0, currentTextFieldValue.text.length)
                            )
                            (before + after) to before.length
                        } else {
                            currentTextFieldValue.text to currentTextFieldValue.selection.end
                        }
                        draftFieldState = TextFieldValue(
                            text = updatedText,
                            selection = TextRange(newCursor)
                        )
                        onDraftChange(updatedText)
                        if (targetEmployeeTrack?.id != track.id) {
                            onSelectTargetEmployee(track)
                        }
                    }
                )
            }

            AnimatedVisibility(visible = targetEmployeeTrack != null && !isRecordingVoice) {
                targetEmployeeTrack?.let { selectedTrack ->
                    val shirtColor = remember(selectedTrack, orderedTracks) {
                        EmployeePersonaHelper.resolveTrackColor(selectedTrack, orderedTracks)
                    }
                    val colorIndex = remember(selectedTrack, orderedTracks) {
                        orderedTracks.indexOfFirst { it.id == selectedTrack.id }.coerceAtLeast(0)
                    }
                    val bannerTextColor = if (dark) lerp(shirtColor, Color.White, 0.56f) else shirtColor
                    val bannerBorderColor = if (dark) {
                        lerp(shirtColor, Color.White, 0.35f).copy(alpha = 0.65f)
                    } else {
                        shirtColor.copy(alpha = 0.45f)
                    }
                    val bannerBgColor = if (dark) {
                        lerp(composerBg, shirtColor, 0.16f)
                    } else {
                        composerBg.copy(alpha = 0.97f)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bannerBgColor,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, bannerBorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("target_employee_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmployeePersonaAvatar(
                                shirtColor = shirtColor,
                                hairIndex = colorIndex % 4,
                                size = 26.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.chat_target_employee_label, selectedTrack.name),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = bannerTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearTargetEmployee,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_target_employee_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.chat_clear_target_employee_cd),
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = orderedTracks.isNotEmpty() && !isRecordingVoice) {
                EmployeePersonaSelectorStrip(
                    tracks = orderedTracks,
                    selectedTrack = targetEmployeeTrack,
                    composerBg = composerBg,
                    onSelect = onSelectTargetEmployee
                )
            }

            AnimatedVisibility(visible = replyingTo != null && !isRecordingVoice) {
                replyingTo?.let { target ->
                    val inputContext = LocalContext.current
                    val replySenderName = EmployeePersonaHelper.resolveSenderDisplayName(
                        message = target,
                        tracks = orderedTracks,
                        profiles = profiles,
                        resolvedTrackOverride = replyingToResolvedTrack
                    )
                    val photoLabel = stringResource(R.string.chat_reply_photo_label)
                    val replyPreview = ChatInteractionHelper.formatReplyPreview(
                        message = target,
                        photoFallbackLabel = photoLabel,
                        voiceFallbackFormat = { duration ->
                            inputContext.getString(R.string.chat_reply_voice_label, duration)
                        }
                    ).ifBlank { photoLabel }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = composerBg.copy(alpha = 0.97f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("reply_preview_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(WhatsAppActionGreen)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Reply,
                                contentDescription = null,
                                tint = WhatsAppActionGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.chat_replying_to, replySenderName),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = WhatsAppActionGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = replyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onClearReply,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("cancel_reply_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.chat_cancel_reply_cd),
                                    tint = iconTint
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = pendingImageBitmap != null || isProcessingImage) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = composerBg.copy(alpha = 0.97f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pendingImageBitmap != null) {
                            Image(
                                bitmap = pendingImageBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.chat_image_preview_cd),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = WhatsAppActionGreen
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        val statusLabel = if (pendingImageBitmap != null) {
                            stringResource(R.string.chat_image_attached_label)
                        } else {
                            stringResource(R.string.chat_image_processing_label)
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_image_status_label")
                        )

                        if (pendingImageBitmap != null) {
                            IconButton(
                                onClick = onClearPendingImage,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("remove_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.chat_remove_image_cd)
                                )
                            }
                        }
                    }
                }
            }

            if (isRecordingVoice) {
                val recLevels = com.rhmvo.office.util.VoiceRecordingSignals.levels.collectAsState().value
                val recPaused = com.rhmvo.office.util.VoiceRecordingSignals.paused.collectAsState().value
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF12163B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    ) {
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("recording_waveform")
                        ) {
                            val barCount = 40
                            val gap = 3.dp.toPx()
                            val barW = (size.width - gap * (barCount - 1)) / barCount
                            for (i in 0 until barCount) {
                                val idx = i - (barCount - recLevels.size)
                                val lv = if (idx >= 0) recLevels[idx] else 0f
                                val h = (size.height * (0.12f + 0.88f * lv.coerceIn(0f, 1f))).coerceAtMost(size.height)
                                drawRoundRect(
                                    color = if (recPaused) Color(0xFF6E7BED) else Color(0xFFD4F252),
                                    topLeft = androidx.compose.ui.geometry.Offset(i * (barW + gap), (size.height - h) / 2f),
                                    size = androidx.compose.ui.geometry.Size(barW, h),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FilledIconButton(
                            onClick = onStopAndSendVoice,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF12163B)
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("stop_send_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.chat_stop_send_voice_cd)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF12163B),
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { com.rhmvo.office.util.VoiceRecordingSignals.onTogglePause?.invoke() }
                                .testTag("pause_voice_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (recPaused) "متابعة" else "إيقاف مؤقت",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = MediaLimits.formatDurationSeconds(recordingElapsedSec),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD4F252),
                                    modifier = Modifier.testTag("recording_timer")
                                )
                            }
                        }
                        FilledIconButton(
                            onClick = onCancelVoice,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFFE5484D),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cancel_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.chat_cancel_voice_cd)
                            )
                        }
                    }
                }
            } else {
                val hasSendableContent = draftMessage.isNotBlank() || pendingImageBitmap != null || isSending
                val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val sendOrMicSlot: @Composable () -> Unit = {
                    if (hasSendableContent) {
                        val canSend = (draftMessage.isNotBlank() || pendingImageBitmap != null) &&
                            !isSending && !isProcessingImage
                        FilledIconButton(
                            onClick = onSend,
                            enabled = canSend,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = WhatsAppActionGreen,
                                contentColor = Color.White,
                                disabledContainerColor = WhatsAppActionGreen.copy(alpha = 0.45f),
                                disabledContentColor = Color.White.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_button")
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.chat_send_cd)
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = WhatsAppActionGreen,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .pointerInput(isSending, isProcessingImage) {
                                    if (isSending || isProcessingImage) return@pointerInput
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        val downTime = System.currentTimeMillis()
                                        val started = latestOnMicPressDown()
                                        waitForUpOrCancellation()
                                        val heldMs = System.currentTimeMillis() - downTime
                                        if (started && heldMs >= 450L) {
                                            latestOnMicHoldRelease()
                                        }
                                    }
                                }
                                .testTag("mic_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.chat_mic_cd),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isRtl) {
                        sendOrMicSlot()
                        AiModeRoundButton(
                            chatMode = chatMode,
                            enabled = !isSending,
                            onToggle = onToggleChatMode
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = composerBg,
                        shadowElevation = 1.5.dp,
                        border = BorderStroke(
                            width = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp, max = 112.dp)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (currentTextFieldValue.text.isEmpty()) {
                                    Text(
                                        text = if (pendingImageBitmap != null) {
                                            stringResource(R.string.chat_image_caption_placeholder)
                                        } else {
                                            stringResource(R.string.chat_whatsapp_input_hint)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = iconTint.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = currentTextFieldValue,
                                    onValueChange = { nextField ->
                                        draftFieldState = nextField
                                        if (nextField.text != draftMessage) {
                                            onDraftChange(nextField.text)
                                        }
                                    },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(WhatsAppActionGreen),
                                    maxLines = 4,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("message_input")
                                )
                            }

                            IconButton(
                                onClick = onAttachImageClick,
                                enabled = !isSending && !isProcessingImage,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attach_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Image,
                                    contentDescription = stringResource(R.string.chat_attach_image_cd),
                                    tint = iconTint
                                )
                            }
                        }
                    }

                    if (isRtl) {
                        AiModeRoundButton(
                            chatMode = chatMode,
                            enabled = !isSending,
                            onToggle = onToggleChatMode
                        )
                        sendOrMicSlot()
                    }
                }
            }
        }
    }
}

@Composable
private fun AiModeRoundButton(
    chatMode: String,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val isAiMode = ChatMessageMode.normalize(chatMode) == ChatMessageMode.AI
    val modeDescription = stringResource(
        if (isAiMode) R.string.chat_mode_toggle_to_direct_cd
        else R.string.chat_mode_toggle_to_ai_cd
    )
    val circleColor = when {
        isAiMode -> WhatsAppActionGreen
        dark -> Color(0xFF2A3942)
        else -> Color(0xFFD1D7DB)
    }
    val iconTint = when {
        isAiMode -> Color.White
        dark -> Color(0xFF8696A0)
        else -> Color(0xFF54656F)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onToggle)
            .semantics { contentDescription = modeDescription }
            .testTag("chat_mode_toggle")
    ) {
        Surface(
            shape = CircleShape,
            color = circleColor,
            tonalElevation = 0.dp,
            shadowElevation = if (isAiMode) 2.dp else 0.dp,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmployeePersonaSelectorStrip(
    tracks: List<TaskTrack>,
    selectedTrack: TaskTrack?,
    composerBg: Color,
    onSelect: (TaskTrack?) -> Unit
) {
    val dark = isSystemInDarkTheme()
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag("chat_employees_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            val isSelected = selectedTrack?.id == track.id
            val shirtColor = EmployeePersonaPalette[index % EmployeePersonaPalette.size]
            val selectedTextColor = if (dark) lerp(shirtColor, Color.White, 0.58f) else shirtColor
            val selectedBorderColor = if (dark) lerp(shirtColor, Color.White, 0.38f) else shirtColor
            val selectedBgColor = if (dark) {
                lerp(composerBg, shirtColor, 0.24f)
            } else {
                shirtColor.copy(alpha = 0.16f)
            }
            Surface(
                onClick = { onSelect(track) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) selectedBgColor else composerBg.copy(alpha = 0.92f),
                border = BorderStroke(
                    width = if (isSelected) 1.3.dp else 0.7.dp,
                    color = if (isSelected) selectedBorderColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                ),
                modifier = Modifier.testTag("chat_employee_chip_${track.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    EmployeePersonaAvatar(
                        shirtColor = shirtColor,
                        hairIndex = index % 4,
                        size = 20.dp
                    )
                    Text(
                        text = stringResource(R.string.chat_employee_track_chip, track.name),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) selectedTextColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MentionSuggestionsPopup(
    suggestions: List<MentionCandidate>,
    employeeTracks: List<TaskTrack> = emptyList(),
    allOrderedTracks: List<TaskTrack> = emptyList(),
    onSelect: (MentionCandidate) -> Unit,
    onSelectEmployee: (TaskTrack) -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("mention_suggestions_popup"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 3.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
        ) {
            if (suggestions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.chat_mentions_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                suggestions.forEachIndexed { index, candidate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(candidate) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("mention_suggestion_${candidate.username}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = candidate.displayName,
                            photoBase64 = candidate.photoBase64,
                            badgeColor = candidate.badgeColor,
                            size = 32.dp,
                            username = candidate.username
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = candidate.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "@${candidate.username}",
                            style = MaterialTheme.typography.labelSmall,
                            color = WhatsAppActionGreen
                        )
                    }
                    if (index < suggestions.lastIndex || employeeTracks.isNotEmpty()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
            if (employeeTracks.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.chat_employees_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                employeeTracks.forEachIndexed { index, track ->
                    val colorIndex = allOrderedTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(index)
                    val shirtColor = EmployeePersonaHelper.resolveTrackColor(track, allOrderedTracks)
                    val mentionLabelColor = if (isSystemInDarkTheme()) lerp(shirtColor, Color.White, 0.52f) else shirtColor
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelectEmployee(track) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("mention_employee_suggestion_${track.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmployeePersonaAvatar(
                            shirtColor = shirtColor,
                            hairIndex = colorIndex % 4,
                            size = 32.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.chat_employee_track_chip, track.name),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ai",
                            style = MaterialTheme.typography.labelSmall,
                            color = mentionLabelColor
                        )
                    }
                    if (index < employeeTracks.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }
}
