package com.ayushshankhdhar.messq.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ayushshankhdhar.messq.core.utils.*
import com.ayushshankhdhar.messq.domain.model.*
import com.ayushshankhdhar.messq.domain.usecase.QueueCalculator
import com.ayushshankhdhar.messq.domain.usecase.SlotValidator
import com.ayushshankhdhar.messq.presentation.theme.StatusAmber
import com.ayushshankhdhar.messq.presentation.theme.StatusGreen
import com.ayushshankhdhar.messq.presentation.theme.StatusRed
import java.time.LocalDateTime

@Composable
fun VegIndicator(vegetarian: Boolean, modifier: Modifier = Modifier) {
    val c = if (vegetarian) StatusGreen else StatusRed
    Box(modifier.size(16.dp).border(1.5.dp, c, RoundedCornerShape(3.dp)), Alignment.Center) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c))
    }
}

@Composable
fun FoodImage(url: String, modifier: Modifier = Modifier) {
    if (url.isNotBlank()) AsyncImage(url, "Food photo", modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
        Icon(Icons.Default.Restaurant, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun FoodItemCard(item: MenuItem, onClick: () -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FoodImage(item.imageUrl, Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VegIndicator(item.vegetarian); Spacer(Modifier.width(6.dp))
                    Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.price.asPrice(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    AssistChip(onClick = {}, label = { Text(item.category.label, style = MaterialTheme.typography.bodySmall) }, enabled = false)
                }
                if (!item.available) Text("Currently unavailable", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            FilledIconButton(onClick = onAdd, enabled = item.available) { Icon(Icons.Default.Add, "Add ${item.name} to cart") }
        }
    }
}

@Composable
fun MiniFoodCard(item: MenuItem, onClick: () -> Unit) {
    Card(Modifier.width(150.dp).clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
        Column {
            FoodImage(item.imageUrl, Modifier.fillMaxWidth().height(90.dp))
            Column(Modifier.padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VegIndicator(item.vegetarian); Spacer(Modifier.width(6.dp))
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                }
                Text(item.price.asPrice(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                Text(if (item.available) "Available" else "Unavailable", style = MaterialTheme.typography.bodySmall,
                    color = if (item.available) StatusGreen else StatusRed)
            }
        }
    }
}

@Composable
fun MenuCategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) }, shape = RoundedCornerShape(50))
}

fun statusColor(s: OrderStatus): Color = when (s) {
    OrderStatus.PENDING, OrderStatus.CONFIRMED -> StatusAmber
    OrderStatus.PREPARING -> Color(0xFF2563EB)
    OrderStatus.READY_FOR_PICKUP, OrderStatus.COMPLETED -> StatusGreen
    OrderStatus.CANCELLED -> StatusRed
}

@Composable
fun OrderStatusBadge(status: OrderStatus, modifier: Modifier = Modifier) {
    val c = statusColor(status)
    Surface(modifier, shape = RoundedCornerShape(50), color = c.copy(alpha = .15f)) {
        Text(status.label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = c, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun OrderProgress(status: OrderStatus) {
    if (status == OrderStatus.CANCELLED) {
        Surface(color = StatusRed.copy(alpha = .12f), shape = RoundedCornerShape(12.dp)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Cancel, null, tint = StatusRed); Spacer(Modifier.width(8.dp))
                Text("This order was cancelled", color = StatusRed, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }
    val steps = listOf("Placed", "Confirmed", "Preparing", "Ready", "Completed")
    val idx = when (status) { OrderStatus.PENDING -> 0; OrderStatus.CONFIRMED -> 1; OrderStatus.PREPARING -> 2; OrderStatus.READY_FOR_PICKUP -> 3; else -> 4 }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        steps.forEachIndexed { i, label ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(3.dp).background(if (i == 0) Color.Transparent else if (i <= idx) StatusGreen else MaterialTheme.colorScheme.outline))
                    Box(Modifier.size(22.dp).clip(CircleShape).background(if (i <= idx) StatusGreen else MaterialTheme.colorScheme.outline), Alignment.Center) {
                        if (i <= idx) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                    Box(Modifier.weight(1f).height(3.dp).background(if (i == steps.lastIndex) Color.Transparent else if (i < idx) StatusGreen else MaterialTheme.colorScheme.outline))
                }
                Text(label, style = MaterialTheme.typography.bodySmall, color = if (i <= idx) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun levelColor(l: QueueLevel): Color = when (l) { QueueLevel.LOW -> StatusGreen; QueueLevel.MODERATE -> StatusAmber; QueueLevel.HIGH -> StatusRed }
fun levelLabel(l: QueueLevel): String = when (l) { QueueLevel.LOW -> "Low"; QueueLevel.MODERATE -> "Moderate"; QueueLevel.HIGH -> "High" }

@Composable
fun QueueStatusCard(queue: QueueInfo?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Card(modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
        Column(Modifier.padding(16.dp)) {
            if (queue == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Queue, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(8.dp))
                    Text("Queue information currently unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val level = QueueCalculator.level(queue); val c = levelColor(level)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(c)); Spacer(Modifier.width(8.dp))
                    Text("Current Queue: ${levelLabel(level)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (queue.orderingPaused) AssistChip(onClick = {}, label = { Text("Ordering paused") }, enabled = false)
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    Column(Modifier.weight(1f)) { Text("People Waiting", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text("${queue.currentQueueCount}", style = MaterialTheme.typography.headlineMedium) }
                    Column(Modifier.weight(1f)) { Text("Estimated Wait", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text("~${QueueCalculator.waitMinutes(queue)} min", style = MaterialTheme.typography.headlineMedium) }
                }
                Spacer(Modifier.height(6.dp))
                Text("Last updated ${queue.updatedAt.asTime()} · wait time is an estimate", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PickupSlotCard(slot: PickupSlot, selected: Boolean, now: LocalDateTime, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bookable = SlotValidator.isBookable(slot, now)
    val reason = when {
        SlotValidator.isPast(slot, now) -> "Past"
        !slot.available -> "Closed"
        SlotValidator.remaining(slot) == 0 -> "Fully booked"
        else -> "${SlotValidator.remaining(slot)} left"
    }
    OutlinedCard(
        onClick = onClick, enabled = bookable, modifier = modifier.fillMaxWidth(),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Schedule, null, tint = if (bookable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            Spacer(Modifier.width(12.dp))
            Text(slotLabel(slot.startTime, slot.endTime), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(reason, color = if (bookable) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (selected) { Spacer(Modifier.width(8.dp)); Icon(Icons.Default.CheckCircle, "Selected", tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
fun NotificationCard(n: AppNotification, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (n.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = .6f))) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(if (n.type.startsWith("ORDER")) Icons.Default.Receipt else Icons.Default.Campaign, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(n.title, fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold)
                Text(n.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(n.createdAt.asDateTime(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!n.read) Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
fun OrderCard(order: Order, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Card(modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .35f))) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Order #${order.shortId()}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OrderStatusBadge(order.orderStatus)
            }
            Spacer(Modifier.height(4.dp))
            Text(order.items.joinToString { "${it.quantity}× ${it.itemName}" }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${dateLabel(order.pickupDate)} · ${order.pickupSlotLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(order.totalAmount.asPrice(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            trailing?.invoke()
        }
    }
}
