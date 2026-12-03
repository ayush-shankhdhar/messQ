package com.ayushshankhdhar.messq.presentation.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayushshankhdhar.messq.domain.model.Role
import com.ayushshankhdhar.messq.presentation.components.*

@Composable
fun SplashScreen(onDestination: (String) -> Unit, vm: SplashViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val dest by vm.destination.collectAsStateWithLifecycle()
    LaunchedEffect(dest) { dest?.let(onDestination) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(Icons.Default.Restaurant, null, tint = Color.White, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(12.dp))
            Text("MessQ", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text("Skip the queue. Savour the meal.", color = Color.White.copy(alpha = .85f))
            Spacer(Modifier.height(32.dp))
            if (state.error != null) {
                Text(state.error!!, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = vm::start, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = MaterialTheme.colorScheme.primary)) { Text("Retry") }
            } else CircularProgressIndicator(color = Color.White)
        }
    }
}

@Composable
fun LoginScreen(onLoggedIn: (Role) -> Unit, onRegister: () -> Unit, onForgot: () -> Unit, onAdmin: () -> Unit, vm: LoginViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.loggedInRole) { state.loggedInRole?.let(onLoggedIn) }
    LoginContent(state, vm::onEmail, vm::onPassword, vm::login, onRegister, onForgot, onAdmin)
}

@Composable
fun LoginContent(state: LoginUiState, onEmail: (String) -> Unit, onPassword: (String) -> Unit, onLogin: () -> Unit, onRegister: () -> Unit, onForgot: () -> Unit, onAdmin: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center) {
        Text("Welcome back", style = MaterialTheme.typography.headlineLarge)
        Text("Log in to order food and skip the queue.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        CustomTextField(state.email, onEmail, "Email", leadingIcon = Icons.Default.Email, error = state.emailError, keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        PasswordTextField(state.password, onPassword, error = state.passwordError, imeAction = ImeAction.Done)
        TextButton(onClick = onForgot, modifier = Modifier.align(Alignment.End)) { Text("Forgot password?") }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp)) }
        PrimaryButton("Log In", onLogin, loading = state.loading)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("New here?", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onRegister) { Text("Create an account") }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        OutlinedButton(onClick = onAdmin, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.AdminPanelSettings, null); Spacer(Modifier.width(8.dp)); Text("Canteen owner? Admin login / sign up")
        }
    }
}

@Composable
fun RegisterScreen(onRegistered: () -> Unit, onBack: () -> Unit, vm: RegisterViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(s.done) { if (s.done) onRegistered() }
    Scaffold(topBar = { AppTopBar("Create account", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CustomTextField(s.fullName, { v -> vm.update { copy(fullName = v) } }, "Full name", leadingIcon = Icons.Default.Person, error = s.errors["name"])
            CustomTextField(s.email, { v -> vm.update { copy(email = v) } }, "Email", leadingIcon = Icons.Default.Email, error = s.errors["email"], keyboardType = KeyboardType.Email)
            CustomTextField(s.regNo, { v -> vm.update { copy(regNo = v) } }, "University registration number", leadingIcon = Icons.Default.Badge, error = s.errors["reg"])
            CustomTextField(s.department, { v -> vm.update { copy(department = v) } }, "Department", leadingIcon = Icons.Default.School, error = s.errors["dept"])
            CustomTextField(s.hostel, { v -> vm.update { copy(hostel = v) } }, "Hostel (optional if department given)", leadingIcon = Icons.Default.Home)
            CustomTextField(s.phone, { v -> vm.update { copy(phone = v) } }, "Phone number (optional)", leadingIcon = Icons.Default.Phone, error = s.errors["phone"], keyboardType = KeyboardType.Phone)
            PasswordTextField(s.password, { v -> vm.update { copy(password = v) } }, error = s.errors["password"])
            PasswordTextField(s.confirm, { v -> vm.update { copy(confirm = v) } }, "Confirm password", error = s.errors["confirm"], imeAction = ImeAction.Done)
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Register", vm::register, loading = s.loading)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun ForgotPasswordScreen(onBack: () -> Unit, vm: ForgotPasswordViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { AppTopBar("Reset password", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Enter your account email and we'll send you a link to reset your password.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            CustomTextField(s.email, vm::onEmail, "Email", leadingIcon = Icons.Default.Email, error = s.emailError, keyboardType = KeyboardType.Email, imeAction = ImeAction.Done)
            if (s.sent) Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                Text("If an account exists for this email, a reset link has been sent. Check your inbox and spam folder.", Modifier.padding(12.dp))
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Send reset link", vm::send, loading = s.loading)
        }
    }
}

@Composable
fun AdminAuthScreen(onLoggedIn: () -> Unit, onBack: () -> Unit, vm: AdminAuthViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(s.done) { if (s.done) onLoggedIn() }
    Scaffold(topBar = { AppTopBar("Canteen owner", onBack) }) { p ->
        Column(Modifier.padding(p).imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (s.register) "Create an admin account" else "Admin login", style = MaterialTheme.typography.headlineMedium)
            Text(if (s.register) "Sign-up needs the access code given by the system admin. Students can't create admin accounts."
                 else "Log in to manage the menu, orders, slots and queue.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !s.register, onClick = { vm.setMode(false) }, label = { Text("Log in") })
                FilterChip(selected = s.register, onClick = { vm.setMode(true) }, label = { Text("Sign up") })
            }
            if (s.register) CustomTextField(s.name, { v -> vm.update { copy(name = v) } }, "Full name", leadingIcon = Icons.Default.Person, error = s.errors["name"])
            CustomTextField(s.email, { v -> vm.update { copy(email = v) } }, "Email", leadingIcon = Icons.Default.Email, error = s.errors["email"], keyboardType = KeyboardType.Email)
            PasswordTextField(s.password, { v -> vm.update { copy(password = v) } }, error = s.errors["password"], imeAction = if (s.register) ImeAction.Next else ImeAction.Done)
            if (s.register) CustomTextField(s.code, { v -> vm.update { copy(code = v) } }, "Admin access code", leadingIcon = Icons.Default.Key, error = s.errors["code"], imeAction = ImeAction.Done)
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(if (s.register) "Create admin account" else "Log in as admin", vm::submit, loading = s.loading)
        }
    }
}
