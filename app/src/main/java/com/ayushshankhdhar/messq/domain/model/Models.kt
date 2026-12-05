package com.ayushshankhdhar.messq.domain.model

enum class Role { STUDENT, ADMIN }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class QueueLevel { LOW, MODERATE, HIGH }

enum class OrderStatus(val label: String) {
    PENDING("Order Placed"), CONFIRMED("Confirmed"), PREPARING("Preparing"),
    READY_FOR_PICKUP("Ready for Pickup"), COMPLETED("Completed"), CANCELLED("Cancelled");
    val isActive: Boolean get() = this != COMPLETED && this != CANCELLED
}

enum class MealType(val label: String) {
    BREAKFAST("Breakfast"), LUNCH("Lunch"), SNACKS("Snacks"), DINNER("Dinner")
}

enum class Category(val label: String) {
    BREAKFAST("Breakfast"), LUNCH("Lunch"), SNACKS("Snacks"), DINNER("Dinner"),
    BEVERAGES("Beverages"), DESSERTS("Desserts")
}

/** Firestore note: Boolean fields use plain names (available, vegetarian, active, read) because the
 *  Firestore POJO mapper strips the "is" prefix from Kotlin properties. */
data class UserProfile(
    val uid: String = "", val fullName: String = "", val email: String = "",
    val registrationNumber: String = "", val department: String = "", val hostel: String = "",
    val phoneNumber: String = "", val profileImageUrl: String = "",
    val role: Role = Role.STUDENT, val createdAt: Long = 0, val updatedAt: Long = 0,
    val active: Boolean = true, val fcmToken: String = ""
)

data class MenuItem(
    val itemId: String = "", val name: String = "", val description: String = "",
    val category: Category = Category.LUNCH, val mealType: MealType = MealType.LUNCH,
    val price: Double = 0.0, val imageUrl: String = "", val available: Boolean = true,
    val vegetarian: Boolean = true, val ingredients: List<String> = emptyList(),
    val allergens: List<String> = emptyList(), val availableFrom: String = "",
    val availableUntil: String = "", val createdAt: Long = 0, val updatedAt: Long = 0,
    val createdBy: String = ""
)

data class CartItem(val item: MenuItem, val quantity: Int)

data class OrderItem(
    val itemId: String = "", val itemName: String = "", val quantity: Int = 0,
    val unitPrice: Double = 0.0, val itemSubtotal: Double = 0.0
)

data class Order(
    val orderId: String = "", val userId: String = "", val userName: String = "",
    val items: List<OrderItem> = emptyList(), val subtotal: Double = 0.0, val fees: Double = 0.0,
    val totalAmount: Double = 0.0, val paymentMethod: String = "PAY_AT_COUNTER",
    val paymentStatus: String = "UNPAID", val orderStatus: OrderStatus = OrderStatus.PENDING,
    val pickupDate: String = "", val pickupSlotId: String = "", val pickupSlotLabel: String = "",
    val pickupBlock: String = "", val pickupCanteen: String = "",
    val specialInstructions: String = "", val cancellationReason: String = "",
    val createdAt: Long = 0, val updatedAt: Long = 0
)
fun Order.shortId(): String = orderId.takeLast(6).uppercase()

/** Free-plan "auto flow" (no server): a placed order is auto-confirmed and becomes Ready 5 minutes after it was placed. */
const val AUTO_READY_MS = 5 * 60 * 1000L
fun effectiveStatus(stored: OrderStatus, createdAt: Long, now: Long): OrderStatus = when (stored) {
    OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.PREPARING ->
        if (createdAt > 0 && now - createdAt >= AUTO_READY_MS) OrderStatus.READY_FOR_PICKUP else OrderStatus.PREPARING
    else -> stored
}
fun Order.withAutoProgress(now: Long = System.currentTimeMillis()): Order = copy(orderStatus = effectiveStatus(orderStatus, createdAt, now))


data class QueueInfo(
    val currentQueueCount: Int = 0, val averageServiceTime: Double = 2.0,
    val lowThreshold: Int = 5, val highThreshold: Int = 15, val orderingPaused: Boolean = false,
    val statusOverride: String = "", val servingNote: String = "",
    val updatedAt: Long = 0, val updatedBy: String = ""
)

data class PickupSlot(
    val slotId: String = "", val date: String = "", val startTime: String = "", val endTime: String = "",
    val capacity: Int = 10, val bookedCount: Int = 0, val available: Boolean = true,
    val createdAt: Long = 0, val updatedAt: Long = 0
)

data class Feedback(
    val feedbackId: String = "", val userId: String = "", val category: String = "",
    val rating: Int = 0, val comment: String = "", val createdAt: Long = 0
)

data class AppNotification(
    val notificationId: String = "", val userId: String = "", val title: String = "",
    val message: String = "", val type: String = "", val read: Boolean = false,
    val relatedOrderId: String = "", val createdAt: Long = 0
)

data class Announcement(
    val announcementId: String = "", val title: String = "", val description: String = "",
    val createdAt: Long = 0, val startAt: Long = 0, val endAt: Long = 0,
    val active: Boolean = true, val createdBy: String = ""
)

data class MessSettings(val messName: String = "MessQ Mess", val timings: String = "", val updatedAt: Long = 0)

data class ChatMessage(val id: Long, val text: String, val fromUser: Boolean, val isError: Boolean = false)

data class RegistrationData(
    val fullName: String, val email: String, val registrationNumber: String,
    val department: String, val hostel: String, val phone: String, val password: String
)

data class LineItem(val itemId: String, val quantity: Int)
data class CreateOrderRequest(val requestId: String, val items: List<LineItem>, val slotId: String, val instructions: String, val block: String, val canteen: String)
