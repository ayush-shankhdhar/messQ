package com.ayushshankhdhar.messq.presentation.student

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.utils.asState
import com.ayushshankhdhar.messq.data.local.prefs.PreferencesRepository
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.repository.*
import com.ayushshankhdhar.messq.domain.usecase.PriceCalculator
import com.ayushshankhdhar.messq.domain.usecase.Validators
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Shares the chosen pickup slot between the Booking and Checkout screens. */
@Singleton
class PickupSelectionHolder @Inject constructor() {
    val selected = MutableStateFlow<PickupSlot?>(null)
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    auth: AuthRepository, users: UserRepository, menuRepo: MenuRepository, queueRepo: QueueRepository,
    orderRepo: OrderRepository, annRepo: AnnouncementRepository, notifRepo: NotificationRepository, prefs: PreferencesRepository
) : ViewModel() {
    private val uid = auth.currentUid ?: ""
    val profile = users.observeProfile(uid).asState(this, auth.currentProfile.value)
    val menu = menuRepo.observeMenu().asState(this, null as List<MenuItem>?)
    val queue = queueRepo.observeQueue().asState(this, null)
    private val orders = orderRepo.observeMyOrders(uid).asState(this, emptyList())
    val activeOrder = orders.map { l -> l.firstOrNull { it.orderStatus.isActive } }.asState(this, null)
    val announcements = annRepo.observeActive().asState(this, emptyList())
    val unread = notifRepo.observeMine(uid).map { l -> l.count { !it.read } }.asState(this, 0)
    val notificationsEnabled = prefs.notificationsEnabled.asState(this, true)
}

@HiltViewModel
class MenuViewModel @Inject constructor(menuRepo: MenuRepository, private val cart: CartRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val category = MutableStateFlow<Category?>(null)
    val meal = MutableStateFlow<MealType?>(null)
    private val all = menuRepo.observeMenu().asState(this, null as List<MenuItem>?)
    val items: StateFlow<List<MenuItem>?> = combine(all, query, category, meal) { list, q, c, m ->
        list?.filter { (c == null || it.category == c) && (m == null || it.mealType == m) && it.name.contains(q.trim(), ignoreCase = true) }
    }.asState(this, null)
    val cartCount = cart.items.map { l -> l.sumOf { it.quantity } }.asState(this, 0)
    fun add(item: MenuItem) = cart.add(item)
}

@HiltViewModel
class FoodDetailsViewModel @Inject constructor(menuRepo: MenuRepository, private val cart: CartRepository, saved: SavedStateHandle) : ViewModel() {
    private val id: String = saved["id"] ?: ""
    val item = menuRepo.observeMenu().map { l -> l.firstOrNull { it.itemId == id } }.asState(this, null)
    val loaded = menuRepo.observeMenu().map { true }.asState(this, false)
    fun addToCart(item: MenuItem, qty: Int) = cart.add(item, qty)
}

