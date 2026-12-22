package com.thelaststudioonearth.sweephearts.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SwipeRevealCardTest {

    private val rounded = RoundedCornerShape(12.dp)
    private val size = Size(400f, 120f)
    private val density = Density(1f)

    @Test
    fun aClosedCardKeepsAllFourCornersRounded() {
        assertSame(rounded, cardShape(rounded, isOpenAtEnd = false))
    }

    @Test
    fun aCardOpenTowardItsButtonHasSquareRightCornersAndRoundedLeftOnes() {
        val open = cardShape(rounded, isOpenAtEnd = true)

        assertEquals(12f, open.topStart.toPx(size, density))
        assertEquals(12f, open.bottomStart.toPx(size, density))
        assertEquals(0f, open.topEnd.toPx(size, density))
        assertEquals(0f, open.bottomEnd.toPx(size, density))
    }
}
