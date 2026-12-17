package com.rhmvo.office.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rhmvo.office.R
import com.rhmvo.office.data.AuthService
import com.rhmvo.office.data.AutomationsErrorFormatter
import com.rhmvo.office.data.AutomationsRepository
import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.data.FirestoreBackoffTracker
import com.rhmvo.office.data.FirestoreRepository
import com.rhmvo.office.data.MessagesRepository
import com.rhmvo.office.data.PayloadTooLargeException
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.data.RestErrorFormatter
import com.rhmvo.office.data.SessionStore
import com.rhmvo.office.data.TasksErrorFormatter
import com.rhmvo.office.data.TasksRepository
import com.rhmvo.office.model.AppTab
import com.rhmvo.office.model.AutomationHelper
import com.rhmvo.office.model.AutomationItem
import com.rhmvo.office.model.AutomationStatus
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.util.VoiceRecordingSignals
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.DisplayNameValidation
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.OfficeMember
import com.rhmvo.office.model.ReactionType
import com.rhmvo.office.model.TaskHelper
import com.rhmvo.office.model.TaskItem
import com.rhmvo.office.model.OfficeUnitHelper
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.TaskTrackHelper
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.notifications.MessageSyncController
import com.rhmvo.office.util.ChatInteractionHelper
import com.rhmvo.office.util.ImageEncodeResult
import com.rhmvo.office.util.ImageFailureStage
import com.rhmvo.office.util.ImageProcessor
import com.rhmvo.office.util.MediaFileCache
import com.rhmvo.office.util.MediaLimits
import com.rhmvo.office.util.MentionParser
import com.rhmvo.office.util.VoiceRecordResult
import com.rhmvo.office.util.VoiceRecorderManager
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class OfficeUiState(
    val currentUser: OfficeMember? = null,
    val selectedTab: AppTab = AppTab.DEFAULT_START_TAB,
    val loginInput: String = "",
    val loginError: String? = null,
    val isLoggingIn: Boolean = false,
    val needsProfileSetup: Boolean = false,
    val isEditingProfile: Boolean = false,
    val isEditingSettings: Boolean = false,
    val isUpdatingMyPhoto: Boolean = false,
    val isUpdatingAssistantPhoto: Boolean = false,
    val settingsError: String? = null,
    val settingsSnackbarMessage: String? = null,
    val profileNameInput: String = "",
    val profilePhotoBase64: String? = null,
    val profilePhotoBitmap: Bitmap? = null,
    val isProcessingProfilePhoto: Boolean = false,
    val isSavingProfile: Boolean = false,
    val profileError: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val hasLoadedMessagesSnapshot: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val chatError: String? = null,
    val draftMessage: String = "",
    val replyingTo: ChatMessage? = null,
    val pendingImageBase64: String? = null,
    val pendingImageBitmap: Bitmap? = null,
    val isProcessingImage: Boolean = false,
    val isRecordingVoice: Boolean = false,
    val recordingElapsedSec: Int = 0,
    val isSending: Boolean = false,
    val chatMode: String = ChatMessageMode.AI,
    val notificationsServiceEnabled: Boolean = true,
    val tasks: List<TaskItem> = emptyList(),
    val hasLoadedTasksSnapshot: Boolean = false,
    val tracks: List<TaskTrack> = listOf(TaskTrack.defaultTrack()),
    val selectedTrackId: String = TaskTrack.DEFAULT_ID,
    val isLoadingTasks: Boolean = false,
    val tasksSnackbarMessage: String? = null,
    val tasksError: String? = null,
    val isViewingTasksArchive: Boolean = false,
    val automations: List<AutomationItem> = emptyList(),
    val hasLoadedAutomationsSnapshot: Boolean = false,
    val isLoadingAutomations: Boolean = false,
    val automationsError: String? = null,
    val automationsSnackbarMessage: String? = null,
    val updatingAutomationIds: Set<String> = emptySet(),
    val targetEmployeeTrack: TaskTrack? = null
)

class OfficeViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val sessionStore = SessionStore(appContext)
    private val authService = AuthService(sessionStore)
    private val restClient = FirebaseRestClient(sessionStore)
    private val firestoreRepository = FirestoreRepository(restClient)
    private val messagesRepository = MessagesRepository.getInstance(appContext)
    private val tasksRepository = TasksRepository.getInstance(appContext)
    private val automationsRepository = AutomationsRepository.getInstance(appContext)
    private val voiceRecorder = VoiceRecorderManager(appContext)
    private val localMediaCache = ConcurrentHashMap<String, Pair<String?, String?>>()
    private val loadingMediaIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val _uiState = MutableStateFlow(
        OfficeUiState(
            notificationsServiceEnabled = sessionStore.isNotificationsServiceEnabled()
        )
    )
    val uiState: StateFlow<OfficeUiState> = _uiState.asStateFlow()
    val profiles: StateFlow<Map<String, UserProfile>> = ProfileCache.profiles

    private var messagesListenerJob: Job? = null
    private var tasksListenerJob: Job? = null
    private var automationsListenerJob: Job? = null
    private var recordingTimerJob: Job? = null

    init {
        viewModelScope.launch {
            tasksRepository.aiEnabled.collect { enabled ->
                val mode = if (enabled) ChatMessageMode.AI else ChatMessageMode.DIRECT
                val current = _uiState.value
                if (current.chatMode != mode || (!enabled && current.targetEmployeeTrack != null)) {
                    _uiState.update {
                        it.copy(
                            chatMode = mode,
                            targetEmployeeTrack = if (enabled) it.targetEmployeeTrack else null
                        )
                    }
                }
            }
        }
        restoreSavedSession()
    }

    private fun startMessagesObservingOnce(username: String) {
        if (messagesListenerJob?.isActive == true) return
        messagesListenerJob = viewModelScope.launch {
            messagesRepository.startObserving(username)
            startReadReceiptsOnce(username)
            launch {
                messagesRepository.messagesFlow.filterNotNull().collect { list ->
                    val resolved = list.map { attachLocalMedia(it) }
                    _uiState.update { current ->
                        val resolvedIds = resolved.map { it.id }.toHashSet()
                        val localPending = current.messages.filter {
                            it.sendState != "sent" && it.id !in resolvedIds
                        }
                        current.copy(
                            messages = resolved + localPending,
                            hasLoadedMessagesSnapshot = true,
                            isLoadingMessages = false
                        )
                    }
                }
            }
            launch {
                messagesRepository.errorFlow.collect { err ->
                    _uiState.update { current ->
                        current.copy(
                            isLoadingMessages = false,
                            chatError = err
                        )
                    }
                }
            }
        }
    }

    private fun startTasksObservingOnce(username: String) {
        if (tasksListenerJob?.isActive == true) return
        tasksListenerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingTasks = !it.hasLoadedTasksSnapshot && it.tasks.isEmpty() && it.tasksError == null
                )
            }
            tasksRepository.startObserving(username)
            tasksRepository.startObservingAiState()
            launch {
                tasksRepository.tasksSnapshotFlow.filterNotNull().collect { snapshot ->
                    if (_uiState.value.currentUser?.username != username) return@collect
                    _uiState.update { current ->
                        val nextTracks = snapshot.tracks
                        val validSelectedTrack = if (nextTracks.any { it.id == current.selectedTrackId }) {
                            current.selectedTrackId
                        } else {
                            TaskTrack.DEFAULT_ID
                        }
                        current.copy(
                            tasks = snapshot.tasks,
                            hasLoadedTasksSnapshot = true,
                            tracks = nextTracks,
                            selectedTrackId = validSelectedTrack,
                            isLoadingTasks = false
                        )
                    }
                }
            }
            launch {
                tasksRepository.errorFlow.collect { err ->
                    if (_uiState.value.currentUser?.username != username) return@collect
                    _uiState.update { current ->
                        current.copy(
                            isLoadingTasks = false,
                            tasksError = err,
                            tasksSnackbarMessage = if (err != null && err != current.tasksError) {
                                err
                            } else {
                                current.tasksSnackbarMessage
                            }
                        )
                    }
                }
            }
        }
    }

    private fun startAutomationsObservingOnce(username: String) {
        if (automationsListenerJob?.isActive == true) {
            automationsRepository.startObserving(username)
            return
        }
        automationsListenerJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingAutomations = !it.hasLoadedAutomationsSnapshot && it.automations.isEmpty() && it.automationsError == null
                )
            }
            automationsRepository.startObserving(username)
            launch {
                automationsRepository.automationsFlow.filterNotNull().collect { items ->
                    if (_uiState.value.currentUser?.username != username) return@collect
                    _uiState.update { current ->
                        current.copy(
                            automations = items,
                            hasLoadedAutomationsSnapshot = true,
                            isLoadingAutomations = false
                        )
                    }
                }
            }
            launch {
                automationsRepository.errorFlow.collect { err ->
                    if (_uiState.value.currentUser?.username != username) return@collect
                    _uiState.update { current ->
                        current.copy(
                            isLoadingAutomations = false,
                            automationsError = err,
                            automationsSnackbarMessage = if (err != null && err != current.automationsError) {
                                err
                            } else {
                                current.automationsSnackbarMessage
                            }
                        )
                    }
                }
            }
        }
    }

    private fun stopAutomationsObserving() {
        automationsListenerJob?.cancel()
        automationsListenerJob = null
        automationsRepository.stopObserving(clearData = false)
    }

    private fun restoreSavedSession() {
        val savedUsername = sessionStore.getSavedUsername() ?: return
        val member = OfficeDirectory.findMember(savedUsername)
        if (member == null) {
            sessionStore.clear()
            return
        }

        val savedChatMode = if (tasksRepository.aiEnabled.value) ChatMessageMode.AI else ChatMessageMode.DIRECT
        if (sessionStore.isProfileSetupDoneFor(member.username)) {
            _uiState.update {
                it.copy(
                    currentUser = member,
                    needsProfileSetup = false,
                    isLoadingMessages = true,
                    chatMode = savedChatMode,
                    notificationsServiceEnabled = sessionStore.isNotificationsServiceEnabled()
                )
            }
            viewModelScope.launch {
                ProfileCache.ensureLoaded(firestoreRepository, member.username)
            }
            startMessagesObservingOnce(member.username)
            startTasksObservingOnce(member.username)
            MessageSyncController.startOrRestoreIfLoggedIn(appContext)
        } else {
            _uiState.update {
                it.copy(
                    currentUser = member,
                    isLoadingMessages = true,
                    chatMode = savedChatMode,
                    notificationsServiceEnabled = sessionStore.isNotificationsServiceEnabled()
                )
            }
            viewModelScope.launch {
                val fetchedResult = runCatching {
                    firestoreRepository.fetchUserProfile(member.username)
                }
                val profile = fetchedResult.getOrNull()
                if (fetchedResult.isSuccess && profile == null) {
                    _uiState.update {
                        it.copy(
                            needsProfileSetup = true,
                            isLoadingMessages = false,
                            profileNameInput = member.presetDisplayName.orEmpty(),
                            profilePhotoBase64 = null,
                            profilePhotoBitmap = null,
                            profileError = null
                        )
                    }
                } else {
                    if (profile != null) {
                        ProfileCache.putProfile(profile)
                        sessionStore.markProfileSetupDoneFor(member.username)
                    }
                    ProfileCache.ensureLoaded(firestoreRepository, member.username)
                    startMessagesObservingOnce(member.username)
                    startTasksObservingOnce(member.username)
                    MessageSyncController.startOrRestoreIfLoggedIn(appContext)
                }
            }
        }
    }

    fun onLoginInputChange(newValue: String) {
        _uiState.update {
            it.copy(
                loginInput = newValue,
                loginError = null
            )
        }
    }

    fun submitLogin() {
        val state = _uiState.value
        if (state.isLoggingIn) return

        val candidate = state.loginInput.trim()
        if (candidate.isEmpty()) {
            _uiState.update {
                it.copy(loginError = appContext.getString(R.string.login_error_empty))
            }
            return
        }

        val member = OfficeDirectory.findMember(candidate)
        if (member == null) {
            _uiState.update {
                it.copy(loginError = appContext.getString(R.string.login_error_invalid))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            runCatching {
                authService.signIn(member.username)
            }.onSuccess {
                val profileResult = runCatching {
                    firestoreRepository.fetchUserProfile(member.username)
                }
                val existingProfile = profileResult.getOrNull()
                val shouldShowSetup = profileResult.isSuccess && existingProfile == null

                val savedChatMode = if (tasksRepository.aiEnabled.value) ChatMessageMode.AI else ChatMessageMode.DIRECT
                if (shouldShowSetup) {
                    _uiState.update {
                        it.copy(
                            currentUser = member,
                            loginInput = "",
                            loginError = null,
                            isLoggingIn = false,
                            needsProfileSetup = true,
                            isEditingProfile = false,
                            profileNameInput = member.presetDisplayName.orEmpty(),
                            profilePhotoBase64 = null,
                            profilePhotoBitmap = null,
                            profileError = null,
                            isLoadingMessages = false,
                            chatMode = savedChatMode,
                            notificationsServiceEnabled = sessionStore.isNotificationsServiceEnabled()
                        )
                    }
                } else {
                    if (existingProfile != null) {
                        ProfileCache.putProfile(existingProfile)
                        sessionStore.markProfileSetupDoneFor(member.username)
                    }
                    _uiState.update {
                        it.copy(
                            currentUser = member,
                            loginInput = "",
                            loginError = null,
                            isLoggingIn = false,
                            needsProfileSetup = false,
                            isEditingProfile = false,
                            isLoadingMessages = true,
                            chatMode = savedChatMode,
                            notificationsServiceEnabled = sessionStore.isNotificationsServiceEnabled()
                        )
                    }
                    launch {
                        ProfileCache.ensureLoaded(firestoreRepository, member.username)
                    }
                    startMessagesObservingOnce(member.username)
                    startTasksObservingOnce(member.username)
                    MessageSyncController.startOrRestoreIfLoggedIn(appContext)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoggingIn = false,
                        loginError = RestErrorFormatter.formatArabicRestError(
                            err = err,
                            operationPrefix = "تعذر تسجيل الدخول"
                        )
                    )
                }
            }
        }
    }

    fun openProfileEdit() {
        val user = _uiState.value.currentUser ?: return
        val cachedProfile = ProfileCache.profiles.value[user.username]
        val initialName = if (OfficeDirectory.canEditDisplayName(user.username)) {
            cachedProfile?.displayName ?: OfficeDirectory.resolveDisplayName(user.username, null)
        } else {
            OfficeDirectory.resolveDisplayName(user.username, null)
        }
        val cachedPhoto = cachedProfile?.photoBase64?.takeIf { it.isNotBlank() }
        _uiState.update {
            it.copy(
                isEditingProfile = true,
                profileNameInput = initialName,
                profilePhotoBase64 = cachedPhoto,
                profilePhotoBitmap = null,
                isProcessingProfilePhoto = false,
                isSavingProfile = false,
                profileError = null
            )
        }
    }

    fun closeProfileEdit() {
        _uiState.update {
            it.copy(
                isEditingProfile = false,
                profilePhotoBitmap = null,
                profileError = null
            )
        }
    }

    fun openSettings() {
        if (_uiState.value.currentUser == null) return
        _uiState.update {
            it.copy(
                isEditingSettings = true,
                settingsError = null
            )
        }
    }

    fun closeSettings() {
        _uiState.update {
            it.copy(
                isEditingSettings = false,
                settingsError = null
            )
        }
    }

    fun consumeSettingsSnackbar() {
        _uiState.update { it.copy(settingsSnackbarMessage = null) }
    }

    fun updateSettingsPhoto(targetIsAssistant: Boolean, uri: Uri) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (targetIsAssistant && !OfficeDirectory.canEditAssistantPhoto(user.username)) return
        val currentlyBusy = if (targetIsAssistant) state.isUpdatingAssistantPhoto else state.isUpdatingMyPhoto
        if (currentlyBusy) return

        val targetUsername = if (targetIsAssistant) {
            OfficeDirectory.ASSISTANT_USERNAME
        } else {
            user.username
        }
        val targetDisplayName = ProfileCache.resolveDisplayName(targetUsername)

        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isUpdatingMyPhoto = if (!targetIsAssistant) true else current.isUpdatingMyPhoto,
                    isUpdatingAssistantPhoto = if (targetIsAssistant) true else current.isUpdatingAssistantPhoto,
                    settingsError = null
                )
            }
            when (val result = ImageProcessor.encodeProfilePhoto(appContext, uri)) {
                is ImageEncodeResult.Success -> {
                    runCatching {
                        firestoreRepository.saveUserProfile(
                            username = targetUsername,
                            displayName = targetDisplayName,
                            photoBase64 = result.base64,
                            requesterUsername = user.username
                        )
                    }.onSuccess { saved ->
                        ProfileCache.putProfile(saved)
                        _uiState.update { current ->
                            current.copy(
                                isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                                isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                                profilePhotoBase64 = if (!targetIsAssistant && current.isEditingProfile) {
                                    saved.photoBase64
                                } else {
                                    current.profilePhotoBase64
                                },
                                profilePhotoBitmap = if (!targetIsAssistant && current.isEditingProfile) {
                                    null
                                } else {
                                    current.profilePhotoBitmap
                                },
                                settingsError = null,
                                settingsSnackbarMessage = appContext.getString(R.string.settings_photo_updated)
                            )
                        }
                    }.onFailure { err ->
                        _uiState.update { current ->
                            current.copy(
                                isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                                isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                                settingsError = RestErrorFormatter.formatArabicRestError(
                                    err = err,
                                    operationPrefix = "تعذر حفظ الصورة"
                                )
                            )
                        }
                    }
                }
                ImageEncodeResult.TooLarge -> {
                    _uiState.update { current ->
                        current.copy(
                            isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                            isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                            settingsError = appContext.getString(R.string.profile_error_photo_too_large)
                        )
                    }
                }
                ImageEncodeResult.Timeout -> {
                    _uiState.update { current ->
                        current.copy(
                            isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                            isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                            settingsError = appContext.getString(R.string.chat_error_image_timeout)
                        )
                    }
                }
                is ImageEncodeResult.Failed -> {
                    _uiState.update { current ->
                        current.copy(
                            isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                            isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                            settingsError = appContext.getString(R.string.profile_error_photo_process)
                        )
                    }
                }
            }
        }
    }

    fun resetSettingsPhoto(targetIsAssistant: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (targetIsAssistant && !OfficeDirectory.canEditAssistantPhoto(user.username)) return
        val currentlyBusy = if (targetIsAssistant) state.isUpdatingAssistantPhoto else state.isUpdatingMyPhoto
        if (currentlyBusy) return

        val targetUsername = if (targetIsAssistant) {
            OfficeDirectory.ASSISTANT_USERNAME
        } else {
            user.username
        }
        val targetDisplayName = ProfileCache.resolveDisplayName(targetUsername)

        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isUpdatingMyPhoto = if (!targetIsAssistant) true else current.isUpdatingMyPhoto,
                    isUpdatingAssistantPhoto = if (targetIsAssistant) true else current.isUpdatingAssistantPhoto,
                    settingsError = null
                )
            }
            runCatching {
                firestoreRepository.saveUserProfile(
                    username = targetUsername,
                    displayName = targetDisplayName,
                    photoBase64 = null,
                    requesterUsername = user.username
                )
            }.onSuccess { saved ->
                ProfileCache.putProfile(saved)
                _uiState.update { current ->
                    current.copy(
                        isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                        isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                        profilePhotoBase64 = if (!targetIsAssistant && current.isEditingProfile) {
                            null
                        } else {
                            current.profilePhotoBase64
                        },
                        profilePhotoBitmap = if (!targetIsAssistant && current.isEditingProfile) {
                            null
                        } else {
                            current.profilePhotoBitmap
                        },
                        settingsError = null,
                        settingsSnackbarMessage = appContext.getString(R.string.settings_photo_reset_done)
                    )
                }
            }.onFailure { err ->
                _uiState.update { current ->
                    current.copy(
                        isUpdatingMyPhoto = if (!targetIsAssistant) false else current.isUpdatingMyPhoto,
                        isUpdatingAssistantPhoto = if (targetIsAssistant) false else current.isUpdatingAssistantPhoto,
                        settingsError = RestErrorFormatter.formatArabicRestError(
                            err = err,
                            operationPrefix = "تعذر استعادة الصورة الافتراضية"
                        )
                    )
                }
            }
        }
    }

    fun onProfileNameChange(newValue: String) {
        val user = _uiState.value.currentUser ?: return
        if (!OfficeDirectory.canEditDisplayName(user.username)) return
        _uiState.update {
            it.copy(
                profileNameInput = newValue,
                profileError = null
            )
        }
    }

    fun pickProfilePhoto(uri: Uri) {
        val state = _uiState.value
        if (state.isProcessingProfilePhoto || state.isSavingProfile) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingProfilePhoto = true, profileError = null) }
            when (val result = ImageProcessor.encodeProfilePhoto(appContext, uri)) {
                is ImageEncodeResult.Success -> {
                    _uiState.update {
                        it.copy(
                            profilePhotoBase64 = result.base64,
                            profilePhotoBitmap = result.previewBitmap,
                            isProcessingProfilePhoto = false,
                            profileError = null
                        )
                    }
                }
                ImageEncodeResult.TooLarge -> {
                    _uiState.update {
                        it.copy(
                            isProcessingProfilePhoto = false,
                            profileError = appContext.getString(R.string.profile_error_photo_too_large)
                        )
                    }
                }
                ImageEncodeResult.Timeout -> {
                    _uiState.update {
                        it.copy(
                            isProcessingProfilePhoto = false,
                            profileError = appContext.getString(R.string.chat_error_image_timeout)
                        )
                    }
                }
                is ImageEncodeResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isProcessingProfilePhoto = false,
                            profileError = appContext.getString(R.string.profile_error_photo_process)
                        )
                    }
                }
            }
        }
    }

    fun removeProfilePhoto() {
        _uiState.update {
            it.copy(
                profilePhotoBase64 = null,
                profilePhotoBitmap = null,
                profileError = null
            )
        }
    }

    fun saveProfile() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (state.isSavingProfile || state.isProcessingProfilePhoto) return

        val finalDisplayName = if (OfficeDirectory.canEditDisplayName(user.username)) {
            when (val validation = OfficeDirectory.validateCustomDisplayName(state.profileNameInput)) {
                is DisplayNameValidation.Valid -> validation.normalized
                DisplayNameValidation.Empty -> {
                    _uiState.update {
                        it.copy(profileError = appContext.getString(R.string.profile_error_name_empty))
                    }
                    return
                }
                DisplayNameValidation.TooLong -> {
                    _uiState.update {
                        it.copy(profileError = appContext.getString(R.string.profile_error_name_too_long))
                    }
                    return
                }
            }
        } else {
            OfficeDirectory.resolveDisplayName(user.username, null)
        }

        val wasInitialSetup = state.needsProfileSetup
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, profileError = null) }
            runCatching {
                firestoreRepository.saveUserProfile(
                    username = user.username,
                    displayName = finalDisplayName,
                    photoBase64 = state.profilePhotoBase64
                )
            }.onSuccess { saved ->
                ProfileCache.putProfile(saved)
                sessionStore.markProfileSetupDoneFor(user.username)
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        needsProfileSetup = false,
                        isEditingProfile = false,
                        profilePhotoBitmap = null,
                        profileError = null,
                        isLoadingMessages = if (wasInitialSetup) true else it.isLoadingMessages
                    )
                }
                if (wasInitialSetup) {
                    launch {
                        ProfileCache.ensureLoaded(firestoreRepository, user.username)
                    }
                    startMessagesObservingOnce(user.username)
                    startTasksObservingOnce(user.username)
                    MessageSyncController.startOrRestoreIfLoggedIn(appContext)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        profileError = RestErrorFormatter.formatArabicRestError(
                            err = err,
                            operationPrefix = "تعذر حفظ الملف الشخصي"
                        )
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    private var readReceiptsStarted = false
    private var lastMarkedReadMessageId: String? = null

    private fun startReadReceiptsOnce(username: String) {
        if (readReceiptsStarted) return
        readReceiptsStarted = true
        viewModelScope.launch {
            runCatching {
                com.rhmvo.office.data.OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
                com.rhmvo.office.data.ReadReceiptsRepository.startObserving(
                    com.rhmvo.office.data.OfficeFirestoreProvider.getFirestore(appContext)
                )
            }
        }
    }

    fun markChatRead() {
        val user = _uiState.value.currentUser ?: return
        val newest = _uiState.value.messages.lastOrNull()
        val newestId = newest?.id
        if (newestId != null && newestId == lastMarkedReadMessageId) return
        lastMarkedReadMessageId = newestId
        val at = maxOf(System.currentTimeMillis(), newest?.createdAtMillis ?: 0L)
        viewModelScope.launch {
            runCatching {
                com.rhmvo.office.data.OfficeFirestoreProvider.ensureAuthenticated(appContext, user.username)
                com.rhmvo.office.data.ReadReceiptsRepository.markRead(
                    com.rhmvo.office.data.OfficeFirestoreProvider.getFirestore(appContext),
                    user.username,
                    at
                )
            }
        }
    }

    fun setTasksTabVisible(visible: Boolean) {
        if (!visible) return
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (state.needsProfileSetup) return
        // Exactly ONE listener per process; idempotent if already active
        startTasksObservingOnce(user.username)
    }

    fun setAutomationsTabVisible(visible: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (state.needsProfileSetup) return
        if (visible) {
            startAutomationsObservingOnce(user.username)
        } else {
            stopAutomationsObserving()
        }
    }

    fun retryTasks() {
        val user = _uiState.value.currentUser ?: return
        _uiState.update {
            it.copy(
                isLoadingTasks = !it.hasLoadedTasksSnapshot && it.tasks.isEmpty(),
                tasksError = null
            )
        }
        startTasksObservingOnce(user.username)
        tasksRepository.manualRetry(user.username)
    }

    private var isLoadingOlderMessages = false
    private var noMoreOlderMessages = false

    fun loadOlderMessages() {
        val user = _uiState.value.currentUser ?: return
        if (isLoadingOlderMessages || noMoreOlderMessages) return
        isLoadingOlderMessages = true
        viewModelScope.launch {
            val added = messagesRepository.loadOlderPage(user.username)
            isLoadingOlderMessages = false
            if (added <= 0) {
                noMoreOlderMessages = true
            }
        }
    }

    fun retryMessages() {
        val user = _uiState.value.currentUser ?: return
        _uiState.update {
            it.copy(
                isLoadingMessages = !it.hasLoadedMessagesSnapshot && it.messages.isEmpty(),
                chatError = null
            )
        }
        startMessagesObservingOnce(user.username)
        messagesRepository.manualRetry(user.username)
    }

    fun retryAutomations() {
        val user = _uiState.value.currentUser ?: return
        _uiState.update {
            it.copy(
                isLoadingAutomations = !it.hasLoadedAutomationsSnapshot && it.automations.isEmpty(),
                automationsError = null
            )
        }
        startAutomationsObservingOnce(user.username)
        automationsRepository.manualRetry(user.username)
    }

    fun toggleAutomationEnabled(item: AutomationItem) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!OfficeDirectory.canControlAutomations(user.username)) {
            _uiState.update {
                it.copy(automationsSnackbarMessage = appContext.getString(R.string.automation_permission_denied))
            }
            return
        }
        if (state.updatingAutomationIds.contains(item.id)) return

        val nextEnabled = AutomationHelper.nextToggleEnabled(item)
        val nextStatus = if (nextEnabled) AutomationStatus.ACTIVE else AutomationStatus.PAUSED
        val previousItems = state.automations

        _uiState.update { current ->
            current.copy(
                updatingAutomationIds = current.updatingAutomationIds + item.id,
                automations = current.automations.map { existing ->
                    if (existing.id == item.id) {
                        existing.copy(enabled = nextEnabled, status = nextStatus)
                    } else {
                        existing
                    }
                }
            )
        }

        viewModelScope.launch {
            automationsRepository.setAutomationEnabled(
                username = user.username,
                automationId = item.id,
                enabled = nextEnabled
            ).onSuccess {
                _uiState.update { current ->
                    current.copy(
                        updatingAutomationIds = current.updatingAutomationIds - item.id,
                        automationsSnackbarMessage = appContext.getString(
                            if (nextEnabled) R.string.automation_resumed_done
                            else R.string.automation_paused_done
                        )
                    )
                }
            }.onFailure { err ->
                val errorMsg = err.message ?: AutomationsErrorFormatter.formatArabicError(err)
                _uiState.update { current ->
                    current.copy(
                        updatingAutomationIds = current.updatingAutomationIds - item.id,
                        automations = previousItems,
                        automationsSnackbarMessage = errorMsg
                    )
                }
            }
        }
    }

    fun consumeAutomationsSnackbar() {
        _uiState.update { it.copy(automationsSnackbarMessage = null) }
    }

    fun addTaskToTrack(trackId: String, text: String, starred: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val nextOrder = TaskHelper.nextOrderForNewTask(state.tasks)
        val activeTrackId = trackId.takeIf { it != TaskTrack.DEFAULT_ID }
        val unitId = OfficeUnitHelper.resolveUnitId(
            explicitUnitId = null,
            trackName = state.tracks.firstOrNull { it.id == (activeTrackId ?: TaskTrack.DEFAULT_ID) }?.name
        )

        viewModelScope.launch {
            tasksRepository.addTask(
                username = user.username,
                text = trimmed,
                starred = starred,
                order = nextOrder,
                trackId = activeTrackId,
                unitId = unitId
            ).onFailure { err ->
                _uiState.update { current ->
                    current.copy(
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    /**
     * Creates an automation task: title + description + recurring schedule, stored on the task
     * document. Nothing executes it yet - the scheduled runner is not part of this pass.
     */
    fun createAutomationTask(
        trackId: String,
        title: String,
        description: String,
        schedule: String
    ) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val trimmedTitle = title.trim()
        val trimmedDescription = description.trim()
        if (trimmedTitle.isEmpty() || trimmedDescription.isEmpty()) return
        val nextOrder = TaskHelper.nextOrderForNewTask(state.tasks)
        val activeTrackId = trackId.takeIf { it != TaskTrack.DEFAULT_ID }
        val unitId = OfficeUnitHelper.resolveUnitId(
            explicitUnitId = null,
            trackName = state.tracks.firstOrNull { it.id == (activeTrackId ?: TaskTrack.DEFAULT_ID) }?.name
        )

        viewModelScope.launch {
            tasksRepository.addTask(
                username = user.username,
                text = trimmedTitle,
                starred = false,
                order = nextOrder,
                trackId = activeTrackId,
                description = trimmedDescription,
                schedule = schedule.trim(),
                kind = TaskHelper.KIND_AUTOMATION,
                unitId = unitId
            ).onSuccess {
                _uiState.update { current ->
                    current.copy(
                        tasksSnackbarMessage = "تمت إضافة الأتمتة في " + OfficeUnitHelper.unitById(unitId)!!.name + "."
                    )
                }
            }.onFailure { err ->
                _uiState.update { current ->
                    current.copy(
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun selectTrack(trackId: String) {
        _uiState.update { current ->
            val validId = if (current.tracks.any { it.id == trackId }) trackId else TaskTrack.DEFAULT_ID
            current.copy(selectedTrackId = validId)
        }
    }

    fun addTrack(name: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val newTrackId = FirestoreRepository.generateRandomId()
        val previousTracks = state.tracks
        val previousSelected = state.selectedTrackId
        val nextTracks = TaskTrackHelper.addTrack(
            currentTracks = previousTracks,
            newId = newTrackId,
            name = trimmed
        )
        _uiState.update {
            it.copy(
                tracks = nextTracks,
                selectedTrackId = newTrackId
            )
        }
        viewModelScope.launch {
            tasksRepository.saveTracks(
                username = user.username,
                tracks = nextTracks
            ).onFailure { err ->
                _uiState.update {
                    it.copy(
                        tracks = previousTracks,
                        selectedTrackId = previousSelected,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun renameTrack(trackId: String, newName: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trackId == TaskTrack.DEFAULT_ID) return
        val previousTracks = state.tracks
        val nextTracks = TaskTrackHelper.renameTrack(previousTracks, trackId, trimmed)
        _uiState.update { it.copy(tracks = nextTracks) }
        viewModelScope.launch {
            tasksRepository.saveTracks(
                username = user.username,
                tracks = nextTracks
            ).onFailure { err ->
                _uiState.update {
                    it.copy(
                        tracks = previousTracks,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun toggleTrackPinned(trackId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previousTracks = state.tracks
        val nextTracks = TaskTrackHelper.togglePinTrack(previousTracks, trackId)
        _uiState.update { it.copy(tracks = nextTracks) }
        viewModelScope.launch {
            tasksRepository.saveTracks(
                username = user.username,
                tracks = nextTracks
            ).onFailure { err ->
                _uiState.update {
                    it.copy(
                        tracks = previousTracks,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun reorderTracks(reorderedTracks: List<TaskTrack>) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (reorderedTracks.isEmpty()) return
        val previousTracks = state.tracks
        val nextTracks = TaskTrackHelper.normalizeSequentialOrders(reorderedTracks)
        _uiState.update { it.copy(tracks = nextTracks) }
        viewModelScope.launch {
            tasksRepository.saveTracks(
                username = user.username,
                tracks = nextTracks
            ).onFailure { err ->
                _uiState.update {
                    it.copy(
                        tracks = previousTracks,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun deleteTrack(trackId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (trackId == TaskTrack.DEFAULT_ID) return
        val previousTracks = state.tracks
        val previousTasks = state.tasks
        val previousSelected = state.selectedTrackId
        val affectedTaskIds = previousTasks.filter { it.trackId == trackId }.map { it.id }
        val (nextTracks, nextTasks) = TaskTrackHelper.deleteTrackAndMoveTasks(
            currentTracks = previousTracks,
            currentTasks = previousTasks,
            trackIdToDelete = trackId
        )
        val nextSelected = if (previousSelected == trackId) TaskTrack.DEFAULT_ID else previousSelected
        _uiState.update {
            it.copy(
                tracks = nextTracks,
                tasks = TaskHelper.sortTasks(nextTasks),
                selectedTrackId = nextSelected
            )
        }
        viewModelScope.launch {
            tasksRepository.deleteTrackAndResetTasks(
                username = user.username,
                updatedTracks = nextTracks,
                affectedTaskIds = affectedTaskIds
            ).onFailure { err ->
                _uiState.update {
                    it.copy(
                        tracks = previousTracks,
                        tasks = previousTasks,
                        selectedTrackId = previousSelected,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }



    fun toggleTaskDone(task: TaskItem) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val completing = !task.done
        val previousTasks = state.tasks
        // Completing archives in the same action so the row leaves the active list at once.
        _uiState.update { current ->
            current.copy(
                tasks = current.tasks.map { item ->
                    if (item.id == task.id) item.copy(done = completing, archived = completing) else item
                }
            )
        }
        viewModelScope.launch {
            tasksRepository.setTaskDoneAndArchived(
                username = user.username,
                task = task,
                done = completing
            ).onFailure { err ->
                _uiState.update {
                    it.copy(
                        tasks = previousTasks,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun toggleTaskStarred(task: TaskItem) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            tasksRepository.setTaskStarred(
                username = user.username,
                taskId = task.id,
                starred = !task.starred
            ).onFailure { err ->
                _uiState.update {
                    it.copy(tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err))
                }
            }
        }
    }

    fun editTaskText(taskId: String, newText: String) {
        val user = _uiState.value.currentUser ?: return
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            tasksRepository.updateTaskText(
                username = user.username,
                taskId = taskId,
                newText = trimmed
            ).onFailure { err ->
                _uiState.update {
                    it.copy(tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err))
                }
            }
        }
    }

    fun deleteTask(taskId: String) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            tasksRepository.deleteTask(
                username = user.username,
                taskId = taskId
            ).onFailure { err ->
                _uiState.update {
                    it.copy(tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err))
                }
            }
        }
    }

    fun reorderTasks(updates: List<Pair<String, Long>>) {
        val user = _uiState.value.currentUser ?: return
        if (updates.isEmpty()) return
        val updateMap = updates.toMap()
        _uiState.update { current ->
            val updated = current.tasks.map { item ->
                val nextOrder = updateMap[item.id]
                if (nextOrder != null) item.copy(order = nextOrder) else item
            }
            current.copy(tasks = TaskHelper.sortTasks(updated))
        }
        viewModelScope.launch {
            tasksRepository.reorderTasks(
                username = user.username,
                orderUpdates = updates
            ).onFailure { err ->
                _uiState.update {
                    it.copy(tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err))
                }
            }
        }
    }

    fun openTasksArchive() {
        _uiState.update { it.copy(isViewingTasksArchive = true) }
    }

    fun closeTasksArchive() {
        _uiState.update { it.copy(isViewingTasksArchive = false) }
    }

    fun setTaskArchived(task: TaskItem, archived: Boolean) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val previousTasks = state.tasks
        _uiState.update { current ->
            current.copy(
                tasks = current.tasks.map { item ->
                    if (item.id == task.id) item.copy(archived = archived) else item
                }
            )
        }
        viewModelScope.launch {
            tasksRepository.setTaskArchived(
                username = user.username,
                task = task,
                archived = archived
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        tasksSnackbarMessage = appContext.getString(
                            if (archived) R.string.tasks_archived_single_done
                            else R.string.tasks_restored_done
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        tasks = previousTasks,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun archiveCompletedTasks(tasksToArchive: List<TaskItem>) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val targets = tasksToArchive.filter { it.done && !it.archived }
        if (targets.isEmpty()) return

        val targetIds = targets.map { it.id }.toSet()
        val previousTasks = state.tasks
        _uiState.update { current ->
            current.copy(
                tasks = current.tasks.map { item ->
                    if (targetIds.contains(item.id)) item.copy(archived = true) else item
                }
            )
        }
        viewModelScope.launch {
            tasksRepository.archiveTasks(
                username = user.username,
                tasks = targets
            ).onSuccess {
                _uiState.update {
                    it.copy(
                        tasksSnackbarMessage = appContext.getString(
                            R.string.tasks_archived_bulk_done,
                            targets.size
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        tasks = previousTasks,
                        tasksSnackbarMessage = err.message ?: TasksErrorFormatter.formatArabicError(err)
                    )
                }
            }
        }
    }

    fun showTasksSnackbar(message: String) {
        if (message.isBlank()) return
        _uiState.update { it.copy(tasksSnackbarMessage = message) }
    }

    fun consumeTasksSnackbar() {
        _uiState.update { it.copy(tasksSnackbarMessage = null) }
    }

    fun logout() {
        messagesListenerJob?.cancel()
        messagesListenerJob = null
        tasksListenerJob?.cancel()
        tasksListenerJob = null
        automationsListenerJob?.cancel()
        automationsListenerJob = null
        messagesRepository.stopObserving()
        tasksRepository.stopObserving(clearData = true)
        tasksRepository.stopObservingAiState()
        automationsRepository.stopObserving(clearData = true)
        tasksRepository.signOut()
        stopRecordingCleanup()
        MessageSyncController.stopAllOnLogout(appContext)
        ProfileCache.clear()
        sessionStore.clear()
        _uiState.value = OfficeUiState(
            notificationsServiceEnabled = sessionStore.isNotificationsServiceEnabled()
        )
    }

    fun refreshGroupMessages() {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            launch {
                ProfileCache.ensureLoaded(firestoreRepository, user.username, forceRefresh = false)
            }
            if (FirestoreBackoffTracker.isQuotaCoolingDown()) {
                _uiState.update {
                    it.copy(chatError = FirestoreBackoffTracker.formatBackoffMessage())
                }
                return@launch
            }
            messagesRepository.restartIfDisconnected(user.username)
        }
    }

    fun toggleNotificationsService() {
        // The chat (and its background message polling) is gone; this switch is inert now.
        _uiState.update { it.copy(notificationsServiceEnabled = false) }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        // Notifications are only used by the daily task reminder now.
    }

    fun onDraftMessageChange(newValue: String) {
        _uiState.update {
            it.copy(
                draftMessage = newValue,
                chatError = null
            )
        }
    }

    fun toggleChatMode() {
        val current = _uiState.value
        val user = current.currentUser ?: return
        val nextEnabled = ChatMessageMode.normalize(current.chatMode) != ChatMessageMode.AI
        _uiState.update {
            it.copy(
                chatMode = if (nextEnabled) ChatMessageMode.AI else ChatMessageMode.DIRECT,
                targetEmployeeTrack = if (nextEnabled) it.targetEmployeeTrack else null
            )
        }
        viewModelScope.launch {
            tasksRepository.setAiEnabled(user.username, nextEnabled)
        }
    }

    fun attachPickedImage(uri: Uri) {
        if (_uiState.value.isProcessingImage || _uiState.value.isSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingImage = true, chatError = null) }
            try {
                when (val result = ImageProcessor.encodePickedImage(appContext, uri)) {
                    is ImageEncodeResult.Success -> {
                        _uiState.update {
                            it.copy(
                                pendingImageBase64 = result.base64,
                                pendingImageBitmap = result.previewBitmap,
                                isProcessingImage = false,
                                chatError = null
                            )
                        }
                    }
                    ImageEncodeResult.TooLarge -> {
                        _uiState.update {
                            it.copy(
                                isProcessingImage = false,
                                chatError = appContext.getString(R.string.chat_error_image_too_large)
                            )
                        }
                    }
                    ImageEncodeResult.Timeout -> {
                        _uiState.update {
                            it.copy(
                                isProcessingImage = false,
                                chatError = appContext.getString(R.string.chat_error_image_timeout)
                            )
                        }
                    }
                    is ImageEncodeResult.Failed -> {
                        val errResId = when (result.stage) {
                            ImageFailureStage.READ -> R.string.chat_error_image_read
                            ImageFailureStage.DECODE -> R.string.chat_error_image_decode
                            ImageFailureStage.COMPRESS -> R.string.chat_error_image_compress
                        }
                        _uiState.update {
                            it.copy(
                                isProcessingImage = false,
                                chatError = appContext.getString(errResId)
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isProcessingImage = false,
                        chatError = appContext.getString(R.string.chat_error_image_process)
                    )
                }
            } finally {
                _uiState.update { it.copy(isProcessingImage = false) }
            }
        }
    }

    fun onImagePickCancelled() {
        _uiState.update {
            it.copy(
                isProcessingImage = false,
                chatError = appContext.getString(R.string.chat_error_image_not_selected)
            )
        }
    }

    fun onImagePickLaunchFailed() {
        _uiState.update {
            it.copy(
                isProcessingImage = false,
                chatError = appContext.getString(R.string.chat_error_image_read)
            )
        }
    }

    fun clearPendingImage() {
        _uiState.update {
            it.copy(
                pendingImageBase64 = null,
                pendingImageBitmap = null
            )
        }
    }

    fun startReplyTo(message: ChatMessage) {
        _uiState.update {
            it.copy(
                replyingTo = message,
                chatError = null
            )
        }
    }

    fun clearReplyTarget() {
        _uiState.update {
            it.copy(replyingTo = null)
        }
    }

    fun toggleReaction(messageId: String, reactionType: ReactionType) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val target = state.messages.firstOrNull { it.id == messageId } ?: return
        val previousReactions = target.reactions
        val nextKey = ChatInteractionHelper.computeNextReactionKey(
            currentReactions = previousReactions,
            username = user.username,
            selectedType = reactionType
        )
        val optimisticReactions = ChatInteractionHelper.applyReactionChange(
            currentReactions = previousReactions,
            username = user.username,
            nextReactionKey = nextKey
        )

        _uiState.update { current ->
            current.copy(
                chatError = null,
                messages = current.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(reactions = optimisticReactions) else msg
                }
            )
        }

        viewModelScope.launch {
            runCatching {
                firestoreRepository.updateMessageReaction(
                    messageId = messageId,
                    username = user.username,
                    reactionKey = nextKey
                )
            }.onFailure { err ->
                _uiState.update { current ->
                    current.copy(
                        chatError = RestErrorFormatter.formatArabicRestError(
                            err = err,
                            operationPrefix = "تعذر تحديث التفاعل"
                        ),
                        messages = current.messages.map { msg ->
                            if (msg.id == messageId) msg.copy(reactions = previousReactions) else msg
                        }
                    )
                }
            }
        }
    }

    private fun buildReplyFields(replyTarget: ChatMessage?): Triple<String?, String?, String?> {
        if (replyTarget == null) return Triple(null, null, null)
        val preview = ChatInteractionHelper.formatReplyPreview(
            message = replyTarget,
            photoFallbackLabel = appContext.getString(R.string.chat_reply_photo_label),
            voiceFallbackFormat = { dur -> appContext.getString(R.string.chat_reply_voice_label, dur) }
        )
        return Triple(replyTarget.id, replyTarget.sender, preview)
    }

    fun selectTargetEmployeeTrack(track: TaskTrack?) {
        _uiState.update { current ->
            val next = if (track != null && current.targetEmployeeTrack?.id == track.id) null else track
            current.copy(targetEmployeeTrack = next)
        }
    }

    fun clearTargetEmployeeTrack() {
        _uiState.update { it.copy(targetEmployeeTrack = null) }
    }

    fun startChatWithEmployee(track: TaskTrack) {
        _uiState.update {
            it.copy(
                targetEmployeeTrack = track,
                selectedTab = AppTab.INSTRUCTIONS
            )
        }
        markChatRead()
    }

    /**
     * «تنفيذ» on a task or an automation no longer writes into a chat. It flags the task in
     * Firestore so the assistant picks it up and executes it, and the result is written back
     * on the same document (executionStatus / executionResult / executionCompletedAt).
     */
    fun requestTaskExecution(track: TaskTrack, task: TaskItem) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = tasksRepository.requestExecution(user.username, task.id)
            val message = if (result.isSuccess) {
                "تم إرسال طلب التنفيذ"
            } else {
                result.exceptionOrNull()?.message ?: "تعذر إرسال طلب التنفيذ"
            }
            _uiState.update { it.copy(tasksSnackbarMessage = message) }
        }
    }

    /** Row-level «تنفيذ» on the tasks page: same queue as the office screen. */
    fun requestTaskExecution(task: TaskItem) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = tasksRepository.requestExecution(user.username, task.id)
            val message = if (result.isSuccess) {
                "تم إرسال طلب التنفيذ"
            } else {
                result.exceptionOrNull()?.message ?: "تعذر إرسال طلب التنفيذ"
            }
            _uiState.update { it.copy(tasksSnackbarMessage = message) }
        }
    }

    fun sendTaskExecutionRequest(track: TaskTrack, task: TaskItem) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (!tasksRepository.aiEnabled.value) return
        val text = appContext.getString(
            R.string.virtual_office_execute_message,
            track.name,
            task.text
        ).trim()
        if (text.isEmpty()) return

        val mentions = (
            MentionParser.extractMentionedUsernames(text, profiles.value) +
                OfficeDirectory.ASSISTANT_USERNAME
            ).distinct()
        val docId = FirestoreRepository.generateRandomId()
        val nowMillis = System.currentTimeMillis()
        val nowIso = com.rhmvo.office.util.TimestampUtils.formatMillisToIso(nowMillis)
        val optimisticMessage = ChatMessage(
            id = docId,
            roomId = OfficeDirectory.GROUP_ROOM_ID,
            sender = user.username,
            text = text,
            mentions = mentions,
            createdAtIso = nowIso,
            createdAtMillis = nowMillis,
            mode = ChatMessageMode.AI,
            track = track.name,
            sendState = "sending"
        )

        _uiState.update {
            it.copy(
                selectedTab = AppTab.INSTRUCTIONS,
                targetEmployeeTrack = track,
                chatError = null,
                messages = it.messages + optimisticMessage
            )
        }
        markChatRead()

        viewModelScope.launch {
            runCatching {
                firestoreRepository.sendMessage(
                    roomId = OfficeDirectory.GROUP_ROOM_ID,
                    sender = user.username,
                    text = text,
                    mentions = mentions,
                    mode = ChatMessageMode.AI,
                    track = track.name,
                    documentId = docId
                )
            }.onSuccess {
                _uiState.update { cur ->
                    cur.copy(
                        messages = cur.messages.map { m ->
                            if (m.id == docId && m.sendState == "sending") m.copy(sendState = "confirmed") else m
                        }
                    )
                }
            }.onFailure { err ->
                val msg = RestErrorFormatter.formatArabicRestError(
                    err = err,
                    operationPrefix = "تعذر إرسال طلب التنفيذ"
                )
                _uiState.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.id == docId && it.sendState != "sent" },
                        chatError = msg
                    )
                }
            }
        }
    }

    fun sendMessage() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val rawText = state.draftMessage.trim()
        val imageBase64 = state.pendingImageBase64
        val imageBitmap = state.pendingImageBitmap
        val replyTarget = state.replyingTo
        if ((rawText.isEmpty() && imageBase64 == null) || state.isSending || state.isProcessingImage) return

        val targetTrack = state.targetEmployeeTrack
        val replyPersonaTrack = if (replyTarget != null &&
            replyTarget.sender.equals(OfficeDirectory.ASSISTANT_USERNAME, ignoreCase = true)
        ) {
            val replyIdx = state.messages.indexOfFirst { it.id == replyTarget.id }
            val preceding = if (replyIdx > 0) state.messages.subList(0, replyIdx) else emptyList()
            val quotedOfReply = replyTarget.replyToId?.let { qid ->
                state.messages.firstOrNull { it.id == qid }
            }
            EmployeePersonaHelper.resolveTrackNameWithContext(
                message = replyTarget,
                quotedMessage = quotedOfReply,
                precedingMessages = preceding,
                tracks = state.tracks
            )
        } else {
            null
        }
        val activeTrackName = targetTrack?.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: replyPersonaTrack
            ?: EmployeePersonaHelper.extractTrackNameFromText(rawText, state.tracks)

        val text = when {
            targetTrack != null && rawText.isNotBlank() ->
                EmployeePersonaHelper.buildDirectedMessageText(targetTrack.name, rawText)
            replyPersonaTrack != null && rawText.isNotBlank() ->
                EmployeePersonaHelper.buildDirectedMessageText(replyPersonaTrack, rawText)
            targetTrack != null ->
                EmployeePersonaHelper.formatPersonaDisplayName(targetTrack.name)
            else -> rawText
        }

        val aiEnabled = tasksRepository.aiEnabled.value
        val parsedMentions = MentionParser.extractMentionedUsernames(text, profiles.value)
        val mentions = if (aiEnabled && (activeTrackName != null || replyPersonaTrack != null)) {
            (parsedMentions + OfficeDirectory.ASSISTANT_USERNAME).distinct()
        } else {
            parsedMentions
        }
        val (replyToId, replyToSender, replyToPreview) = buildReplyFields(replyTarget)
        val messageMode = if (aiEnabled && (targetTrack != null || replyPersonaTrack != null)) {
            ChatMessageMode.AI
        } else {
            ChatMessageMode.normalize(state.chatMode)
        }
        val docId = FirestoreRepository.generateRandomId()
        if (imageBase64 != null) {
            localMediaCache[docId] = Pair(imageBase64, null)
            MediaFileCache.put(appContext, docId, imageBase64)
        }

        val nowMillis = System.currentTimeMillis()
        val nowIso = com.rhmvo.office.util.TimestampUtils.formatMillisToIso(nowMillis)
        val optimisticMessage = ChatMessage(
            id = docId,
            roomId = OfficeDirectory.GROUP_ROOM_ID,
            sender = user.username,
            text = text,
            mentions = mentions,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToPreview = replyToPreview,
            hasImage = imageBase64 != null,
            imageBase64 = imageBase64,
            createdAtIso = nowIso,
            createdAtMillis = nowMillis,
            mode = messageMode,
            track = activeTrackName,
            sendState = "sending"
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSending = true,
                    draftMessage = "",
                    replyingTo = null,
                    pendingImageBase64 = null,
                    pendingImageBitmap = null,
                    chatError = null,
                    messages = it.messages + optimisticMessage
                )
            }
            runCatching {
                firestoreRepository.sendMessage(
                    roomId = OfficeDirectory.GROUP_ROOM_ID,
                    sender = user.username,
                    text = text,
                    mentions = mentions,
                    replyToId = replyToId,
                    replyToSender = replyToSender,
                    replyToPreview = replyToPreview,
                    imageBase64 = imageBase64,
                    mode = messageMode,
                    track = activeTrackName,
                    documentId = docId
                )
            }.onSuccess {
                _uiState.update { cur ->
                    cur.copy(
                        isSending = false,
                        messages = cur.messages.map { m ->
                            if (m.id == docId && m.sendState == "sending") m.copy(sendState = "confirmed") else m
                        }
                    )
                }
            }.onFailure { err ->
                val sendPrefix = if (imageBase64 != null) {
                    appContext.getString(R.string.chat_error_image_send_prefix)
                } else {
                    "تعذر إرسال الرسالة"
                }
                val msg = if (err is PayloadTooLargeException) {
                    appContext.getString(R.string.chat_error_doc_too_large)
                } else {
                    RestErrorFormatter.formatArabicRestError(
                        err = err,
                        operationPrefix = sendPrefix
                    )
                }
                _uiState.update { current ->
                    current.copy(
                        isSending = false,
                        messages = current.messages.filterNot { it.id == docId && it.sendState != "sent" },
                        draftMessage = current.draftMessage.ifBlank { rawText },
                        replyingTo = current.replyingTo ?: replyTarget,
                        pendingImageBase64 = current.pendingImageBase64 ?: imageBase64,
                        pendingImageBitmap = current.pendingImageBitmap ?: imageBitmap,
                        chatError = msg
                    )
                }
            }
        }
    }

    fun startVoiceRecording() {
        val state = _uiState.value
        if (state.isRecordingVoice || state.isSending || state.currentUser == null) return

        voiceDraft = null
        VoiceRecordingSignals.draftReady.value = false
        VoiceRecordingSignals.draftPlaying.value = false
        val started = voiceRecorder.startRecording {
            viewModelScope.launch { keepVoiceAsDraftAtLimit() }
        }
        if (!started) {
            _uiState.update {
                it.copy(chatError = appContext.getString(R.string.chat_error_audio_record))
            }
            return
        }

        _uiState.update {
            it.copy(
                isRecordingVoice = true,
                recordingElapsedSec = 0,
                chatError = null
            )
        }

        recordingTimerJob?.cancel()
        VoiceRecordingSignals.levels.value = emptyList()
        VoiceRecordingSignals.paused.value = false
        VoiceRecordingSignals.onTogglePause = { toggleVoicePause() }
        recordingTimerJob = viewModelScope.launch {
            var elapsedMs = 0L
            while (isActive) {
                delay(100L)
                if (VoiceRecordingSignals.paused.value) continue
                elapsedMs += 100L
                val level = voiceRecorder.currentLevel()
                VoiceRecordingSignals.levels.value = (VoiceRecordingSignals.levels.value + level).takeLast(48)
                if (elapsedMs % 1000L == 0L) {
                    _uiState.update { it.copy(recordingElapsedSec = (elapsedMs / 1000L).toInt()) }
                }
            }
        }
    }

    private var voiceDraft: VoiceRecordResult.Success? = null
    private var voiceDraftPlayer: com.rhmvo.office.util.VoicePlayerManager? = null

    private suspend fun keepVoiceAsDraftAtLimit() {
        if (!_uiState.value.isRecordingVoice || voiceDraft != null) return
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        when (val result = voiceRecorder.stopAndEncode()) {
            is VoiceRecordResult.Success -> {
                voiceDraft = result
                VoiceRecordingSignals.paused.value = true
                VoiceRecordingSignals.draftPlaying.value = false
                VoiceRecordingSignals.draftReady.value = true
                _uiState.update {
                    it.copy(
                        recordingElapsedSec = result.durationSec,
                        chatError = "وصل التسجيل لأقصى حجم مسموح ولم يُرسل. استمع إليه ثم أرسله أو احذفه."
                    )
                }
            }
            else -> {
                VoiceRecordingSignals.paused.value = false
                _uiState.update {
                    it.copy(
                        isRecordingVoice = false,
                        recordingElapsedSec = 0,
                        chatError = appContext.getString(R.string.chat_error_audio_too_large)
                    )
                }
            }
        }
    }

    private fun toggleDraftPlayback() {
        val draft = voiceDraft ?: return
        val player = voiceDraftPlayer ?: com.rhmvo.office.util.VoicePlayerManager(appContext, viewModelScope).also { p ->
            voiceDraftPlayer = p
            viewModelScope.launch {
                p.playbackState.collect { st ->
                    VoiceRecordingSignals.draftPlaying.value = st.activeMessageId == "voice_draft" && st.isPlaying
                }
            }
        }
        player.togglePlayPause(
            messageId = "voice_draft",
            audioBase64 = draft.base64,
            fallbackDurationSec = draft.durationSec,
            onError = {
                _uiState.update { it.copy(chatError = appContext.getString(R.string.chat_error_audio_play)) }
            }
        )
    }

    private fun clearVoiceDraft() {
        voiceDraft = null
        voiceDraftPlayer?.stop()
        VoiceRecordingSignals.draftReady.value = false
        VoiceRecordingSignals.draftPlaying.value = false
    }

    fun toggleVoicePause() {
        if (!_uiState.value.isRecordingVoice) return
        if (voiceDraft != null) {
            toggleDraftPlayback()
            return
        }
        if (VoiceRecordingSignals.paused.value) {
            if (voiceRecorder.resume()) VoiceRecordingSignals.paused.value = false
        } else {
            if (voiceRecorder.pause()) VoiceRecordingSignals.paused.value = true
        }
    }

    fun stopAndSendVoiceRecording() {
        val state = _uiState.value
        if (!state.isRecordingVoice) return
        val user = state.currentUser ?: return
        val replyTarget = state.replyingTo
        val targetTrackName = state.targetEmployeeTrack?.name
        val aiEnabled = tasksRepository.aiEnabled.value
        val messageMode = if (aiEnabled && targetTrackName != null) {
            ChatMessageMode.AI
        } else {
            ChatMessageMode.normalize(state.chatMode)
        }
        val voiceMentions = if (aiEnabled && targetTrackName != null) {
            listOf(OfficeDirectory.ASSISTANT_USERNAME)
        } else {
            emptyList()
        }
        val voiceText = if (targetTrackName != null) {
            EmployeePersonaHelper.formatPersonaDisplayName(targetTrackName)
        } else {
            ""
        }
        val (replyToId, replyToSender, replyToPreview) = buildReplyFields(replyTarget)

        recordingTimerJob?.cancel()
        recordingTimerJob = null
        VoiceRecordingSignals.paused.value = false
        val draftToSend = voiceDraft
        clearVoiceDraft()
        _uiState.update {
            it.copy(
                isRecordingVoice = false,
                recordingElapsedSec = 0,
                replyingTo = null
            )
        }

        viewModelScope.launch {
            when (val result: VoiceRecordResult = draftToSend ?: voiceRecorder.stopAndEncode()) {
                is VoiceRecordResult.Success -> {
                    _uiState.update { it.copy(isSending = true, chatError = null) }
                    val docId = FirestoreRepository.generateRandomId()
                    localMediaCache[docId] = Pair(null, result.base64)
                    MediaFileCache.put(appContext, docId, result.base64)
                    runCatching {
                        firestoreRepository.sendMessage(
                            roomId = OfficeDirectory.GROUP_ROOM_ID,
                            sender = user.username,
                            text = voiceText,
                            mentions = voiceMentions,
                            replyToId = replyToId,
                            replyToSender = replyToSender,
                            replyToPreview = replyToPreview,
                            audioBase64 = result.base64,
                            audioDurationSec = result.durationSec,
                            mode = messageMode,
                            track = targetTrackName,
                            documentId = docId
                        )
                    }.onSuccess {
                        _uiState.update { it.copy(isSending = false) }
                    }.onFailure { err ->
                        val msg = if (err is PayloadTooLargeException) {
                            appContext.getString(R.string.chat_error_doc_too_large)
                        } else {
                            RestErrorFormatter.formatArabicRestError(
                                err = err,
                                operationPrefix = "تعذر إرسال الرسالة الصوتية"
                            )
                        }
                        _uiState.update {
                            it.copy(
                                isSending = false,
                                replyingTo = it.replyingTo ?: replyTarget,
                                chatError = msg
                            )
                        }
                    }
                }
                VoiceRecordResult.TooLarge -> {
                    _uiState.update {
                        it.copy(chatError = appContext.getString(R.string.chat_error_audio_too_large))
                    }
                }
                VoiceRecordResult.EmptyOrTooShort, VoiceRecordResult.Failed -> {
                    _uiState.update {
                        it.copy(chatError = appContext.getString(R.string.chat_error_audio_record))
                    }
                }
            }
        }
    }

    fun cancelVoiceRecording() {
        stopRecordingCleanup()
    }

    fun showMicPermissionDeniedError() {
        _uiState.update {
            it.copy(chatError = appContext.getString(R.string.chat_error_mic_permission))
        }
    }

    fun showAudioPlaybackError() {
        _uiState.update {
            it.copy(chatError = appContext.getString(R.string.chat_error_audio_play))
        }
    }

    private fun stopRecordingCleanup() {
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        voiceRecorder.cancelRecording()
        clearVoiceDraft()
        VoiceRecordingSignals.paused.value = false
        _uiState.update {
            it.copy(
                isRecordingVoice = false,
                recordingElapsedSec = 0
            )
        }
    }

    fun loadFullMediaForMessage(messageId: String) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val target = state.messages.firstOrNull { it.id == messageId } ?: return
        if ((target.hasImage && !target.imageBase64.isNullOrBlank()) ||
            (target.hasAudio && !target.audioBase64.isNullOrBlank())
        ) {
            return
        }
        if (!loadingMediaIds.add(messageId)) return

        viewModelScope.launch {
            try {
                val cached = MediaFileCache.get(appContext, messageId)
                if (cached != null) {
                    _uiState.update { current ->
                        current.copy(
                            messages = current.messages.map { msg ->
                                if (msg.id == messageId) {
                                    if (target.hasImage) msg.copy(imageBase64 = cached)
                                    else if (target.hasAudio) msg.copy(audioBase64 = cached)
                                    else msg
                                } else msg
                            }
                        )
                    }
                    return@launch
                }

                val fieldPath = when {
                    target.hasImage -> "imageBase64"
                    target.hasAudio -> "audioBase64"
                    else -> return@launch
                }

                runCatching {
                    firestoreRepository.fetchMessageField(messageId, fieldPath, user.username)
                }.onSuccess { fetched ->
                    if (!fetched.isNullOrBlank()) {
                        MediaFileCache.put(appContext, messageId, fetched)
                        _uiState.update { current ->
                            current.copy(
                                messages = current.messages.map { msg ->
                                    if (msg.id == messageId) {
                                        if (target.hasImage) msg.copy(imageBase64 = fetched)
                                        else msg.copy(audioBase64 = fetched)
                                    } else msg
                                }
                            )
                        }
                    }
                }
            } finally {
                loadingMediaIds.remove(messageId)
            }
        }
    }

    private fun attachLocalMedia(message: ChatMessage): ChatMessage {
        val cached = localMediaCache[message.id]
        val diskFallback = if ((message.hasImage && message.imageBase64.isNullOrBlank() && cached?.first.isNullOrBlank()) ||
            (message.hasAudio && message.audioBase64.isNullOrBlank() && cached?.second.isNullOrBlank())
        ) {
            MediaFileCache.get(appContext, message.id)
        } else {
            null
        }
        val resolvedImage = message.imageBase64
            ?: cached?.first
            ?: if (message.hasImage) diskFallback else null
        val resolvedAudio = message.audioBase64
            ?: cached?.second
            ?: if (message.hasAudio && !message.hasImage) diskFallback else null
        return message.copy(
            imageBase64 = resolvedImage,
            audioBase64 = resolvedAudio
        )
    }

    override fun onCleared() {
        super.onCleared()
        messagesListenerJob?.cancel()
        tasksListenerJob?.cancel()
        automationsListenerJob?.cancel()
        recordingTimerJob?.cancel()
        voiceRecorder.cancelRecording()
    }
}


