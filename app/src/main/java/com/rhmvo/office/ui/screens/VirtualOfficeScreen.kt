package com.rhmvo.office.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rhmvo.office.R
import com.rhmvo.office.model.EmployeePersonaHelper
import com.rhmvo.office.model.TaskItem
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.TaskTrackHelper
import com.rhmvo.office.ui.components.EmployeePersonaAvatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * One employee per task track.
 *
 * The employee is a view over live track data: its open tasks, its finished count and whether it
 * should be resting. Nothing here executes anything.
 */
data class VirtualOfficeEmployee(
    val track: TaskTrack,
    val openTasks: List<TaskItem>,
    val doneCount: Int,
    val colorIndex: Int
) {
    val isIdle: Boolean get() = openTasks.isEmpty()
}

/**
 * Seam for the real worker that comes later: an implementation receives a track and a task and is
 * responsible for actually carrying it out. Today the only implementation is the app chat relay,
 * which asks the assistant to start the work. A real worker plugs in here without touching the scene.
 */
interface VirtualOfficeWorkerGateway {
    fun requestExecution(track: TaskTrack, task: TaskItem)
}

object VirtualOfficePlanner {
    fun buildEmployees(
        tracks: List<TaskTrack>,
        tasks: List<TaskItem>
    ): List<VirtualOfficeEmployee> {
        val orderedTracks = tracks.sortedWith(compareBy({ it.order }, { it.name }))
        return orderedTracks.mapIndexed { index, track ->
            val trackTasks = TaskTrackHelper
                .tasksForTrack(tasks, track.id, tracks)
                .filter { !it.archived }
            VirtualOfficeEmployee(
                track = track,
                openTasks = trackTasks.filter { !it.done }.sortedBy { it.order },
                doneCount = trackTasks.count { it.done },
                colorIndex = index
            )
        }
    }
}

