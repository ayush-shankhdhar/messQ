package com.ayushshankhdhar.messq.presentation.student

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.core.utils.*
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.usecase.PriceCalculator
import com.ayushshankhdhar.messq.presentation.components.*
import java.time.LocalDateTime
import java.util.Calendar

@Composable
fun HomeScreen(
    onMenu: () -> Unit, onFood: (String) -> Unit, onCart: () -> Unit, onBooking: () -> Unit, onQueue: () -> Unit,
    onOrders: () -> Unit, onAssistant: () -> Unit, onNotifications: () -> Unit, onOrder: (String) -> Unit,
    pad: PaddingValues, onNotifPermission: () -> Unit, vm: HomeViewModel = hiltViewModel()
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val menu by vm.menu.collectAsStateWithLifecycle()
    val queue by vm.queue.collectAsStateWithLifecycle()
    val active by vm.activeOrder.collectAsStateWithLifecycle()
    val ann by vm.announcements.collectAsStateWithLifecycle()
    val unread by vm.unread.collectAsStateWithLifecycle()
    val notifEnabled by vm.notificationsEnabled.collectAsStateWithLifecycle()

    // Ask for the notification permission once, in context, only if notifications are enabled in app settings.
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onNotifPermission() }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(notifEnabled) {
        if (!asked && notifEnabled) {
            asked = true
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(pad).statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(profile?.fullName ?: "", profile?.profileImageUrl ?: "")
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(greeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(profile?.fullName?.substringBefore(" ")?.ifBlank { "Student" } ?: "Student", style = MaterialTheme.typography.headlineMedium)
                    Text(todayLabel(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onNotifications) {
                    BadgedBox(badge = { if (unread > 0) Badge { Text("$unread") } }) { Icon(Icons.Default.Notifications, "Notifications, $unread unread") }
                }
            }
        }
        item { QueueStatusCard(queue, onClick = onQueue) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(Icons.Default.RestaurantMenu, "View Menu", onMenu, Modifier.weight(1f))
                    QuickAction(Icons.Default.ShoppingCart, "Order Food", onCart, Modifier.weight(1f))
                    QuickAction(Icons.Default.EventAvailable, "Book Slot", onBooking, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(Icons.Default.Queue, "Live Queue", onQueue, Modifier.weight(1f))
                    QuickAction(Icons.Default.Receipt, "My Orders", onOrders, Modifier.weight(1f))
                    QuickAction(Icons.Default.SmartToy, "AI Assistant", onAssistant, Modifier.weight(1f))
                }
            }
        }
        item {
            SectionHeader("Upcoming order")
            val o = active
            if (o == null) Card(Modifier.fillMaxWidth()) { EmptyState(Icons.Default.Receipt, "No active order", "Order food in advance and it will show up here.") }
            else OrderCard(o, onClick = { onOrder(o.orderId) }, trailing = {
                TextButton(onClick = { onOrder(o.orderId) }) { Text("Track Order") }
            })
        }
        item { SectionHeader("Today's menu", actionLabel = "View All Menu", onAction = onMenu) }
        if (menu == null) item { LoadingIndicator(Modifier.fillMaxWidth().height(120.dp)) }
        else if (menu!!.isEmpty()) item { EmptyState(Icons.Default.RestaurantMenu, "Menu not available", "The mess has not published a menu yet.") }
        else MealType.values().forEach { meal ->
            val list = menu!!.filter { it.mealType == meal }
            if (list.isNotEmpty()) {
                item { Text(meal.label, style = MaterialTheme.typography.titleMedium) }
                item { LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(list.take(8), key = { it.itemId }) { MiniFoodCard(it) { onFood(it.itemId) } } } }
            }
        }
        item { SectionHeader("Announcements") }
        if (ann.isEmpty()) item { Text("No announcements right now.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else items(ann.take(5), key = { it.announcementId }) { a ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.padding(14.dp)) {
                    Icon(Icons.Default.Campaign, null, tint = MaterialTheme.colorScheme.secondary); Spacer(Modifier.width(10.dp))
                    Column { Text(a.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); Text(a.description, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    Card(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun MenuScreen(pad: PaddingValues, onFood: (String) -> Unit, onCart: () -> Unit, vm: MenuViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val cat by vm.category.collectAsStateWithLifecycle()
    val meal by vm.meal.collectAsStateWithLifecycle()
    val count by vm.cartCount.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {}
    Scaffold(
        modifier = Modifier.padding(pad),
        topBar = { AppTopBar("Menu", actions = {
            IconButton(onClick = onCart) { BadgedBox(badge = { if (count > 0) Badge { Text("$count") } }) { Icon(Icons.Default.ShoppingCart, "Cart, $count items") } }
        }) },
        snackbarHost = { SnackbarHost(snack) }
    ) { p ->
        Column(Modifier.padding(p).padding(horizontal = 16.dp)) {
            AppSearchBar(query, { vm.query.value = it })
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { MenuCategoryChip("All", cat == null) { vm.category.value = null } }
                items(Category.values().toList()) { c -> MenuCategoryChip(c.label, cat == c) { vm.category.value = if (cat == c) null else c } }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                item { MenuCategoryChip("Any meal", meal == null) { vm.meal.value = null } }
                items(MealType.values().toList()) { m -> MenuCategoryChip(m.label, meal == m) { vm.meal.value = if (meal == m) null else m } }
            }
            val list = items
            when {
                list == null -> LoadingIndicator()
                list.isEmpty() -> EmptyState(Icons.Default.SearchOff, "No food found", if (query.isNotBlank()) "Try a different search or filter." else "The menu is empty right now.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(list, key = { it.itemId }) { item -> FoodItemCard(item, onClick = { onFood(item.itemId) }, onAdd = { vm.add(item) }) }
                }
            }
        }
    }
}

@Composable
fun FoodDetailsScreen(onBack: () -> Unit, onCart: () -> Unit, vm: FoodDetailsViewModel = hiltViewModel()) {
    val item by vm.item.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    var qty by rememberSaveable { mutableIntStateOf(1) }
    Scaffold(topBar = { AppTopBar(item?.name ?: "Food details", onBack) }) { p ->
        val it = item
        when {
            it == null && !loaded -> LoadingIndicator(Modifier.fillMaxSize().padding(p))
            it == null -> ErrorState("This item is no longer on the menu.", onBack, Modifier.fillMaxSize().padding(p))
            else -> Column(Modifier.padding(p).verticalScroll(rememberScrollState())) {
                FoodImage(it.imageUrl, Modifier.fillMaxWidth().height(240.dp))
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VegIndicator(it.vegetarian); Spacer(Modifier.width(8.dp))
                        Text(it.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                        Text(it.price.asPrice(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("${it.category.label} · ${it.mealType.label}" + if (it.availableFrom.isNotBlank() && it.availableUntil.isNotBlank()) " · ${time12(it.availableFrom)}–${time12(it.availableUntil)}" else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (it.available) "Available" else "Currently unavailable", color = if (it.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    if (it.description.isNotBlank()) Text(it.description)
                    if (it.ingredients.isNotEmpty()) { Text("Ingredients", style = MaterialTheme.typography.titleMedium); Text(it.ingredients.joinToString(", ")) }
                    Text("Allergen information", style = MaterialTheme.typography.titleMedium)
                    Text(if (it.allergens.isNotEmpty()) it.allergens.joinToString(", ") else "Not provided by the mess. Please ask the staff if you have allergies.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuantitySelector(qty, { q -> qty = q })
                        Spacer(Modifier.width(16.dp))
                        PrimaryButton("Add to Cart · ${(it.price * qty).asPrice()}", { vm.addToCart(it, qty); onCart() }, Modifier.weight(1f), enabled = it.available, icon = Icons.Default.ShoppingCart)
                    }
                }
            }
        }
    }
}

@Composable
fun CartScreen(onBack: () -> Unit, onCheckout: () -> Unit, onMenu: () -> Unit, vm: CartViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val subtotal by vm.subtotal.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    Scaffold(topBar = { AppTopBar("My Cart", onBack, actions = { if (items.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Clear") } }) }) { p ->
        if (items.isEmpty()) EmptyState(Icons.Default.ShoppingCart, "Your cart is empty", "Browse the menu and add something tasty.", Modifier.fillMaxSize().padding(p).padding(32.dp), "Browse menu", onMenu)
        else Column(Modifier.padding(p)) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.item.itemId }) { ci ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            FoodImage(ci.item.imageUrl, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ci.item.name, fontWeight = FontWeight.SemiBold)
                                Text("${ci.item.price.asPrice()} each", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text((ci.item.price * ci.quantity).asPrice(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                QuantitySelector(ci.quantity, { q -> vm.setQuantity(ci.item.itemId, q) })
                                TextButton(onClick = { vm.remove(ci.item.itemId) }) { Icon(Icons.Default.Delete, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Remove") }
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PriceSummary(subtotal, PriceCalculator.total(subtotal))
                PrimaryButton("Proceed to Checkout", onCheckout)
            }
        }
    }
    if (confirmClear) ConfirmationDialog("Clear cart?", "All items will be removed.", "Clear", { vm.clear(); confirmClear = false }, { confirmClear = false })
}

@Composable
fun SlotPicker(vm: BookingViewModel) {
    val date by vm.date.collectAsStateWithLifecycle()
    val slots by vm.slots.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val now = remember(slots) { LocalDateTime.now() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.dates) { d -> MenuCategoryChip(dateLabel(d), d == date) { vm.selectDate(d) } }
        }
        // Only slots that start and end inside the 9:00–17:00 pickup window are shown.
        val list = slots?.filter { it.startTime >= Constants.PICKUP_OPEN && it.endTime <= Constants.PICKUP_CLOSE }
        when {
            list == null -> LoadingIndicator(Modifier.fillMaxWidth().height(100.dp))
            list.isEmpty() -> EmptyState(Icons.Default.EventBusy, "No slots for this day", "The mess has not published pickup slots for this date.", Modifier.fillMaxWidth().padding(16.dp))
            else -> list.forEach { s -> PickupSlotCard(s, selected?.slotId == s.slotId, now, onClick = { vm.select(s) }) }
        }
    }
}

@Composable
fun BookingScreen(onBack: () -> Unit, onContinue: () -> Unit, vm: BookingViewModel = hiltViewModel()) {
    val selected by vm.selected.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar("Book Pickup Slot", onBack) }) { p ->
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose a date and a time to collect your order. Full, closed and past slots can't be selected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            SlotPicker(vm)
            PrimaryButton(if (selected == null) "Select a slot" else "Continue to Cart", onContinue, enabled = selected != null)
        }
    }
}

@Composable
fun CheckoutScreen(onBack: () -> Unit, onPlaced: (String) -> Unit, bookingVm: BookingViewModel = hiltViewModel(), vm: CheckoutViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val slot by vm.slot.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val queue by vm.queue.collectAsStateWithLifecycle()
    LaunchedEffect(ui.placedOrderId) { ui.placedOrderId?.let(onPlaced) }
    val subtotal = PriceCalculator.subtotal(items)
    val paused = queue?.orderingPaused == true
    Scaffold(topBar = { AppTopBar("Checkout", onBack) }) { p ->
        Column(Modifier.padding(p).imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (paused) Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                Text("The mess has temporarily paused new orders. Please try again shortly.", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
            SectionHeader("Items")
            items.forEach { ci -> Row { Text("${ci.quantity}× ${ci.item.name}", Modifier.weight(1f)); Text((ci.item.price * ci.quantity).asPrice()) } }
            SectionHeader("Pickup location")
            DropdownField("Select block", ui.block, Constants.BLOCKS, vm::onBlock)
            DropdownField("Select canteen", ui.canteen, Constants.CANTEENS, vm::onCanteen)
            SectionHeader("Pickup slot (9:00 AM – 5:00 PM)")
            SlotPicker(bookingVm)
            CustomTextField(ui.instructions, vm::onInstructions, "Special instructions (optional)", singleLine = false, minLines = 2, imeAction = ImeAction.Done)
            SectionHeader("Payment")
            Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Payments, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(10.dp)); Text("Pay at Counter") } }
            PriceSummary(subtotal, PriceCalculator.total(subtotal))
            Text("Final prices are verified by the mess server when you confirm.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Confirm Order", vm::placeOrder, loading = ui.placing, enabled = items.isNotEmpty() && slot != null && ui.block.isNotBlank() && ui.canteen.isNotBlank() && !paused)
        }
    }
}

/** Read-only dropdown (exposed menu) used for the block and canteen choices. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownField(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(o); expanded = false }) }
        }
    }
}

@Composable
fun OrderConfirmedScreen(orderId: String, onTrack: () -> Unit, onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(96.dp))
        Spacer(Modifier.height(16.dp))
        Text("Order placed!", style = MaterialTheme.typography.headlineMedium)
        Text("Order #${orderId.takeLast(6).uppercase()} was accepted by the mess. Pay at the counter on pickup.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        PrimaryButton("Track Order", onTrack)
        Spacer(Modifier.height(8.dp))
        SecondaryButton("Back to Home", onHome)
    }
}
