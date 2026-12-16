package com.rhmvo.office.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.rhmvo.office.R
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.OfficeMember
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.notifications.ReminderScheduler
import com.rhmvo.office.ui.components.UserAvatar
import com.rhmvo.office.ui.theme.WhatsAppActionGreen
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentUser: OfficeMember,
    profiles: Map<String, UserProfile>,
    isUpdatingMyPhoto: Boolean,
    isUpdatingAssistantPhoto: Boolean,
    errorMessage: String?,
    snackbarMessage: String?,
    onPickPhoto: (targetIsAssistant: Boolean, uri: Uri) -> Unit,
    onResetToDefault: (targetIsAssistant: Boolean) -> Unit,
    onSnackbarConsumed: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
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

    val isBusy = isUpdatingMyPhoto || isUpdatingAssistantPhoto
    BackHandler(enabled = !isBusy) {
        onBack()
    }

    var chooserTargetIsAssistant by remember { mutableStateOf<Boolean?>(null) }
    var pendingPickerIsAssistant by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickPhoto(pendingPickerIsAssistant, uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null) {
            onPickPhoto(pendingPickerIsAssistant, capturedUri)
        }
    }

    chooserTargetIsAssistant?.let { targetIsAssistant ->
        AlertDialog(
            onDismissRequest = { chooserTargetIsAssistant = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_choose_source_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            chooserTargetIsAssistant = null
                            pendingPickerIsAssistant = targetIsAssistant
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_source_gallery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.settings_source_gallery))
                    }

                    OutlinedButton(
                        onClick = {
                            chooserTargetIsAssistant = null
                            pendingPickerIsAssistant = targetIsAssistant
                            val launched = runCatching {
                                val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
                                val captureFile = File(captureDir, "avatar_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    captureFile
                                )
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            }.isSuccess
                            if (!launched) {
                                pendingCameraUri = null
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_source_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.settings_source_camera))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { chooserTargetIsAssistant = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(text = stringResource(R.string.settings_cancel))
                }
            }
        )
    }

    val myDisplayName = ProfileCache.resolveDisplayName(currentUser.username, profiles)
    val myPhotoBase64 = ProfileCache.resolvePhotoBase64(currentUser.username, profiles)
    val showAssistantSection = OfficeDirectory.canEditAssistantPhoto(currentUser.username)
    val assistantMember = OfficeDirectory.findMember(OfficeDirectory.ASSISTANT_USERNAME)
    val assistantDisplayName = ProfileCache.resolveDisplayName(OfficeDirectory.ASSISTANT_USERNAME, profiles)
    val assistantPhotoBase64 = ProfileCache.resolvePhotoBase64(OfficeDirectory.ASSISTANT_USERNAME, profiles)

    Scaffold(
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
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back_cd)
                        )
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
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("settings_error_text")
                        )
                    }
                }

                AvatarSettingsCard(
                    sectionTitle = stringResource(R.string.settings_my_photo_section),
                    accountDisplayName = myDisplayName,
                    accountUsername = currentUser.username,
                    photoBase64 = myPhotoBase64,
                    badgeColor = currentUser.badgeColor,
                    isUpdating = isUpdatingMyPhoto,
                    onChangePhotoClick = { chooserTargetIsAssistant = false },
                    onResetDefaultClick = { onResetToDefault(false) },
                    testTagPrefix = "settings_my"
                )

                if (showAssistantSection && assistantMember != null) {
                    AvatarSettingsCard(
                        sectionTitle = stringResource(R.string.settings_assistant_photo_section),
                        accountDisplayName = assistantDisplayName,
                        accountUsername = assistantMember.username,
                        photoBase64 = assistantPhotoBase64,
                        badgeColor = assistantMember.badgeColor,
                        isUpdating = isUpdatingAssistantPhoto,
                        onChangePhotoClick = { chooserTargetIsAssistant = true },
                        onResetDefaultClick = { onResetToDefault(true) },
                        testTagPrefix = "settings_assistant"
                    )
                }

                DailyReminderCard()
            }
        }
    }
}

@Composable
private fun AvatarSettingsCard(
    sectionTitle: String,
    accountDisplayName: String,
    accountUsername: String,
    photoBase64: String?,
    badgeColor: androidx.compose.ui.graphics.Color,
    isUpdating: Boolean,
    onChangePhotoClick: () -> Unit,
    onResetDefaultClick: () -> Unit,
    testTagPrefix: String
) {
    val hasCustomPhoto = !photoBase64.isNullOrBlank()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_section_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    UserAvatar(
                        displayName = accountDisplayName,
                        photoBase64 = photoBase64,
                        badgeColor = badgeColor,
                        size = 84.dp,
                        username = accountUsername,
                        contentDescription = sectionTitle
                    )
                    if (isUpdating) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = WhatsAppActionGreen
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = accountDisplayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "@$accountUsername",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (hasCustomPhoto) R.string.settings_custom_photo_active
                            else R.string.settings_default_pixel_active
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasCustomPhoto) WhatsAppActionGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onChangePhotoClick,
                    enabled = !isUpdating,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppActionGreen,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_change_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_change_photo),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onResetDefaultClick,
                    enabled = !isUpdating && hasCustomPhoto,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_reset_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_reset_default),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyReminderCard() {
    val context = LocalContext.current
    var reminderTime by remember { mutableStateOf(ReminderScheduler.getTime(context)) }
    var showDialog by remember { mutableStateOf(false) }
    var draftTime by remember { mutableStateOf(reminderTime) }
    var errorText by remember { mutableStateOf<String?>(null) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "وقت تذكير المهام",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftTime,
                        onValueChange = {
                            draftTime = it
                            errorText = null
                        },
                        singleLine = true,
                        label = { Text(text = "مثال: 10:00") }
                    )
                    if (errorText != null) {
                        Text(
                            text = errorText.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = draftTime.trim()
                        if (ReminderScheduler.isValidTime(trimmed)) {
                            reminderTime = trimmed
                            ReminderScheduler.setTime(context, trimmed)
                            showDialog = false
                        } else {
                            errorText = "اكتب الوقت بالشكل ده: 10:00"
                        }
                    }
                ) {
                    Text(text = "حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = "إلغاء")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "تذكير المهام اليومي",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "المهام اللي عليها نجمة بيتم تذكيرك بيها كل يوم الساعة " + reminderTime + " على كل الأجهزة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    draftTime = reminderTime
                    showDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(text = "تغيير وقت التذكير")
            }
        }
    }
}
