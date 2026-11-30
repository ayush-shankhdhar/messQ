package com.ayushshankhdhar.messq

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayushshankhdhar.messq.core.utils.ConnectivityObserver
import com.ayushshankhdhar.messq.data.local.prefs.PreferencesRepository
import com.ayushshankhdhar.messq.domain.model.ThemeMode
import com.ayushshankhdhar.messq.domain.model.UserProfile
import com.ayushshankhdhar.messq.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    prefs: PreferencesRepository, connectivity: ConnectivityObserver, private val auth: AuthRepository
) : ViewModel() {
    val themeMode = prefs.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val online = connectivity.online.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val profile: StateFlow<UserProfile?> = auth.currentProfile

    /** Order id from a tapped push notification; consumed by the student host. */
    val pendingOrderId = MutableStateFlow<String?>(null)

    /** Restores the profile after process death (Firebase session persists). Returns false if the user must log in. */
    fun restore(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (auth.currentProfile.value != null) return@launch onResult(true)
            if (auth.currentUid == null) return@launch onResult(false)
            val r = auth.restoreSession()
            onResult(r is com.ayushshankhdhar.messq.core.result.Resource.Success && r.data != null)
        }
    }

    fun logout(done: () -> Unit) { viewModelScope.launch { auth.logout(); done() } }
    fun registerPush(enabled: Boolean) { viewModelScope.launch { auth.registerPushToken(enabled) } }
}
