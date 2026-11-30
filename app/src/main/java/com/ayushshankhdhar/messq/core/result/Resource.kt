package com.ayushshankhdhar.messq.core.result

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException

sealed interface Resource<out T> {
    data class Success<T>(val data: T) : Resource<T>
    data class Error(val message: String) : Resource<Nothing>
}

class UserMessageException(message: String) : Exception(message)

const val GENERIC_ERROR = "Something went wrong. Please try again."
const val NETWORK_ERROR = "No internet connection. Please check your network and try again."

suspend inline fun <T> safeResource(block: () -> T): Resource<T> = try {
    Resource.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Resource.Error(e.toUserMessage())
}

fun Throwable.toUserMessage(): String = when (this) {
    is UserMessageException -> message ?: GENERIC_ERROR
    is FirebaseNetworkException -> NETWORK_ERROR
    is FirebaseAuthWeakPasswordException -> "Password is too weak."
    is FirebaseAuthUserCollisionException -> "An account with this email already exists."
    is FirebaseAuthInvalidUserException, is FirebaseAuthInvalidCredentialsException -> "Invalid email or password."
    is FirebaseTooManyRequestsException -> "Too many attempts. Please try again later."
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "You don't have permission to do that."
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> NETWORK_ERROR
        else -> GENERIC_ERROR
    }
    is FirebaseFunctionsException -> when (code) {
        FirebaseFunctionsException.Code.UNAVAILABLE, FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> NETWORK_ERROR
        FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Please log in again."
        FirebaseFunctionsException.Code.PERMISSION_DENIED -> "You don't have permission to do that."
        FirebaseFunctionsException.Code.INTERNAL, FirebaseFunctionsException.Code.UNKNOWN -> GENERIC_ERROR
        else -> message?.takeIf { it.isNotBlank() } ?: GENERIC_ERROR
    }
    else -> GENERIC_ERROR
}
