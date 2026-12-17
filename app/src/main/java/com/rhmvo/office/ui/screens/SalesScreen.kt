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
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import com.rhmvo.office.data.SalesClient
import com.rhmvo.office.data.SalesClientsRepository
import com.rhmvo.office.model.OfficeMember
import kotlinx.coroutines.launch

/**
 * «المبيعات» — the sales page, native inside the app instead of the old web tab.
 * Same fields the web page carried: client name, company, website, needs, notes, WhatsApp numbers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(currentUser: OfficeMember) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var clients by remember { mutableStateOf<List<SalesClient>>(emptyList()) }
    var editing by remember { mutableStateOf<SalesClient?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var draftCompany by remember { mutableStateOf("") }
    var draftWebsite by remember { mutableStateOf("") }
    var draftNeeds by remember { mutableStateOf("") }
    var draftNotes by remember { mutableStateOf("") }
    var draftWhatsapps by remember { mutableStateOf("") }

    fun openEditor(client: SalesClient?) {
        editing = client
        draftName = client?.name.orEmpty()
        draftCompany = client?.company.orEmpty()
        draftWebsite = client?.website.orEmpty()
        draftNeeds = client?.needs?.joinToString("\n").orEmpty()
        draftNotes = client?.notes.orEmpty()
        draftWhatsapps = client?.whatsapps?.joinToString("\n").orEmpty()
        showEditor = true
    }

    fun persist(next: List<SalesClient>) {
        clients = next
        errorMessage = null
        scope.launch {
            val result = SalesClientsRepository.save(context, currentUser.username, next)
            if (result.isFailure) {
                errorMessage = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "تعذر حفظ بيانات العملاء."
            }
        }
    }

    LaunchedEffect(currentUser.username) {
        isLoading = true
        val result = SalesClientsRepository.load(context, currentUser.username)
        isLoading = false
        result.onSuccess { clients = it }
        result.onFailure { error ->
            errorMessage = error.message?.takeIf { it.isNotBlank() } ?: "تعذر تحميل بيانات العملاء."
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (editing == null) "عميل جديد" else "تعديل بيانات العميل",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        label = { Text(text = "اسم العميل") }
                    )
                    OutlinedTextField(
                        value = draftCompany,
                        onValueChange = { draftCompany = it },
                        singleLine = true,
                        label = { Text(text = "الشركة") }
                    )
                    OutlinedTextField(
                        value = draftWebsite,
                        onValueChange = { draftWebsite = it },
                        singleLine = true,
                        label = { Text(text = "الموقع") }
                    )
                    OutlinedTextField(
                        value = draftWhatsapps,
                        onValueChange = { draftWhatsapps = it },
                        label = { Text(text = "أرقام واتساب (كل رقم في سطر)") },
                        maxLines = 3
                    )
                    OutlinedTextField(
                        value = draftNeeds,
                        onValueChange = { draftNeeds = it },
                        label = { Text(text = "الاحتياجات (كل بند في سطر)") },
                        maxLines = 5
                    )
                    OutlinedTextField(
                        value = draftNotes,
                        onValueChange = { draftNotes = it },
                        label = { Text(text = "معلومات") },
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = draftName.trim()
                        if (name.isEmpty()) return@TextButton
                        val client = SalesClient(
                            id = editing?.id ?: SalesClientsRepository.newId(),
                            name = name,
                            company = draftCompany.trim(),
                            website = draftWebsite.trim(),
                            needs = draftNeeds.split("\n").map { it.trim() }.filter { it.isNotEmpty() },
                            notes = draftNotes.trim(),
                            whatsapps = draftWhatsapps
                                .split("\n", ",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                        )
                        val next = if (editing == null) {
                            clients + client
                        } else {
                            clients.map { if (it.id == client.id) client else it }
                        }
                        persist(next)
                        showEditor = false
                    }
                ) {
                    Text(text = "حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) {
                    Text(text = "إلغاء")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { openEditor(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("sales_add_client")
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = "عميل جديد")
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "مركز المبيعات",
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
            Text(
                text = "أهم العملاء",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    isLoading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }

                    clients.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "مفيش عملاء لسه. اضغط + لإضافة أول عميل.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("sales_clients_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(clients, key = { it.id }) { client ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = client.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (client.company.isNotBlank()) {
                                                Text(
                                                    text = client.company,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { openEditor(client) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "تعديل",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                persist(clients.filterNot { it.id == client.id })
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "حذف",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (client.website.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = client.website,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    if (client.whatsapps.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "واتساب: " + client.whatsapps.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    if (client.needs.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HorizontalDivider()
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "الاحتياجات",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        client.needs.forEach { need ->
                                            Text(
                                                text = "• $need",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }

                                    if (client.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "معلومات",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = client.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
