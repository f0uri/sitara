package com.youssef.sitara.util

/**
 * Version comparison for the updater, kept pure so it can be tested without Android.
 * A tag that is not a number at all never counts as newer.
 */
object Version {
    fun isNewer(latest: String, current: String): Boolean {
        val left = latest.split(".", "-").mapNotNull { it.toIntOrNull() }
        val right = current.split(".", "-").mapNotNull { it.toIntOrNull() }
        if (left.isEmpty()) return false
        for (index in 0 until maxOf(left.size, right.size)) {
            val a = left.getOrElse(index) { 0 }
            val b = right.getOrElse(index) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}
