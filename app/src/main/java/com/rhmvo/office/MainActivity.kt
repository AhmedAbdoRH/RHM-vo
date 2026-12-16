package com.rhmvo.office

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rhmvo.office.model.AppTab
import com.rhmvo.office.model.TabSwipeNavigator
import com.rhmvo.office.model.TaskHelper
import com.rhmvo.office.notifications.MessageSyncController
import com.rhmvo.office.notifications.NotificationHelper
import com.rhmvo.office.ui.OfficeViewModel
import com.rhmvo.office.ui.screens.ChatScreen
import com.rhmvo.office.ui.screens.LoginScreen
import com.rhmvo.office.ui.screens.ProfileScreen
import com.rhmvo.office.ui.screens.SettingsScreen
import com.rhmvo.office.ui.screens.TasksArchiveScreen
import com.rhmvo.office.ui.screens.TasksScreen
import com.rhmvo.office.ui.screens.WebTabScreen
import com.rhmvo.office.ui.screens.VirtualOfficeScreen
import com.rhmvo.office.ui.screens.createConfiguredWebView
import com.rhmvo.office.ui.theme.RhmVoTheme
import com.rhmvo.office.ui.theme.SlateBackgroundDark
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    @SuppressLint("InvalidFragmentVersionForActivityResult")
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        NotificationHelper.ensureChannels(this)
        MessageSyncController.startOrRestoreIfLoggedIn(this)
        setContent {
            RhmVoApp()
        }
    }
}

private enum class AppDestination {
    LOGIN,
    PROFILE_SETUP,
    PROFILE_EDIT,
    SETTINGS,
    TASK_ARCHIVE,
    MAIN
}

