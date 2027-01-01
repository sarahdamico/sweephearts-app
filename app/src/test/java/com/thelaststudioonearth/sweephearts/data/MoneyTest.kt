package com.thelaststudioonearth.sweephearts.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun typedDollarsBecomeCents() {
        assertEquals(150L, Money.parseCents("1.50"))
        assertEquals(150L, Money.parseCents("1.5"))
        assertEquals(200L, Money.parseCents("$2"))
        assertEquals(5L, Money.parseCents("0.05"))
        assertEquals(125_000L / 2, Money.parseCents("625"))
        assertEquals(100_000L, Money.parseCents("1,000.00"))
    }

    @Test
    fun anythingElseIsRefused() {
        assertNull(Money.parseCents(""))
        assertNull(Money.parseCents("abc"))
        assertNull(Money.parseCents("1.505"))
        assertNull(Money.parseCents("-1"))
        assertNull(Money.parseCents("1000.01"))
        assertNull(Money.parseCents("99999999999999999999"))
    }

    @Test
    fun aHigherLimitAllowsLargerAmountsUpToIt() {
        assertEquals(125_050L, Money.parseCents("1250.50", maxCents = 1_000_000))
        assertEquals(1_000_000L, Money.parseCents("10000", maxCents = 1_000_000))
        assertNull(Money.parseCents("10000.01", maxCents = 1_000_000))
    }

    @Test
    fun centsReadAsDollars() {
        assertEquals("$1.50", Money.format(150))
        assertEquals("$0.05", Money.format(5))
        assertEquals("$1,250.00", Money.format(125_000))
        assertEquals("1250.00", Money.plain(125_000))
    }
}