package com.ayushshankhdhar.messq.core.utils

import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

fun Double.asPrice(): String = "₹" + if (this % 1.0 == 0.0) toLong().toString() else "%.2f".format(this)
fun Long.asDateTime(): String = if (this == 0L) "-" else SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(this))
fun Long.asTime(): String = if (this == 0L) "-" else SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(this))
fun Long.asDate(): String = if (this == 0L) "-" else SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(this))

fun time12(hhmm: String): String = runCatching {
    LocalTime.parse(hhmm).format(DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault()))
}.getOrDefault(hhmm)

fun slotLabel(start: String, end: String) = "${time12(start)} – ${time12(end)}"
fun dateLabel(iso: String): String = runCatching {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.getDefault()))
}.getOrDefault(iso)

fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good Morning"; in 12..16 -> "Good Afternoon"; else -> "Good Evening"
}
fun todayLabel(): String = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
fun startOfTodayMillis(): Long = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
fun initials(name: String): String =
    name.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
