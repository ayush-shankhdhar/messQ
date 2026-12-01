package com.ayushshankhdhar.messq.presentation.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayushshankhdhar.messq.core.utils.*
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.usecase.OrderTransitions
import com.ayushshankhdhar.messq.domain.usecase.QueueCalculator
import com.ayushshankhdhar.messq.presentation.components.*

@Composable
fun SnackFor(msg: String?, host: SnackbarHostState, clear: () -> Unit) { LaunchedEffect(msg) { msg?.let { host.showSnackbar(it); clear() } } }

@Composable
fun AdminDashboardScreen(pad: PaddingValues, onQueue: () -> Unit, onOrders: () -> Unit, vm: AdminDashboardViewModel = hiltViewModel()) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val queue by vm.queue.collectAsStateWithLifecycle()
    Scaffold(Modifier.padding(pad), topBar = { AppTopBar("Admin Dashboard") }) { p ->
        val s = stats
        if (s == null) LoadingIndicator(Modifier.fillMaxSize().padding(p))
        else Column(Modifier.padding(p).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Today", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Orders today", "${s.total}", Icons.Default.Receipt, Modifier.weight(1f))
                StatCard("Pending", "${s.pending}", Icons.Default.HourglassTop, Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Preparing", "${s.preparing}", Icons.Default.Restaurant, Modifier.weight(1f))
                StatCard("Ready", "${s.ready}", Icons.Default.CheckCircle, Modifier.weight(1f))
                StatCard("Completed", "${s.completed}", Icons.Default.DoneAll, Modifier.weight(1f))
            }
            QueueStatusCard(queue, onClick = onQueue)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Order value", style = MaterialTheme.typography.titleMedium)
                    Text("Collected at counter (marked paid): ${s.collected.asPrice()}")
                    Text("Awaiting payment (active, unpaid): ${s.unpaid.asPrice()}")
                }
            }
            SectionHeader("Recent activity", actionLabel = "All orders", onAction = onOrders)
            if (s.recent.isEmpty()) Text("No orders yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.recent.forEach { o -> OrderCard(o, onClick = onOrders) }
        }
    }
}

@Composable
fun AdminOrdersScreen(pad: PaddingValues, vm: AdminOrdersViewModel = hiltViewModel()) {
    val orders by vm.orders.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busyId.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    SnackFor(msg, snack) { vm.message.value = null }
    var cancelTarget by remember { mutableStateOf<Order?>(null) }
    var reason by remember { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(Modifier.padding(pad), topBar = { AppTopBar("Orders") }, snackbarHost = { SnackbarHost(snack) }) { p ->
        Column(Modifier.padding(p).padding(horizontal = 16.dp)) {
            AppSearchBar(query, { vm.query.value = it }, placeholder = "Search by order ID")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                item { MenuCategoryChip("All", filter == null) { vm.filter.value = null } }
                items(OrderStatus.values().toList()) { st -> MenuCategoryChip(st.label, filter == st) { vm.filter.value = if (filter == st) null else st } }
            }
            val list = orders
            when {
                list == null -> LoadingIndicator()
                list.isEmpty() -> EmptyState(Icons.Default.Receipt, "No orders", "Matching orders will appear here.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(list, key = { it.orderId }) { o ->
                        OrderCard(o, onClick = { expanded = if (expanded == o.orderId) null else o.orderId }, trailing = {
                            if (expanded == o.orderId) Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                                Text("Student: ${o.userName.ifBlank { "-" }} · Placed ${o.createdAt.asDateTime()}", style = MaterialTheme.typography.bodySmall)
                                o.items.forEach { Text("${it.quantity}× ${it.itemName} — ${it.itemSubtotal.asPrice()}", style = MaterialTheme.typography.bodyMedium) }
                                if (o.specialInstructions.isNotBlank()) Text("Note: ${o.specialInstructions}", style = MaterialTheme.typography.bodySmall)
                                if (o.cancellationReason.isNotBlank()) Text("Cancelled: ${o.cancellationReason}", color = MaterialTheme.colorScheme.error)
                                val next = OrderTransitions.next(o.orderStatus)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (next != null) PrimaryButton(when (next) {
                                        OrderStatus.CONFIRMED -> "Confirm"; OrderStatus.PREPARING -> "Start preparing"
                                        OrderStatus.READY_FOR_PICKUP -> "Mark ready"; else -> "Complete"
                                    }, { vm.update(o, next) }, Modifier.weight(1f), loading = busy == o.orderId)
                                    if (OrderTransitions.canMove(o.orderStatus, OrderStatus.CANCELLED))
                                        SecondaryButton("Cancel", { reason = ""; cancelTarget = o }, Modifier.weight(1f))
                                }
                            }
                        })
                    }
                }
            }
        }
    }
    cancelTarget?.let { o ->
        AlertDialog(onDismissRequest = { cancelTarget = null }, title = { Text("Cancel order #${o.shortId()}?") }, text = {
            CustomTextField(reason, { reason = it.take(200) }, "Reason (required)", singleLine = false, minLines = 2)
        }, confirmButton = { TextButton(enabled = reason.trim().length >= 3, onClick = { vm.update(o, OrderStatus.CANCELLED, reason.trim()); cancelTarget = null }) { Text("Cancel order") } },
            dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text("Keep") } })
    }
}

