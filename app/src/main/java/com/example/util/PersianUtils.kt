package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PersianUtils {
    private val latinDigits = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = latinDigits.indexOf(ch)
            sb.append(if (idx >= 0) persianDigits[idx] else ch)
        }
        return sb.toString()
    }

    fun toPersianDigits(number: Int): String = toPersianDigits(number.toString())

    fun formatDateTime(date: Date): String {
        val formatter = SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale.US)
        return toPersianDigits(formatter.format(date))
    }

    fun formatFileStamp(date: Date = Date()): String {
        val formatter = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return formatter.format(date)
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1 -> "همین الان"
            minutes < 60 -> "${toPersianDigits(minutes.toInt())} دقیقه پیش"
            hours < 24 -> "${toPersianDigits(hours.toInt())} ساعت پیش"
            days == 1L -> "دیروز"
            days < 7 -> "${toPersianDigits(days.toInt())} روز پیش"
            else -> formatDateTime(Date(timestampMillis))
        }
    }
}
