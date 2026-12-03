package com.ayushshankhdhar.messq.presentation.student

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayushshankhdhar.messq.BuildConfig
import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.core.utils.*
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.presentation.components.*

@Composable
fun OrdersScreen(pad: PaddingValues, onOrder: (String) -> Unit, onMenu: () -> Unit, vm: OrdersViewModel = hiltViewModel()) {
    val orders by vm.orders.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Active", "Completed", "Cancelled")
    Scaffold(modifier = Modifier.padding(pad), topBar = { AppTopBar("My Orders") }) { p ->
        Column(Modifier.padding(p)) {
            TabRow(selectedTabIndex = tab) { tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) } }
            val all = orders
            if (all == null) LoadingIndicator()
            else {
                val list = all.filter {
                    when (tab) { 0 -> it.orderStatus.isActive; 1 -> it.orderStatus == OrderStatus.COMPLETED; else -> it.orderStatus == OrderStatus.CANCELLED }
                }
                if (list.isEmpty()) EmptyState(Icons.Default.Receipt, "No ${tabs[tab].lowercase()} orders", "Your ${tabs[tab].lowercase()} orders will appear here.", actionLabel = if (tab == 0) "Order food" else null, onAction = if (tab == 0) onMenu else null)
                else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { it.orderId }) { o -> OrderCard(o, onClick = { onOrder(o.orderId) }) }
                }
            }
        }
    }
}

@Composable
fun OrderDetailsScreen(onBack: () -> Unit, onCart: () -> Unit, vm: OrderDetailsViewModel = hiltViewModel()) {
    val order by vm.order.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it); vm.message.value = null } }
    Scaffold(topBar = { AppTopBar("Order details", onBack) }, snackbarHost = { SnackbarHost(snack) }) { p ->
        val o = order
        if (o == null) LoadingIndicator(Modifier.fillMaxSize().padding(p))
        else Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Order #${o.shortId()}", style = MaterialTheme.typography.headlineMedium); Text(o.createdAt.asDateTime(), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                OrderStatusBadge(o.orderStatus)
            }
            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { OrderProgress(o.orderStatus) } }
            if (o.orderStatus == OrderStatus.CANCELLED && o.cancellationReason.isNotBlank()) Text("Reason: ${o.cancellationReason}", color = MaterialTheme.colorScheme.error)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    o.items.forEach { Row { Text("${it.quantity}× ${it.itemName}", Modifier.weight(1f)); Text(it.itemSubtotal.asPrice()) } }
                    HorizontalDivider()
                    Row { Text("Total", Modifier.weight(1f), fontWeight = FontWeight.Bold); Text(o.totalAmount.asPrice(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Pickup", "${dateLabel(o.pickupDate)}, ${o.pickupSlotLabel}")
                    if (o.pickupBlock.isNotBlank()) InfoRow("Location", "${o.pickupBlock}, ${o.pickupCanteen}")
                    InfoRow("Payment", if (o.paymentMethod == "PAY_AT_COUNTER") "Pay at Counter (${o.paymentStatus.lowercase()})" else o.paymentMethod)
                    if (o.specialInstructions.isNotBlank()) InfoRow("Notes", o.specialInstructions)
                }
            }
            SecondaryButton("Reorder", { vm.reorder(o, onCart) }, icon = Icons.Default.Replay)
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row { Text(label, Modifier.width(90.dp), color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value, Modifier.weight(1f)) }
}

@Composable
fun QueueScreen(onBack: () -> Unit, onOrder: () -> Unit, vm: QueueViewModel = hiltViewModel()) {
    val q by vm.queue.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it); vm.message.value = null } }
    Scaffold(topBar = { AppTopBar("Live Queue", onBack, actions = {
        IconButton(onClick = vm::refresh, enabled = !refreshing) { Icon(Icons.Default.Refresh, "Refresh queue") }
    }) }, snackbarHost = { SnackbarHost(snack) }) { p ->
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            QueueStatusCard(q)
            if (q != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow("Serving", q!!.servingNote.ifBlank { "No update from the counter" })
                        InfoRow("Avg service", "${q!!.averageServiceTime} min / person (set by the mess)")
                        InfoRow("Counted as", "People currently waiting at the counter, updated by mess staff")
                    }
                }
                if (q!!.orderingPaused) Text("New orders are paused right now.", color = MaterialTheme.colorScheme.error)
            }
            PrimaryButton("Order Food", onOrder, enabled = q?.orderingPaused != true)
        }
    }
}

