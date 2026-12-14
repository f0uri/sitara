package com.youssef.sitara.data.repository

import java.util.Locale

/** Small pure formatters. They are unit-tested because every card and sheet uses them. */
object Formatting {

    /** 3125.0 -> "52:05", 3725.0 -> "1:02:05". Zero or less -> "". */
    fun duration(seconds: Double): String {
        if (seconds <= 0.0) return ""
        val total = seconds.toLong()
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val secs = total % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, secs)
        }
    }

    /** 924 -> "924", 12400 -> "12.4K", 2300000 -> "2.3M". */
    fun count(value: Int): String {
        if (value < 1000) return value.toString()
        if (value < 1_000_000) {
            val thousands = value / 1000.0
            return if (thousands >= 100) {
                String.format(Locale.ROOT, "%.0fK", thousands)
            } else {
                String.format(Locale.ROOT, "%.1fK", thousands)
            }
        }
        return String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0)
    }

    /** 2026-12-09T19:07:02.450242Z -> "2026-12-09". Anything unparseable -> "". */
    fun date(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        val cut = iso.indexOf('T')
        return if (cut >= 10) iso.substring(0, 10) else iso
    }
}
