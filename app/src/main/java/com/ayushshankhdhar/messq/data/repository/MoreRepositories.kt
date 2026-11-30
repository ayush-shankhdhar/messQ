package com.ayushshankhdhar.messq.data.repository

import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.result.UserMessageException
import com.ayushshankhdhar.messq.core.result.safeResource
import com.ayushshankhdhar.messq.data.local.database.AnnouncementEntity
import com.ayushshankhdhar.messq.data.local.database.CacheDao
import com.ayushshankhdhar.messq.data.remote.firebase.listen
import com.ayushshankhdhar.messq.di.ApplicationScope
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.repository.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QueueRepositoryImpl @Inject constructor(private val db: FirebaseFirestore, private val auth: FirebaseAuth) : QueueRepository {
    private val ref get() = db.collection("queue").document(Constants.MESS_ID)
    override fun observeQueue(): Flow<QueueInfo?> = ref.listen({ it.toObject(QueueInfo::class.java) }, { null })
    override suspend fun refresh() = safeResource { ref.get(Source.SERVER).await(); Unit }
    override suspend fun updateQueue(info: QueueInfo) = safeResource {
        ref.set(info.copy(updatedAt = System.currentTimeMillis(), updatedBy = auth.currentUser?.uid ?: "")).await(); Unit
    }
    override fun observeSettings(): Flow<MessSettings?> =
        db.collection("settings").document("mess").listen({ it.toObject(MessSettings::class.java) }, { null })
    override suspend fun saveSettings(settings: MessSettings) = safeResource {
        db.collection("settings").document("mess").set(settings.copy(updatedAt = System.currentTimeMillis())).await(); Unit
    }
}

@Singleton
class BookingRepositoryImpl @Inject constructor(private val db: FirebaseFirestore) : BookingRepository {
    private val col get() = db.collection("pickupSlots")
    private fun mapSlots(s: com.google.firebase.firestore.QuerySnapshot) =
        s.documents.mapNotNull { d -> d.toObject(PickupSlot::class.java)?.copy(slotId = d.id) }.sortedWith(compareBy({ it.date }, { it.startTime }))
    override fun observeSlots(date: String) = col.whereEqualTo("date", date).listen({ mapSlots(it) }, { emptyList() })
    override fun observeUpcomingSlots(fromDate: String) = col.whereGreaterThanOrEqualTo("date", fromDate).listen({ mapSlots(it) }, { emptyList() })

    override suspend fun createSlots(slots: List<PickupSlot>) = safeResource {
        val now = System.currentTimeMillis()
        slots.chunked(400).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { s ->
                // Deterministic id (date + start) prevents duplicate slots for the same time window.
                val ref = col.document("${s.date}_${s.startTime.replace(":", "")}")
                b.set(ref, s.copy(slotId = ref.id, bookedCount = 0, createdAt = now, updatedAt = now))
            }
            b.commit().await()
        }
    }
    override suspend fun updateSlot(slotId: String, capacity: Int, available: Boolean) = safeResource {
        col.document(slotId).update(mapOf("capacity" to capacity, "available" to available, "updatedAt" to System.currentTimeMillis())).await(); Unit
    }
    override suspend fun deleteSlot(slotId: String) = safeResource { col.document(slotId).delete().await(); Unit }
}

@Singleton
class FeedbackRepositoryImpl @Inject constructor(private val db: FirebaseFirestore, private val auth: FirebaseAuth) : FeedbackRepository {
    override suspend fun submit(category: String, rating: Int, comment: String) = safeResource {
        val uid = auth.currentUser?.uid ?: throw UserMessageException("Please log in again.")
        val ref = db.collection("feedback").document()
        ref.set(Feedback(ref.id, uid, category, rating, comment.trim(), System.currentTimeMillis())).await(); Unit
    }
    override fun observeAll(): Flow<List<Feedback>> =
        db.collection("feedback").orderBy("createdAt", Query.Direction.DESCENDING).limit(200)
            .listen({ s -> s.documents.mapNotNull { d -> d.toObject(Feedback::class.java)?.copy(feedbackId = d.id) } }, { emptyList() })
}