@Composable
fun AdminMenuScreen(pad: PaddingValues, onEdit: (String) -> Unit, vm: AdminMenuViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    SnackFor(msg, snack) { vm.message.value = null }
    var delTarget by remember { mutableStateOf<MenuItem?>(null) }
    Scaffold(Modifier.padding(pad), topBar = { AppTopBar("Menu") }, snackbarHost = { SnackbarHost(snack) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { onEdit("") }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Add food") }) }) { p ->
        Column(Modifier.padding(p).padding(horizontal = 16.dp)) {
            AppSearchBar(query, { vm.query.value = it })
            val list = items
            when {
                list == null -> LoadingIndicator()
                list.isEmpty() -> EmptyState(Icons.Default.RestaurantMenu, "No food items", if (query.isBlank()) "Add your first item, or load the demo menu from Settings." else "No match.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp)) {
                    items(list, key = { it.itemId }) { m ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                FoodImage(m.imageUrl, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, fontWeight = FontWeight.SemiBold)
                                    Text("${m.price.asPrice()} · ${m.category.label} · ${m.mealType.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(m.available, { vm.toggle(m) })
                                IconButton(onClick = { onEdit(m.itemId) }) { Icon(Icons.Default.Edit, "Edit ${m.name}") }
                                IconButton(onClick = { delTarget = m }) { Icon(Icons.Default.Delete, "Delete ${m.name}") }
                            }
                        }
                    }
                }
            }
        }
    }
    delTarget?.let { m -> ConfirmationDialog("Delete ${m.name}?", "Past orders keep their saved item details.", "Delete", { vm.delete(m); delTarget = null }, { delTarget = null }) }
}

@Composable
fun MenuEditScreen(onBack: () -> Unit, vm: MenuEditViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(s.saved) { if (s.saved) onBack() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::upload) }
    Scaffold(topBar = { AppTopBar(if (s.item.itemId.isBlank()) "Add food" else "Edit food", onBack) }) { p ->
        if (s.loading) LoadingIndicator(Modifier.fillMaxSize().padding(p))
        else Column(Modifier.padding(p).imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FoodImage(s.item.imageUrl, Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp)))
            SecondaryButton(if (s.uploading) "Uploading…" else "Upload image", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !s.uploading, icon = Icons.Default.AddPhotoAlternate)
            CustomTextField(s.item.name, { v -> vm.item { copy(name = v) } }, "Name", error = s.errors["name"])
            CustomTextField(s.item.description, { v -> vm.item { copy(description = v) } }, "Description", singleLine = false, minLines = 2)
            CustomTextField(s.price, vm::price, "Price (₹)", error = s.errors["price"], keyboardType = KeyboardType.Decimal)
            DropdownSelector("Category", Category.values().toList(), s.item.category, { it.label }, { c -> vm.item { copy(category = c) } })
            DropdownSelector("Meal", MealType.values().toList(), s.item.mealType, { it.label }, { m -> vm.item { copy(mealType = m) } })
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Vegetarian", Modifier.weight(1f)); Switch(s.item.vegetarian, { v -> vm.item { copy(vegetarian = v) } }) }
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Available", Modifier.weight(1f)); Switch(s.item.available, { v -> vm.item { copy(available = v) } }) }
            CustomTextField(s.ingredients, vm::ingredients, "Ingredients (comma separated, optional)")
            CustomTextField(s.allergens, vm::allergens, "Allergens (comma separated, only if known)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(s.item.availableFrom, { v -> vm.item { copy(availableFrom = v) } }, "From (HH:mm)", Modifier.weight(1f), error = s.errors["from"])
                CustomTextField(s.item.availableUntil, { v -> vm.item { copy(availableUntil = v) } }, "Until (HH:mm)", Modifier.weight(1f), error = s.errors["until"], imeAction = ImeAction.Done)
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Save", vm::save, loading = s.saving)
        }
    }
}

@Composable
fun AdminQueueScreen(pad: PaddingValues, vm: AdminQueueViewModel = hiltViewModel()) {
    val e by vm.edit.collectAsStateWithLifecycle()
    val active by vm.activeCount.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    SnackFor(msg, snack) { vm.message.value = null }
    Scaffold(Modifier.padding(pad), topBar = { AppTopBar("Queue") }, snackbarHost = { SnackbarHost(snack) }) { p ->
        Column(Modifier.padding(p).imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("What students currently see", style = MaterialTheme.typography.titleMedium)
            QueueStatusCard(live)
            HorizontalDivider()
            Text("People waiting at the counter", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(e.count, { v -> vm.update { copy(count = v.filter(Char::isDigit)) } }, "Count", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                SecondaryButton("Use active orders ($active)", { vm.update { copy(count = active.toString()) } }, Modifier)
            }
            CustomTextField(e.avg, { v -> vm.update { copy(avg = v) } }, "Average service time (min / person)", keyboardType = KeyboardType.Decimal)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CustomTextField(e.low, { v -> vm.update { copy(low = v.filter(Char::isDigit)) } }, "Low ≤", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                CustomTextField(e.high, { v -> vm.update { copy(high = v.filter(Char::isDigit)) } }, "Moderate ≤", Modifier.weight(1f), keyboardType = KeyboardType.Number)
            }
            Text("Status", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { MenuCategoryChip("Auto", e.override.isBlank()) { vm.update { copy(override = "") } } }
                items(QueueLevel.values().toList()) { l -> MenuCategoryChip(levelLabel(l), e.override == l.name) { vm.update { copy(override = l.name) } } }
            }
            CustomTextField(e.note, { v -> vm.update { copy(note = v) } }, "Serving note (optional)", imeAction = ImeAction.Done)
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Pause new orders", Modifier.weight(1f)); Switch(e.paused, { v -> vm.update { copy(paused = v) } }) }
            PrimaryButton("Save & publish", vm::save)
        }
    }
}
