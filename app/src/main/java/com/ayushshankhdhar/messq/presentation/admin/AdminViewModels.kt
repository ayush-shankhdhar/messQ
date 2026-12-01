package com.ayushshankhdhar.messq.presentation.admin

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.utils.asState
import com.ayushshankhdhar.messq.core.utils.startOfTodayMillis
import com.ayushshankhdhar.messq.data.local.prefs.PreferencesRepository
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.repository.*
import com.ayushshankhdhar.messq.domain.usecase.Validators
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

private fun <T> Resource<T>.msg(ok: String) = when (this) { is Resource.Success -> ok; is Resource.Error -> message }

data class DashboardStats(
    val total: Int = 0, val pending: Int = 0, val preparing: Int = 0, val ready: Int = 0, val completed: Int = 0,
    val collected: Double = 0.0, val unpaid: Double = 0.0, val recent: List<Order> = emptyList()
)

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(orders: OrderRepository, queue: QueueRepository) : ViewModel() {
    val queue = queue.observeQueue().asState(this, null)
    val stats = orders.observeAllOrders().map { all ->
        val today = all.filter { it.createdAt >= startOfTodayMillis() }
        DashboardStats(
            total = today.size,
            pending = today.count { it.orderStatus == OrderStatus.PENDING || it.orderStatus == OrderStatus.CONFIRMED },
            preparing = today.count { it.orderStatus == OrderStatus.PREPARING },
            ready = today.count { it.orderStatus == OrderStatus.READY_FOR_PICKUP },
            completed = today.count { it.orderStatus == OrderStatus.COMPLETED },
            collected = today.filter { it.paymentStatus == "PAID" }.sumOf { it.totalAmount },
            unpaid = today.filter { it.orderStatus.isActive }.sumOf { it.totalAmount },
            recent = all.take(5)
        )
    }.asState(this, null as DashboardStats?)
}

@HiltViewModel
class AdminOrdersViewModel @Inject constructor(private val repo: OrderRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val filter = MutableStateFlow<OrderStatus?>(null)
    private val all = repo.observeAllOrders().asState(this, null as List<Order>?)
    val orders = combine(all, query, filter) { l, q, f ->
        l?.filter { (f == null || it.orderStatus == f) && (q.isBlank() || it.orderId.contains(q.trim(), true)) }
    }.asState(this, null)
    val message = MutableStateFlow<String?>(null)
    val busyId = MutableStateFlow<String?>(null)

    fun update(order: Order, status: OrderStatus, reason: String = "") {
        if (busyId.value != null) return
        viewModelScope.launch {
            busyId.value = order.orderId
            message.value = repo.updateStatus(order.orderId, status, reason).msg("Order updated")
            busyId.value = null
        }
    }
}

@HiltViewModel
class AdminMenuViewModel @Inject constructor(private val repo: MenuRepository) : ViewModel() {
    val query = MutableStateFlow("")
    private val all = repo.observeMenu().asState(this, null as List<MenuItem>?)
    val items = combine(all, query) { l, q -> l?.filter { it.name.contains(q.trim(), true) } }.asState(this, null)
    val message = MutableStateFlow<String?>(null)
    fun toggle(i: MenuItem) { viewModelScope.launch { repo.setAvailability(i.itemId, !i.available).let { if (it is Resource.Error) message.value = it.message } } }
    fun delete(i: MenuItem) { viewModelScope.launch { message.value = repo.deleteItem(i.itemId).msg("${i.name} deleted") } }
    fun seed() { viewModelScope.launch { message.value = when (val r = repo.seedDemoData()) { is Resource.Success -> "Loaded ${r.data} demo items"; is Resource.Error -> r.message } } }
}

data class MenuEditState(
    val item: MenuItem = MenuItem(), val price: String = "", val ingredients: String = "", val allergens: String = "",
    val errors: Map<String, String> = emptyMap(), val loading: Boolean = true, val saving: Boolean = false,
    val uploading: Boolean = false, val error: String? = null, val saved: Boolean = false
)

