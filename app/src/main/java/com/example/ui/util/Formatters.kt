package com.example.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesianLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(indonesianLocale).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    return formatter.format(amount)
}

fun formatHeaderDate(date: Date = Date()): String {
    val formatter = SimpleDateFormat("EEE, d MMM yyyy", indonesianLocale)
    return formatter.format(date)
}

fun formatTimeOnly(date: Date): String {
    val formatter = SimpleDateFormat("HH:mm", indonesianLocale)
    return formatter.format(date)
}

fun formatDateTime(date: Date): String {
    val formatter = SimpleDateFormat("d MMM yyyy, HH:mm", indonesianLocale)
    return formatter.format(date)
}
