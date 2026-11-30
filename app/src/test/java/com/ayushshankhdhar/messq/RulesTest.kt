package com.ayushshankhdhar.messq

import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class ValidatorsTest {
    @Test fun email() { assertNull(Validators.email("a@b.com")); assertNotNull(Validators.email("nope")) }
    @Test fun password() {
        assertNotNull(Validators.password("short1")); assertNotNull(Validators.password("onlyletters")); assertNull(Validators.password("abcdefg1"))
    }
    @Test fun confirm() { assertNull(Validators.confirm("a", "a")); assertNotNull(Validators.confirm("a", "b")) }
    @Test fun registration() { assertNull(Validators.registration("12345678")); assertNotNull(Validators.registration("12 3")) }
    @Test fun phoneOptional() { assertNull(Validators.phoneOptional("")); assertNull(Validators.phoneOptional("9876543210")); assertNotNull(Validators.phoneOptional("12")) }
    @Test fun price() { assertNull(Validators.price("25.5")); assertNotNull(Validators.price("0")); assertNotNull(Validators.price("abc")) }
    @Test fun name() { assertNotNull(Validators.name(" ")); assertNull(Validators.name("Ayush")) }
}

class PriceCalculatorTest {
    private fun ci(p: Double, q: Int) = CartItem(MenuItem(itemId = "$p", price = p), q)
    @Test fun subtotal() { assertEquals(2 * 30.0 + 3 * 10.0, PriceCalculator.subtotal(listOf(ci(30.0, 2), ci(10.0, 3))), 0.001) }
    @Test fun totalNoFeesEqualsSubtotal() { assertEquals(80.0, PriceCalculator.total(80.0), 0.001) }
    @Test fun totalWithDiscountNeverNegative() { assertEquals(0.0, PriceCalculator.total(10.0, 0.0, 50.0), 0.001) }
}

class QueueCalculatorTest {
    @Test fun levels() {
        assertEquals(QueueLevel.LOW, QueueCalculator.level(QueueInfo(currentQueueCount = 5)))
        assertEquals(QueueLevel.MODERATE, QueueCalculator.level(QueueInfo(currentQueueCount = 6)))
        assertEquals(QueueLevel.MODERATE, QueueCalculator.level(QueueInfo(currentQueueCount = 15)))
        assertEquals(QueueLevel.HIGH, QueueCalculator.level(QueueInfo(currentQueueCount = 16)))
    }
    @Test fun customThresholds() { assertEquals(QueueLevel.HIGH, QueueCalculator.level(QueueInfo(currentQueueCount = 4, lowThreshold = 1, highThreshold = 3))) }
    @Test fun overrideWins() { assertEquals(QueueLevel.HIGH, QueueCalculator.level(QueueInfo(currentQueueCount = 0, statusOverride = "HIGH"))) }
    @Test fun wait() { assertEquals(18, QueueCalculator.waitMinutes(QueueInfo(currentQueueCount = 12, averageServiceTime = 1.5))) }
}

class OrderTransitionsTest {
    @Test fun happyPath() {
        assertTrue(OrderTransitions.canMove(OrderStatus.PENDING, OrderStatus.CONFIRMED))
        assertEquals(OrderStatus.PREPARING, OrderTransitions.next(OrderStatus.CONFIRMED))
    }
    @Test fun invalid() {
        assertFalse(OrderTransitions.canMove(OrderStatus.PREPARING, OrderStatus.COMPLETED))
        assertFalse(OrderTransitions.canMove(OrderStatus.COMPLETED, OrderStatus.CANCELLED))
        assertNull(OrderTransitions.next(OrderStatus.CANCELLED))
    }
}

class SlotValidatorTest {
    private val now = LocalDateTime.of(2026, 11, 30, 12, 0)
    private fun slot(date: String = "2026-11-30", end: String = "12:15", cap: Int = 2, booked: Int = 0, avail: Boolean = true) =
        PickupSlot(date = date, startTime = "12:00", endTime = end, capacity = cap, bookedCount = booked, available = avail)
    @Test fun bookable() { assertTrue(SlotValidator.isBookable(slot(), now)) }
    @Test fun full() { assertFalse(SlotValidator.isBookable(slot(booked = 2), now)) }
    @Test fun closed() { assertFalse(SlotValidator.isBookable(slot(avail = false), now)) }
    @Test fun past() { assertFalse(SlotValidator.isBookable(slot(end = "11:45"), now)); assertFalse(SlotValidator.isBookable(slot(date = "2026-11-29"), now)) }
    @Test fun future() { assertTrue(SlotValidator.isBookable(slot(date = "2026-12-01"), now)) }
}
