package com.ayushshankhdhar.messq.presentation.student

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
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

private val tabs = listOf(
    NavItem(Routes.S_HOME, "Home", Icons.Default.Home), NavItem(Routes.S_MENU, "Menu", Icons.Default.RestaurantMenu),
    NavItem(Routes.S_ORDERS, "Orders", Icons.Default.Receipt), NavItem(Routes.S_ASSISTANT, "Assistant", Icons.Default.SmartToy),
    NavItem(Routes.S_PROFILE, "Profile", Icons.Default.Person)
)

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true
}
fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

@Composable
fun StudentHost(mainVm: MainViewModel, onLogout: () -> Unit) {
    val profile by mainVm.profile.collectAsStateWithLifecycle()
    var checked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { mainVm.restore { ok -> if (!ok) onLogout(); checked = true } }
    // Role guard: only STUDENT accounts may see this graph.
    LaunchedEffect(profile) { if (profile != null && profile!!.role != Role.STUDENT) onLogout() }
    if (profile == null || profile!!.role != Role.STUDENT) { LoadingIndicator(); return }

    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val pending by mainVm.pendingOrderId.collectAsStateWithLifecycle()
    LaunchedEffect(pending) { pending?.let { nav.go(Routes.order(it)); mainVm.pendingOrderId.value = null } }
    LaunchedEffect(Unit) { mainVm.registerPush(true) }

    Scaffold(bottomBar = { if (route in tabs.map { it.route }) BottomNavigationBar(tabs, route) { nav.goTab(it) } }) { pad ->
        NavHost(nav, Routes.S_HOME, Modifier.padding(pad).consumeWindowInsets(pad)) {
            val none = androidx.compose.foundation.layout.PaddingValues()
            composable(Routes.S_HOME) {
                HomeScreen(onMenu = { nav.goTab(Routes.S_MENU) }, onFood = { nav.go(Routes.food(it)) }, onCart = { nav.go(Routes.S_CART) },
                    onBooking = { nav.go(Routes.S_BOOKING) }, onQueue = { nav.go(Routes.S_QUEUE) }, onOrders = { nav.goTab(Routes.S_ORDERS) },
                    onAssistant = { nav.goTab(Routes.S_ASSISTANT) }, onNotifications = { nav.go(Routes.S_NOTIFS) }, onOrder = { nav.go(Routes.order(it)) },
                    pad = none, onNotifPermission = { mainVm.registerPush(true) })
            }
            composable(Routes.S_MENU) { MenuScreen(none, { nav.go(Routes.food(it)) }, { nav.go(Routes.S_CART) }) }
            composable(Routes.S_ORDERS) { OrdersScreen(none, { nav.go(Routes.order(it)) }, { nav.goTab(Routes.S_MENU) }) }
            composable(Routes.S_ASSISTANT) { AssistantScreen(none) }
            composable(Routes.S_PROFILE) {
                ProfileScreen(none, { nav.go(Routes.S_NOTIFS) }, { nav.go(Routes.S_FEEDBACK) }, { nav.go(Routes.S_SETTINGS) }, onLogout)
            }
            composable(Routes.S_FOOD, listOf(navArgument("id") { type = NavType.StringType })) {
                FoodDetailsScreen({ nav.popBackStack() }, { nav.go(Routes.S_CART) })
            }
            composable(Routes.S_CART) { CartScreen({ nav.popBackStack() }, { nav.go(Routes.S_CHECKOUT) }, { nav.goTab(Routes.S_MENU) }) }
            composable(Routes.S_BOOKING) { BookingScreen({ nav.popBackStack() }, { nav.go(Routes.S_CART) }) }
            composable(Routes.S_CHECKOUT) {
                CheckoutScreen({ nav.popBackStack() }, { id -> nav.navigate(Routes.confirmed(id)) { popUpTo(Routes.S_HOME) } })
            }
            composable(Routes.S_CONFIRMED, listOf(navArgument("id") { type = NavType.StringType })) { e ->
                val id = e.arguments?.getString("id") ?: ""
                OrderConfirmedScreen(id, { nav.navigate(Routes.order(id)) { popUpTo(Routes.S_HOME) } }, { nav.goTab(Routes.S_HOME) })
            }
            composable(Routes.S_ORDER, listOf(navArgument("id") { type = NavType.StringType })) { OrderDetailsScreen({ nav.popBackStack() }, { nav.go(Routes.S_CART) }) }
            composable(Routes.S_QUEUE) { QueueScreen({ nav.popBackStack() }, { nav.goTab(Routes.S_MENU) }) }
            composable(Routes.S_NOTIFS) { NotificationsScreen({ nav.popBackStack() }, { nav.go(Routes.order(it)) }) }
            composable(Routes.S_FEEDBACK) { FeedbackScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.S_SETTINGS) { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
