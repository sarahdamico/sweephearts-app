package com.thelaststudioonearth.sweephearts.data.maintenance

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class DailyCleanupTest {

    private val today = LocalDate.of(2027, 3, 17)
    private val now = Instant.parse("2027-03-17T14:00:00Z")

    @Test
    fun runsOnceADay() {
        assertTrue(isCleanupDue(lastRunOn = null, today))
        assertTrue(isCleanupDue(lastRunOn = "2027-03-16", today))
        assertFalse(isCleanupDue(lastRunOn = "2027-03-17", today))
    }

    @Test
    fun onlyDocumentsPastTheirExpiryGo() {
        assertTrue(hasExpired(now.minusSeconds(1), now))
        assertFalse(hasExpired(now, now))
        assertFalse(hasExpired(now.plusSeconds(1), now))
        assertFalse(hasExpired(null, now))
    }
}
