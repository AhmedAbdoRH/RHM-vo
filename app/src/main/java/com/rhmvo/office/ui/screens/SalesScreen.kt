package com.rhmvo.office.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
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
 * Same fields the web page carried: client name, company, website, needs, notes, concerns and
 * WhatsApp numbers, with the same five-part control row and the arrow that opens the detail.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(currentUser: OfficeMember) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var clients by remember { mutableStateOf<List<SalesClient>>(emptyList()) }
    var expandedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editing by remember { mutableStateOf<SalesClient?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var draftCompany by remember { mutableStateOf("") }
    var draftWebsite by remember { mutableStateOf("") }
    var draftNeeds by remember { mutableStateOf("") }
    var draftNotes by remember { mutableStateOf("") }
    var draftConcerns by remember { mutableStateOf("") }
    var draftWhatsapps by remember { mutableStateOf("") }

    fun openEditor(client: SalesClient?) {
        editing = client
        draftName = client?.name.orEmpty()
        draftCompany = client?.company.orEmpty()
        draftWebsite = client?.website.orEmpty()
        draftNeeds = client?.needs?.joinToString("\n").orEmpty()
        draftNotes = client?.notes?.joinToString("\n").orEmpty()
        draftConcerns = client?.concerns?.joinToString("\n").orEmpty()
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

    fun move(client: SalesClient, offset: Int) {
        val index = clients.indexOfFirst { it.id == client.id }
        val target = index + offset
        if (index < 0 || target < 0 || target >= clients.size) return
        val mutable = clients.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        persist(mutable)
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
                        label = { Text(text = "معلومات (كل بند في سطر)") },
                        maxLines = 5
                    )
                    OutlinedTextField(
                        value = draftConcerns,
                        onValueChange = { draftConcerns = it },
                        label = { Text(text = "المخاوف (كل بند في سطر)") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = draftName.trim()
                        if (name.isEmpty()) return@TextButton
                        fun lines(value: String) = value.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                        val client = SalesClient(
                            id = editing?.id ?: SalesClientsRepository.newId(),
                            name = name,
                            company = draftCompany.trim(),
                            website = draftWebsite.trim(),
                            needs = lines(draftNeeds),
                            notes = lines(draftNotes),
                            concerns = lines(draftConcerns),
                            whatsapps = lines(draftWhatsapps)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أهم العملاء",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (!isLoading && clients.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = clients.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(clients, key = { it.id }) { client ->
                            val index = clients.indexOfFirst { it.id == client.id }
                            SalesClientCard(
                                client = client,
                                isExpanded = client.id in expandedIds,
                                canMoveUp = index > 0,
                                canMoveDown = index >= 0 && index < clients.lastIndex,
                                onToggle = {
                                    expandedIds = if (client.id in expandedIds) {
                                        expandedIds - client.id
                                    } else {
                                        expandedIds + client.id
                                    }
                                },
                                onDelete = { persist(clients.filterNot { it.id == client.id }) },
                                onEdit = { openEditor(client) },
                                onCopy = {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("client", buildClientCopyText(client))
                                    )
                                    Toast.makeText(
                                        context,
                                        "تم نسخ بيانات العميل",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onMoveUp = { move(client, -1) },
                                onMoveDown = { move(client, 1) },
                                onRate = { stars ->
                                    persist(
                                        clients.map {
                                            if (it.id == client.id) it.copy(rating = stars) else it
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One client card. The header keeps identity on top (badge, name, the counted detail arrow and
 * the two contact buttons) and the secondary line underneath carries the company, the site and
 * the five-star rating, so nothing has to be squeezed to make room. The five controls keep their
 * own evenly weighted row.
 */
@Composable
private fun SalesClientCard(
    client: SalesClient,
    isExpanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRate: (Int) -> Unit
) {
    val detailCount = client.needs.size + client.notes.size +
        client.concerns.size + client.whatsapps.size
    val initial = client.name.trim().firstOrNull()?.toString() ?: "؟"
    val secondary = listOf(client.company.trim(), client.website.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
    val context = LocalContext.current
    val primaryNumber = client.whatsapps.firstOrNull()?.trim().orEmpty()
    val canContact = primaryNumber.count { it.isDigit() } >= 7

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 7.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = client.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                        ContactAction(
                            icon = Icons.Rounded.Call,
                            label = "اتصال",
                            tint = MaterialTheme.colorScheme.primary,
                            enabled = canContact,
                            onClick = { dialNumber(context, primaryNumber) }
                        )
                        ContactAction(
                            icon = Icons.Rounded.Chat,
                            label = "واتساب",
                            tint = WhatsAppGreen,
                            enabled = canContact,
                            onClick = { openWhatsApp(context, primaryNumber) }
                        )
                        Row(
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onToggle)
                                .background(
                                    if (isExpanded) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("sales_expand_" + client.id),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = detailCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isExpanded) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Icon(
                                imageVector = if (isExpanded) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = if (isExpanded) "طي" else "فتح التفاصيل",
                                tint = if (isExpanded) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (secondary.isNotEmpty()) {
                            Text(
                                text = secondary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        StarRating(rating = client.rating, onRate = onRate)
                    }
                }
            }

            if (isExpanded) {
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SalesSection(title = "الاحتياجات", items = client.needs)
                    SalesSection(title = "معلومات", items = client.notes)
                    SalesSection(title = "المخاوف", items = client.concerns)
                    if (client.whatsapps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "واتساب",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = client.whatsapps.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SalesControl(
                    icon = Icons.Rounded.Delete,
                    label = "حذف",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    onClick = onDelete
                )
                SalesControl(
                    icon = Icons.Rounded.Edit,
                    label = "تعديل",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onEdit
                )
                SalesControl(
                    icon = Icons.Rounded.ContentCopy,
                    label = "نسخ المحتوى",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sales_copy_" + client.id),
                    onClick = onCopy
                )
                SalesControl(
                    icon = Icons.Rounded.ArrowForward,
                    label = "تحريك لليمين",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    enabled = canMoveUp,
                    modifier = Modifier.weight(1f),
                    onClick = onMoveUp
                )
                SalesControl(
                    icon = Icons.Rounded.ArrowBack,
                    label = "تحريك لليسار",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    enabled = canMoveDown,
                    modifier = Modifier.weight(1f),
                    onClick = onMoveDown
                )
            }
        }
    }
}

/**
 * Five small stars. Tapping a star sets that rating; tapping the star that is already the rating
 * clears it back to zero.
 */
@Composable
private fun StarRating(rating: Int, onRate: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (star in 1..5) {
            val filled = star <= rating
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable { onRate(if (rating == star) 0 else star) }
                    .testTag("sales_star_" + star),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "تقييم " + star,
                    tint = if (filled) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private val WhatsAppGreen = Color(0xFF25D366)

/**
 * Call and WhatsApp, in the card header next to the identity. Disabled when the client has no
 * usable number, so the card keeps its shape and nothing fires a broken intent.
 */
@Composable
private fun ContactAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(28.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(17.dp)
        )
    }
}

/** Keeps a leading + so international numbers dial correctly, drops spaces and dashes. */
private fun dialableNumber(raw: String): String {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    if (digits.isEmpty()) return ""
    return if (trimmed.startsWith("+")) "+" + digits else digits
}

/** wa.me takes the number as digits only, no + and no spaces. */
private fun whatsAppNumber(raw: String): String = raw.filter { it.isDigit() }

private fun dialNumber(context: Context, raw: String) {
    val number = dialableNumber(raw)
    if (number.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number))
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "مفيش تطبيق اتصال على الجهاز", Toast.LENGTH_SHORT).show()
    }
}

private fun openWhatsApp(context: Context, raw: String) {
    val number = whatsAppNumber(raw)
    if (number.isEmpty()) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + number))
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "مفيش واتساب على الجهاز", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SalesControl(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(34.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun SalesSection(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(2.dp))
    items.forEach { item ->
        Row(modifier = Modifier.padding(vertical = 1.dp)) {
            Text(
                text = "•",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = item,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}

/**
 * One client's card as WhatsApp-ready text, the same idea as the old sales page's copy button.
 */
private fun buildClientCopyText(client: SalesClient): String {
    val builder = StringBuilder()
    builder.append(client.name.trim())
    if (client.company.isNotBlank()) builder.append(" — ").append(client.company.trim())
    if (client.website.isNotBlank()) builder.append("\nالموقع: ").append(client.website.trim())
    if (client.whatsapps.isNotEmpty()) {
        builder.append("\nواتساب: ").append(client.whatsapps.joinToString(" · "))
    }
    fun section(title: String, items: List<String>) {
        if (items.isEmpty()) return
        builder.append("\n\n").append(title).append(":")
        items.forEach { builder.append("\n• ").append(it) }
    }
    section("الاحتياجات", client.needs)
    section("معلومات", client.notes)
    section("المخاوف", client.concerns)
    return builder.toString()
}
