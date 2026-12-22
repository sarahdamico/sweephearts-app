package com.thelaststudioonearth.sweephearts.schedule

import java.time.DayOfWeek
import java.time.Month

/**
 * How a chore repeats. One subtype per `schedule.type` in docs/data-model.md.
 *
 * Constructors reject values the data model doesn't allow, so the engine never has to guess what a
 * malformed schedule means.
 */
sealed interface Schedule {

    /** `once`: due on one date, then retired. */
    data object Once : Schedule

    /** `everyXDays`: due [intervalDays] days after the last completion. */
    data class EveryXDays(val intervalDays: Int) : Schedule {
        init {
            require(intervalDays >= 1) { "intervalDays must be at least 1, was $intervalDays" }
        }
    }

    /**
     * `daysOfWeek`: due on each of [daysOfWeek] in every [intervalWeeks]th week.
     *
     * Which weeks are "on" isn't stored here: it is anchored on the chore's current due date (see
     * [nextDueDate]), so pushing a chore into another week moves the whole cycle with it.
     */
    data class DaysOfWeek(
        val daysOfWeek: Set<DayOfWeek>,
        val intervalWeeks: Int = 1,
    ) : Schedule {
        init {
            require(daysOfWeek.isNotEmpty()) { "daysOfWeek must name at least one weekday" }
            require(intervalWeeks >= 1) { "intervalWeeks must be at least 1, was $intervalWeeks" }
        }

        companion object {
            /** Builds the schedule from ISO weekday numbers (1 = Monday ... 7 = Sunday), as stored. */
            fun fromIsoWeekdays(isoWeekdays: Collection<Int>, intervalWeeks: Int = 1): DaysOfWeek {
                val weekdays = isoWeekdays.map { isoWeekday ->
                    require(isoWeekday in 1..7) { "ISO weekday must be 1-7, was $isoWeekday" }
                    DayOfWeek.of(isoWeekday)
                }
                return DaysOfWeek(weekdays.toSet(), intervalWeeks)
            }
        }
    }

    /**
     * `dayOfMonth`: due on each of [days] (1-31) every month, and on the month's last day too when
     * [lastDay] is set. A day the month doesn't have (the 31st in April) falls on its last day.
     */
    data class DayOfMonth(val days: Set<Int>, val lastDay: Boolean = false) : Schedule {
        /** One day each month: 1-31, or [LAST_DAY] for the month's last day. */
        constructor(dayOfMonth: Int) : this(
            days = if (dayOfMonth == LAST_DAY) emptySet() else setOf(dayOfMonth),
            lastDay = dayOfMonth == LAST_DAY,
        )

        init {
            require(days.isNotEmpty() || lastDay) { "A day of the month schedule needs at least one day" }
            require(days.all { it in 1..31 }) { "Days of the month must be 1-31, were $days" }
        }

        /** How many dates a month has from this schedule, counting a 31-day month. */
        val timesPerMonth: Int get() = days.size + if (lastDay && 31 !in days) 1 else 0

        /** The single day, or [LAST_DAY], when the schedule is just one day a month; otherwise null. */
        val singleDay: Int?
            get() = when {
                days.size == 1 && !lastDay -> days.single()
                days.isEmpty() && lastDay -> LAST_DAY
                else -> null
            }

        companion object {
            /** How a lone last-day schedule is written in the one-day form. */
            const val LAST_DAY = 0
        }
    }

    /**
     * `dayOfYear`: due on [month] [dayOfMonth] each year. Feb 29 falls on Feb 28 in non-leap years.
     */
    data class DayOfYear(val month: Month, val dayOfMonth: Int) : Schedule {
        init {
            // maxLength() allows Feb 29; any other day past the month's end (Apr 31) can't be picked
            // in the form, so it is treated as a bug rather than silently moved.
            require(dayOfMonth in 1..month.maxLength()) {
                "dayOfMonth must be 1-${month.maxLength()} for $month, was $dayOfMonth"
            }
        }
    }
}
