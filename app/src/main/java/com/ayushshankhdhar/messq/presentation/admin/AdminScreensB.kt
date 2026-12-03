package com.ayushshankhdhar.messq.presentation.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.core.utils.*
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.presentation.components.*
import com.ayushshankhdhar.messq.presentation.student.ProfileRow
import java.time.LocalDate

@Composable
fun AdminSlotsScreen(onBack: () -> Unit, vm: AdminSlotsViewModel = hiltViewModel()) {
    val slots by vm.slots.collectAsStateWithLifecycle()
    val orders by vm.orders.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    SnackFor(msg, snack) { vm.message.value = null }
    var showGen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    Scaffold(topBar = { AppTopBar("Pickup Slots", onBack) }, snackbarHost = { SnackbarHost(snack) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { showGen = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Create slots") }) }) { p ->
        val list = slots
        when {
            list == null -> LoadingIndicator(Modifier.fillMaxSize().padding(p))
            list.isEmpty() -> EmptyState(Icons.Default.EventAvailable, "No upcoming slots", "Create pickup slots so students can reserve a time.", Modifier.fillMaxSize().padding(p).padding(32.dp))
            else -> LazyColumn(Modifier.padding(p), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list.groupBy { it.date }.forEach { (date, group) ->
                    item(key = "h$date") { Text(dateLabel(date), style = MaterialTheme.typography.titleMedium) }
                    items(group, key = { it.slotId }) { s ->
                        Card(Modifier.fillMaxWidth().clickable { expanded = if (expanded == s.slotId) null else s.slotId }) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(slotLabel(s.startTime, s.endTime), fontWeight = FontWeight.SemiBold)
                                        Text("${s.bookedCount}/${s.capacity} booked" + if (!s.available) " · Closed" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { vm.setCapacity(s, s.capacity - 1) }) { Icon(Icons.Default.Remove, "Decrease capacity") }
                                    IconButton(onClick = { vm.setCapacity(s, s.capacity + 1) }) { Icon(Icons.Default.Add, "Increase capacity") }
                                    Switch(s.available, { vm.toggle(s) })
                                    IconButton(onClick = { vm.delete(s) }) { Icon(Icons.Default.Delete, "Delete slot") }
                                }
                                if (expanded == s.slotId) {
                                    val bookings = orders.filter { it.pickupSlotId == s.slotId && it.orderStatus != OrderStatus.CANCELLED }
                                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                    if (bookings.isEmpty()) Text("No bookings yet.", style = MaterialTheme.typography.bodySmall)
                                    bookings.forEach { Text("#${it.shortId()} · ${it.userName.ifBlank { "Student" }} · ${it.orderStatus.label}", style = MaterialTheme.typography.bodyMedium) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showGen) {
        var date by remember { mutableStateOf(LocalDate.now().toString()) }
        var start by remember { mutableStateOf("09:00") }; var end by remember { mutableStateOf("17:00") }
        var mins by remember { mutableStateOf("15") }; var cap by remember { mutableStateOf("10") }
        AlertDialog(onDismissRequest = { showGen = false }, title = { Text("Create slots") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(date, { date = it }, "Date (yyyy-MM-dd)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomTextField(start, { start = it }, "Start", Modifier.weight(1f)); CustomTextField(end, { end = it }, "End", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomTextField(mins, { mins = it }, "Minutes / slot", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                    CustomTextField(cap, { cap = it }, "Capacity", Modifier.weight(1f), keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)
                }
            }
        }, confirmButton = { TextButton(onClick = {
            if (runCatching { LocalDate.parse(date) }.isFailure) vm.message.value = "Use date format yyyy-MM-dd." else { vm.generate(date, start, end, mins, cap); showGen = false }
        }) { Text("Create") } }, dismissButton = { TextButton(onClick = { showGen = false }) { Text("Cancel") } })
    }
}

@Composable
fun AdminAnnouncementsScreen(onBack: () -> Unit, vm: AdminAnnouncementsViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    SnackFor(msg, snack) { vm.message.value = null }
    var editing by remember { mutableStateOf<Announcement?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var delTarget by remember { mutableStateOf<Announcement?>(null) }
    Scaffold(topBar = { AppTopBar("Announcements", onBack) }, snackbarHost = { SnackbarHost(snack) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { editing = null; showDialog = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("New") }) }) { p ->
        val list = items
        when {
            list == null -> LoadingIndicator(Modifier.fillMaxSize().padding(p))
            list.isEmpty() -> EmptyState(Icons.Default.Campaign, "No announcements", "Post an update for students.", Modifier.fillMaxSize().padding(p).padding(32.dp))
            else -> LazyColumn(Modifier.padding(p), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.announcementId }) { a ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(a.title, fontWeight = FontWeight.Bold); Text(a.description)
                                Text((if (a.active) "Visible" else "Hidden") + " · from ${a.startAt.asDate()}" + if (a.endAt > 0) " to ${a.endAt.asDate()}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { editing = a; showDialog = true }) { Icon(Icons.Default.Edit, "Edit") }
                            IconButton(onClick = { delTarget = a }) { Icon(Icons.Default.Delete, "Delete") }
                        }
                    }
                }
            }
        }
    }
    if (showDialog) {
        val e = editing
        var title by remember(e) { mutableStateOf(e?.title ?: "") }; var desc by remember(e) { mutableStateOf(e?.description ?: "") }
        var start by remember(e) { mutableStateOf(if (e != null && e.startAt > 0) java.time.Instant.ofEpochMilli(e.startAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() else "") }
        var end by remember(e) { mutableStateOf(if (e != null && e.endAt > 0) java.time.Instant.ofEpochMilli(e.endAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() else "") }
        var active by remember(e) { mutableStateOf(e?.active ?: true) }
        AlertDialog(onDismissRequest = { showDialog = false }, title = { Text(if (e == null) "New announcement" else "Edit announcement") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(title, { title = it.take(80) }, "Title")
                CustomTextField(desc, { desc = it.take(500) }, "Description", singleLine = false, minLines = 3)
                CustomTextField(start, { start = it }, "Start date (optional, yyyy-MM-dd)")
                CustomTextField(end, { end = it }, "End date (optional, yyyy-MM-dd)", imeAction = ImeAction.Done)
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Visible to students", Modifier.weight(1f)); Switch(active, { active = it }) }
            }
        }, confirmButton = { TextButton(onClick = { vm.save(e, title, desc, start, end, active) { showDialog = false } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } })
    }
    delTarget?.let { a -> ConfirmationDialog("Delete announcement?", a.title, "Delete", { vm.delete(a); delTarget = null }, { delTarget = null }) }
}

@Composable
fun AdminFeedbackScreen(onBack: () -> Unit, vm: AdminFeedbackViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val cat by vm.category.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar("Feedback", onBack) }) { p ->
        Column(Modifier.padding(p).padding(horizontal = 16.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                item { MenuCategoryChip("All", cat == null) { vm.category.value = null } }
                items(Constants.FEEDBACK_CATEGORIES) { c -> MenuCategoryChip(c, cat == c) { vm.category.value = if (cat == c) null else c } }
            }
            val list = items
            when {
                list == null -> LoadingIndicator()
                list.isEmpty() -> EmptyState(Icons.Default.RateReview, "No feedback", "Student feedback will appear here.")
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Average: ${"%.1f".format(list.map { it.rating }.average())} / 5", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.width(8.dp))
                        Text("(${list.size} reviews)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(list, key = { it.feedbackId }) { f ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { RatingComponent(f.rating, size = 18.dp); Spacer(Modifier.width(8.dp)); Text(f.category, style = MaterialTheme.typography.bodySmall) }
                                    if (f.comment.isNotBlank()) Text(f.comment)
                                    Text(f.createdAt.asDateTime(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun BarChart(data: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val maxV = (data.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val n = data.size.coerceAtLeast(1); val slot = size.width / n; val bw = slot * 0.6f
            data.forEachIndexed { i, (_, v) ->
                val h = size.height * v / maxV
                drawRoundRect(color, Offset(i * slot + (slot - bw) / 2, size.height - h), Size(bw, h), CornerRadius(8f, 8f))
            }
        }
        Row(Modifier.fillMaxWidth()) { data.forEach { (l, v) -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$v", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold); Text(l, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
    }
}

@Composable
fun HBars(data: List<Pair<String, Number>>, modifier: Modifier = Modifier) {
    val maxV = (data.maxOfOrNull { it.second.toDouble() } ?: 0.0).coerceAtLeast(1.0)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        data.forEach { (l, v) ->
            Column {
                Row { Text(l, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall); Text(if (v is Int) "$v" else "%.1f".format(v.toDouble()), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold) }
                Box(Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))) {
                    Box(Modifier.fillMaxWidth((v.toDouble() / maxV).toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
                }
            }
        }
    }
}

@Composable
fun AdminAnalyticsScreen(onBack: () -> Unit, vm: AdminAnalyticsViewModel = hiltViewModel()) {
    val d by vm.data.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar("Analytics", onBack) }) { p ->
        val a = d
        if (a == null) LoadingIndicator(Modifier.fillMaxSize().padding(p))
        else Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Based on the most recent 300 orders and 200 feedback entries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChartCard("Orders – last 7 days (trend)") { BarChart(a.byDay) }
            ChartCard("Completed vs cancelled") { HBars(listOf("Completed" to a.completed, "Cancelled" to a.cancelled)) }
            ChartCard("Popular items (units)") { if (a.popular.isEmpty()) Text("No orders yet.") else HBars(a.popular) }
            ChartCard("Meal-wise distribution (units)") { if (a.byMeal.isEmpty()) Text("No orders yet.") else HBars(a.byMeal) }
            ChartCard("Feedback ratings") {
                if (a.ratingCount == 0) Text("No feedback yet.")
                else { Text("Overall ${"%.1f".format(a.avgRating)} / 5 from ${a.ratingCount} reviews", fontWeight = FontWeight.SemiBold); HBars(a.ratingByCategory) }
            }
        }
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(title, style = MaterialTheme.typography.titleMedium); content() } }
}

@Composable
fun AdminMoreScreen(pad: PaddingValues, nav: (String) -> Unit) {
    Scaffold(Modifier.padding(pad), topBar = { AppTopBar("More") }) { p ->
        Column(Modifier.padding(p).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProfileRow(Icons.Default.EventAvailable, "Pickup slots") { nav(com.ayushshankhdhar.messq.navigation.Routes.A_SLOTS) }
            ProfileRow(Icons.Default.RateReview, "Feedback") { nav(com.ayushshankhdhar.messq.navigation.Routes.A_FEEDBACK) }
            ProfileRow(Icons.Default.Analytics, "Analytics") { nav(com.ayushshankhdhar.messq.navigation.Routes.A_ANALYTICS) }
            ProfileRow(Icons.Default.Campaign, "Announcements") { nav(com.ayushshankhdhar.messq.navigation.Routes.A_ANNOUNCE) }
            ProfileRow(Icons.Default.Settings, "Settings") { nav(com.ayushshankhdhar.messq.navigation.Routes.A_SETTINGS) }
        }
    }
}

@Composable
fun AdminSettingsScreen(onBack: () -> Unit, onLogout: () -> Unit, vm: AdminSettingsViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    SnackFor(msg, snack) { vm.message.value = null }
    var name by remember(settings) { mutableStateOf(settings?.messName ?: "") }
    var timings by remember(settings) { mutableStateOf(settings?.timings ?: "") }
    var confirmSeed by remember { mutableStateOf(false) }
    Scaffold(topBar = { AppTopBar("Admin Settings", onBack) }, snackbarHost = { SnackbarHost(snack) }) { p ->
        Column(Modifier.padding(p).imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Mess information (used by the AI assistant)")
            CustomTextField(name, { name = it }, "Mess name")
            CustomTextField(timings, { timings = it.take(400) }, "Mess timings (e.g. Breakfast 7:30–9:30, Lunch 12:00–14:00)", singleLine = false, minLines = 3)
            PrimaryButton("Save", { vm.save(name, timings) })
            SectionHeader("Theme")
            ThemeMode.values().forEach { m -> Row(Modifier.fillMaxWidth().clickable { vm.setTheme(m) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(theme == m, { vm.setTheme(m) }); Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) } }
            SectionHeader("Demo data")
            SecondaryButton("Load demo menu", { confirmSeed = true }, icon = Icons.Default.CloudUpload)
            Text("Adds sample items with demo prices (configurable examples only).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Log out", { vm.logout(onLogout) }, icon = Icons.AutoMirrored.Filled.Logout)
        }
    }
    if (confirmSeed) ConfirmationDialog("Load demo menu?", "Existing demo items will be overwritten.", "Load", { vm.seed(); confirmSeed = false }, { confirmSeed = false })
}
