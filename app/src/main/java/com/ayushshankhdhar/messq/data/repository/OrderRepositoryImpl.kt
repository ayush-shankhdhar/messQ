package com.ayushshankhdhar.messq.data.repository

import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.result.UserMessageException
import com.ayushshankhdhar.messq.core.result.safeResource
import com.ayushshankhdhar.messq.data.local.database.CacheDao
import com.ayushshankhdhar.messq.data.local.database.OrderEntity
import com.ayushshankhdhar.messq.data.remote.firebase.listen
import com.ayushshankhdhar.messq.di.ApplicationScope
import com.ayushshankhdhar.messq.domain.model.CreateOrderRequest
import com.ayushshankhdhar.messq.domain.model.Order
import com.ayushshankhdhar.messq.domain.model.OrderStatus
import com.ayushshankhdhar.messq.domain.repository.OrderRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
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
    private val db: FirebaseFirestore, private val functions: FirebaseFunctions, private val dao: CacheDao,
    private val gson: Gson, @ApplicationScope private val scope: CoroutineScope
) : OrderRepository {
    private val col get() = db.collection("orders")

    /** Orders are created ONLY by the trusted Cloud Function (validates prices, availability, slot capacity transactionally). */
    override suspend fun createOrder(request: CreateOrderRequest): Resource<String> = safeResource {
        val payload = mapOf(
            "requestId" to request.requestId, "slotId" to request.slotId, "instructions" to request.instructions,
            "items" to request.items.map { mapOf("itemId" to it.itemId, "quantity" to it.quantity) }
        )
        val data = functions.getHttpsCallable("createOrder").call(payload).await().data as? Map<*, *>
        data?.get("orderId") as? String ?: throw UserMessageException("Order could not be confirmed. Please try again.")
    }

    override fun observeMyOrders(uid: String): Flow<List<Order>> = callbackFlow {
        val reg = col.whereEqualTo("userId", uid).addSnapshotListener { snap, err ->
            if (snap != null && err == null) {
                val list = snap.documents.mapNotNull { d -> d.toObject(Order::class.java)?.copy(orderId = d.id) }.sortedByDescending { it.createdAt }
                trySend(list)
                scope.launch { dao.replaceOrders(uid, list.map { OrderEntity(it.orderId, uid, it.createdAt, gson.toJson(it)) }) }
            } else scope.launch {
                trySend(dao.orders(uid).mapNotNull { runCatching { gson.fromJson(it.json, Order::class.java) }.getOrNull() })
            }
        }
        awaitClose { reg.remove() }
    }

    override fun observeOrder(orderId: String): Flow<Order?> =
        col.document(orderId).listen({ it.toObject(Order::class.java)?.copy(orderId = it.id) }, { null })

    override fun observeAllOrders(): Flow<List<Order>> =
        col.orderBy("createdAt", Query.Direction.DESCENDING).limit(300)
            .listen({ s -> s.documents.mapNotNull { d -> d.toObject(Order::class.java)?.copy(orderId = d.id) } }, { emptyList() })

    override suspend fun updateStatus(orderId: String, status: OrderStatus, reason: String) = safeResource {
        functions.getHttpsCallable("updateOrderStatus")
            .call(mapOf("orderId" to orderId, "status" to status.name, "reason" to reason)).await(); Unit
    }
}
