package com.rhmvo.office.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rhmvo.office.R
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.OfficeMember
import com.rhmvo.office.model.TaskHelper
import com.rhmvo.office.model.TaskItem
import com.rhmvo.office.util.TimestampUtils
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.TaskTrackHelper
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.ui.components.UserAvatar
import com.rhmvo.office.ui.theme.RhmVoTheme
import com.rhmvo.office.ui.theme.WhatsAppActionGreen
import java.util.Locale
import kotlin.math.abs

private val SheetStarredBg = Color(0xFF2B2412)
private val SheetStarredBorder = Color(0x6CE5C17B)
private val SheetStarGold = Color(0xFFF5C451)
private val SheetDeleteRed = Color(0xFFEF5350)
private val SheetRowBg = Color(0xFF161E21)
private val SheetRowBorder = Color(0xFF253137)
private val TrackInactiveBg = Color(0xFF1D272B)
private val TrackInactiveFg = Color(0xFF8C9BA1)
private val TrackBadgeInactiveBg = Color(0xFF28353B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    currentUser: OfficeMember,
    profiles: Map<String, UserProfile>,
    tasks: List<TaskItem>,
    tracks: List<TaskTrack> = listOf(TaskTrack.defaultTrack()),
    selectedTrackId: String = TaskTrack.DEFAULT_ID,
    hasLoadedSnapshot: Boolean = false,
    isLoading: Boolean,
    errorMessage: String?,
    snackbarMessage: String?,
    notificationsServiceEnabled: Boolean,
    onTasksVisibilityChange: (Boolean) -> Unit,
    onRetry: () -> Unit = {},
    onSelectTrack: (String) -> Unit = {},
    onAddTrack: (String) -> Unit = {},
    onRenameTrack: (trackId: String, newName: String) -> Unit = { _, _ -> },
    onToggleTrackPinned: (String) -> Unit = {},
    onDeleteTrack: (String) -> Unit = {},
    onReorderTracks: (List<TaskTrack>) -> Unit = {},
    onAddTaskToTrack: (trackId: String, text: String, starred: Boolean) -> Unit,
    onCreateAutomationTask: (trackId: String, title: String, description: String, schedule: String) -> Unit = { _, _, _, _ -> },
    onToggleDone: (TaskItem) -> Unit,
    onToggleStarred: (TaskItem) -> Unit,
    onEditTaskText: (taskId: String, newText: String) -> Unit,
    onExecuteTask: (TaskItem) -> Unit = {},
    onDeleteTask: (taskId: String) -> Unit,
    onArchiveTask: (TaskItem) -> Unit = {},
    onArchiveCompletedTasks: (List<TaskItem>) -> Unit = {},
    onOpenArchive: () -> Unit = {},
    onVoiceError: (String) -> Unit = {},
    onReorderTasks: (List<Pair<String, Long>>) -> Unit,
    onSnackbarConsumed: () -> Unit,
    onToggleNotificationsService: () -> Unit,
    onEditProfile: () -> Unit,
    onLogout: () -> Unit,
    isVisible: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestVisibilityCallback by rememberUpdatedState(onTasksVisibilityChange)

    DisposableEffect(lifecycleOwner, isVisible) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> latestVisibilityCallback(isVisible)
                Lifecycle.Event.ON_STOP -> latestVisibilityCallback(false)
                else -> Unit
            }
        }
        val isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        latestVisibilityCallback(isVisible && isStarted)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            latestVisibilityCallback(false)
        }
    }

    RhmVoTheme(darkTheme = true) {
        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(snackbarMessage) {
            if (!snackbarMessage.isNullOrBlank()) {
                snackbarHostState.showSnackbar(
                    message = snackbarMessage,
                    duration = SnackbarDuration.Short
                )
                onSnackbarConsumed()
            }
        }

        var menuExpanded by remember { mutableStateOf(false) }
        var editingTask by remember { mutableStateOf<TaskItem?>(null) }
        var showAddTrackDialog by remember { mutableStateOf(false) }
        var showAutomationDialog by remember { mutableStateOf(false) }
        var renamingTrack by remember { mutableStateOf<TaskTrack?>(null) }

        editingTask?.let { target ->
            EditTaskDialog(
                initialText = target.text,
                onDismiss = { editingTask = null },
                onSave = { updatedText ->
                    onEditTaskText(target.id, updatedText)
                    editingTask = null
                }
            )
        }

        if (showAddTrackDialog) {
            TrackNameDialog(
                title = stringResource(R.string.tasks_add_track_title),
                confirmLabel = stringResource(R.string.tasks_track_add_confirm),
                initialName = "",
                onDismiss = { showAddTrackDialog = false },
                onConfirm = { newName ->
                    onAddTrack(newName)
                    showAddTrackDialog = false
                }
            )
        }

        if (showAutomationDialog) {
            AutomationTaskDialog(
                tracks = tracks,
                initialTrackId = selectedTrackId,
                onDismiss = { showAutomationDialog = false },
                onConfirm = { trackId, title, description, schedule ->
                    onCreateAutomationTask(trackId, title, description, schedule)
                    showAutomationDialog = false
                }
            )
        }

        renamingTrack?.let { targetTrack ->
            TrackNameDialog(
                title = stringResource(R.string.tasks_rename_track_title),
                confirmLabel = stringResource(R.string.tasks_edit_save),
                initialName = targetTrack.name,
                onDismiss = { renamingTrack = null },
                onConfirm = { updatedName ->
                    onRenameTrack(targetTrack.id, updatedName)
                    renamingTrack = null
                }
            )
        }

        val myDisplayName = ProfileCache.resolveDisplayName(currentUser.username, profiles)
        val myPhotoBase64 = ProfileCache.resolvePhotoBase64(currentUser.username, profiles)
        val openCountsByTrack = remember(tasks, tracks) {
            TaskTrackHelper.openTaskCountsByTrack(tasks, tracks)
        }
        val visibleTasks = remember(tasks, selectedTrackId, tracks) {
            TaskTrackHelper.tasksForTrack(tasks, selectedTrackId, tracks)
        }
        val archivedCount = remember(tasks) {
            tasks.count { it.archived }
        }
        val visibleDoneTasks = remember(visibleTasks) {
            visibleTasks.filter { it.done && !it.archived }
        }
        val activeTasks = remember(tasks) { tasks.filter { !it.archived } }
        val remainingCount = remember(activeTasks) { activeTasks.count { !it.done } }
        val sortedTracks = remember(tracks) { TaskTrackHelper.sortTracks(tracks) }
        var expandedTrackIds by remember { mutableStateOf(setOf(selectedTrackId)) }
        val allTracksExpanded = sortedTracks.isNotEmpty() && sortedTracks.all { expandedTrackIds.contains(it.id) }

        var trackDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
        var isListeningSpeech by remember { mutableStateOf(false) }
        var activeVoiceTrackId by remember { mutableStateOf<String?>(null) }
        var pendingVoiceTrackId by remember { mutableStateOf<String?>(null) }
        var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

        val latestTrackDrafts by rememberUpdatedState(trackDrafts)
        val latestOnVoiceError by rememberUpdatedState(onVoiceError)
        val noSpeechMsg = stringResource(R.string.tasks_voice_no_speech)
        val unavailableSpeechMsg = stringResource(R.string.tasks_voice_unavailable)
        val errorSpeechMsg = stringResource(R.string.tasks_voice_error)
        val micPermDeniedMsg = stringResource(R.string.chat_error_mic_permission)

        DisposableEffect(Unit) {
            onDispose {
                runCatching { speechRecognizer?.destroy() }
                speechRecognizer = null
                isListeningSpeech = false
                activeVoiceTrackId = null
            }
        }

        fun startSpeechRecognition(targetTrackId: String, languageTag: String, allowDeviceFallback: Boolean) {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                isListeningSpeech = false
                activeVoiceTrackId = null
                latestOnVoiceError(unavailableSpeechMsg)
                return
            }
            activeVoiceTrackId = targetTrackId
            val started = runCatching {
                speechRecognizer?.destroy()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListeningSpeech = true
                    }

                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        isListeningSpeech = false
                    }

                    override fun onError(error: Int) {
                        val isLangUnsupported = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                        if (isLangUnsupported && allowDeviceFallback) {
                            val fallbackTag = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
                            if (!fallbackTag.equals(languageTag, ignoreCase = true)) {
                                startSpeechRecognition(targetTrackId, fallbackTag, allowDeviceFallback = false)
                                return
                            }
                        }
                        isListeningSpeech = false
                        activeVoiceTrackId = null
                        val message = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> noSpeechMsg
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> micPermDeniedMsg
                            else -> errorSpeechMsg
                        }
                        latestOnVoiceError(message)
                    }

                    override fun onResults(results: Bundle?) {
                        isListeningSpeech = false
                        activeVoiceTrackId = null
                        val spoken = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (spoken.isEmpty()) {
                            latestOnVoiceError(noSpeechMsg)
                            return
                        }
                        val existing = latestTrackDrafts[targetTrackId].orEmpty()
                        val merged = if (existing.isBlank()) {
                            spoken
                        } else {
                            "${existing.trimEnd()} $spoken"
                        }
                        trackDrafts = latestTrackDrafts + (targetTrackId to merged)
                    }

                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                isListeningSpeech = true
                recognizer.startListening(intent)
            }.isSuccess

            if (!started) {
                isListeningSpeech = false
                activeVoiceTrackId = null
                latestOnVoiceError(unavailableSpeechMsg)
            }
        }

        val voiceMicPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            val targetId = pendingVoiceTrackId
            pendingVoiceTrackId = null
            if (granted && targetId != null) {
                startSpeechRecognition(targetId, "ar-EG", allowDeviceFallback = true)
            } else if (!granted) {
                latestOnVoiceError(micPermDeniedMsg)
            }
        }

        fun handleVoiceMicClick(trackId: String) {
            if (isListeningSpeech && activeVoiceTrackId == trackId) {
                runCatching { speechRecognizer?.stopListening() }
                isListeningSpeech = false
                activeVoiceTrackId = null
                return
            }
            if (isListeningSpeech) {
                runCatching { speechRecognizer?.stopListening() }
                isListeningSpeech = false
                activeVoiceTrackId = null
            }
            val hasAudioPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasAudioPermission) {
                startSpeechRecognition(trackId, "ar-EG", allowDeviceFallback = true)
            } else {
                pendingVoiceTrackId = trackId
                voiceMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clipToBounds(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.rhm_logo),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.tasks_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.tasks_summary, remainingCount, activeTasks.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onOpenArchive,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tasks_archive_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (archivedCount > 0) {
                                        Badge(
                                            containerColor = WhatsAppActionGreen,
                                            contentColor = Color.White
                                        ) {
                                            Text(text = archivedCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Archive,
                                    contentDescription = stringResource(R.string.tasks_archive_button_cd),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tasks_top_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.menu_more_cd)
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = stringResource(R.string.menu_profile),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = myDisplayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        UserAvatar(
                                            displayName = myDisplayName,
                                            photoBase64 = myPhotoBase64,
                                            badgeColor = currentUser.badgeColor,
                                            size = 24.dp,
                                            username = currentUser.username,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onEditProfile()
                                    },
                                    modifier = Modifier.testTag("tasks_menu_profile")
                                )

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
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.tasks_archive_completed_menu),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Archive,
                                            contentDescription = null,
                                            tint = WhatsAppActionGreen
                                        )
                                    },
                                    enabled = visibleDoneTasks.isNotEmpty(),
                                    onClick = {
                                        menuExpanded = false
                                        onArchiveCompletedTasks(visibleDoneTasks)
                                    },
                                    modifier = Modifier.testTag("tasks_menu_archive_completed")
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
                                    onClick = { onToggleNotificationsService() }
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
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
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
                                .padding(horizontal = 12.dp, vertical = 4.dp),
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
                                        .testTag("tasks_error_banner")
                                )
                                TextButton(
                                    onClick = onRetry,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("tasks_retry_button")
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
                        isLoading && visibleTasks.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        visibleTasks.isEmpty() && !errorMessage.isNullOrBlank() -> {
                            OfflineTasksState(
                                onRetry = onRetry,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }

                        visibleTasks.isEmpty() && !hasLoadedSnapshot -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        tracks.isEmpty() -> {
                            EmptyTasksState(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }

                        else -> {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                TrackStripsToolbar(
                                    allExpanded = allTracksExpanded,
                                    onToggleAll = {
                                        expandedTrackIds = if (allTracksExpanded) {
                                            emptySet()
                                        } else {
                                            sortedTracks.map { it.id }.toSet()
                                        }
                                    },
                                    onAddTrackClick = { showAddTrackDialog = true },
                                    onAddAutomationClick = { showAutomationDialog = true }
                                )
                                TrackStripsAccordion(
                                    tracks = sortedTracks,
                                    tasks = tasks,
                                    openCountsByTrack = openCountsByTrack,
                                    expandedTrackIds = expandedTrackIds,
                                    trackDrafts = trackDrafts,
                                    activeVoiceTrackId = if (isListeningSpeech) activeVoiceTrackId else null,
                                    onToggleExpanded = { trackId ->
                                        expandedTrackIds = if (expandedTrackIds.contains(trackId)) {
                                            expandedTrackIds - trackId
                                        } else {
                                            expandedTrackIds + trackId
                                        }
                                        onSelectTrack(trackId)
                                    },
                                    onExpandTrack = { trackId ->
                                        expandedTrackIds = expandedTrackIds + trackId
                                        onSelectTrack(trackId)
                                    },
                                    onTrackDraftChange = { trackId, draft ->
                                        trackDrafts = trackDrafts + (trackId to draft)
                                    },
                                    onVoiceMicClick = { trackId -> handleVoiceMicClick(trackId) },
                                    onAddTaskToTrack = { trackId, text, starred ->
                                        onAddTaskToTrack(trackId, text, starred)
                                        trackDrafts = trackDrafts - trackId
                                    },
                                    onTogglePinTrack = onToggleTrackPinned,
                                    onRenameTrackClick = { renamingTrack = it },
                                    onDeleteTrackClick = { onDeleteTrack(it.id) },
                                    onExecuteClick = onExecuteTask,
                                    onToggleDone = onToggleDone,
                                    onToggleStarred = onToggleStarred,
                                    onEditClick = { editingTask = it },
                                    onDeleteClick = { onDeleteTask(it.id) },
                                    onArchiveClick = onArchiveTask,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draft by remember(initialName) { mutableStateOf(initialName) }
    val canSave = draft.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.tasks_track_name_hint),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canSave) onConfirm(draft)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("track_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (canSave) onConfirm(draft) },
                enabled = canSave,
                modifier = Modifier.testTag("save_track_name_button")
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_track_name_button")
            ) {
                Text(text = stringResource(R.string.tasks_edit_cancel))
            }
        }
    )
}



