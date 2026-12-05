package com.ayushshankhdhar.messq.data.repository

import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.result.UserMessageException
import com.ayushshankhdhar.messq.core.result.safeResource
import com.ayushshankhdhar.messq.data.local.database.CacheDao
import com.ayushshankhdhar.messq.data.local.database.OrderEntity
import com.ayushshankhdhar.messq.data.remote.firebase.listen
import com.ayushshankhdhar.messq.di.ApplicationScope
import com.ayushshankhdhar.messq.core.utils.slotLabel
import com.ayushshankhdhar.messq.domain.model.CreateOrderRequest
import com.ayushshankhdhar.messq.domain.model.PickupSlot
import com.ayushshankhdhar.messq.domain.usecase.OrderTransitions
import com.ayushshankhdhar.messq.domain.usecase.SlotValidator
import java.time.LocalDateTime
import com.ayushshankhdhar.messq.domain.model.Order
import com.ayushshankhdhar.messq.domain.model.effectiveStatus
import com.ayushshankhdhar.messq.domain.model.withAutoProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import com.ayushshankhdhar.messq.domain.model.OrderStatus
import com.ayushshankhdhar.messq.domain.repository.OrderRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OrderRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore, private val auth: FirebaseAuth, private val dao: CacheDao,
    private val gson: Gson, @ApplicationScope private val scope: CoroutineScope
) : OrderRepository {
    private val col get() = db.collection("orders")

    /** Result of a transaction body: either a value or a user-facing error (we never throw inside a Firestore transaction). */
    private class Tx(val value: String? = null, val error: String? = null)

    /**
     * Free-plan (no Cloud Functions) order placement. Everything is validated against the database inside ONE
     * Firestore transaction: prices come from menuItems (never the client), the slot is checked and its
     * bookedCount is incremented atomically, and requestId doubles as the order id so a retry can't duplicate it.
     */
    override suspend fun createOrder(request: CreateOrderRequest): Resource<String> = safeResource {
        val uid = auth.currentUser?.uid ?: throw UserMessageException("Please log in again.")
        if (request.block !in Constants.BLOCKS) throw UserMessageException("Please select a valid block.")
        if (request.canteen !in Constants.CANTEENS) throw UserMessageException("Please select a valid canteen.")
        val qty = request.items.groupBy { it.itemId }.mapValues { e -> e.value.sumOf { it.quantity }.coerceAtMost(20) }
        if (qty.isEmpty() || qty.size > 20 || qty.values.any { it < 1 }) throw UserMessageException("Your cart is empty or invalid.")
        val note = request.instructions.trim().take(200)
        val orderRef = col.document(request.requestId)

        val result = db.runTransaction { tx ->
            if (tx.get(orderRef).exists()) return@runTransaction Tx(orderRef.id) // idempotent retry
            val queue = tx.get(db.collection("queue").document(Constants.MESS_ID))
            val slotRef = db.collection("pickupSlots").document(request.slotId)
            val slotSnap = tx.get(slotRef)
            val itemSnaps = qty.keys.map { tx.get(db.collection("menuItems").document(it)) }
            val user = tx.get(db.collection("users").document(uid))

            if (queue.getBoolean("orderingPaused") == true) return@runTransaction Tx(error = "The mess has paused new orders. Please try again shortly.")
            val slot = slotSnap.toObject(PickupSlot::class.java)?.copy(slotId = slotSnap.id)
                ?: return@runTransaction Tx(error = "That pickup slot no longer exists.")
            if (slot.startTime < Constants.PICKUP_OPEN || slot.endTime > Constants.PICKUP_CLOSE) return@runTransaction Tx(error = "Pickup is only available between 9:00 AM and 5:00 PM.")
            if (!slot.available) return@runTransaction Tx(error = "That pickup slot is closed.")
            if (SlotValidator.isPast(slot, LocalDateTime.now())) return@runTransaction Tx(error = "That pickup slot has already passed.")
            if (slot.bookedCount >= slot.capacity) return@runTransaction Tx(error = "That pickup slot is fully booked. Please choose another.")

            val lines = ArrayList<Map<String, Any>>()
            var subtotal = 0.0
            for (snap in itemSnaps) {
                if (!snap.exists()) return@runTransaction Tx(error = "An item in your cart is no longer on the menu.")
                val name = snap.getString("name") ?: ""
                if (snap.getBoolean("available") != true) return@runTransaction Tx(error = "$name is no longer available.")
                val price = snap.getDouble("price") ?: 0.0
                val q = qty.getValue(snap.id)
                val line = Math.round(price * q * 100) / 100.0
                subtotal += line
                lines += mapOf("itemId" to snap.id, "itemName" to name, "quantity" to q, "unitPrice" to price, "itemSubtotal" to line)
            }
            subtotal = Math.round(subtotal * 100) / 100.0
            val now = System.currentTimeMillis()
            tx.set(orderRef, mapOf(
                "orderId" to orderRef.id, "userId" to uid, "userName" to (user.getString("fullName") ?: ""),
                "items" to lines, "subtotal" to subtotal, "fees" to 0.0, "totalAmount" to subtotal,
                "paymentMethod" to "PAY_AT_COUNTER", "paymentStatus" to "UNPAID", "orderStatus" to OrderStatus.PENDING.name,
                "pickupDate" to slot.date, "pickupSlotId" to slot.slotId, "pickupSlotLabel" to slotLabel(slot.startTime, slot.endTime),
                "pickupBlock" to request.block, "pickupCanteen" to request.canteen,
                "specialInstructions" to note, "cancellationReason" to "", "createdAt" to now, "updatedAt" to now
            ))
            tx.update(slotRef, mapOf("bookedCount" to slot.bookedCount + 1, "updatedAt" to now))
            Tx(orderRef.id)
        }.await()

        result.error?.let { throw UserMessageException(it) }
        val id = result.value ?: throw UserMessageException("Order could not be confirmed. Please try again.")
        runCatching { notify(uid, "Order placed", "Your order #${id.takeLast(6).uppercase()} was received. Pay at the counter on pickup.", "ORDER_PLACED", id) }
        id
    }

    private suspend fun notify(uid: String, title: String, message: String, type: String, orderId: String) {
        val ref = db.collection("notifications").document()
        ref.set(mapOf("notificationId" to ref.id, "userId" to uid, "title" to title, "message" to message, "type" to type,
            "read" to false, "relatedOrderId" to orderId, "createdAt" to System.currentTimeMillis())).await()
    }

    /** Re-emits every 15s so the time-based status (auto-ready after 5 min) advances without a database write. */
    private val ticker: Flow<Long> = flow { while (true) { emit(System.currentTimeMillis()); delay(15_000) } }

    override fun observeMyOrders(uid: String): Flow<List<Order>> = rawMyOrders(uid).let { src ->
        combine(src, ticker) { l, now -> l.map { it.withAutoProgress(now) } }
    }

    private fun rawMyOrders(uid: String): Flow<List<Order>> = callbackFlow {
        val reg = col.whereEqualTo("userId", uid).addSnapshotListener { snap, err ->
            if (snap != null && err == null) {
                val list = snap.documents.mapNotNull { d -> d.toObject(Order::class.java)?.copy(orderId = d.id) }.sortedByDescending { it.createdAt }
                trySend(list.map { it.withAutoProgress() })
                scope.launch { dao.replaceOrders(uid, list.map { OrderEntity(it.orderId, uid, it.createdAt, gson.toJson(it)) }) }
            } else scope.launch {
                trySend(dao.orders(uid).mapNotNull { runCatching { gson.fromJson(it.json, Order::class.java)?.withAutoProgress() }.getOrNull() })
            }
        }
        awaitClose { reg.remove() }
    }

    override fun observeOrder(orderId: String): Flow<Order?> =
        combine(col.document(orderId).listen({ it.toObject(Order::class.java)?.copy(orderId = it.id) }, { null }), ticker) { o, now -> o?.withAutoProgress(now) }

    override fun observeAllOrders(): Flow<List<Order>> =
        combine(col.orderBy("createdAt", Query.Direction.DESCENDING).limit(300)
            .listen({ s -> s.documents.mapNotNull { d -> d.toObject(Order::class.java)?.copy(orderId = d.id) } }, { emptyList() }), ticker) { l, now -> l.map { it.withAutoProgress(now) } }

    /** Admin-only (enforced by Firestore rules). Validates the transition and frees the slot on cancellation, atomically. */
    override suspend fun updateStatus(orderId: String, status: OrderStatus, reason: String) = safeResource {
        val why = reason.trim().take(200)
        if (status == OrderStatus.CANCELLED && why.length < 3) throw UserMessageException("A cancellation reason is required.")
        val ref = col.document(orderId)
        val result = db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (!snap.exists()) return@runTransaction Tx(error = "Order not found.")
            val stored = runCatching { OrderStatus.valueOf(snap.getString("orderStatus") ?: "") }.getOrDefault(OrderStatus.PENDING)
            val from = effectiveStatus(stored, snap.getLong("createdAt") ?: 0L, System.currentTimeMillis())
            if (!OrderTransitions.canMove(from, status)) return@runTransaction Tx(error = "Cannot change an order from ${from.label} to ${status.label}.")
            val slotRef = db.collection("pickupSlots").document(snap.getString("pickupSlotId")?.ifBlank { "none" } ?: "none")
            val slotSnap = if (status == OrderStatus.CANCELLED) tx.get(slotRef) else null
            val update = mutableMapOf<String, Any>("orderStatus" to status.name, "updatedAt" to System.currentTimeMillis())
            if (status == OrderStatus.CANCELLED) update["cancellationReason"] = why
            if (status == OrderStatus.COMPLETED) update["paymentStatus"] = "PAID" // cash/UPI collected at the counter
            tx.update(ref, update)
            val booked = slotSnap?.getLong("bookedCount") ?: 0L
            if (slotSnap?.exists() == true && booked > 0) tx.update(slotRef, mapOf("bookedCount" to booked - 1, "updatedAt" to System.currentTimeMillis()))
            Tx(snap.getString("userId"))
        }.await()
        result.error?.let { throw UserMessageException(it) }
        val uid = result.value
        if (!uid.isNullOrBlank()) {
            val (title, msg) = when (status) {
                OrderStatus.CONFIRMED -> "Order confirmed" to "The mess confirmed your order."
                OrderStatus.PREPARING -> "Order is being prepared" to "Your food is being prepared."
                OrderStatus.READY_FOR_PICKUP -> "Order ready!" to "Your order is ready for pickup."
                OrderStatus.COMPLETED -> "Order completed" to "Thanks for ordering with MessQ."
                else -> "Order cancelled" to "Your order was cancelled. Reason: $why"
            }
            runCatching { notify(uid, title, msg, "ORDER_${status.name}", orderId) }
        }
        Unit
    }
}
