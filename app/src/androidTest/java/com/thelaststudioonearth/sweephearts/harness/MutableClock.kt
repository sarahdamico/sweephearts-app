package com.thelaststudioonearth.sweephearts.harness

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** A clock tests can set and move, so date rules are tested at exact moments. */
class MutableClock(
    @Volatile private var current: Instant,
    private val zone: ZoneId,
) : Clock() {

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(current, zone)

    override fun instant(): Instant = current

    fun setTo(dateTime: LocalDateTime) {
        current = dateTime.atZone(zone).toInstant()
    }

    fun setTo(date: LocalDate, time: LocalTime = DEFAULT_TIME) = setTo(date.atTime(time))

    fun advanceBy(duration: Duration) {
        current += duration
    }

    fun today(): LocalDate = LocalDate.now(this)

    companion object {
        // A fixed zone, so results don't depend on the test device's time zone setting.
        val TEST_ZONE: ZoneId = ZoneId.of("America/New_York")
        val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)
        val DEFAULT_DATE: LocalDate = LocalDate.of(2027, 3, 15)

        fun startingAtDefault() = MutableClock(DEFAULT_DATE.atTime(DEFAULT_TIME).atZone(TEST_ZONE).toInstant(), TEST_ZONE)
    }
}
