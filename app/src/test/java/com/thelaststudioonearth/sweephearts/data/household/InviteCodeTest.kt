package com.thelaststudioonearth.sweephearts.data.household

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class InviteCodeTest {

    @Test
    fun theAlphabetLeavesOutLookAlikeCharacters() {
        for (lookAlike in "0O1IL") assertFalse("$lookAlike is in the alphabet", lookAlike in InviteCode.ALPHABET)
        assertEquals(31, InviteCode.ALPHABET.length)
    }

    @Test
    fun theAlphabetMatchesTheSecurityRulesPattern() {
        // firestore.rules accepts invite codes matching ^[2-9A-HJKMNP-Z]{6}$.
        val rulesCharacters = (('2'..'9') + ('A'..'H') + listOf('J', 'K', 'M', 'N') + ('P'..'Z')).joinToString("")
        assertEquals(rulesCharacters, InviteCode.ALPHABET)
    }

    @Test
    fun generatedCodesUseTheAlphabetAndLength() {
        repeat(1_000) {
            val code = InviteCode.generate()
            assertEquals(InviteCode.LENGTH, code.length)
            assertTrue(code, code.all { it in InviteCode.ALPHABET })
        }
    }

    @Test
    fun generatedCodesVary() {
        assertTrue(List(50) { InviteCode.generate() }.toSet().size > 45)
    }

    @Test
    fun displaysWithADashInTheMiddle() {
        assertEquals("K7P-29X", InviteCode.display("K7P29X"))
    }

    @Test
    fun normalizesCaseDashesAndSpaces() {
        assertEquals("K7P29X", InviteCode.normalize("k7p-29x"))
        assertEquals("K7P29X", InviteCode.normalize(" K7P 29X "))
        assertEquals("K7P29X", InviteCode.normalize("K7P29X"))
    }

    @Test
    fun rejectsInputThatCantBeACode() {
        assertNull(InviteCode.normalize(""))
        assertNull(InviteCode.normalize("K7P29"))
        assertNull(InviteCode.normalize("K7P29XA"))
        assertNull(InviteCode.normalize("K7P20X"))
        assertNull(InviteCode.normalize("K7P-2!X"))
    }

    @Test
    fun qrPayloadsRoundTrip() {
        val payload = InviteCode.qrPayload("K7P29X")
        assertEquals("sweephearts://join?code=K7P29X", payload)
        assertEquals("K7P29X", InviteCode.fromQrPayload(payload))
    }

    @Test
    fun ignoresQrCodesThatArentInvites() {
        assertNull(InviteCode.fromQrPayload("https://example.com/?code=K7P29X"))
        assertNull(InviteCode.fromQrPayload("sweephearts://join?code=NOPE"))
    }

    @Test
    fun invitesLastTenMinutes() {
        val created = Instant.parse("2027-03-15T13:00:00Z")
        assertEquals(Instant.parse("2027-03-15T13:10:00Z"), InviteCode.expiresAt(created))
    }
}
