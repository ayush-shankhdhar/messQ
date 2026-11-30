package com.ayushshankhdhar.messq.data.remote.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Snapshot listener as a Flow. Errors map to [onError] value so collectors never crash. */
fun <T> Query.listen(map: (QuerySnapshot) -> T, onError: () -> T): Flow<T> = callbackFlow {
    val reg = addSnapshotListener { snap, err -> trySend(if (snap != null && err == null) map(snap) else onError()) }
    awaitClose { reg.remove() }
}

fun <T> DocumentReference.listen(map: (DocumentSnapshot) -> T, onError: () -> T): Flow<T> = callbackFlow {
    val reg = addSnapshotListener { snap, err -> trySend(if (snap != null && err == null) map(snap) else onError()) }
    awaitClose { reg.remove() }
}
