package com.ayushshankhdhar.messq.navigation

object Routes {
    const val SPLASH = "splash"; const val ONBOARDING = "onboarding"; const val LOGIN = "login"
    const val REGISTER = "register"; const val FORGOT = "forgot"; const val ADMIN_AUTH = "admin_auth"; const val STUDENT = "student"; const val ADMIN = "admin"

    // Student destinations (nested graph)
    const val S_HOME = "s_home"; const val S_MENU = "s_menu"; const val S_ORDERS = "s_orders"
    const val S_ASSISTANT = "s_assistant"; const val S_PROFILE = "s_profile"; const val S_CART = "s_cart"
    const val S_CHECKOUT = "s_checkout"; const val S_QUEUE = "s_queue"; const val S_BOOKING = "s_booking"
    const val S_NOTIFS = "s_notifications"; const val S_FEEDBACK = "s_feedback"; const val S_SETTINGS = "s_settings"
    const val S_FOOD = "s_food/{id}"; const val S_ORDER = "s_order/{id}"; const val S_CONFIRMED = "s_confirmed/{id}"
    fun food(id: String) = "s_food/$id"
    fun order(id: String) = "s_order/$id"
    fun confirmed(id: String) = "s_confirmed/$id"

    // Admin destinations (nested graph)
    const val A_DASH = "a_dash"; const val A_ORDERS = "a_orders"; const val A_MENU = "a_menu"; const val A_QUEUE = "a_queue"
    const val A_MORE = "a_more"; const val A_SLOTS = "a_slots"; const val A_FEEDBACK = "a_feedback"
    const val A_ANALYTICS = "a_analytics"; const val A_ANNOUNCE = "a_announce"; const val A_SETTINGS = "a_settings"
    const val A_MENU_EDIT = "a_menu_edit/{id}"
    fun menuEdit(id: String) = "a_menu_edit/${id.ifBlank { "new" }}"
}
