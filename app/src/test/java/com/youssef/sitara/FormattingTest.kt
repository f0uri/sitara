package com.youssef.sitara

import com.youssef.sitara.data.repository.Formatting
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {

    @Test
    fun durationUnderAnHourHasNoHourField() {
        assertEquals("52:05", Formatting.duration(3125.0))
        assertEquals("0:07", Formatting.duration(7.0))
    }

    @Test
    fun durationOverAnHourKeepsTheHourField() {
        assertEquals("1:02:05", Formatting.duration(3725.0))
    }

    @Test
    fun unknownDurationIsEmptyNotZero() {
        assertEquals("", Formatting.duration(0.0))
        assertEquals("", Formatting.duration(-5.0))
    }

    @Test
    fun countsShortenAtTheRightThresholds() {
        assertEquals("924", Formatting.count(924))
        assertEquals("12.4K", Formatting.count(12400))
        assertEquals("2.3M", Formatting.count(2300000))
    }

    @Test
    fun dateKeepsOnlyTheDay() {
        assertEquals("2026-12-09", Formatting.date("2026-12-09T19:07:02.450242Z"))
        assertEquals("", Formatting.date(null))
        assertEquals("2026-12-09", Formatting.date("2026-12-09"))
    }
}
