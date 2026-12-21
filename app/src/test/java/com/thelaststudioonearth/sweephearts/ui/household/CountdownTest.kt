package com.thelaststudioonearth.sweephearts.ui.household

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration

class CountdownTest {

    @Test
    fun showsMinutesAndPaddedSeconds() {
        assertEquals("10:00", formatCountdown(Duration.ofMinutes(10)))
        assertEquals("9:05", formatCountdown(Duration.ofSeconds(9 * 60 + 5)))
        assertEquals("0:01", formatCountdown(Duration.ofSeconds(1)))
    }

    @Test
    fun neverGoesNegative() {
        assertEquals("0:00", formatCountdown(Duration.ofSeconds(-30)))
    }
}
