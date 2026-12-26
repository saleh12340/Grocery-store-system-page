package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.round

/**
 * Formatting and sanitization utilities ensuring strict English ASCII digits (0-9)
 * across all amounts, quantities, barcodes, dates, and invoice numbers.
 */
object Formatters {
    private val enSymbols = DecimalFormatSymbols(Locale.US)
    private val numberFormat = DecimalFormat("#,##0.##", enSymbols)
    private val qtyFormat = DecimalFormat("0.###", enSymbols)
    private val plainDecimalFormat = DecimalFormat("0.##", enSymbols)

    /**
     * Converts Arabic-Indic (٠-٩) and Eastern Arabic/Persian (۰-۹) digits to English digits (0-9).
     */
    fun toEnDigits(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫', '،' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Parses a numeric string cleanly after normalizing Arabic digits and stripping commas. */
    fun parseDouble(input: String?): Double {
        val cleaned = toEnDigits(input).replace(",", "").trim()
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    }

    /** Formats a number using English tabular digits with comma grouping and up to 2 decimals. */
    fun fmt(value: Double): String {
        val safe = if (value.isFinite()) value else 0.0
        val rounded = round2(safe)
        return numberFormat.format(if (rounded == -0.0) 0.0 else rounded)
    }

    /** Formats a quantity up to 3 decimals without unnecessary trailing zeros. */
    fun fmtQty(value: Double): String {
        val safe = if (value.isFinite()) value else 0.0
        val rounded = round3(safe)
        return qtyFormat.format(if (rounded == -0.0) 0.0 else rounded)
    }

    /** Formats an editable input field value without thousand separators. */
    fun fmtPlain(value: Double): String {
        val safe = if (value.isFinite()) value else 0.0
        val rounded = round2(safe)
        if (rounded == 0.0) return "0"
        return plainDecimalFormat.format(if (rounded == -0.0) 0.0 else rounded)
    }

    fun round2(value: Double): Double = round(value * 100.0) / 100.0
    fun round3(value: Double): Double = round(value * 1000.0) / 1000.0

    fun uid(): String =
        java.lang.Long.toString(System.currentTimeMillis(), 36) + "-" +
            UUID.randomUUID().toString().take(6)

    fun todayStr(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    /** Returns Arabic weekday name followed by English YYYY-MM-DD date (e.g., السبت 2026-12-26). */
    fun todayDisplayAr(date: Date = Date()): String {
        val dayIndex = SimpleDateFormat("u", Locale.US).format(date).toIntOrNull() ?: 1
        val dayAr = when (dayIndex) {
            1 -> "الإثنين"
            2 -> "الثلاثاء"
            3 -> "الأربعاء"
            4 -> "الخميس"
            5 -> "الجمعة"
            6 -> "السبت"
            7 -> "الأحد"
            else -> ""
        }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
        return "$dayAr $dateStr"
    }

    fun monthPrefix(): String = todayStr().take(7)

    fun nowTimeStr(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date())
    }

    fun formatDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(epochMillis))
    }

    fun sanitizeDecimalInput(input: String): String {
        val normalized = toEnDigits(input)
        val out = StringBuilder()
        var dotSeen = false
        for (ch in normalized) {
            if (ch in '0'..'9') {
                out.append(ch)
            } else if (ch == '.' && !dotSeen) {
                out.append(ch)
                dotSeen = true
            }
        }
        return out.toString()
    }
}