@HiltViewModel
class MenuEditViewModel @Inject constructor(private val repo: MenuRepository, private val storage: StorageRepository, saved: SavedStateHandle) : ViewModel() {
    private val id: String = saved["id"] ?: "new"
    private val _s = MutableStateFlow(MenuEditState())
    val state = _s.asStateFlow()

    init {
        viewModelScope.launch {
            if (id == "new") _s.value = MenuEditState(loading = false)
            else {
                val it = repo.observeMenu().first().firstOrNull { m -> m.itemId == id }
                _s.value = if (it == null) MenuEditState(loading = false, error = "Item not found")
                else MenuEditState(it, it.price.toString().removeSuffix(".0"), it.ingredients.joinToString(", "), it.allergens.joinToString(", "), loading = false)
            }
        }
    }

    fun item(block: MenuItem.() -> MenuItem) = _s.update { it.copy(item = it.item.block(), errors = emptyMap()) }
    fun price(v: String) = _s.update { it.copy(price = v, errors = emptyMap()) }
    fun ingredients(v: String) = _s.update { it.copy(ingredients = v) }
    fun allergens(v: String) = _s.update { it.copy(allergens = v) }

    fun upload(uri: Uri) {
        viewModelScope.launch {
            _s.update { it.copy(uploading = true, error = null) }
            when (val r = storage.uploadImage("menu", uri)) {
                is Resource.Success -> _s.update { it.copy(uploading = false, item = it.item.copy(imageUrl = r.data)) }
                is Resource.Error -> _s.update { it.copy(uploading = false, error = r.message) }
            }
        }
    }

    fun save() {
        val s = _s.value
        if (s.saving) return
        val errs = buildMap {
            Validators.required(s.item.name, "Name")?.let { put("name", it) }
            Validators.price(s.price)?.let { put("price", it) }
            Validators.timeOptional(s.item.availableFrom)?.let { put("from", it) }
            Validators.timeOptional(s.item.availableUntil)?.let { put("until", it) }
        }
        if (errs.isNotEmpty()) { _s.update { it.copy(errors = errs) }; return }
        fun split(v: String) = v.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val toSave = s.item.copy(name = s.item.name.trim(), description = s.item.description.trim(), price = s.price.toDouble(),
            ingredients = split(s.ingredients), allergens = split(s.allergens))
        viewModelScope.launch {
            _s.update { it.copy(saving = true, error = null) }
            when (val r = repo.saveItem(toSave)) {
                is Resource.Success -> _s.update { it.copy(saving = false, saved = true) }
                is Resource.Error -> _s.update { it.copy(saving = false, error = r.message) }
            }
        }
    }
}

data class QueueEdit(val count: String = "0", val avg: String = "2", val low: String = "5", val high: String = "15", val override: String = "", val note: String = "", val paused: Boolean = false)

@HiltViewModel
class AdminQueueViewModel @Inject constructor(private val repo: QueueRepository, orders: OrderRepository) : ViewModel() {
    val live = repo.observeQueue().asState(this, null)
    val activeCount = orders.observeAllOrders().map { l -> l.count { it.orderStatus in listOf(OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.PREPARING) } }.asState(this, 0)
    val edit = MutableStateFlow(QueueEdit())
    val message = MutableStateFlow<String?>(null)
    private var loaded = false

    init { viewModelScope.launch { live.filterNotNull().first().let { q -> if (!loaded) { loaded = true; load(q) } } } }
    private fun load(q: QueueInfo) { edit.value = QueueEdit(q.currentQueueCount.toString(), q.averageServiceTime.toString(), q.lowThreshold.toString(), q.highThreshold.toString(), q.statusOverride, q.servingNote, q.orderingPaused) }
    fun update(block: QueueEdit.() -> QueueEdit) = edit.update { it.block() }

