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
     * `dayOfMonth`: due on [dayOfMonth] (1-31) each month, or on the month's last day when it is
     * [LAST_DAY]. A day the month doesn't have (the 31st in April) falls on its last day.
     */
    data class DayOfMonth(val dayOfMonth: Int) : Schedule {
        init {
            require(dayOfMonth in LAST_DAY..31) {
                "dayOfMonth must be 1-31, or $LAST_DAY for the last day, was $dayOfMonth"
            }
        }

        companion object {
            /** The stored value for the Chore Maker's separate **Last day** option. */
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