@Composable
fun NotificationsScreen(onBack: () -> Unit, onOrder: (String) -> Unit, vm: NotificationsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar("Notifications", onBack, actions = { if (items.orEmpty().any { !it.read }) TextButton(onClick = vm::markAll) { Text("Mark all read") } }) }) { p ->
        val list = items
        when {
            list == null -> LoadingIndicator(Modifier.fillMaxSize().padding(p))
            list.isEmpty() -> EmptyState(Icons.Default.NotificationsNone, "No notifications", "Order updates and announcements will show up here.", Modifier.fillMaxSize().padding(p).padding(32.dp))
            else -> LazyColumn(Modifier.padding(p), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.notificationId }) { n -> NotificationCard(n) { vm.markRead(n); if (n.relatedOrderId.isNotBlank()) onOrder(n.relatedOrderId) } }
            }
        }
    }
}

@Composable
fun FeedbackScreen(onBack: () -> Unit, vm: FeedbackViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar("Feedback", onBack) }) { p ->
        if (s.submitted) EmptyState(Icons.Default.CheckCircle, "Thank you!", "Your feedback was submitted.", Modifier.fillMaxSize().padding(p).padding(32.dp), "Submit another", vm::reset)
        else Column(Modifier.padding(p).imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("How was your experience?", style = MaterialTheme.typography.titleMedium)
            RatingComponent(s.rating, vm::rating)
            Text("Category", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(Constants.FEEDBACK_CATEGORIES) { c -> MenuCategoryChip(c, s.category == c) { vm.category(c) } } }
            CustomTextField(s.comment, vm::comment, "Comments (optional)", singleLine = false, minLines = 4, imeAction = ImeAction.Default)
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Submit Feedback", vm::submit, loading = s.loading)
        }
    }
}

@Composable
fun AssistantScreen(pad: PaddingValues, vm: AssistantViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    LaunchedEffect(s.messages.size, s.loading) { if (s.messages.isNotEmpty()) listState.animateScrollToItem(s.messages.size) }
    Scaffold(modifier = Modifier.padding(pad), topBar = {
        AppTopBar("MessQ Assistant", actions = { if (s.messages.isNotEmpty()) IconButton(onClick = vm::clear) { Icon(Icons.Default.DeleteSweep, "Clear conversation") } })
    }) { p ->
        Column(Modifier.padding(p).imePadding()) {
            LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row {
                        Avatar("AI", "", 36.dp); Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text("Hello! I'm your MessQ Assistant. I can help you explore today's menu, check food availability, and answer questions about the mess.", Modifier.padding(12.dp))
                        }
                    }
                }
                if (s.messages.isEmpty()) item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(vm.suggestions) { q -> SuggestionChip(onClick = { vm.send(q) }, label = { Text(q) }) } }
                }
                items(s.messages, key = { it.id }) { m ->
                    val mine = m.fromUser
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Surface(shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 300.dp),
                            color = when { m.isError -> MaterialTheme.colorScheme.errorContainer; mine -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.surfaceVariant }) {
                            Column(Modifier.padding(12.dp)) {
                                Text(m.text, color = when { m.isError -> MaterialTheme.colorScheme.onErrorContainer; mine -> MaterialTheme.colorScheme.onPrimary; else -> MaterialTheme.colorScheme.onSurface })
                                if (m.isError) TextButton(onClick = vm::retry) { Text("Retry") }
                            }
                        }
                    }
                }
                if (s.loading) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("Thinking…", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            }
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(s.input, vm::onInput, Modifier.weight(1f), placeholder = { Text("Ask about the menu…") }, shape = RoundedCornerShape(24.dp), maxLines = 3,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { vm.send() }))
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick = { vm.send() }, enabled = s.input.isNotBlank() && !s.loading) { Icon(Icons.AutoMirrored.Filled.Send, "Send message") }
            }
        }
    }
}

