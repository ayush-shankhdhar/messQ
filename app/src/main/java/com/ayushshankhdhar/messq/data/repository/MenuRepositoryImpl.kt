package com.ayushshankhdhar.messq.data.repository

import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.result.safeResource
import com.ayushshankhdhar.messq.data.local.database.CacheDao
import com.ayushshankhdhar.messq.data.local.database.MenuEntity
import com.ayushshankhdhar.messq.di.ApplicationScope
import com.ayushshankhdhar.messq.domain.model.MenuItem
import com.ayushshankhdhar.messq.domain.repository.MenuRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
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
class MenuRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore, private val auth: FirebaseAuth, private val dao: CacheDao,
    private val gson: Gson, @ApplicationScope private val scope: CoroutineScope
) : MenuRepository {
    private val col get() = db.collection("menuItems")

    private suspend fun cached(): List<MenuItem> =
        dao.menu().mapNotNull { runCatching { gson.fromJson(it.json, MenuItem::class.java) }.getOrNull() }.sortedBy { it.name }

    /** Firestore is the source of truth; every snapshot is written through to Room, which is used when the listener fails. */
    override fun observeMenu(): Flow<List<MenuItem>> = callbackFlow {
        val reg = col.addSnapshotListener { snap, err ->
            if (snap != null && err == null) {
                val items = snap.documents.mapNotNull { d -> d.toObject(MenuItem::class.java)?.copy(itemId = d.id) }.sortedBy { it.name }
                trySend(items)
                scope.launch { dao.replaceMenu(items.map { MenuEntity(it.itemId, gson.toJson(it)) }) }
            } else scope.launch { trySend(cached()) }
        }
        awaitClose { reg.remove() }
    }

    override suspend fun saveItem(item: MenuItem): Resource<Unit> = safeResource {
        val now = System.currentTimeMillis()
        val ref = if (item.itemId.isBlank()) col.document() else col.document(item.itemId)
        val toSave = item.copy(
            itemId = ref.id, updatedAt = now,
            createdAt = if (item.createdAt == 0L) now else item.createdAt,
            createdBy = item.createdBy.ifBlank { auth.currentUser?.uid ?: "" }
        )
        ref.set(toSave).await(); Unit
    }

    override suspend fun deleteItem(itemId: String) = safeResource { col.document(itemId).delete().await(); Unit }

    override suspend fun setAvailability(itemId: String, available: Boolean) = safeResource {
        col.document(itemId).update(mapOf("available" to available, "updatedAt" to System.currentTimeMillis())).await(); Unit
    }

    override suspend fun seedDemoData(): Resource<Int> = safeResource {
        val uid = auth.currentUser?.uid ?: ""
        val now = System.currentTimeMillis()
        val batch = db.batch()
        SeedData.items.forEach { batch.set(col.document(it.itemId), it.copy(createdAt = now, updatedAt = now, createdBy = uid)) }
        batch.commit().await()
        SeedData.items.size
    }
}