@Singleton
class NotificationRepositoryImpl @Inject constructor(private val db: FirebaseFirestore) : NotificationRepository {
    private val col get() = db.collection("notifications")
    override fun observeMine(uid: String): Flow<List<AppNotification>> =
        col.whereEqualTo("userId", uid).listen(
            { s -> s.documents.mapNotNull { d -> d.toObject(AppNotification::class.java)?.copy(notificationId = d.id) }.sortedByDescending { it.createdAt } },
            { emptyList() })
    override suspend fun markRead(id: String) = safeResource { col.document(id).update("read", true).await(); Unit }
    override suspend fun markAllRead(ids: List<String>) = safeResource {
        ids.chunked(400).forEach { chunk -> db.batch().also { b -> chunk.forEach { b.update(col.document(it), "read", true) } }.commit().await() }
    }
}

@Singleton
class AnnouncementRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore, private val auth: FirebaseAuth, private val dao: CacheDao,
    private val gson: Gson, @ApplicationScope private val scope: CoroutineScope
) : AnnouncementRepository {
    private val col get() = db.collection("announcements")

    private fun all(): Flow<List<Announcement>> = callbackFlow {
        val reg = col.orderBy("createdAt", Query.Direction.DESCENDING).limit(50).addSnapshotListener { snap, err ->
            if (snap != null && err == null) {
                val list = snap.documents.mapNotNull { d -> d.toObject(Announcement::class.java)?.copy(announcementId = d.id) }
                trySend(list)
                scope.launch { dao.replaceAnnouncements(list.map { AnnouncementEntity(it.announcementId, it.createdAt, gson.toJson(it)) }) }
            } else scope.launch {
                trySend(dao.announcements().mapNotNull { runCatching { gson.fromJson(it.json, Announcement::class.java) }.getOrNull() })
            }
        }
        awaitClose { reg.remove() }
    }

    override fun observeAll(): Flow<List<Announcement>> = all()
    override fun observeActive(): Flow<List<Announcement>> = all().map { list ->
        val now = System.currentTimeMillis()
        list.filter { it.active && it.startAt <= now && (it.endAt == 0L || it.endAt >= now) }
    }
    override suspend fun save(a: Announcement) = safeResource {
        val now = System.currentTimeMillis()
        val ref = if (a.announcementId.isBlank()) col.document() else col.document(a.announcementId)
        ref.set(a.copy(announcementId = ref.id, createdAt = if (a.createdAt == 0L) now else a.createdAt,
            startAt = if (a.startAt == 0L) now else a.startAt, createdBy = auth.currentUser?.uid ?: "")).await(); Unit
    }
    override suspend fun delete(id: String) = safeResource { col.document(id).delete().await(); Unit }
}

@Singleton
class ChatRepositoryImpl @Inject constructor(private val functions: FirebaseFunctions) : ChatRepository {
    /** The Gemini key lives only in Cloud Functions (Firebase secret). The app sends just the question + short history. */
    override suspend fun ask(message: String, history: List<ChatMessage>): Resource<String> = safeResource {
        val payload = mapOf(
            "message" to message,
            "history" to history.filter { !it.isError }.takeLast(6).map { mapOf("role" to if (it.fromUser) "user" else "assistant", "text" to it.text.take(Constants.MAX_CHAT_LENGTH)) }
        )
        val data = functions.getHttpsCallable("chatAssistant").call(payload).await().data as? Map<*, *>
        (data?.get("reply") as? String)?.takeIf { it.isNotBlank() } ?: throw UserMessageException("The assistant returned an empty answer. Please try again.")
    }
}

@Singleton
class CartRepositoryImpl @Inject constructor() : CartRepository {
    private val _items = MutableStateFlow<List<CartItem>>(emptyList())
    override val items: StateFlow<List<CartItem>> = _items.asStateFlow()
    override fun add(item: MenuItem, quantity: Int) = _items.update { list ->
        val existing = list.find { it.item.itemId == item.itemId }
        if (existing == null) list + CartItem(item, quantity.coerceIn(1, 20))
        else list.map { if (it.item.itemId == item.itemId) it.copy(quantity = (it.quantity + quantity).coerceAtMost(20)) else it }
    }
    override fun setQuantity(itemId: String, quantity: Int) = _items.update { list ->
        list.map { if (it.item.itemId == itemId) it.copy(quantity = quantity.coerceIn(1, 20)) else it }
    }
    override fun remove(itemId: String) = _items.update { l -> l.filterNot { it.item.itemId == itemId } }
    override fun clear() { _items.value = emptyList() }
}