@Composable
fun ProfileScreen(pad: PaddingValues, onNotifications: () -> Unit, onFeedback: () -> Unit, onSettings: () -> Unit, onLogout: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val edit by vm.edit.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    var confirmLogout by remember { mutableStateOf(false) }
    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it); vm.message.value = null } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::uploadImage) }
    Scaffold(modifier = Modifier.padding(pad), topBar = { AppTopBar("Profile") }, snackbarHost = { SnackbarHost(snack) }) { p ->
        val u = profile
        if (u == null) LoadingIndicator(Modifier.fillMaxSize().padding(p))
        else Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProfileHeader(u.fullName, u.email, u.profileImageUrl, onAvatarClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Reg. no.", u.registrationNumber.ifBlank { "-" })
                    InfoRow("Department", u.department.ifBlank { "-" })
                    InfoRow("Hostel", u.hostel.ifBlank { "-" })
                    InfoRow("Phone", u.phoneNumber.ifBlank { "-" })
                    InfoRow("Role", u.role.name)
                }
            }
            SecondaryButton("Edit profile", vm::startEdit, icon = Icons.Default.Edit)
            ProfileRow(Icons.Default.Notifications, "Notifications", onNotifications)
            ProfileRow(Icons.Default.RateReview, "Give feedback", onFeedback)
            ProfileRow(Icons.Default.Settings, "Settings & theme", onSettings)
            ProfileRow(Icons.AutoMirrored.Filled.Logout, "Log out", { confirmLogout = true })
        }
    }
    edit?.let { e ->
        AlertDialog(onDismissRequest = vm::cancelEdit, title = { Text("Edit profile") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(e.fullName, { v -> vm.updateEdit { copy(fullName = v) } }, "Full name", error = e.errors["name"])
                CustomTextField(e.department, { v -> vm.updateEdit { copy(department = v) } }, "Department")
                CustomTextField(e.hostel, { v -> vm.updateEdit { copy(hostel = v) } }, "Hostel")
                CustomTextField(e.phone, { v -> vm.updateEdit { copy(phone = v) } }, "Phone", error = e.errors["phone"], keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done)
            }
        }, confirmButton = { TextButton(onClick = vm::saveEdit, enabled = !busy) { Text("Save") } }, dismissButton = { TextButton(onClick = vm::cancelEdit) { Text("Cancel") } })
    }
    if (confirmLogout) ConfirmationDialog("Log out?", "You will need to log in again.", "Log out", { confirmLogout = false; vm.logout(onLogout) }, { confirmLogout = false })
}

@Composable
fun ProfileRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp))
            Text(label, Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val theme by vm.theme.collectAsStateWithLifecycle()
    val notif by vm.notificationsEnabled.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it); vm.message.value = null } }
    Scaffold(topBar = { AppTopBar("Settings", onBack) }, snackbarHost = { SnackbarHost(snack) }) { p ->
        Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("Theme")
            ThemeMode.values().forEach { m ->
                Row(Modifier.fillMaxWidth().clickable { vm.setTheme(m) }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(theme == m, { vm.setTheme(m) }); Text(m.name.lowercase().replaceFirstChar { it.uppercase() })
                }
            }
            SectionHeader("Notifications")
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Push notifications", Modifier.weight(1f)); Switch(notif, vm::setNotifications) }
            SectionHeader("Account")
            SecondaryButton("Send password reset email", vm::sendPasswordReset, icon = Icons.Default.Lock)
            SectionHeader("About")
            Text("MessQ v${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("AI answers come from Google Gemini via a secure backend and use only the mess's published data.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
