package com.ayushshankhdhar.messq.domain.repository

import android.net.Uri
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val currentUid: String?
    val currentProfile: StateFlow<UserProfile?>
    suspend fun login(email: String, password: String): Resource<UserProfile>
    suspend fun register(data: RegistrationData): Resource<UserProfile>
    /** Canteen-owner login: fails (and signs out) if the account is not an admin. */
    suspend fun adminLogin(email: String, password: String): Resource<UserProfile>
    /** Canteen-owner sign-up: needs a valid invite code that exists in the database (adminInvites/{code}). */
    suspend fun registerAdmin(fullName: String, email: String, password: String, code: String): Resource<UserProfile>
    suspend fun resetPassword(email: String): Resource<Unit>
    /** Returns Success(null) when no session exists. */
    suspend fun restoreSession(): Resource<UserProfile?>
    suspend fun logout()
    suspend fun registerPushToken(enabled: Boolean)
}

interface UserRepository {
    fun observeProfile(uid: String): Flow<UserProfile?>
    suspend fun updateProfile(uid: String, fullName: String, department: String, hostel: String, phone: String): Resource<Unit>
    suspend fun updateProfileImage(uid: String, url: String): Resource<Unit>
}

interface StorageRepository { suspend fun uploadImage(folder: String, uri: Uri): Resource<String> }

interface MenuRepository {
    fun observeMenu(): Flow<List<MenuItem>>
    suspend fun saveItem(item: MenuItem): Resource<Unit>
    suspend fun deleteItem(itemId: String): Resource<Unit>
    suspend fun setAvailability(itemId: String, available: Boolean): Resource<Unit>
    suspend fun seedDemoData(): Resource<Int>
}

interface OrderRepository {
    suspend fun createOrder(request: CreateOrderRequest): Resource<String>
    fun observeMyOrders(uid: String): Flow<List<Order>>
    fun observeOrder(orderId: String): Flow<Order?>
    fun observeAllOrders(): Flow<List<Order>>
    suspend fun updateStatus(orderId: String, status: OrderStatus, reason: String = ""): Resource<Unit>
}

interface QueueRepository {
    fun observeQueue(): Flow<QueueInfo?>
    suspend fun refresh(): Resource<Unit>
    suspend fun updateQueue(info: QueueInfo): Resource<Unit>
    fun observeSettings(): Flow<MessSettings?>
    suspend fun saveSettings(settings: MessSettings): Resource<Unit>
}

interface BookingRepository {
    fun observeSlots(date: String): Flow<List<PickupSlot>>
    fun observeUpcomingSlots(fromDate: String): Flow<List<PickupSlot>>
    suspend fun createSlots(slots: List<PickupSlot>): Resource<Unit>
    suspend fun updateSlot(slotId: String, capacity: Int, available: Boolean): Resource<Unit>
    suspend fun deleteSlot(slotId: String): Resource<Unit>
}

interface FeedbackRepository {
    suspend fun submit(category: String, rating: Int, comment: String): Resource<Unit>
    fun observeAll(): Flow<List<Feedback>>
}

interface NotificationRepository {
    fun observeMine(uid: String): Flow<List<AppNotification>>
    suspend fun markRead(id: String): Resource<Unit>
    suspend fun markAllRead(ids: List<String>): Resource<Unit>
}

interface AnnouncementRepository {
    fun observeActive(): Flow<List<Announcement>>
    fun observeAll(): Flow<List<Announcement>>
    suspend fun save(a: Announcement): Resource<Unit>
    suspend fun delete(id: String): Resource<Unit>
}

interface ChatRepository { suspend fun ask(message: String, history: List<ChatMessage>): Resource<String> }

interface CartRepository {
    val items: StateFlow<List<CartItem>>
    fun add(item: MenuItem, quantity: Int = 1)
    fun setQuantity(itemId: String, quantity: Int)
    fun remove(itemId: String)
    fun clear()
}
