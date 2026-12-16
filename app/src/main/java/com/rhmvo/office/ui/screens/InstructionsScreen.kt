package com.rhmvo.office.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rhmvo.office.data.InstructionsRepository
import com.rhmvo.office.data.OfficeInstruction
import com.rhmvo.office.model.OfficeMember
import kotlinx.coroutines.launch

/**
 * «التعليمات» — the page that replaced the group chat.
 * The owner writes standing instructions here; the assistant reads them every morning
 * at 07:00 and follows them during the day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstructionsScreen(currentUser: OfficeMember) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var instructions by remember { mutableStateOf<List<OfficeInstruction>>(emptyList()) }
    var draftText by remember { mutableStateOf("") }
    var editingTarget by remember { mutableStateOf<OfficeInstruction?>(null) }
    var editingText by remember { mutableStateOf("") }

    fun persist(next: List<OfficeInstruction>) {
        instructions = next
        errorMessage = null
        isSaving = true
        scope.launch {
            val result = InstructionsRepository.save(context, currentUser.username, next)
            isSaving = false
            if (result.isFailure) {
                errorMessage = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "تعذر حفظ التعليمات، جرب تاني."
            }
        }
    }

    fun reload() {
        scope.launch {
            isLoading = true
            errorMessage = null
            val result = InstructionsRepository.load(context, currentUser.username)
            isLoading = false
            result.onSuccess { instructions = it }
            result.onFailure { error ->
                errorMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "تعذر تحميل التعليمات، جرب تاني."
            }
        }
    }

    LaunchedEffect(currentUser.username) {
        isLoading = true
        val result = InstructionsRepository.load(context, currentUser.username)
        isLoading = false
        result.onSuccess { instructions = it }
        result.onFailure { error ->
            errorMessage = error.message?.takeIf { it.isNotBlank() }
                ?: "تعذر تحميل التعليمات، جرب تاني."
        }
    }

    editingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { editingTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(text = "تعديل التعليمات", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text(text = "نص التعليمات") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = editingText.trim()
                        if (trimmed.isNotEmpty()) {
                            persist(
                                instructions.map { item ->
                                    if (item.id == target.id) item.copy(text = trimmed) else item
                                }
                            )
                        }
                        editingTarget = null
                    }
                ) {
                    Text(text = "حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTarget = null }) {
                    Text(text = "إلغاء")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "التعليمات",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = "الموظف بيقرا التعليمات دي كل يوم الصبح الساعة 7:00 وينفذها طول اليوم.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اكتب التعليمات بالعامية زي ما بتكلمه، وهو هيلتزم بيها كل يوم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = { reload() }) {
                            Text(text = "إعادة المحاولة")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    instructions.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "مفيش تعليمات لسه. اكتب أول تعليمات تحت.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("instructions_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(instructions, key = { it.id }) { instruction ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            start = 12.dp,
                                            end = 4.dp,
                                            top = 6.dp,
                                            bottom = 6.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Switch(
                                            checked = instruction.active,
                                            onCheckedChange = { checked ->
                                                persist(
                                                    instructions.map { item ->
                                                        if (item.id == instruction.id) {
                                                            item.copy(active = checked)
                                                        } else {
                                                            item
                                                        }
                                                    }
                                                )
                                            }
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = instruction.text,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (instruction.active) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        IconButton(
                                            onClick = {
                                                editingTarget = instruction
                                                editingText = instruction.text
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "تعديل",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                persist(instructions.filterNot { it.id == instruction.id })
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "حذف",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("instruction_input"),
                    placeholder = { Text(text = "اكتب تعليمات جديدة…") },
                    maxLines = 4
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val trimmed = draftText.trim()
                        if (trimmed.isEmpty()) return@IconButton
                        val nextOrder = (instructions.maxOfOrNull { it.order } ?: 0L) + 1L
                        persist(
                            instructions + OfficeInstruction(
                                id = InstructionsRepository.newId(),
                                text = trimmed,
                                active = true,
                                order = nextOrder
                            )
                        )
                        draftText = ""
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("instruction_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "إضافة تعليمات",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
