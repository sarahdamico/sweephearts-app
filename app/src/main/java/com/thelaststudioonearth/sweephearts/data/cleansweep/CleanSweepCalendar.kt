package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import java.time.LocalDate
import java.time.Month

/** When The Clean Sweep is available, from the phone's local date (docs/features/clean-sweep.md). */
object CleanSweepCalendar {

    /** The day a year's review unlocks: Christmas Eve. */
    fun unlocksOn(year: Int): LocalDate = LocalDate.of(year, Month.DECEMBER, UNLOCK_DAY)

    /**
     * The year of the most recent review that can be opened on [today]: this year's from Christmas
     * Eve, otherwise last year's while its history lasts, or null when neither applies.
     */
    fun latestYear(today: LocalDate): Int? {
        if (!today.isBefore(unlocksOn(today.year))) return today.year
        val lastYear = today.year - 1
        val lastYearsHistoryLastsUntil = LocalDate.of(lastYear, Month.JANUARY, 1).plusMonths(ChoresRepository.RETENTION_MONTHS)
        return lastYear.takeIf { today.isBefore(lastYearsHistoryLastsUntil) }
    }

    /** The year whose "The Clean Sweep is here" card shows on [today], from Christmas Eve through January. */
    fun cardYear(today: LocalDate): Int? = when {
        !today.isBefore(unlocksOn(today.year)) -> today.year
        today.month == Month.JANUARY -> today.year - 1
        else -> null
    }

    private const val UNLOCK_DAY = 24
}
