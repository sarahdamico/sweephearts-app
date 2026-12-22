package com.thelaststudioonearth.sweephearts.data.kids

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalletsTest {

    @Test
    fun thePreviewAddsOrSubtractsWhatsTyped() {
        assertEquals(750L, previewBalance(500, "2.50", adding = true))
        assertEquals(250L, previewBalance(500, "2.5", adding = false))
        assertEquals(-500L, previewBalance(500, "10", adding = false))
    }

    @Test
    fun thereIsNoPreviewUntilAnAmountIsTyped() {
        assertNull(previewBalance(500, "", adding = true))
        assertNull(previewBalance(500, "0", adding = true))
        assertNull(previewBalance(500, "2.", adding = true))
        assertNull(previewBalance(500, "abc", adding = false))
    }
}