    fun save() {
        val e = edit.value
        val count = e.count.toIntOrNull(); val avg = e.avg.toDoubleOrNull(); val low = e.low.toIntOrNull(); val high = e.high.toIntOrNull()
        if (count == null || count < 0 || avg == null || avg <= 0 || low == null || high == null || low < 0 || high <= low) {
            message.value = "Check values: count ≥ 0, service time > 0, high threshold > low threshold."; return
        }
        viewModelScope.launch {
            message.value = repo.updateQueue(QueueInfo(count, avg, low, high, e.paused, e.override, e.note.trim())).msg("Queue updated")
        }
    }
}

@HiltViewModel
class AdminSlotsViewModel @Inject constructor(private val repo: BookingRepository, orders: OrderRepository) : ViewModel() {
    val slots = repo.observeUpcomingSlots(LocalDate.now().toString()).asState(this, null as List<PickupSlot>?)
    val orders = orders.observeAllOrders().asState(this, emptyList())
    val message = MutableStateFlow<String?>(null)

    fun generate(date: String, start: String, end: String, minutes: String, capacity: String) {
        val m = minutes.toIntOrNull(); val cap = capacity.toIntOrNull()
        val s = runCatching { LocalTime.parse(start) }.getOrNull(); val e = runCatching { LocalTime.parse(end) }.getOrNull()
        if (s == null || e == null || m == null || m < 5 || cap == null || cap < 1 || !e.isAfter(s)) {
            message.value = "Enter valid times (HH:mm), interval ≥ 5 min and capacity ≥ 1."; return
        }
        val list = mutableListOf<PickupSlot>()
        var t: LocalTime = s
        while (!t.plusMinutes(m.toLong()).isAfter(e) && t.plusMinutes(m.toLong()).isAfter(t)) {
            list += PickupSlot(date = date, startTime = t.toString(), endTime = t.plusMinutes(m.toLong()).toString(), capacity = cap)
            t = t.plusMinutes(m.toLong())
        }
        viewModelScope.launch { message.value = repo.createSlots(list).msg("Created ${list.size} slots") }
    }
    fun setCapacity(s: PickupSlot, cap: Int) {
        if (cap < s.bookedCount || cap < 1) { message.value = "Capacity can't be below current bookings (${s.bookedCount})."; return }
        viewModelScope.launch { repo.updateSlot(s.slotId, cap, s.available).let { if (it is Resource.Error) message.value = it.message } }
    }
    fun toggle(s: PickupSlot) { viewModelScope.launch { repo.updateSlot(s.slotId, s.capacity, !s.available).let { if (it is Resource.Error) message.value = it.message } } }
    fun delete(s: PickupSlot) {
        if (s.bookedCount > 0) { message.value = "This slot has bookings. Close it instead of deleting."; return }
        viewModelScope.launch { message.value = repo.deleteSlot(s.slotId).msg("Slot deleted") }
    }
}

@HiltViewModel
class AdminAnnouncementsViewModel @Inject constructor(private val repo: AnnouncementRepository) : ViewModel() {
    val items = repo.observeAll().asState(this, null as List<Announcement>?)
    val message = MutableStateFlow<String?>(null)