@Composable
fun RhmVoApp(viewModel: OfficeViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        RhmVoTheme {
            val destination = when {
                uiState.currentUser == null -> AppDestination.LOGIN
                uiState.needsProfileSetup -> AppDestination.PROFILE_SETUP
                uiState.isEditingSettings -> AppDestination.SETTINGS
                uiState.isEditingProfile -> AppDestination.PROFILE_EDIT
                uiState.isViewingTasksArchive -> AppDestination.TASK_ARCHIVE
                else -> AppDestination.MAIN
            }

            Crossfade(
                targetState = destination,
                label = "rhmvo_navigation"
            ) { screen ->
                when (screen) {
                    AppDestination.LOGIN -> {
                        LoginScreen(
                            usernameInput = uiState.loginInput,
                            errorMessage = uiState.loginError,
                            isLoading = uiState.isLoggingIn,
                            onUsernameChange = viewModel::onLoginInputChange,
                            onLoginSubmit = viewModel::submitLogin
                        )
                    }

                    AppDestination.PROFILE_SETUP,
                    AppDestination.PROFILE_EDIT -> {
                        val user = uiState.currentUser
                        if (user != null) {
                            ProfileScreen(
                                currentUser = user,
                                isEditMode = screen == AppDestination.PROFILE_EDIT,
                                displayNameInput = uiState.profileNameInput,
                                photoBase64 = uiState.profilePhotoBase64,
                                photoPreviewBitmap = uiState.profilePhotoBitmap,
                                isProcessingPhoto = uiState.isProcessingProfilePhoto,
                                isSaving = uiState.isSavingProfile,
                                errorMessage = uiState.profileError,
                                onDisplayNameChange = viewModel::onProfileNameChange,
                                onPhotoPicked = viewModel::pickProfilePhoto,
                                onRemovePhoto = viewModel::removeProfilePhoto,
                                onSave = viewModel::saveProfile,
                                onOpenSettings = viewModel::openSettings,
                                onBack = viewModel::closeProfileEdit
                            )
                        }
                    }

                    AppDestination.SETTINGS -> {
                        val user = uiState.currentUser
                        if (user != null) {
                            SettingsScreen(
                                currentUser = user,
                                profiles = profiles,
                                isUpdatingMyPhoto = uiState.isUpdatingMyPhoto,
                                isUpdatingAssistantPhoto = uiState.isUpdatingAssistantPhoto,
                                errorMessage = uiState.settingsError,
                                snackbarMessage = uiState.settingsSnackbarMessage,
                                onPickPhoto = viewModel::updateSettingsPhoto,
                                onResetToDefault = viewModel::resetSettingsPhoto,
                                onSnackbarConsumed = viewModel::consumeSettingsSnackbar,
                                onBack = viewModel::closeSettings
                            )
                        }
                    }

                    AppDestination.TASK_ARCHIVE -> {
                        val user = uiState.currentUser
                        if (user != null) {
                            val archivedTasks = remember(uiState.tasks) {
                                TaskHelper.archivedTasks(uiState.tasks)
                            }
                            TasksArchiveScreen(
                                archivedTasks = archivedTasks,
                                tracks = uiState.tracks,
                                errorMessage = uiState.tasksError,
                                snackbarMessage = uiState.tasksSnackbarMessage,
                                onRestoreTask = { task -> viewModel.setTaskArchived(task, archived = false) },
                                onDeleteTask = viewModel::deleteTask,
                                onSnackbarConsumed = viewModel::consumeTasksSnackbar,
                                onBack = viewModel::closeTasksArchive
                            )
                        }
                    }

                    AppDestination.MAIN -> {
                        val user = uiState.currentUser
                        if (user != null) {
                            val context = LocalContext.current
                            val density = LocalDensity.current
                            val thresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
                            val velocityThresholdPx = remember(density) { with(density) { 450.dp.toPx() } }

                            var isFullscreenViewerOpen by remember { mutableStateOf(false) }
                            val tabs = remember { AppTab.entries }
                            val defaultIndex = remember { tabs.indexOf(AppTab.DEFAULT_START_TAB).coerceAtLeast(0) }
                            val pagerState = rememberPagerState(initialPage = defaultIndex) { tabs.size }
                            val coroutineScope = rememberCoroutineScope()

                            val webViews = remember { mutableMapOf<AppTab, WebView>() }
                            val chatListState = rememberLazyListState()

                            DisposableEffect(Unit) {
                                onDispose {
                                    webViews.values.forEach { wv ->
                                        try {
                                            (wv.parent as? ViewGroup)?.removeView(wv)
                                            wv.stopLoading()
                                            wv.destroy()
                                        } catch (_: Exception) {}
                                    }
                                    webViews.clear()
                                }
                            }

                            LaunchedEffect(pagerState.currentPage) {
                                val currentTab = tabs.getOrNull(pagerState.currentPage)
                                if (currentTab != null && uiState.selectedTab != currentTab) {
                                    viewModel.selectTab(currentTab)
                                }
                            }

                            LaunchedEffect(uiState.selectedTab) {
                                val targetIndex = tabs.indexOf(uiState.selectedTab)
                                if (targetIndex >= 0 && pagerState.currentPage != targetIndex) {
                                    pagerState.animateScrollToPage(targetIndex)
                                }
                            }

                            val showBottomBar = !isFullscreenViewerOpen

                            BackHandler(
                                enabled = uiState.selectedTab != AppTab.TASKS && !isFullscreenViewerOpen
                            ) {
                                val tasksIndex = tabs.indexOf(AppTab.TASKS).coerceAtLeast(0)
                                coroutineScope.launch {
                                    pagerState.scrollToPage(tasksIndex)
                                }
                                viewModel.selectTab(AppTab.TASKS)
                            }

                            Scaffold(
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                bottomBar = {
                                    if (showBottomBar) {
                                        OfficeBottomNavigationBar(
                                            selectedTab = uiState.selectedTab,
                                            onSelectTab = { tab ->
                                                viewModel.selectTab(tab)
                                                val targetIndex = tabs.indexOf(tab)
                                                if (targetIndex >= 0) {
                                                    coroutineScope.launch {
                                                        pagerState.animateScrollToPage(targetIndex)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            ) { outerPadding ->
                                val bottomPadding = PaddingValues(
                                    bottom = outerPadding.calculateBottomPadding()
                                )
                            val layoutDirection = LocalLayoutDirection.current
                            val isRtl = layoutDirection == LayoutDirection.Rtl
                            val pagerContainerModifier = Modifier
                                .fillMaxSize()
                                .padding(bottomPadding)
                                .consumeWindowInsets(bottomPadding)
                                .pointerInput(isRtl) {
                                    var accumulatedDragX = 0f
                                    var dragStartTime = 0L
                                    var lastDragTime = 0L
                                    var isWebViewHandling = false

                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                accumulatedDragX = 0f
                                                dragStartTime = SystemClock.uptimeMillis()
                                                lastDragTime = dragStartTime
                                                isWebViewHandling = false
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                if (change.isConsumed) {
                                                    return@detectHorizontalDragGestures
                                                }

                                                val currentTab = tabs.getOrNull(pagerState.currentPage)
                                                val currentWebView = currentTab?.let { webViews[it] }

                                                if (currentWebView != null) {
                                                    val canScrollInDirection = if (dragAmount < 0f) {
                                                        currentWebView.canScrollHorizontally(1)
                                                    } else if (dragAmount > 0f) {
                                                        currentWebView.canScrollHorizontally(-1)
                                                    } else false

                                                    if (canScrollInDirection) {
                                                        isWebViewHandling = true
                                                    }
                                                }

                                                if (!isWebViewHandling) {
                                                    accumulatedDragX += dragAmount
                                                    lastDragTime = SystemClock.uptimeMillis()
                                                    change.consume()
                                                }
                                            },
                                            onDragEnd = {
                                                if (!isWebViewHandling) {
                                                    val durationMs = (lastDragTime - dragStartTime).coerceAtLeast(1L)
                                                    val velocityPxPerSec = (accumulatedDragX / durationMs) * 1000f

                                                    val isDistancePassed = abs(accumulatedDragX) >= thresholdPx
                                                    val isVelocityHigh = abs(velocityPxPerSec) >= velocityThresholdPx &&
                                                        abs(accumulatedDragX) >= (thresholdPx / 3f)

                                                    if (isDistancePassed || isVelocityHigh) {
                                                        val targetPage = TabSwipeNavigator.resolveSwipeTargetPage(
                                                            currentPage = pagerState.currentPage,
                                                            totalPages = tabs.size,
                                                            dragDeltaX = accumulatedDragX,
                                                            isRtl = isRtl
                                                        )

                                                        if (targetPage != pagerState.currentPage) {
                                                            coroutineScope.launch {
                                                                pagerState.animateScrollToPage(targetPage)
                                                            }
                                                        }
                                                    }
                                                }
                                                accumulatedDragX = 0f
                                                isWebViewHandling = false
                                            },
                                            onDragCancel = {
                                                accumulatedDragX = 0f
                                                isWebViewHandling = false
                                            }
                                        )
                                    }

                                Box(
                                    modifier = pagerContainerModifier
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        userScrollEnabled = false,
                                        beyondViewportPageCount = 0,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clipToBounds()
                                    ) { page ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(SlateBackgroundDark)
                                                .clipToBounds()
                                        ) {
                                            when (tabs[page]) {
                                                AppTab.TASKS -> {
                                                    TasksScreen(
                                                        currentUser = user,
                                                        profiles = profiles,
                                                        tasks = uiState.tasks,
                                                        tracks = uiState.tracks,
                                                        selectedTrackId = uiState.selectedTrackId,
                                                        hasLoadedSnapshot = uiState.hasLoadedTasksSnapshot,
                                                        isLoading = uiState.isLoadingTasks,
                                                        errorMessage = uiState.tasksError,
                                                        snackbarMessage = uiState.tasksSnackbarMessage,
                                                        notificationsServiceEnabled = uiState.notificationsServiceEnabled,
                                                        isVisible = uiState.selectedTab == AppTab.TASKS,
                                                        onTasksVisibilityChange = viewModel::setTasksTabVisible,
                                                        onRetry = viewModel::retryTasks,
                                                        onSelectTrack = viewModel::selectTrack,
                                                        onAddTrack = viewModel::addTrack,
                                                        onRenameTrack = viewModel::renameTrack,
                                                        onToggleTrackPinned = viewModel::toggleTrackPinned,
                                                        onDeleteTrack = viewModel::deleteTrack,
                                                        onReorderTracks = viewModel::reorderTracks,
                                                        onAddTaskToTrack = viewModel::addTaskToTrack,
                                                        onCreateAutomationTask = viewModel::createAutomationTask,
                                                        onToggleDone = viewModel::toggleTaskDone,
                                                        onToggleStarred = viewModel::toggleTaskStarred,
                                                        onEditTaskText = viewModel::editTaskText,
                                                        onDeleteTask = viewModel::deleteTask,
                                                        onArchiveTask = { task -> viewModel.setTaskArchived(task, archived = true) },
                                                        onArchiveCompletedTasks = viewModel::archiveCompletedTasks,
                                                        onOpenArchive = viewModel::openTasksArchive,
                                                        onVoiceError = viewModel::showTasksSnackbar,
                                                        onReorderTasks = viewModel::reorderTasks,
                                                        onSnackbarConsumed = viewModel::consumeTasksSnackbar,
                                                        onToggleNotificationsService = viewModel::toggleNotificationsService,
                                                        onEditProfile = viewModel::openProfileEdit,
                                                        onLogout = viewModel::logout
                                                    )
                                                }

                                                AppTab.CHAT -> {
                                                    ChatScreen(
                                                        currentUser = user,
                                                        profiles = profiles,
                                                        messages = uiState.messages,
                                                        tracks = uiState.tracks,
                                                        targetEmployeeTrack = uiState.targetEmployeeTrack,
                                                        hasLoadedSnapshot = uiState.hasLoadedMessagesSnapshot,
                                                        isLoading = uiState.isLoadingMessages,
                                                        errorMessage = uiState.chatError,
                                                        onRetry = viewModel::retryMessages,
                                                        draftMessage = uiState.draftMessage,
                                                        replyingTo = uiState.replyingTo,
                                                        pendingImageBitmap = uiState.pendingImageBitmap,
                                                        isProcessingImage = uiState.isProcessingImage,
                                                        isRecordingVoice = uiState.isRecordingVoice,
                                                        recordingElapsedSec = uiState.recordingElapsedSec,
                                                        isSending = uiState.isSending,
                                                        chatMode = uiState.chatMode,
                                                        notificationsServiceEnabled = uiState.notificationsServiceEnabled,
                                                        onToggleChatMode = viewModel::toggleChatMode,
                                                        onSelectTargetEmployee = viewModel::selectTargetEmployeeTrack,
                                                        onClearTargetEmployee = viewModel::clearTargetEmployeeTrack,
                                                        onDraftChange = viewModel::onDraftMessageChange,
                                                        onStartReply = viewModel::startReplyTo,
                                                        onClearReply = viewModel::clearReplyTarget,
                                                        onToggleReaction = viewModel::toggleReaction,
                                                        onImagePicked = viewModel::attachPickedImage,
                                                        onImagePickCancelled = viewModel::onImagePickCancelled,
                                                        onImagePickFailed = viewModel::onImagePickLaunchFailed,
                                                        onClearPendingImage = viewModel::clearPendingImage,
                                                        onSend = viewModel::sendMessage,
                                                        onStartVoiceRecording = viewModel::startVoiceRecording,
                                                        onStopAndSendVoiceRecording = viewModel::stopAndSendVoiceRecording,
                                                        onCancelVoiceRecording = viewModel::cancelVoiceRecording,
                                                        onMicPermissionDenied = viewModel::showMicPermissionDeniedError,
                                                        onAudioPlaybackError = viewModel::showAudioPlaybackError,
                                                        onNotificationPermissionResult = viewModel::onNotificationPermissionResult,
                                                        onToggleNotificationsService = viewModel::toggleNotificationsService,
                                                        onEditProfile = viewModel::openProfileEdit,
                                                        onOpenSettings = viewModel::openSettings,
                                                        onRefresh = viewModel::refreshGroupMessages,
                                                        onLogout = viewModel::logout,
                                                        onLoadMedia = viewModel::loadFullMediaForMessage,
                                                        onLoadOlderMessages = viewModel::loadOlderMessages,
                                                        hasBottomNavBar = showBottomBar,
                                                        onFullscreenViewerChange = { isOpen ->
                                                            isFullscreenViewerOpen = isOpen
                                                        },
                                                        isTabActive = uiState.selectedTab == AppTab.CHAT,
                                                        listState = chatListState
                                                    )
                                                }


                                            AppTab.VIRTUAL_OFFICE -> {
                                                VirtualOfficeScreen(
                                                    tracks = uiState.tracks,
                                                    tasks = uiState.tasks,
                                                    onAddTask = { track, text, starred ->
                                                        viewModel.addTaskToTrack(track.id, text, starred)
                                                    },
                                                    onDeleteTask = viewModel::deleteTask,
                                                    onExecuteTask = { track, task ->
                                                        viewModel.sendTaskExecutionRequest(track, task)
                                                    },
                                                    onChatWithEmployee = viewModel::startChatWithEmployee,
                                                    onOpenGroupChat = {
                                                        viewModel.selectTab(AppTab.CHAT)
                                                    }
                                                )
                                            }
                                            AppTab.SITES_AND_APPS -> {
                                                val webView = webViews.getOrPut(AppTab.SITES_AND_APPS) {
                                                    createConfiguredWebView(
                                                        context = context,
                                                        initialUrl = AppTab.SITES_AND_APPS.url.orEmpty()
                                                    )
                                                }
                                                WebTabScreen(
                                                    url = AppTab.SITES_AND_APPS.url.orEmpty(),
                                                    tabTitle = stringResource(R.string.tab_sites_and_apps),
                                                    isVisible = uiState.selectedTab == AppTab.SITES_AND_APPS,
                                                    testTagPrefix = "sites_tab",
                                                    webView = webView
                                                )
                                            }

                                            AppTab.TAGR_ONLINE -> {
                                                val webView = webViews.getOrPut(AppTab.TAGR_ONLINE) {
                                                    createConfiguredWebView(
                                                        context = context,
                                                        initialUrl = AppTab.TAGR_ONLINE.url.orEmpty()
                                                    )
                                                }
                                                WebTabScreen(
                                                    url = AppTab.TAGR_ONLINE.url.orEmpty(),
                                                    tabTitle = stringResource(R.string.tab_tagr_online),
                                                    isVisible = uiState.selectedTab == AppTab.TAGR_ONLINE,
                                                    testTagPrefix = "tagr_online_tab",
                                                    webView = webView
                                                )
                                            }

                                                AppTab.SALES -> {
                                                    val webView = webViews.getOrPut(AppTab.SALES) {
                                                        createConfiguredWebView(
                                                            context = context,
                                                            initialUrl = AppTab.SALES.url.orEmpty()
                                                        )
                                                    }
                                                    WebTabScreen(
                                                        url = AppTab.SALES.url.orEmpty(),
                                                        tabTitle = stringResource(R.string.tab_sales),
                                                        isVisible = uiState.selectedTab == AppTab.SALES,
                                                        testTagPrefix = "sales_tab",
                                                        webView = webView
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
        }
    }
}

@Composable
private fun OfficeBottomNavigationBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    val barContent: @Composable () -> Unit = {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("bottom_nav_bar"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val labelText = when (tab) {
                            AppTab.TASKS -> stringResource(R.string.tab_tasks)
                            AppTab.CHAT -> stringResource(R.string.tab_group_chat)
                            AppTab.VIRTUAL_OFFICE -> stringResource(R.string.tab_virtual_office)
                            AppTab.SITES_AND_APPS -> stringResource(R.string.tab_sites_and_apps)
                            AppTab.TAGR_ONLINE -> stringResource(R.string.tab_tagr_online)
                            AppTab.SALES -> stringResource(R.string.tab_sales)
                        }
                        val iconVector = when (tab) {
                            AppTab.TASKS -> if (isSelected) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle
                            AppTab.CHAT -> if (isSelected) Icons.Rounded.Forum else Icons.Outlined.Forum
                            AppTab.VIRTUAL_OFFICE -> if (isSelected) Icons.Rounded.Apartment else Icons.Outlined.Apartment
                            AppTab.SITES_AND_APPS -> if (isSelected) Icons.Rounded.Language else Icons.Outlined.Language
                            AppTab.TAGR_ONLINE -> if (isSelected) Icons.Rounded.Storefront else Icons.Outlined.Storefront
                            AppTab.SALES -> if (isSelected) Icons.Rounded.TrendingUp else Icons.Outlined.TrendingUp
                        }
                        val tag = when (tab) {
                            AppTab.TASKS -> "nav_tab_tasks"
                            AppTab.CHAT -> "nav_tab_chat"
                            AppTab.VIRTUAL_OFFICE -> "nav_tab_virtual_office"
                            AppTab.SITES_AND_APPS -> "nav_tab_sites"
                            AppTab.TAGR_ONLINE -> "nav_tab_tagr_online"
                            AppTab.SALES -> "nav_tab_sales"
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onSelectTab(tab) }
                                .testTag(tag),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(40.dp)
                                        .height(24.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                             else Color.Transparent
                                        )
                                ) {
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = labelText,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        lineHeight = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedTab != AppTab.CHAT) {
        RhmVoTheme(darkTheme = true) {
            barContent()
        }
    } else {
        barContent()
    }
}

