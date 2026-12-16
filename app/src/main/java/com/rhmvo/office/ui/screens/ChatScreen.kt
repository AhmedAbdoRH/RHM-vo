package com.rhmvo.office.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rhmvo.office.R
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.OfficeMember
import com.rhmvo.office.model.ReactionType
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.notifications.AppVisibilityTracker
import com.rhmvo.office.notifications.NotificationHelper
import com.rhmvo.office.ui.theme.WhatsAppActionGreen
import com.rhmvo.office.ui.theme.WhatsAppTopBarDark
import com.rhmvo.office.ui.theme.WhatsAppTopBarLight
import com.rhmvo.office.util.TimestampUtils
import com.rhmvo.office.util.VoicePlayerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface ChatTimelineItem {
    val key: String

    data class DayHeader(
        val dayKey: Long,
        val label: String
    ) : ChatTimelineItem {
        override val key: String = "day_$dayKey"
    }

    data class MessageItem(
        val message: ChatMessage,
        val isSameSenderAsPrev: Boolean,
        val isSameSenderAsNext: Boolean
    ) : ChatTimelineItem {
        override val key: String = message.id
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    currentUser: OfficeMember,
    profiles: Map<String, UserProfile>,
    messages: List<ChatMessage>,
    tracks: List<TaskTrack> = emptyList(),
    targetEmployeeTrack: TaskTrack? = null,
    hasLoadedSnapshot: Boolean = false,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit = {},
    draftMessage: String,
    replyingTo: ChatMessage?,
    pendingImageBitmap: Bitmap?,
    isProcessingImage: Boolean,
    isRecordingVoice: Boolean,
    recordingElapsedSec: Int,
    isSending: Boolean,
    chatMode: String = ChatMessageMode.AI,
    notificationsServiceEnabled: Boolean,
    onToggleChatMode: () -> Unit = {},
    onSelectTargetEmployee: (TaskTrack?) -> Unit = {},
    onClearTargetEmployee: () -> Unit = {},
    onDraftChange: (String) -> Unit,
    onStartReply: (ChatMessage) -> Unit,
    onClearReply: () -> Unit,
    onToggleReaction: (String, ReactionType) -> Unit,
    onImagePicked: (Uri) -> Unit,
    onImagePickCancelled: () -> Unit = {},
    onImagePickFailed: () -> Unit = {},
    onClearPendingImage: () -> Unit,
    onSend: () -> Unit,
    onStartVoiceRecording: () -> Unit,
    onStopAndSendVoiceRecording: () -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onAudioPlaybackError: () -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit = {},
    onToggleNotificationsService: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onLogout: () -> Unit,
    onLoadMedia: (String) -> Unit = {},
    onLoadOlderMessages: () -> Unit = {},
    hasBottomNavBar: Boolean = false,
    onFullscreenViewerChange: (Boolean) -> Unit = {},
    isTabActive: Boolean = true,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val voicePlayer = remember(context, coroutineScope) {
        VoicePlayerManager(context, coroutineScope)
    }
    val playbackState by voicePlayer.playbackState.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, isTabActive) {
        val isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val chatForeground = isTabActive && isResumed
        AppVisibilityTracker.isChatForeground = chatForeground
        if (chatForeground) {
            NotificationHelper.clearGroupChatNotifications(context)
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    AppVisibilityTracker.isChatForeground = isTabActive
                    if (isTabActive) {
                        NotificationHelper.clearGroupChatNotifications(context)
                    }
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> AppVisibilityTracker.isChatForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            AppVisibilityTracker.isChatForeground = false
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isTabActive) {
                voicePlayer.stop()
            }
        }
    }

    var fullscreenImagePayload by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(fullscreenImagePayload) {
        onFullscreenViewerChange(fullscreenImagePayload != null)
    }
    DisposableEffect(Unit) {
        onDispose {
            onFullscreenViewerChange(false)
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }
    var actionMenuMessageId by remember { mutableStateOf<String?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }

    var isAwaitingPhotoPicker by rememberSaveable { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        try {
            if (uri != null) {
                onImagePicked(uri)
            } else {
                onImagePickCancelled()
            }
        } finally {
            isAwaitingPhotoPicker = false
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceRecording()
        } else {
            onMicPermissionDenied()
        }
    }

    val todayLabel = stringResource(R.string.chat_day_today)
    val yesterdayLabel = stringResource(R.string.chat_day_yesterday)

    val messagesById = remember(messages) {
        messages.associateBy { it.id }
    }

    val (timelineItems, messageIndexById, resolvedTrackByMsgId) = remember(messages, tracks, todayLabel, yesterdayLabel) {
        val items = ArrayList<ChatTimelineItem>(messages.size + 8)
        val indexMap = HashMap<String, Int>(messages.size)
        val trackMap = HashMap<String, String?>(messages.size)
        messages.forEachIndexed { idx, msg ->
            val quotedMsg = msg.replyToId?.let { messagesById[it] }
            val resolved = EmployeePersonaHelper.resolveTrackNameWithContext(
                message = msg,
                quotedMessage = quotedMsg,
                precedingMessages = messages.subList(0, idx),
                tracks = tracks
            ) ?: if (msg.sender.equals(OfficeDirectory.ASSISTANT_USERNAME, ignoreCase = true) && quotedMsg != null) {
                trackMap[quotedMsg.id]
            } else {
                null
            }
            trackMap[msg.id] = resolved
        }

        var lastDayKey = -1L
        messages.forEachIndexed { idx, msg ->
            val msgDayKey = TimestampUtils.dayKey(msg.createdAtMillis)
            val prevMsg = messages.getOrNull(idx - 1)
            val nextMsg = messages.getOrNull(idx + 1)

            if (msgDayKey > 0L && msgDayKey != lastDayKey) {
                val label = TimestampUtils.formatArabicDayLabel(
                    millis = msg.createdAtMillis,
                    todayLabel = todayLabel,
                    yesterdayLabel = yesterdayLabel
                )
                if (label.isNotBlank()) {
                    items.add(ChatTimelineItem.DayHeader(dayKey = msgDayKey, label = label))
                }
                lastDayKey = msgDayKey
            }

            val prevDayKey = prevMsg?.let { TimestampUtils.dayKey(it.createdAtMillis) } ?: -1L
            val nextDayKey = nextMsg?.let { TimestampUtils.dayKey(it.createdAtMillis) } ?: -1L
            val currentGroupingKey = EmployeePersonaHelper.resolveSenderGroupingKey(
                message = msg,
                tracks = tracks,
                resolvedTrackOverride = trackMap[msg.id]
            )
            val prevGroupingKey = prevMsg?.let {
                EmployeePersonaHelper.resolveSenderGroupingKey(
                    message = it,
                    tracks = tracks,
                    resolvedTrackOverride = trackMap[it.id]
                )
            }
            val nextGroupingKey = nextMsg?.let {
                EmployeePersonaHelper.resolveSenderGroupingKey(
                    message = it,
                    tracks = tracks,
                    resolvedTrackOverride = trackMap[it.id]
                )
            }
            val sameSenderPrev = prevMsg != null && prevGroupingKey == currentGroupingKey && prevDayKey == msgDayKey
            val sameSenderNext = nextMsg != null && nextGroupingKey == currentGroupingKey && nextDayKey == msgDayKey

            indexMap[msg.id] = items.size
            items.add(
                ChatTimelineItem.MessageItem(
                    message = msg,
                    isSameSenderAsPrev = sameSenderPrev,
                    isSameSenderAsNext = sameSenderNext
                )
            )
        }

        Triple(items, indexMap, trackMap)
    }

    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) true
            else {
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (total - 3).coerceAtLeast(0)
            }
        }
    }

    // rememberSaveable: rotation must not re-trigger the initial scroll or the older-page query.
    var hasInitialScrolled by rememberSaveable { mutableStateOf(false) }
    val newestMessageId = messages.lastOrNull()?.id
    LaunchedEffect(timelineItems.size, newestMessageId) {
        if (timelineItems.isEmpty()) return@LaunchedEffect
        val targetIndex = timelineItems.lastIndex
        if (!hasInitialScrolled) {
            listState.scrollToItem(targetIndex)
            hasInitialScrolled = true
        } else if (isNearBottom || messages.lastOrNull()?.sender == currentUser.username) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val isAtTop by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) {
                false
            } else {
                (info.visibleItemsInfo.firstOrNull()?.index ?: 0) <= 2
            }
        }
    }
    LaunchedEffect(isAtTop, hasInitialScrolled, timelineItems.size) {
        if (hasInitialScrolled && isAtTop) {
            onLoadOlderMessages()
        }
    }

    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1600L)
            highlightedMessageId = null
        }
    }

    fullscreenImagePayload?.let { payload ->
        FullscreenImageDialog(
            imagePayload = payload,
            onDismiss = { fullscreenImagePayload = null }
        )
    }

    val activeActionMessage = remember(actionMenuMessageId, messages) {
        actionMenuMessageId?.let { targetId ->
            messages.firstOrNull { it.id == targetId }
        }
    }
    if (activeActionMessage != null) {
        MessageActionDialog(
            message = activeActionMessage,
            currentUsername = currentUser.username,
            onToggleReaction = { type ->
                onToggleReaction(activeActionMessage.id, type)
                actionMenuMessageId = null
            },
            onReply = {
                onStartReply(activeActionMessage)
                actionMenuMessageId = null
            },
            onDismiss = { actionMenuMessageId = null }
        )
    }

    val dark = isSystemInDarkTheme()
    val topBarColor = if (dark) WhatsAppTopBarDark else WhatsAppTopBarLight
    val groupMembersSubtitle = remember(profiles) {
        OfficeDirectory.members.joinToString("، ") { member ->
            ProfileCache.resolveDisplayName(member.username, profiles)
        }
    }

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        ChatWallpaperBackground()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.rhm_logo),
                                contentDescription = OfficeDirectory.GROUP_ROOM_TITLE,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = OfficeDirectory.GROUP_ROOM_TITLE,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = groupMembersSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.86f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.menu_more_cd),
                                    tint = Color.White
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.menu_edit_profile),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onEditProfile()
                                    },
                                    modifier = Modifier.testTag("edit_profile_menu_item")
                                )

                                HorizontalDivider()

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.menu_settings),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.testTag("settings_menu_item")
                                )

                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.menu_notifications_title),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = stringResource(
                                                        if (notificationsServiceEnabled) {
                                                            R.string.menu_notifications_on_sub
                                                        } else {
                                                            R.string.menu_notifications_off_sub
                                                        }
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = notificationsServiceEnabled,
                                                onCheckedChange = null
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (notificationsServiceEnabled) {
                                                Icons.Rounded.NotificationsActive
                                            } else {
                                                Icons.Rounded.NotificationsOff
                                            },
                                            contentDescription = null,
                                            tint = if (notificationsServiceEnabled) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    },
                                    onClick = {
                                        onToggleNotificationsService()
                                    },
                                    modifier = Modifier.testTag("toggle_notifications_menu_item")
                                )

                                HorizontalDivider()

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.menu_logout),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onLogout()
                                    },
                                    modifier = Modifier.testTag("logout_button")
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = topBarColor,
                        titleContentColor = Color.White,
                        actionIconContentColor = Color.White
                    )
                )
        },
        bottomBar = {
            MessageInputBar(
                draftMessage = draftMessage,
                replyingTo = replyingTo,
                replyingToResolvedTrack = replyingTo?.let { resolvedTrackByMsgId[it.id] },
                profiles = profiles,
                tracks = tracks,
                targetEmployeeTrack = targetEmployeeTrack,
                pendingImageBitmap = pendingImageBitmap,
                isProcessingImage = isProcessingImage || isAwaitingPhotoPicker,
                isRecordingVoice = isRecordingVoice,
                recordingElapsedSec = recordingElapsedSec,
                isSending = isSending,
                chatMode = chatMode,
                onToggleChatMode = onToggleChatMode,
                onSelectTargetEmployee = onSelectTargetEmployee,
                onClearTargetEmployee = onClearTargetEmployee,
                onDraftChange = onDraftChange,
                onClearReply = onClearReply,
                onAttachImageClick = {
                    isAwaitingPhotoPicker = true
                    runCatching {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }.onFailure {
                        isAwaitingPhotoPicker = false
                        onImagePickFailed()
                    }
                },
                onClearPendingImage = onClearPendingImage,
                onSend = onSend,
                onMicPressDown = {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        onStartVoiceRecording()
                        true
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        false
                    }
                },
                onMicHoldRelease = { if (!com.rhmvo.office.util.VoiceRecordingSignals.draftReady.value) onStopAndSendVoiceRecording() },
                onStopAndSendVoice = onStopAndSendVoiceRecording,
                onCancelVoice = onCancelVoiceRecording,
                hasBottomNavBar = hasBottomNavBar
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_error_banner")
                            )
                            TextButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_retry_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_retry),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                when {
                    isLoading && messages.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    messages.isEmpty() && !errorMessage.isNullOrBlank() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (dark) Color(0xFF182229).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.92f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.chat_offline_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(onClick = onRetry) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = stringResource(R.string.action_retry))
                                    }
                                }
                            }
                        }
                    }

                    messages.isEmpty() && !hasLoadedSnapshot -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    messages.isEmpty() -> {
                        EmptyChatState(modifier = Modifier.fillMaxSize())
                    }

                    else -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("messages_list"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(
                                    items = timelineItems,
                                    key = { it.key }
                                ) { item ->
                                    when (item) {
                                        is ChatTimelineItem.DayHeader -> {
                                            DaySeparatorChip(
                                                label = item.label,
                                                dayKey = item.dayKey
                                            )
                                        }

                                        is ChatTimelineItem.MessageItem -> {
                                            val msg = item.message
                                            val isMine = msg.sender == currentUser.username
                                            val quotedMessage = msg.replyToId?.let { messagesById[it] }
                                            MessageBubbleRow(
                                                message = msg,
                                                isMine = isMine,
                                                isSameSenderAsPrev = item.isSameSenderAsPrev,
                                                isSameSenderAsNext = item.isSameSenderAsNext,
                                                currentUsername = currentUser.username,
                                                isHighlighted = highlightedMessageId == msg.id,
                                                profiles = profiles,
                                                tracks = tracks,
                                                resolvedEmployeeTrack = resolvedTrackByMsgId[msg.id],
                                                quotedMessage = quotedMessage,
                                                quotedResolvedTrack = quotedMessage?.let { resolvedTrackByMsgId[it.id] },
                                                playbackState = playbackState,
                                                onLongPress = { actionMenuMessageId = msg.id },
                                                onSwipeReply = { onStartReply(msg) },
                                                onQuoteClick = { targetId ->
                                                    val targetIndex = messageIndexById[targetId]
                                                    if (targetIndex != null) {
                                                        coroutineScope.launch {
                                                            listState.animateScrollToItem(targetIndex)
                                                            highlightedMessageId = targetId
                                                        }
                                                    }
                                                },
                                                onReactionChipClick = { type ->
                                                    onToggleReaction(msg.id, type)
                                                },
                                                onImageClick = { payload ->
                                                    fullscreenImagePayload = payload
                                                },
                                                onVoiceToggle = {
                                                    val audio = msg.audioBase64 ?: return@MessageBubbleRow
                                                    voicePlayer.togglePlayPause(
                                                        messageId = msg.id,
                                                        audioBase64 = audio,
                                                        fallbackDurationSec = msg.audioDurationSec ?: 1,
                                                        onError = onAudioPlaybackError
                                                    )
                                                },
                                                onLoadMedia = onLoadMedia
                                            )
                                        }
                                    }
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !isNearBottom && timelineItems.size > 2,
                                enter = fadeIn() + scaleIn(),
                                exit = fadeOut() + scaleOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(14.dp)
                            ) {
                                SmallFloatingActionButton(
                                    onClick = {
                                        if (timelineItems.isNotEmpty()) {
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(timelineItems.lastIndex)
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    containerColor = if (dark) Color(0xFF1F2C34) else Color.White,
                                    contentColor = WhatsAppActionGreen,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("scroll_to_bottom_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.chat_scroll_bottom_cd)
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
}

@Composable
private fun EmptyChatState(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    Box(
        modifier = modifier.padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (dark) Color(0xFF182229).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.92f),
            shadowElevation = 2.dp,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(WhatsAppActionGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = WhatsAppActionGreen,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.chat_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.chat_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

