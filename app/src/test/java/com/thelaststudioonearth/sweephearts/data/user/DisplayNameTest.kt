package com.thelaststudioonearth.sweephearts.data.user

import com.thelaststudioonearth.sweephearts.data.user.DisplayName.Validation
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayNameTest {

    @Test
    fun trimsSurroundingSpaces() {
        assertEquals(Validation.Valid("Sarah"), DisplayName.validate("  Sarah \t"))
    }

    @Test
    fun keepsSpacesInsideTheName() {
        assertEquals(Validation.Valid("Mary Ann"), DisplayName.validate("Mary Ann"))
    }

    @Test
    fun rejectsEmptyAndBlankNames() {
        assertEquals(Validation.Empty, DisplayName.validate(""))
        assertEquals(Validation.Empty, DisplayName.validate("   "))
    }

    @Test
    fun acceptsOneCharacter() {
        assertEquals(Validation.Valid("S"), DisplayName.validate("S"))
    }

    @Test
    fun acceptsExactlyTheMaximumLength() {
        val longest = "a".repeat(DisplayName.MAX_LENGTH)
        assertEquals(Validation.Valid(longest), DisplayName.validate(longest))
    }

    @Test
    fun rejectsOneOverTheMaximumLength() {
        assertEquals(Validation.TooLong, DisplayName.validate("a".repeat(DisplayName.MAX_LENGTH + 1)))
    }

    @Test
    fun measuresLengthAfterTrimming() {
        val longestWithPadding = "  " + "a".repeat(DisplayName.MAX_LENGTH) + "  "
        assertEquals(Validation.Valid("a".repeat(DisplayName.MAX_LENGTH)), DisplayName.validate(longestWithPadding))
    }
}
