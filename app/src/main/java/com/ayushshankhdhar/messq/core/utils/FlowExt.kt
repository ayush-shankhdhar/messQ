package com.ayushshankhdhar.messq.core.utils

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*

/** Lifecycle-friendly StateFlow. `null` initial value means "still loading" for list/data flows. */
fun <T> Flow<T>.asState(vm: ViewModel, initial: T): StateFlow<T> =
    catch { }.stateIn(vm.viewModelScope, SharingStarted.WhileSubscribed(5000), initial)