@Composable
fun VirtualOfficeScreen(
    tracks: List<TaskTrack>,
    tasks: List<TaskItem>,
    onAddTask: (TaskTrack, String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onExecuteTask: (TaskTrack, TaskItem) -> Unit,
    onChatWithEmployee: (TaskTrack) -> Unit,
    onOpenGroupChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val employees = remember(tracks, tasks) {
        VirtualOfficePlanner.buildEmployees(tracks, tasks)
    }
    val automationTrackIds = remember(tasks) {
        tasks.filter { it.isAutomation && !it.archived }
            .mapNotNull { task -> task.trackId?.trim()?.takeIf { it.isNotEmpty() } }
            .toSet()
    }
    var selectedTrackId by remember { mutableStateOf<String?>(null) }
    var sentTaskId by remember { mutableStateOf<String?>(null) }
    var cairoNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val officeContext = LocalContext.current
    val officeZoomPrefs = remember { officeContext.getSharedPreferences("office_prefs", android.content.Context.MODE_PRIVATE) }
    var officeZoom by remember { mutableFloatStateOf(officeZoomPrefs.getFloat("office_zoom_level", 1f)) }
    fun applyOfficeZoom(value: Float) {
        val clamped = value.coerceIn(0.4f, 1.4f)
        officeZoom = clamped
        officeZoomPrefs.edit().putFloat("office_zoom_level", clamped).apply()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cairoNowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(60_000L)
            cairoNowMillis = System.currentTimeMillis()
        }
    }

    val lightingPalette = remember(cairoNowMillis) {
        EgyptOfficeLighting.paletteForCairoTime(cairoNowMillis)
    }

    val selectedEmployee = employees.firstOrNull { it.track.id == selectedTrackId }
    val workingCount = employees.count { !it.isIdle }
    val openTasksCount = employees.sumOf { it.openTasks.size }
    val idleCount = employees.count { it.isIdle }

    val transition = rememberInfiniteTransition(label = "office-idle")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "office-idle-phase"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(lightingPalette.headerBg)
            .testTag("virtual_office_screen")
    ) {
        VirtualOfficeHeader(
            employeesCount = employees.size,
            workingCount = workingCount,
            openTasksCount = openTasksCount,
            idleCount = idleCount,
            palette = lightingPalette,
            onOpenGroupChat = onOpenGroupChat
        )
        OfficeZoomBar(zoom = officeZoom, onZoomChange = { applyOfficeZoom(it) })
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(lightingPalette.floorTileLight)
                .clipToBounds()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = officeZoom
                        scaleY = officeZoom
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
            ) {
                if (employees.isEmpty()) {
                    OfficeRoom(
                        employees = emptyList(),
                        phase = phase,
                        palette = lightingPalette,
                        onEmployeeClick = {},
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = lightingPalette.emptyCardBg,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = "لا توجد مسارات بعد. أضف مساراً من تبويب المهام ليظهر له موظف هنا.",
                            fontSize = 13.sp,
                            color = lightingPalette.headerTitle,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    OfficeRoom(
                        employees = employees,
                        phase = phase,
                        palette = lightingPalette,
                        automationTrackIds = automationTrackIds,
                        onEmployeeClick = { employee ->
                            sentTaskId = null
                            selectedTrackId = employee.track.id
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (selectedEmployee != null) {
        TrackEmployeeSheet(
            employee = selectedEmployee,
            allTracks = tracks,
            sentTaskId = sentTaskId,
            onDismiss = { selectedTrackId = null },
            onAddTask = { text, starred ->
                onAddTask(selectedEmployee.track, text, starred)
            },
            onDeleteTask = onDeleteTask,
            onChatWithEmployee = {
                val track = selectedEmployee.track
                selectedTrackId = null
                onChatWithEmployee(track)
            },
            onExecute = { task ->
                sentTaskId = task.id
                onExecuteTask(selectedEmployee.track, task)
                selectedTrackId = null
            }
        )
    }
}

@Composable
private fun OfficeZoomBar(
    zoom: Float,
    onZoomChange: (Float) -> Unit
) {
    val zoomLevels = listOf(0.4f, 0.6f, 0.8f, 1.0f, 1.2f, 1.4f)
    val currentZoomIndex = zoomLevels.indices.minByOrNull { kotlin.math.abs(zoomLevels[it] - zoom) } ?: 3
    fun stepZoom(delta: Int) {
        val newIndex = (currentZoomIndex + delta).coerceIn(0, zoomLevels.size - 1)
        onZoomChange(zoomLevels[newIndex])
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "حجم المكتب",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(2.dp))
        zoomLevels.forEach { level ->
            val selected = kotlin.math.abs(zoom - level) < 0.01f
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .clickable { onZoomChange(level) }
                    .testTag("office_zoom_" + (level * 100).toInt())
            ) {
                Text(
                    text = (level * 100).toInt().toString() + "%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        IconButton(modifier = Modifier.height(28.dp).width(28.dp), onClick = { stepZoom(-1) }) {
            Text(text = "−", style = MaterialTheme.typography.titleMedium)
        }
        IconButton(modifier = Modifier.height(28.dp).width(28.dp), onClick = { stepZoom(1) }) {
            Text(text = "+", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun VirtualOfficeHeader(
    employeesCount: Int,
    workingCount: Int,
    openTasksCount: Int,
    idleCount: Int,
    palette: OfficeLightingPalette,
    onOpenGroupChat: () -> Unit
) {
    Surface(
        color = palette.headerBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(
                    text = "RHM Digital Solutions",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.headerTitle
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = "لكل مسار موظف يعرف مهامه. اضغط على المكتب لعرض المهام وطلب تنفيذها.",
                    fontSize = 9.sp,
                    color = palette.headerSubtitle
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OfficeCounterChip(text = "$employeesCount موظف", palette = palette)
                    OfficeCounterChip(text = "$workingCount شغّال", palette = palette)
                    OfficeCounterChip(text = "$openTasksCount مهمة", palette = palette)
                    OfficeCounterChip(text = "$idleCount استراحة", palette = palette)
                    Spacer(modifier = Modifier.weight(1f))
                    OfficeChatEntry(onClick = onOpenGroupChat)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = palette.headerBorder)
        }
    }
}

@Composable
private fun OfficeCounterChip(
    text: String,
    palette: OfficeLightingPalette
) {
    Surface(
        color = palette.chipBg,
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = palette.chipText,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun OfficeChatEntry(onClick: () -> Unit) {
    Surface(
        color = Color(0xFF2E7D6F),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("virtual_office_group_chat_entry")
    ) {
        Text(
            text = stringResource(R.string.virtual_office_open_group_chat),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackEmployeeSheet(
    employee: VirtualOfficeEmployee,
    allTracks: List<TaskTrack>,
    sentTaskId: String?,
    onDismiss: () -> Unit,
    onAddTask: (String, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onChatWithEmployee: () -> Unit,
    onExecute: (TaskItem) -> Unit
) {
    val shirtColor = remember(employee, allTracks) {
        EmployeePersonaHelper.resolveTrackColor(employee.track, allTracks)
    }
    var newTaskDraft by remember(employee.track.id) { mutableStateOf("") }
    var isStarred by remember(employee.track.id) { mutableStateOf(false) }
    val canSubmitTask = newTaskDraft.isNotBlank()

    fun submitTask() {
        val trimmed = newTaskDraft.trim()
        if (trimmed.isEmpty()) return
        onAddTask(trimmed, isStarred)
        newTaskDraft = ""
        isStarred = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmployeePersonaAvatar(
                    shirtColor = shirtColor,
                    hairIndex = employee.colorIndex % 4,
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "موظف مسار ${employee.track.name}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (employee.openTasks.isEmpty()) {
                            "لا توجد مهام مفتوحة على هذا المسار الآن، فالموظف في الاستراحة."
                        } else {
                            "${employee.openTasks.size} مهمة مفتوحة • ${employee.doneCount} مكتملة"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onChatWithEmployee,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("virtual_office_chat_with_${employee.track.id}")
            ) {
                Text(
                    text = stringResource(R.string.virtual_office_chat_with_employee),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = newTaskDraft,
                    onValueChange = { newTaskDraft = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.virtual_office_add_task_hint, employee.track.name),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSubmitTask) submitTask() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("virtual_office_add_task_input")
                )
                IconButton(
                    onClick = { isStarred = !isStarred },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("virtual_office_star_task_button")
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = stringResource(R.string.tasks_star_toggle_cd),
                        tint = if (isStarred) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledIconButton(
                    onClick = { submitTask() },
                    enabled = canSubmitTask,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("virtual_office_add_task_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.virtual_office_add_task_cd)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (employee.openTasks.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(employee.openTasks, key = { it.id }) { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.text,
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onExecute(task) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("virtual_office_execute_${task.id}")
                            ) {
                                Text(text = "تنفيذ", fontSize = 11.sp)
                            }
                            IconButton(
                                onClick = { onDeleteTask(task.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("virtual_office_delete_${task.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.tasks_delete_cd),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
