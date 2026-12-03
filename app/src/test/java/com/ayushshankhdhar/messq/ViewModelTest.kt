package com.ayushshankhdhar.messq

import com.ayushshankhdhar.messq.core.result.Resource
import com.ayushshankhdhar.messq.data.repository.CartRepositoryImpl
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.repository.AuthRepository
import com.ayushshankhdhar.messq.presentation.auth.LoginViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

private class FakeAuth(var result: Resource<UserProfile>) : AuthRepository {
    var calls = 0
    override val currentUid: String? = null
    override val currentProfile: StateFlow<UserProfile?> = MutableStateFlow(null)
    override suspend fun login(email: String, password: String): Resource<UserProfile> { calls++; return result }
    override suspend fun register(data: RegistrationData): Resource<UserProfile> = result
    override suspend fun adminLogin(email: String, password: String): Resource<UserProfile> = result
    override suspend fun registerAdmin(fullName: String, email: String, password: String, code: String): Resource<UserProfile> = result
    override suspend fun resetPassword(email: String): Resource<Unit> = Resource.Success(Unit)
    override suspend fun restoreSession(): Resource<UserProfile?> = Resource.Success(null)
    override suspend fun logout() {}
    override suspend fun registerPushToken(enabled: Boolean) {}
}

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun invalidInputShowsErrorsAndDoesNotCallRepo() {
        val auth = FakeAuth(Resource.Success(UserProfile()))
        val vm = LoginViewModel(auth); vm.onEmail("bad"); vm.login()
        assertNotNull(vm.state.value.emailError); assertNotNull(vm.state.value.passwordError); assertEquals(0, auth.calls)
    }
    @Test fun successReportsRole() {
        val vm = LoginViewModel(FakeAuth(Resource.Success(UserProfile(role = Role.ADMIN))))
        vm.onEmail("a@b.com"); vm.onPassword("secret123"); vm.login()
        assertEquals(Role.ADMIN, vm.state.value.loggedInRole)
    }
    @Test fun failureShowsMessage() {
        val vm = LoginViewModel(FakeAuth(Resource.Error("Invalid email or password.")))
        vm.onEmail("a@b.com"); vm.onPassword("x"); vm.login()
        assertEquals("Invalid email or password.", vm.state.value.error); assertFalse(vm.state.value.loading)
    }
}

class CartRepositoryTest {
    private val repo = CartRepositoryImpl()
    private val dal = MenuItem(itemId = "dal", name = "Dal", price = 30.0)
    @Test fun addMergesQuantity() { repo.add(dal); repo.add(dal, 2); assertEquals(3, repo.items.value.single().quantity) }
    @Test fun quantityNeverBelowOne() { repo.add(dal); repo.setQuantity("dal", 0); assertEquals(1, repo.items.value.single().quantity) }
    @Test fun removeAndClear() { repo.add(dal); repo.remove("dal"); assertTrue(repo.items.value.isEmpty()); repo.add(dal); repo.clear(); assertTrue(repo.items.value.isEmpty()) }
}
