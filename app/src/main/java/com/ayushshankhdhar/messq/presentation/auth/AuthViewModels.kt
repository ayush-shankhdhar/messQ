package com.ayushshankhdhar.messq.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.data.local.prefs.PreferencesRepository
import com.ayushshankhdhar.messq.domain.model.RegistrationData
import com.ayushshankhdhar.messq.domain.model.Role
import com.ayushshankhdhar.messq.domain.repository.AuthRepository
import com.ayushshankhdhar.messq.domain.usecase.Validators
import com.ayushshankhdhar.messq.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------- Splash ----------
data class SplashState(val error: String? = null)

@HiltViewModel
class SplashViewModel @Inject constructor(private val auth: AuthRepository, private val prefs: PreferencesRepository) : ViewModel() {
    private val _state = MutableStateFlow(SplashState())
    val state = _state.asStateFlow()
    val destination = MutableStateFlow<String?>(null)

    init { start() }

    fun start() {
        _state.value = SplashState()
        viewModelScope.launch {
            val minShow = launch { delay(1200) }
            val route = if (auth.currentUid != null) {
                when (val r = auth.restoreSession()) {
                    is Resource.Success -> r.data?.let { if (it.role == Role.ADMIN) Routes.ADMIN else Routes.STUDENT } ?: Routes.LOGIN
                    is Resource.Error -> { _state.value = SplashState(r.message); return@launch }
                }
            } else if (prefs.onboardingDone.first()) Routes.LOGIN else Routes.ONBOARDING
            minShow.join()
            destination.value = route
        }
    }
}

// ---------- Onboarding ----------
@HiltViewModel
class OnboardingViewModel @Inject constructor(private val prefs: PreferencesRepository) : ViewModel() {
    fun complete(done: () -> Unit) { viewModelScope.launch { prefs.setOnboardingDone(); done() } }
}

// ---------- Login ----------
data class LoginUiState(
    val email: String = "", val password: String = "", val emailError: String? = null, val passwordError: String? = null,
    val loading: Boolean = false, val error: String? = null, val loggedInRole: Role? = null
)

@HiltViewModel
class LoginViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state = _state.asStateFlow()
    fun onEmail(v: String) = _state.update { it.copy(email = v, emailError = null, error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, passwordError = null, error = null) }
    fun login() {
        val s = _state.value
        if (s.loading) return
        val eErr = Validators.email(s.email); val pErr = Validators.loginPassword(s.password)
        if (eErr != null || pErr != null) { _state.update { it.copy(emailError = eErr, passwordError = pErr) }; return }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = auth.login(s.email, s.password)) {
                is Resource.Success -> _state.update { it.copy(loading = false, loggedInRole = r.data.role) }
                is Resource.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}

// ---------- Register ----------
data class RegisterUiState(
    val fullName: String = "", val email: String = "", val regNo: String = "", val department: String = "",
    val hostel: String = "", val phone: String = "", val password: String = "", val confirm: String = "",
    val errors: Map<String, String> = emptyMap(), val loading: Boolean = false, val error: String? = null, val done: Boolean = false
)

@HiltViewModel
class RegisterViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state = _state.asStateFlow()
    fun update(block: RegisterUiState.() -> RegisterUiState) = _state.update { it.block().copy(error = null) }

    fun validate(s: RegisterUiState): Map<String, String> = buildMap {
        Validators.name(s.fullName)?.let { put("name", it) }
        Validators.email(s.email)?.let { put("email", it) }
        Validators.registration(s.regNo)?.let { put("reg", it) }
        Validators.required(s.department.ifBlank { s.hostel }, "Hostel or department")?.let { put("dept", it) }
        Validators.phoneOptional(s.phone)?.let { put("phone", it) }
        Validators.password(s.password)?.let { put("password", it) }
        Validators.confirm(s.password, s.confirm)?.let { put("confirm", it) }
    }

    fun register() {
        val s = _state.value
        if (s.loading) return
        val errs = validate(s)
        if (errs.isNotEmpty()) { _state.update { it.copy(errors = errs) }; return }
        _state.update { it.copy(loading = true, errors = emptyMap(), error = null) }
        viewModelScope.launch {
            val r = auth.register(RegistrationData(s.fullName, s.email, s.regNo, s.department, s.hostel, s.phone, s.password))
            when (r) {
                is Resource.Success -> _state.update { it.copy(loading = false, done = true) }
                is Resource.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}

// ---------- Forgot password ----------
data class ForgotUiState(val email: String = "", val emailError: String? = null, val loading: Boolean = false, val sent: Boolean = false, val error: String? = null)

@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForgotUiState())
    val state = _state.asStateFlow()
    fun onEmail(v: String) = _state.update { it.copy(email = v, emailError = null, error = null) }
    fun send() {
        val s = _state.value
        if (s.loading) return
        Validators.email(s.email)?.let { e -> _state.update { it.copy(emailError = e) }; return }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = auth.resetPassword(s.email)) {
                is Resource.Success -> _state.update { it.copy(loading = false, sent = true) }
                is Resource.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}

// ---------- Admin (canteen owner) login / sign-up ----------
data class AdminAuthUiState(
    val register: Boolean = false, val name: String = "", val email: String = "", val password: String = "", val code: String = "",
    val errors: Map<String, String> = emptyMap(), val loading: Boolean = false, val error: String? = null, val done: Boolean = false
)

@HiltViewModel
class AdminAuthViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AdminAuthUiState())
    val state = _state.asStateFlow()
    fun update(block: AdminAuthUiState.() -> AdminAuthUiState) = _state.update { it.block().copy(error = null, errors = emptyMap()) }
    fun setMode(register: Boolean) = _state.update { it.copy(register = register, error = null, errors = emptyMap()) }

    fun submit() {
        val s = _state.value
        if (s.loading) return
        val errs = buildMap<String, String> {
            Validators.email(s.email)?.let { put("email", it) }
            if (s.register) {
                Validators.name(s.name)?.let { put("name", it) }
                Validators.password(s.password)?.let { put("password", it) }
                Validators.required(s.code.trim(), "Access code")?.let { put("code", it) }
                if (s.code.trim().length in 1..5) put("code", "Access code is at least 6 characters")
            } else {
                Validators.loginPassword(s.password)?.let { put("password", it) }
            }
        }
        if (errs.isNotEmpty()) { _state.update { it.copy(errors = errs) }; return }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val r = if (s.register) auth.registerAdmin(s.name, s.email, s.password, s.code) else auth.adminLogin(s.email, s.password)
            when (r) {
                is Resource.Success -> _state.update { it.copy(loading = false, done = true) }
                is Resource.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}
