package com.ayushshankhdhar.messq.data.repository

import com.ayushshankhdhar.messq.core.constants.Constants
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.result.UserMessageException
import com.ayushshankhdhar.messq.core.result.safeResource
import com.ayushshankhdhar.messq.data.local.database.CacheDao
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.repository.AuthRepository
import com.ayushshankhdhar.messq.domain.repository.CartRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val messaging: FirebaseMessaging,
    private val dao: CacheDao,
    private val cart: CartRepository
) : AuthRepository {
    private val _profile = MutableStateFlow<UserProfile?>(null)
    override val currentProfile: StateFlow<UserProfile?> = _profile.asStateFlow()
    override val currentUid: String? get() = auth.currentUser?.uid

    /** Role comes from the server-set custom claim "admin" (see functions/scripts/set-admin.js), never from client data. */
    private suspend fun loadProfile(forceRefresh: Boolean): UserProfile? {
        val user = auth.currentUser ?: return null
        val token = user.getIdToken(forceRefresh).await()
        val isAdmin = token.claims["admin"] == true
        val ref = db.collection("users").document(user.uid)
        val doc = ref.get().await()
        val base = doc.toObject(UserProfile::class.java)?.copy(uid = user.uid) ?: UserProfile(
            uid = user.uid, fullName = user.displayName ?: user.email?.substringBefore("@") ?: "Student",
            email = user.email ?: "", createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
        ).also { p -> if (!isAdmin) runCatching { ref.set(p).await() } }
        if (!base.active) { auth.signOut(); throw UserMessageException("This account has been disabled.") }
        return base.copy(role = if (isAdmin) Role.ADMIN else Role.STUDENT).also { _profile.value = it }
    }

    override suspend fun login(email: String, password: String): Resource<UserProfile> = safeResource {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        loadProfile(true) ?: throw UserMessageException("Could not load your profile.")
    }

    override suspend fun register(data: RegistrationData): Resource<UserProfile> = safeResource {
        val cred = auth.createUserWithEmailAndPassword(data.email.trim(), data.password).await()
        val uid = cred.user!!.uid
        val now = System.currentTimeMillis()
        val profile = UserProfile(
            uid = uid, fullName = data.fullName.trim(), email = data.email.trim(),
            registrationNumber = data.registrationNumber.trim().uppercase(), department = data.department.trim(),
            hostel = data.hostel.trim(), phoneNumber = data.phone.trim(), role = Role.STUDENT,
            createdAt = now, updatedAt = now
        )
        try {
            // The registrationNumbers doc can only be created once -> guarantees unique registration numbers.
            db.batch()
                .set(db.collection("registrationNumbers").document(profile.registrationNumber), mapOf("uid" to uid))
                .set(db.collection("users").document(uid), profile)
                .commit().await()
        } catch (e: Exception) {
            cred.user?.delete()?.await()
            auth.signOut()
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                throw UserMessageException("This registration number is already registered.")
            throw e
        }
        _profile.value = profile
        profile
    }

    override suspend fun resetPassword(email: String): Resource<Unit> = safeResource {
        auth.sendPasswordResetEmail(email.trim()).await(); Unit
    }

    override suspend fun restoreSession(): Resource<UserProfile?> = safeResource { loadProfile(false) }

    override suspend fun logout() {
        runCatching { messaging.unsubscribeFromTopic(Constants.ANNOUNCEMENT_TOPIC).await() }
        auth.signOut()
        // Clear local data first, and drop the profile LAST: nulling it swaps the host screen to a spinner,
        // which disposes the caller's ViewModel and would cancel this coroutine before it navigates to Login.
        runCatching { cart.clear() }
        runCatching { dao.clearAllOrders() }
        _profile.value = null
    }

    override suspend fun registerPushToken(enabled: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            if (enabled) {
                val token = messaging.token.await()
                db.collection("users").document(uid).update("fcmToken", token).await()
                messaging.subscribeToTopic(Constants.ANNOUNCEMENT_TOPIC).await()
            } else {
                db.collection("users").document(uid).update("fcmToken", "").await()
                messaging.unsubscribeFromTopic(Constants.ANNOUNCEMENT_TOPIC).await()
            }
        }
    }
}