@HiltViewModel
class CartViewModel @Inject constructor(private val cart: CartRepository) : ViewModel() {
    val items = cart.items
    val subtotal = cart.items.map { PriceCalculator.subtotal(it) }.asState(this, 0.0)
    fun setQuantity(id: String, q: Int) = cart.setQuantity(id, q)
    fun remove(id: String) = cart.remove(id)
    fun clear() = cart.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BookingViewModel @Inject constructor(repo: BookingRepository, private val holder: PickupSelectionHolder) : ViewModel() {
    val dates: List<String> = (0..6).map { LocalDate.now().plusDays(it.toLong()).toString() }
    private val _date = MutableStateFlow(dates.first())
    val date = _date.asStateFlow()
    val slots = _date.flatMapLatest { repo.observeSlots(it) }.asState(this, null as List<PickupSlot>?)
    val selected = holder.selected
    fun selectDate(d: String) { _date.value = d; if (holder.selected.value?.date != d) holder.selected.value = null }
    fun select(slot: PickupSlot) { holder.selected.value = slot }
}

data class CheckoutUiState(val block: String = "", val canteen: String = "", val instructions: String = "", val placing: Boolean = false, val error: String? = null, val placedOrderId: String? = null)

@HiltViewModel
class CheckoutViewModel @Inject constructor(
    private val cart: CartRepository, private val orders: OrderRepository, private val holder: PickupSelectionHolder, queueRepo: QueueRepository
) : ViewModel() {
    val items = cart.items
    val slot = holder.selected
    val queue = queueRepo.observeQueue().asState(this, null)
    private val _ui = MutableStateFlow(CheckoutUiState())
    val ui = _ui.asStateFlow()
    /** Idempotency key: the server returns the same order if this request is retried, preventing duplicates. */
    private var requestId = "ord_" + UUID.randomUUID().toString().replace("-", "")

    fun onInstructions(v: String) = _ui.update { it.copy(instructions = v.take(200)) }
    fun onBlock(v: String) = _ui.update { it.copy(block = v) }
    fun onCanteen(v: String) = _ui.update { it.copy(canteen = v) }

    fun placeOrder() {
        if (_ui.value.placing || _ui.value.placedOrderId != null) return
        val s = holder.selected.value
        val list = cart.items.value
        if (list.isEmpty()) { _ui.update { it.copy(error = "Your cart is empty.") }; return }
        if (_ui.value.block.isBlank() || _ui.value.canteen.isBlank()) { _ui.update { it.copy(error = "Please select your block and canteen.") }; return }
        if (s == null) { _ui.update { it.copy(error = "Please choose a pickup slot.") }; return }
        _ui.update { it.copy(placing = true, error = null) }
        viewModelScope.launch {
            val req = CreateOrderRequest(requestId, list.map { LineItem(it.item.itemId, it.quantity) }, s.slotId, _ui.value.instructions.trim(), _ui.value.block, _ui.value.canteen)
            when (val r = orders.createOrder(req)) {
                is Resource.Success -> {
                    cart.clear(); holder.selected.value = null
                    _ui.update { it.copy(placing = false, placedOrderId = r.data) }
                }
                is Resource.Error -> _ui.update { it.copy(placing = false, error = r.message) }
            }
        }
    }
}

@HiltViewModel
class OrdersViewModel @Inject constructor(auth: AuthRepository, orders: OrderRepository) : ViewModel() {
    val orders = orders.observeMyOrders(auth.currentUid ?: "").asState(this, null as List<Order>?)
}

@HiltViewModel
class OrderDetailsViewModel @Inject constructor(
    orders: OrderRepository, private val menuRepo: MenuRepository, private val cart: CartRepository, saved: SavedStateHandle
) : ViewModel() {
    private val id: String = saved["id"] ?: ""
    val order = orders.observeOrder(id).asState(this, null)
    val message = MutableStateFlow<String?>(null)

    fun reorder(order: Order, onDone: () -> Unit) {
        viewModelScope.launch {
            val menu = menuRepo.observeMenu().first().associateBy { it.itemId }
            var added = 0; var skipped = 0
            order.items.forEach { oi ->
                val m = menu[oi.itemId]
                if (m != null && m.available) { cart.add(m, oi.quantity); added++ } else skipped++
            }
            if (added == 0) message.value = "None of these items are currently available."
            else { if (skipped > 0) message.value = "$skipped item(s) are no longer available and were skipped."; onDone() }
        }
    }
}

@HiltViewModel
class QueueViewModel @Inject constructor(private val repo: QueueRepository) : ViewModel() {
    val queue = repo.observeQueue().asState(this, null)
    val refreshing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            message.value = when (val r = repo.refresh()) { is Resource.Success -> "Queue refreshed"; is Resource.Error -> r.message }
            refreshing.value = false
        }
    }
}

