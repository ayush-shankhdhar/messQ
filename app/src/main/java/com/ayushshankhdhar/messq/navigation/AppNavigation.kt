package com.ayushshankhdhar.messq.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ayushshankhdhar.messq.MainViewModel
import com.ayushshankhdhar.messq.domain.model.Role
import com.ayushshankhdhar.messq.presentation.admin.AdminHost
import com.ayushshankhdhar.messq.presentation.auth.AdminAuthScreen
import com.ayushshankhdhar.messq.presentation.auth.ForgotPasswordScreen
import com.ayushshankhdhar.messq.presentation.auth.LoginScreen
import com.ayushshankhdhar.messq.presentation.auth.RegisterScreen
import com.ayushshankhdhar.messq.presentation.auth.SplashScreen
import com.ayushshankhdhar.messq.presentation.onboarding.OnboardingScreen
import com.ayushshankhdhar.messq.presentation.student.StudentHost

@Composable
fun AppNavigation(mainVm: MainViewModel) {
    val nav = rememberNavController()
    fun clearTo(route: String) = nav.navigate(route) { popUpTo(nav.graph.id) { inclusive = true }; launchSingleTop = true }
    NavHost(nav, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) { SplashScreen(onDestination = { clearTo(it) }) }
        composable(Routes.ONBOARDING) { OnboardingScreen(onFinish = { clearTo(Routes.LOGIN) }) }
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoggedIn = { role -> clearTo(if (role == Role.ADMIN) Routes.ADMIN else Routes.STUDENT) },
                onRegister = { nav.navigate(Routes.REGISTER) { launchSingleTop = true } },
                onForgot = { nav.navigate(Routes.FORGOT) { launchSingleTop = true } },
                onAdmin = { nav.navigate(Routes.ADMIN_AUTH) { launchSingleTop = true } }
            )
        }
        composable(Routes.REGISTER) { RegisterScreen(onRegistered = { clearTo(Routes.STUDENT) }, onBack = { nav.popBackStack() }) }
        composable(Routes.ADMIN_AUTH) { AdminAuthScreen(onLoggedIn = { clearTo(Routes.ADMIN) }, onBack = { nav.popBackStack() }) }
        composable(Routes.FORGOT) { ForgotPasswordScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.STUDENT) { StudentHost(mainVm, onLogout = { clearTo(Routes.LOGIN) }) }
        composable(Routes.ADMIN) { AdminHost(mainVm, onLogout = { clearTo(Routes.LOGIN) }) }
    }
}