@Composable
private fun TasksReorderableList(
    tasks: List<TaskItem>,
    onToggleDone: (TaskItem) -> Unit,
    onToggleStarred: (TaskItem) -> Unit,
    onEditClick: (TaskItem) -> Unit,
    onDeleteClick: (TaskItem) -> Unit,
    onArchiveClick: (TaskItem) -> Unit,
    onExecuteClick: (TaskItem) -> Unit,
    onReorderCommit: (List<Pair<String, Long>>) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var localTasks by remember { mutableStateOf(tasks) }
    var draggingTaskId by remember { mutableStateOf<String?>(null) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(tasks, draggingTaskId) {
        if (draggingTaskId == null) {
            localTasks = tasks
        }
    }

    val latestLocalTasks by rememberUpdatedState(localTasks)
    val latestTasksFromServer by rememberUpdatedState(tasks)
    val latestOnReorderCommit by rememberUpdatedState(onReorderCommit)

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("tasks_list"),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = localTasks,
            key = { it.id }
        ) { task ->
            val isDragging = draggingTaskId == task.id
            val dragModifier = Modifier
                .zIndex(if (isDragging) 1f else 0f)
                .graphicsLayer {
                    translationY = if (isDragging) dragDeltaY else 0f
                    scaleX = if (isDragging) 1.015f else 1f
                    scaleY = if (isDragging) 1.015f else 1f
                }

            TaskRowCard(
                task = task,
                isDragging = isDragging,
                onToggleDone = { onToggleDone(task) },
                onToggleStarred = { onToggleStarred(task) },
                onEditClick = { onEditClick(task) },
                onExecuteClick = { onExecuteClick(task) },
                onDeleteClick = { onDeleteClick(task) },
                onArchiveClick = { onArchiveClick(task) },
                dragHandleModifier = Modifier.pointerInput(task.id) {
                    detectDragGestures(
                        onDragStart = {
                            draggingTaskId = task.id
                            dragDeltaY = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragDeltaY += dragAmount.y
                            val currentList = latestLocalTasks
                            val currentIndex = currentList.indexOfFirst { it.id == task.id }
                            if (currentIndex < 0) return@detectDragGestures
                            val visibleItems = listState.layoutInfo.visibleItemsInfo
                            val draggedInfo = visibleItems.firstOrNull { it.key == task.id }
                                ?: return@detectDragGestures
                            val draggedCenter = draggedInfo.offset + dragDeltaY + draggedInfo.size / 2f

                            val targetIndex = when {
                                dragDeltaY > 0f && currentIndex + 1 < currentList.size -> currentIndex + 1
                                dragDeltaY < 0f && currentIndex - 1 >= 0 -> currentIndex - 1
                                else -> -1
                            }
                            if (targetIndex < 0) return@detectDragGestures
                            if (!TaskHelper.canSwapInSameGroup(currentList[currentIndex], currentList[targetIndex])) {
                                return@detectDragGestures
                            }
                            val targetItem = currentList[targetIndex]
                            val targetInfo = visibleItems.firstOrNull { it.key == targetItem.id }
                                ?: return@detectDragGestures
                            val targetCenter = targetInfo.offset + targetInfo.size / 2f

                            val shouldSwap = if (targetIndex > currentIndex) {
                                draggedCenter > targetCenter
                            } else {
                                draggedCenter < targetCenter
                            }
                            if (shouldSwap) {
                                val mutable = currentList.toMutableList()
                                val moved = mutable.removeAt(currentIndex)
                                mutable.add(targetIndex, moved)
                                localTasks = mutable
                                dragDeltaY += (draggedInfo.offset - targetInfo.offset).toFloat()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val currentList = latestLocalTasks
                            val updates = TaskHelper.computeOrderUpdatesForGroupMove(currentList, task.id)
                            draggingTaskId = null
                            dragDeltaY = 0f
                            if (updates.isNotEmpty()) {
                                latestOnReorderCommit(updates)
                            } else {
                                localTasks = latestTasksFromServer
                            }
                        },
                        onDragCancel = {
                            draggingTaskId = null
                            dragDeltaY = 0f
                            localTasks = latestTasksFromServer
                        }
                    )
                },
                modifier = dragModifier
            )
        }
    }
}

