package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val frenchLocale = Locale.Builder().setLanguage("fr").setRegion("BF").build()

    private val numberFormat: DecimalFormat
        get() {
            val symbols = DecimalFormatSymbols(frenchLocale).apply {
                groupingSeparator = ' '
            }
            return DecimalFormat("#,##0", symbols)
        }

    fun formatFcfa(amount: Long, showSuffix: Boolean = true): String {
        val formatted = numberFormat.format(amount)
        return if (showSuffix) "$formatted F CFA" else "$formatted F"
    }

    fun formatSignedFcfa(amount: Long, isIncome: Boolean, compactSuffix: Boolean = true): String {
        val sign = if (isIncome) "+" else "-"
        val absVal = kotlin.math.abs(amount)
        val suffix = if (compactSuffix) "F" else "F CFA"
        return "$sign${numberFormat.format(absVal)} $suffix"
    }

    fun formatRelativeDateTime(timestampMs: Long): String {
        val nowCal = Calendar.getInstance()
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val timeStr = SimpleDateFormat("HH:mm", frenchLocale).format(Date(timestampMs))

        return when {
            isSameDay(nowCal, targetCal) -> "Aujourd'hui, $timeStr"
            isYesterday(nowCal, targetCal) -> "Hier, $timeStr"
            nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) -> {
                val datePart = SimpleDateFormat("d MMM", frenchLocale).format(Date(timestampMs))
                "$datePart, $timeStr"
            }
            else -> {
                SimpleDateFormat("d MMM yyyy", frenchLocale).format(Date(timestampMs))
            }
        }
    }

    fun formatDateHeader(timestampMs: Long): String {
        val nowCal = Calendar.getInstance()
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return when {
            isSameDay(nowCal, targetCal) -> "Aujourd'hui"
            isYesterday(nowCal, targetCal) -> "Hier"
            else -> SimpleDateFormat("EEEE d MMMM yyyy", frenchLocale)
                .format(Date(timestampMs))
                .replaceFirstChar { it.uppercaseChar() }
        }
    }

    fun formatFullDateTime(timestampMs: Long): String {
        return SimpleDateFormat("dd/MM/yyyy HH:mm", frenchLocale).format(Date(timestampMs))
    }

    fun currentMonthKey(timestampMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timestampMs))
    }

    fun formatMonthLabel(monthKey: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return monthKey
            SimpleDateFormat("MMM yyyy", frenchLocale).format(parsed)
                .replaceFirstChar { it.uppercaseChar() }
        } catch (_: Exception) {
            monthKey
        }
    }

    fun dayBucketKey(timestampMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestampMs))
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun isYesterday(now: Calendar, target: Calendar): Boolean {
        val y = now.clone() as Calendar
        y.add(Calendar.DAY_OF_YEAR, -1)
        return isSameDay(y, target)
    }
}