    /** Dates are "yyyy-MM-dd" (optional). End date is inclusive (end of that day). */
    fun save(existing: Announcement?, title: String, desc: String, start: String, end: String, active: Boolean, done: () -> Unit) {
        if (title.isBlank() || desc.isBlank()) { message.value = "Title and description are required."; return }
        fun parse(v: String, endOfDay: Boolean): Long? = if (v.isBlank()) 0L else runCatching {
            val d = LocalDate.parse(v.trim()); (if (endOfDay) d.plusDays(1).atStartOfDay().minusNanos(1) else d.atStartOfDay()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
        val s = parse(start, false); val e = parse(end, true)
        if (s == null || e == null) { message.value = "Use dates like 2026-12-31."; return }
        if (e != 0L && s != 0L && e < s) { message.value = "End date must be after start date."; return }
        viewModelScope.launch {
            val a = (existing ?: Announcement()).copy(title = title.trim(), description = desc.trim(), startAt = s, endAt = e, active = active)
            val r = repo.save(a); message.value = r.msg("Announcement saved"); if (r is Resource.Success) done()
        }
    }
    fun delete(a: Announcement) { viewModelScope.launch { message.value = repo.delete(a.announcementId).msg("Announcement deleted") } }
}

@HiltViewModel
class AdminFeedbackViewModel @Inject constructor(repo: FeedbackRepository) : ViewModel() {
    val category = MutableStateFlow<String?>(null)
    private val all = repo.observeAll().asState(this, null as List<Feedback>?)
    val items = combine(all, category) { l, c -> l?.filter { c == null || it.category == c } }.asState(this, null)
}

data class AnalyticsData(
    val byDay: List<Pair<String, Int>> = emptyList(), val popular: List<Pair<String, Int>> = emptyList(),
    val byMeal: List<Pair<String, Int>> = emptyList(), val completed: Int = 0, val cancelled: Int = 0,
    val avgRating: Double = 0.0, val ratingCount: Int = 0, val ratingByCategory: List<Pair<String, Double>> = emptyList()
)

@HiltViewModel
class AdminAnalyticsViewModel @Inject constructor(orders: OrderRepository, feedback: FeedbackRepository, menu: MenuRepository) : ViewModel() {
    val data = combine(orders.observeAllOrders(), feedback.observeAll(), menu.observeMenu()) { os, fb, m ->
        val zone = ZoneId.systemDefault()
        val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
        val perDay = os.groupingBy { java.time.Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }.eachCount()
        val valid = os.filter { it.orderStatus != OrderStatus.CANCELLED }
        val qty = mutableMapOf<String, Int>()
        valid.forEach { o -> o.items.forEach { qty[it.itemName] = (qty[it.itemName] ?: 0) + it.quantity } }
        val mealOf = m.associate { it.itemId to it.mealType.label }
        val meals = mutableMapOf<String, Int>()
        valid.forEach { o -> o.items.forEach { val k = mealOf[it.itemId] ?: "Other"; meals[k] = (meals[k] ?: 0) + it.quantity } }
        AnalyticsData(
            byDay = days.map { it.dayOfMonth.toString() + "/" + it.monthValue to (perDay[it] ?: 0) },
            popular = qty.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            byMeal = meals.entries.sortedByDescending { it.value }.map { it.key to it.value },
            completed = os.count { it.orderStatus == OrderStatus.COMPLETED }, cancelled = os.count { it.orderStatus == OrderStatus.CANCELLED },
            avgRating = if (fb.isEmpty()) 0.0 else fb.map { it.rating }.average(), ratingCount = fb.size,
            ratingByCategory = fb.groupBy { it.category }.map { (k, v) -> k to v.map { it.rating }.average() }
        )
    }.asState(this, null as AnalyticsData?)
}

@HiltViewModel
class AdminSettingsViewModel @Inject constructor(
    private val queueRepo: QueueRepository, private val menu: MenuRepository, private val prefs: PreferencesRepository, private val auth: AuthRepository
) : ViewModel() {
    val settings = queueRepo.observeSettings().asState(this, null)
    val theme = prefs.themeMode.asState(this, ThemeMode.SYSTEM)
    val message = MutableStateFlow<String?>(null)
    fun save(name: String, timings: String) { viewModelScope.launch { message.value = queueRepo.saveSettings(MessSettings(name.trim().ifBlank { "MessQ Mess" }, timings.trim())).msg("Settings saved") } }
    fun seed() { viewModelScope.launch { message.value = when (val r = menu.seedDemoData()) { is Resource.Success -> "Loaded ${r.data} demo items"; is Resource.Error -> r.message } } }
    fun setTheme(m: ThemeMode) { viewModelScope.launch { prefs.setTheme(m) } }
    fun logout(done: () -> Unit) { viewModelScope.launch { auth.logout(); done() } }
}