data class ProfileEdit(val fullName: String = "", val department: String = "", val hostel: String = "", val phone: String = "", val errors: Map<String, String> = emptyMap())

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository, private val users: UserRepository, private val storage: StorageRepository, prefs: PreferencesRepository, private val prefsRepo: PreferencesRepository
) : ViewModel() {
    private val uid = auth.currentUid ?: ""
    val profile = users.observeProfile(uid).asState(this, auth.currentProfile.value)
    val theme = prefs.themeMode.asState(this, ThemeMode.SYSTEM)
    val notificationsEnabled = prefs.notificationsEnabled.asState(this, true)
    val message = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    val edit = MutableStateFlow<ProfileEdit?>(null)

    fun startEdit() { profile.value?.let { edit.value = ProfileEdit(it.fullName, it.department, it.hostel, it.phoneNumber) } }
    fun updateEdit(block: ProfileEdit.() -> ProfileEdit) = edit.update { it?.block()?.copy(errors = emptyMap()) }
    fun cancelEdit() { edit.value = null }

    fun saveEdit() {
        val e = edit.value ?: return
        val errs = buildMap {
            Validators.name(e.fullName)?.let { put("name", it) }
            Validators.phoneOptional(e.phone)?.let { put("phone", it) }
        }
        if (errs.isNotEmpty()) { edit.value = e.copy(errors = errs); return }
        viewModelScope.launch {
            busy.value = true
            when (val r = users.updateProfile(uid, e.fullName, e.department, e.hostel, e.phone)) {
                is Resource.Success -> { edit.value = null; message.value = "Profile updated" }
                is Resource.Error -> message.value = r.message
            }
            busy.value = false
        }
    }

    fun uploadImage(uri: Uri) {
        viewModelScope.launch {
            busy.value = true
            when (val up = storage.uploadImage("profiles/$uid", uri)) {
                is Resource.Success -> message.value = when (val r = users.updateProfileImage(uid, up.data)) { is Resource.Success -> "Photo updated"; is Resource.Error -> r.message }
                is Resource.Error -> message.value = up.message
            }
            busy.value = false
        }
    }

    fun setTheme(m: ThemeMode) { viewModelScope.launch { prefsRepo.setTheme(m) } }
    fun setNotifications(v: Boolean) { viewModelScope.launch { prefsRepo.setNotifications(v); auth.registerPushToken(v) } }
    fun sendPasswordReset() {
        val email = profile.value?.email ?: return
        viewModelScope.launch {
            message.value = when (val r = auth.resetPassword(email)) {
                is Resource.Success -> "Password reset link sent to $email"; is Resource.Error -> r.message
            }
        }
    }
    fun logout(done: () -> Unit) { viewModelScope.launch { auth.logout(); done() } }
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(auth: AuthRepository, private val repo: NotificationRepository) : ViewModel() {
    val items = repo.observeMine(auth.currentUid ?: "").asState(this, null as List<AppNotification>?)
    fun markRead(n: AppNotification) { if (!n.read) viewModelScope.launch { repo.markRead(n.notificationId) } }
    fun markAll() { viewModelScope.launch { repo.markAllRead(items.value.orEmpty().filter { !it.read }.map { it.notificationId }) } }
}

data class FeedbackUiState(val category: String = "", val rating: Int = 0, val comment: String = "", val loading: Boolean = false, val error: String? = null, val submitted: Boolean = false)

@HiltViewModel
class FeedbackViewModel @Inject constructor(private val repo: FeedbackRepository) : ViewModel() {
    private val _s = MutableStateFlow(FeedbackUiState())
    val state = _s.asStateFlow()
    fun category(c: String) = _s.update { it.copy(category = c, error = null) }
    fun rating(r: Int) = _s.update { it.copy(rating = r, error = null) }
    fun comment(c: String) = _s.update { it.copy(comment = c.take(500)) }
    fun reset() { _s.value = FeedbackUiState() }
    fun submit() {
        val s = _s.value
        if (s.loading) return
        if (s.category.isBlank()) { _s.update { it.copy(error = "Select a category") }; return }
        if (s.rating !in 1..5) { _s.update { it.copy(error = "Choose a star rating") }; return }
        _s.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.submit(s.category, s.rating, s.comment)) {
                is Resource.Success -> _s.update { it.copy(loading = false, submitted = true) }
                is Resource.Error -> _s.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}

data class AssistantUiState(val messages: List<ChatMessage> = emptyList(), val loading: Boolean = false, val input: String = "")

@HiltViewModel
class AssistantViewModel @Inject constructor(private val chat: ChatRepository) : ViewModel() {
    private val _s = MutableStateFlow(AssistantUiState())
    val state = _s.asStateFlow()
    private var nextId = 1L
    val suggestions = listOf("What is available for lunch today?", "Which vegetarian options are available?", "Suggest something from today's menu", "When is the next pickup slot?", "What are the mess timings?")

    fun onInput(v: String) = _s.update { it.copy(input = v.take(com.ayushshankhdhar.messq.core.constants.Constants.MAX_CHAT_LENGTH)) }
    fun clear() { _s.value = AssistantUiState() }

    fun send(text: String = _s.value.input) {
        val q = text.trim()
        if (q.isEmpty() || _s.value.loading) return
        val history = _s.value.messages
        _s.update { it.copy(messages = it.messages.filter { m -> !m.isError } + ChatMessage(nextId++, q, true), input = "", loading = true) }
        viewModelScope.launch {
            val reply = when (val r = chat.ask(q, history)) {
                is Resource.Success -> ChatMessage(nextId++, r.data, false)
                is Resource.Error -> ChatMessage(nextId++, r.message, false, isError = true)
            }
            _s.update { it.copy(messages = it.messages + reply, loading = false) }
        }
    }

    fun retry() {
        val last = _s.value.messages.lastOrNull { it.fromUser } ?: return
        _s.update { it.copy(messages = it.messages.filter { m -> !m.isError }.dropLastWhile { m -> m.id == last.id }) }
        send(last.text)
    }
}
