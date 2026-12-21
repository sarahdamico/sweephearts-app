package com.thelaststudioonearth.sweephearts.data.household

import java.security.SecureRandom
import java.time.Duration
import java.time.Instant

/**
 * Invite codes: six characters from an alphabet without the look-alikes 0, O, 1, I and L, shown as
 * `XXX-XXX`. The same alphabet is enforced by the security rules for `invites/{code}`.
 */
object InviteCode {
    const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val LENGTH = 6
    val LIFETIME: Duration = Duration.ofMinutes(10)

    private const val QR_PREFIX = "sweephearts://join?code="
    private val random = SecureRandom()

    fun generate(): String = buildString { repeat(LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }

    /** "K7P29X" -> "K7P-29X". */
    fun display(code: String): String = "${code.take(LENGTH / 2)}-${code.drop(LENGTH / 2)}"

    /**
     * Turns what someone typed into a stored code, ignoring case, the dash, and spaces. Returns null
     * when it can't be a code at all.
     */
    fun normalize(input: String): String? {
        val code = input.filterNot { it == '-' || it.isWhitespace() }.uppercase()
        return code.takeIf { it.length == LENGTH && it.all(ALPHABET::contains) }
    }

    fun qrPayload(code: String): String = QR_PREFIX + code

    /** The code in a scanned QR payload, or null if the QR code isn't a SweepHearts invite. */
    fun fromQrPayload(payload: String): String? =
        payload.takeIf { it.startsWith(QR_PREFIX) }?.removePrefix(QR_PREFIX)?.let(::normalize)

    fun expiresAt(createdAt: Instant): Instant = createdAt + LIFETIME
}
