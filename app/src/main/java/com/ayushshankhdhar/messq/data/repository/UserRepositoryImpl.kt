package com.ayushshankhdhar.messq.data.repository

import android.net.Uri
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.core.result.UserMessageException
import com.ayushshankhdhar.messq.core.result.safeResource
import com.ayushshankhdhar.messq.data.remote.firebase.listen
import com.ayushshankhdhar.messq.domain.model.UserProfile
import com.ayushshankhdhar.messq.domain.repository.StorageRepository
import com.ayushshankhdhar.messq.domain.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepositoryImpl @Inject constructor(private val db: FirebaseFirestore) : UserRepository {
    override fun observeProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid).listen({ it.toObject(UserProfile::class.java)?.copy(uid = it.id) }, { null })

    override suspend fun updateProfile(uid: String, fullName: String, department: String, hostel: String, phone: String) = safeResource {
        db.collection("users").document(uid).update(
            mapOf("fullName" to fullName.trim(), "department" to department.trim(), "hostel" to hostel.trim(),
                "phoneNumber" to phone.trim(), "updatedAt" to System.currentTimeMillis())
        ).await(); Unit
    }

    override suspend fun updateProfileImage(uid: String, url: String) = safeResource {
        db.collection("users").document(uid).update(mapOf("profileImageUrl" to url, "updatedAt" to System.currentTimeMillis())).await(); Unit
    }
}

@Singleton
class StorageRepositoryImpl @Inject constructor(private val storage: FirebaseStorage, private val auth: FirebaseAuth) : StorageRepository {
    override suspend fun uploadImage(folder: String, uri: Uri): Resource<String> = safeResource {
        if (auth.currentUser == null) throw UserMessageException("Please log in again.")
        val ref = storage.reference.child("$folder/${UUID.randomUUID()}.jpg")
        ref.putFile(uri).await()
        ref.downloadUrl.await().toString()
    }
}
