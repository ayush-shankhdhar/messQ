package com.ayushshankhdhar.messq.domain.usecase

import com.ayushshankhdhar.messq.domain.model.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.ceil

object Validators {
    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val REG_NO = Regex("^[A-Za-z0-9]{6,15}$")
    private val PHONE = Regex("^\\+?[0-9]{10,13}$")

    fun name(v: String): String? = if (v.trim().length < 2) "Enter your full name" else null
    fun email(v: String): String? = if (!EMAIL.matches(v.trim())) "Enter a valid email address" else null
    fun registration(v: String): String? =
        if (!REG_NO.matches(v.trim())) "Registration number must be 6-15 letters/digits" else null
    fun password(v: String): String? = when {
        v.length < 8 -> "Password must be at least 8 characters"
        v.none { it.isLetter() } || v.none { it.isDigit() } -> "Password must contain letters and digits"
        else -> null
    }
    fun loginPassword(v: String): String? = if (v.isEmpty()) "Enter your password" else null
    fun confirm(p: String, c: String): String? = if (p != c) "Passwords do not match" else null
    fun phoneOptional(v: String): String? = if (v.isBlank() || PHONE.matches(v.trim())) null else "Enter a valid phone number"
    fun required(v: String, label: String): String? = if (v.isBlank()) "$label is required" else null
    fun price(v: String): String? = if (v.toDoubleOrNull()?.let { it > 0 && it < 100000 } == true) null else "Enter a valid price"
    fun timeOptional(v: String): String? =
        if (v.isBlank() || Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(v)) null else "Use HH:mm (24h)"
}

object PriceCalculator {
    fun subtotal(items: List<CartItem>): Double = items.sumOf { it.item.price * it.quantity }
    fun total(subtotal: Double, fees: Double = 0.0, discount: Double = 0.0): Double = maxOf(0.0, subtotal + fees - discount)
}

object QueueCalculator {
    fun level(info: QueueInfo): QueueLevel {
        info.statusOverride.takeIf { it.isNotBlank() }?.let { o -> QueueLevel.values().firstOrNull { it.name == o }?.let { return it } }
        return when {
            info.currentQueueCount <= info.lowThreshold -> QueueLevel.LOW
            info.currentQueueCount <= info.highThreshold -> QueueLevel.MODERATE
            else -> QueueLevel.HIGH
        }
    }
    /** Estimated wait = people ahead x average service time (minutes). This is a simple estimate, not a prediction. */
    fun waitMinutes(info: QueueInfo): Int = ceil(info.currentQueueCount * info.averageServiceTime).toInt()
}

object OrderTransitions {
    private val map = mapOf(
        OrderStatus.PENDING to listOf(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
        OrderStatus.CONFIRMED to listOf(OrderStatus.PREPARING, OrderStatus.CANCELLED),
        OrderStatus.PREPARING to listOf(OrderStatus.READY_FOR_PICKUP, OrderStatus.CANCELLED),
        OrderStatus.READY_FOR_PICKUP to listOf(OrderStatus.COMPLETED, OrderStatus.CANCELLED),
        OrderStatus.COMPLETED to emptyList(), OrderStatus.CANCELLED to emptyList()
    )
    fun allowed(from: OrderStatus): List<OrderStatus> = map[from].orEmpty()
    fun canMove(from: OrderStatus, to: OrderStatus) = to in allowed(from)
    fun next(from: OrderStatus): OrderStatus? = allowed(from).firstOrNull { it != OrderStatus.CANCELLED }
}

object SlotValidator {
    fun isPast(slot: PickupSlot, now: LocalDateTime): Boolean = runCatching {
        LocalDateTime.of(LocalDate.parse(slot.date), LocalTime.parse(slot.endTime)) <= now
    }.getOrDefault(true)
    fun remaining(slot: PickupSlot) = maxOf(0, slot.capacity - slot.bookedCount)
    fun isBookable(slot: PickupSlot, now: LocalDateTime) = slot.available && remaining(slot) > 0 && !isPast(slot, now)
}
