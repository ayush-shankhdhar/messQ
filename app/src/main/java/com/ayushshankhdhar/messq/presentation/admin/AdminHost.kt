package com.ayushshankhdhar.messq.presentation.admin

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ayushshankhdhar.messq.MainViewModel
import com.ayushshankhdhar.messq.domain.model.Role
import com.ayushshankhdhar.messq.navigation.Routes
import com.ayushshankhdhar.messq.presentation.components.BottomNavigationBar
import com.ayushshankhdhar.messq.presentation.components.LoadingIndicator
import com.ayushshankhdhar.messq.presentation.components.NavItem
import com.ayushshankhdhar.messq.presentation.student.go
import com.ayushshankhdhar.messq.presentation.student.goTab

private val tabs = listOf(
    NavItem(Routes.A_DASH, "Dashboard", Icons.Default.Dashboard), NavItem(Routes.A_ORDERS, "Orders", Icons.Default.Receipt),
    NavItem(Routes.A_MENU, "Menu", Icons.Default.RestaurantMenu), NavItem(Routes.A_QUEUE, "Queue", Icons.Default.Queue),
    NavItem(Routes.A_MORE, "More", Icons.Default.MoreHoriz)
)

@Composable
fun AdminHost(mainVm: MainViewModel, onLogout: () -> Unit) {
    val profile by mainVm.profile.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { mainVm.restore { ok -> if (!ok) onLogout() } }
    // Role guard: students can never reach this graph. (Real enforcement is in Firestore rules + Cloud Functions.)
    LaunchedEffect(profile) { if (profile != null && profile!!.role != Role.ADMIN) onLogout() }
    if (profile == null || profile!!.role != Role.ADMIN) { LoadingIndicator(); return }

    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    Scaffold(bottomBar = { if (route in tabs.map { it.route }) BottomNavigationBar(tabs, route) { nav.goTab(it) } }) { pad ->
        NavHost(nav, Routes.A_DASH, Modifier.padding(pad).consumeWindowInsets(pad)) {
            val none = PaddingValues()
            composable(Routes.A_DASH) { AdminDashboardScreen(none, { nav.goTab(Routes.A_QUEUE) }, { nav.goTab(Routes.A_ORDERS) }) }
            composable(Routes.A_ORDERS) { AdminOrdersScreen(none) }
            composable(Routes.A_MENU) { AdminMenuScreen(none, { nav.go(Routes.menuEdit(it)) }) }
            composable(Routes.A_QUEUE) { AdminQueueScreen(none) }
            composable(Routes.A_MORE) { AdminMoreScreen(none) { nav.go(it) } }
            composable(Routes.A_MENU_EDIT, listOf(navArgument("id") { type = NavType.StringType })) { MenuEditScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.A_SLOTS) { AdminSlotsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.A_FEEDBACK) { AdminFeedbackScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.A_ANALYTICS) { AdminAnalyticsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.A_ANNOUNCE) { AdminAnnouncementsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.A_SETTINGS) { AdminSettingsScreen({ nav.popBackStack() }, onLogout) }
        }
    }
}