@Composable
private fun TaskRowCard(
    task: TaskItem,
    isDragging: Boolean,
    onToggleDone: () -> Unit,
    onToggleStarred: () -> Unit,
    onEditClick: () -> Unit,
    onExecuteClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onArchiveClick: () -> Unit,
    dragHandleModifier: Modifier,
    showDragHandle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isDragging -> MaterialTheme.colorScheme.surfaceVariant
        task.starred -> SheetStarredBg
        else -> SheetRowBg
    }
    val borderColor = when {
        isDragging -> MaterialTheme.colorScheme.primary
        task.starred -> SheetStarredBorder
        else -> SheetRowBorder
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (isDragging) 6.dp else if (task.starred) 2.dp else 0.dp,
        shadowElevation = if (isDragging) 8.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_row_${task.id}")
    ) {
        // RTL Row: first child is far right, last child is far left
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Far right: drag handle
            if (showDragHandle) {
                Box(
                    modifier = dragHandleModifier
                        .size(width = 30.dp, height = 48.dp)
                        .testTag("task_drag_handle_" + task.id),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.tasks_drag_handle_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Checkbox
            Checkbox(
                checked = task.done,
                onCheckedChange = { onToggleDone() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("task_checkbox_${task.id}")
            )

            // Task text + optional archive pill when done
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Text(
                    text = task.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .alpha(if (task.done) 0.45f else 1f)
                        .testTag("task_text_${task.id}")
                )

                if (task.isAutomation) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "أتمتة",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (task.schedule.isNotBlank()) {
                            Text(
                                text = task.schedule,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("task_schedule_${task.id}")
                            )
                        }
                    }
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("task_description_${task.id}")
                        )
                    }
                }

                if (task.executionStatus.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    ExecutionStatusLine(task = task)
                }

                if (task.done) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = WhatsAppActionGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, WhatsAppActionGreen.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onArchiveClick)
                            .testTag("task_archive_${task.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Archive,
                                contentDescription = null,
                                tint = WhatsAppActionGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.tasks_archive_action),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WhatsAppActionGreen
                            )
                        }
                    }
                }
            }

            // Star toggle
            IconButton(
                onClick = onToggleStarred,
                modifier = Modifier
                    .size(40.dp, 48.dp)
                    .testTag("task_star_${task.id}")
            ) {
                Icon(
                    imageVector = if (task.starred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = stringResource(R.string.tasks_star_toggle_cd),
                    tint = if (task.starred) SheetStarGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Edit pencil icon
            IconButton(
                onClick = onEditClick,
                modifier = Modifier
                    .size(40.dp, 48.dp)
                    .testTag("task_edit_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.tasks_edit_cd),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }

            // «تنفيذ»: asks the assistant to run this task or automation now
            IconButton(
                onClick = onExecuteClick,
                modifier = Modifier
                    .size(40.dp, 48.dp)
                    .testTag("task_execute_" + task.id)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "تنفيذ",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Far left: delete red trash icon (no confirmation)
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(40.dp, 48.dp)
                    .testTag("task_delete_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.tasks_delete_cd),
                    tint = SheetDeleteRed,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * What happened to a task the assistant was asked to run: the state as a small chip, the time it
 * was asked for or finished, and the result text the assistant wrote back.
 */
@Composable
private fun ExecutionStatusLine(task: TaskItem) {
    val status = task.executionStatus.trim().lowercase()
    val label = when (status) {
        "pending" -> "قيد التنفيذ"
        "running", "in_progress", "started" -> "بيتنفذ"
        "done", "completed", "success", "succeeded" -> "تم التنفيذ"
        "failed", "error" -> "فشل التنفيذ"
        else -> task.executionStatus.trim()
    }
    val color = when (status) {
        "pending", "running", "in_progress", "started" -> MaterialTheme.colorScheme.secondary
        "done", "completed", "success", "succeeded" -> WhatsAppActionGreen
        "failed", "error" -> SheetDeleteRed
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val stampMillis = if (task.executionCompletedAtMillis > 0L) {
        task.executionCompletedAtMillis
    } else {
        task.executionRequestedAtMillis
    }
    val stamp = if (stampMillis > 0L) TimestampUtils.formatLocalTime(stampMillis) else ""

    Column(modifier = Modifier.testTag("task_execution_" + task.id)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = color.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            if (stamp.isNotEmpty()) {
                Text(
                    text = stamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (task.executionResult.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = task.executionResult,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("task_execution_result_" + task.id)
            )
        }
    }
}

@Composable
private fun EditTaskDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    val canSave = draft.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.tasks_edit_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = false,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_task_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { if (canSave) onSave(draft) },
                enabled = canSave,
                modifier = Modifier.testTag("save_edit_task_button")
            ) {
                Text(text = stringResource(R.string.tasks_edit_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_edit_task_button")
            ) {
                Text(text = stringResource(R.string.tasks_edit_cancel))
            }
        }
    )
}

@Composable
private fun EmptyTasksState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.tasks_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.tasks_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OfflineTasksState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(32.dp)
            .testTag("tasks_offline_state"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.tasks_offline_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.tasks_offline_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("tasks_offline_retry_button")
            ) {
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

@Composable
private fun AutomationTaskDialog(
    tracks: List<TaskTrack>,
    initialTrackId: String,
    onDismiss: () -> Unit,
    onConfirm: (trackId: String, title: String, description: String, schedule: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("يومي") }
    var timeText by remember { mutableStateOf("") }
    var trackId by remember { mutableStateOf(initialTrackId) }
    val canSubmit = title.isNotBlank() && description.isNotBlank()
    val schedule = buildString {
        append(frequency)
        val time = timeText.trim()
        if (time.isNotEmpty()) {
            append(" · ")
            append(time)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "أتمتة جديدة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الأتمتة") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = SheetRowBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_task_title")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("الوصف: إيه اللي بتعمله وإمتى") },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = SheetRowBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_task_description")
                )
                Text(
                    text = "التكرار",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("يومي", "أسبوعي", "شهري").forEach { option ->
                        val selected = frequency == option
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else SheetRowBorder
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { frequency = option }
                                .testTag("automation_frequency_" + option)
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it },
                    label = { Text("الوقت (اختياري، مثال 09:00)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = SheetRowBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_task_time")
                )
                if (tracks.isNotEmpty()) {
                    Text(
                        text = "القائمة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "no_track") {
                            val noneSelected = trackId.isBlank()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (noneSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (noneSelected) MaterialTheme.colorScheme.primary else SheetRowBorder
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { trackId = "" }
                                    .testTag("automation_track_none")
                            ) {
                                Text(
                                    text = "لا شيء",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (noneSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (noneSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        items(tracks, key = { it.id }) { track ->
                            val selected = trackId == track.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else SheetRowBorder
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { trackId = track.id }
                            ) {
                                Text(
                                    text = track.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "الطلب بيتسجل على المهمة، والمساعد ينفذها ويكتب النتيجة هنا.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trackId, title.trim(), description.trim(), schedule) },
                enabled = canSubmit,
                modifier = Modifier.testTag("automation_task_save")
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun TrackStripsToolbar(
    allExpanded: Boolean,
    onToggleAll: () -> Unit,
    onAddTrackClick: () -> Unit,
    onAddAutomationClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleAll)
                .testTag("tracks_show_all_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (allExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(
                        if (allExpanded) R.string.tasks_tracks_collapse_all else R.string.tasks_tracks_show_all
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(
            onClick = onAddAutomationClick,
            modifier = Modifier.testTag("tracks_add_automation_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "أتمتة جديدة",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(
            onClick = onAddTrackClick,
            modifier = Modifier.testTag("tracks_add_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.tasks_add_track_cd),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun TrackStripsAccordion(
    tracks: List<TaskTrack>,
    tasks: List<TaskItem>,
    openCountsByTrack: Map<String, Int>,
    expandedTrackIds: Set<String>,
    trackDrafts: Map<String, String>,
    activeVoiceTrackId: String?,
    onToggleExpanded: (String) -> Unit,
    onExpandTrack: (String) -> Unit,
    onTrackDraftChange: (String, String) -> Unit,
    onVoiceMicClick: (String) -> Unit,
    onAddTaskToTrack: (trackId: String, text: String, starred: Boolean) -> Unit,
    onTogglePinTrack: (String) -> Unit,
    onRenameTrackClick: (TaskTrack) -> Unit,
    onDeleteTrackClick: (TaskTrack) -> Unit,
    onToggleDone: (TaskItem) -> Unit,
    onToggleStarred: (TaskItem) -> Unit,
    onEditClick: (TaskItem) -> Unit,
    onExecuteClick: (TaskItem) -> Unit,
    onDeleteClick: (TaskItem) -> Unit,
    onArchiveClick: (TaskItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val tasksByTrack = remember(tasks, tracks) {
        tracks.associate { track ->
            track.id to TaskTrackHelper.tasksForTrack(tasks, track.id, tracks)
        }
    }
    LazyColumn(
        modifier = modifier.testTag("tracks_strips_list"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(tracks, key = { it.id }) { track ->
            TrackStripCard(
                track = track,
                openCount = openCountsByTrack[track.id] ?: 0,
                expanded = expandedTrackIds.contains(track.id),
                tasks = tasksByTrack[track.id].orEmpty(),
                draftText = trackDrafts[track.id].orEmpty(),
                isListeningSpeech = activeVoiceTrackId == track.id,
                onToggleExpanded = { onToggleExpanded(track.id) },
                onExpandTrack = { onExpandTrack(track.id) },
                onDraftChange = { onTrackDraftChange(track.id, it) },
                onVoiceMicClick = { onVoiceMicClick(track.id) },
                onAddTask = { text, starred -> onAddTaskToTrack(track.id, text, starred) },
                onTogglePinTrack = onTogglePinTrack,
                onRenameTrackClick = onRenameTrackClick,
                onDeleteTrackClick = onDeleteTrackClick,
                onToggleDone = onToggleDone,
                onToggleStarred = onToggleStarred,
                onEditClick = onEditClick,
                onExecuteClick = onExecuteClick,
                onDeleteClick = onDeleteClick,
                onArchiveClick = onArchiveClick
            )
        }
    }
}

@Composable
private fun TrackStripCard(
    track: TaskTrack,
    openCount: Int,
    expanded: Boolean,
    tasks: List<TaskItem>,
    draftText: String,
    isListeningSpeech: Boolean,
    onToggleExpanded: () -> Unit,
    onExpandTrack: () -> Unit,
    onDraftChange: (String) -> Unit,
    onVoiceMicClick: () -> Unit,
    onAddTask: (text: String, starred: Boolean) -> Unit,
    onTogglePinTrack: (String) -> Unit,
    onRenameTrackClick: (TaskTrack) -> Unit,
    onDeleteTrackClick: (TaskTrack) -> Unit,
    onToggleDone: (TaskItem) -> Unit,
    onToggleStarred: (TaskItem) -> Unit,
    onEditClick: (TaskItem) -> Unit,
    onExecuteClick: (TaskItem) -> Unit,
    onDeleteClick: (TaskItem) -> Unit,
    onArchiveClick: (TaskItem) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var composerVisibleWhenExpanded by remember(track.id) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (expanded) SheetRowBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else SheetRowBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("track_strip_" + track.id)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                    .testTag("track_strip_header_" + track.id),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(
                        if (expanded) R.string.tasks_track_collapse_cd else R.string.tasks_track_expand_cd
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (track.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.tasks_track_pinned_cd),
                        tint = WhatsAppActionGreen,
                        modifier = Modifier
                            .size(14.dp)
                            .rotate(45f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (openCount > 0) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = openCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (openCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = {
                        composerVisibleWhenExpanded = true
                        if (!expanded) {
                            onExpandTrack()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("track_strip_quick_add_" + track.id)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.tasks_track_add_task_cd),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.tasks_track_menu_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (track.pinned) R.string.tasks_track_unpin else R.string.tasks_track_pin
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (track.pinned) {
                                        Icons.Outlined.PushPin
                                    } else {
                                        Icons.Rounded.PushPin
                                    },
                                    contentDescription = null,
                                    tint = WhatsAppActionGreen
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePinTrack(track.id)
                            },
                            modifier = Modifier.testTag("track_strip_pin_" + track.id)
                        )
                        if (!track.isDefault) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.tasks_track_rename),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onRenameTrackClick(track)
                                },
                                modifier = Modifier.testTag("track_strip_rename_" + track.id)
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.tasks_track_delete),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteTrackClick(track)
                                },
                                modifier = Modifier.testTag("track_strip_delete_" + track.id)
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InlineTrackTaskComposer(
                        track = track,
                        draftText = draftText,
                        isListeningSpeech = isListeningSpeech,
                        requestInitialFocus = composerVisibleWhenExpanded,
                        onFocusHandled = { composerVisibleWhenExpanded = false },
                        onDraftChange = onDraftChange,
                        onVoiceMicClick = onVoiceMicClick,
                        onAddTask = onAddTask
                    )
                    if (tasks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.tasks_track_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("track_strip_empty_" + track.id)
                        )
                    } else {
                        tasks.forEach { task ->
                            TaskRowCard(
                                task = task,
                                isDragging = false,
                                onToggleDone = { onToggleDone(task) },
                                onToggleStarred = { onToggleStarred(task) },
                                onEditClick = { onEditClick(task) },
                                onExecuteClick = { onExecuteClick(task) },
                                onDeleteClick = { onDeleteClick(task) },
                                onArchiveClick = { onArchiveClick(task) },
                                dragHandleModifier = Modifier,
                                showDragHandle = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineTrackTaskComposer(
    track: TaskTrack,
    draftText: String,
    isListeningSpeech: Boolean,
    requestInitialFocus: Boolean,
    onFocusHandled: () -> Unit,
    onDraftChange: (String) -> Unit,
    onVoiceMicClick: () -> Unit,
    onAddTask: (text: String, starred: Boolean) -> Unit
) {
    var isStarred by remember(track.id) { mutableStateOf(false) }
    val focusRequester = remember(track.id) { FocusRequester() }
    val canSubmit = draftText.isNotBlank()

    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) {
            runCatching { focusRequester.requestFocus() }
            onFocusHandled()
        }
    }

    fun submit() {
        val trimmed = draftText.trim()
        if (trimmed.isEmpty()) return
        onAddTask(trimmed, isStarred)
        isStarred = false
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = draftText,
            onValueChange = onDraftChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.tasks_track_add_task_hint, track.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = onVoiceMicClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("track_voice_mic_" + track.id)
                ) {
                    Icon(
                        imageVector = if (isListeningSpeech) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        contentDescription = stringResource(
                            if (isListeningSpeech) R.string.tasks_voice_listening_cd
                            else R.string.tasks_voice_mic_cd
                        ),
                        tint = if (isListeningSpeech) WhatsAppActionGreen
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = SheetRowBorder,
                focusedContainerColor = MaterialTheme.colorScheme.background,
                unfocusedContainerColor = MaterialTheme.colorScheme.background
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (canSubmit) submit() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .testTag("track_task_input_" + track.id)
        )

        IconButton(
            onClick = { isStarred = !isStarred },
            modifier = Modifier
                .size(44.dp)
                .testTag("track_star_toggle_" + track.id)
        ) {
            Icon(
                imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = stringResource(R.string.tasks_star_toggle_cd),
                tint = if (isStarred) SheetStarGold else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FilledIconButton(
            onClick = { submit() },
            enabled = canSubmit,
            shape = RoundedCornerShape(12.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier
                .size(44.dp)
                .testTag("track_add_task_button_" + track.id)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.tasks_add_cd)
            )
        }
    }
}



