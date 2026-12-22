package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import java.time.LocalDate
import java.time.Month

/** When The Clean Sweep is available, from the phone's local date (docs/features/clean-sweep.md). */
object CleanSweepCalendar {

    /** The day a year's review unlocks: Christmas Eve. */
    fun unlocksOn(year: Int): LocalDate = LocalDate.of(year, Month.DECEMBER, UNLOCK_DAY)

    /**
     * The years whose review can be opened on [today], newest first: this year's, so far until
     * Christmas Eve, and last year's while its history lasts.
     */
    fun openableYears(today: LocalDate): List<Int> {
        val lastYear = today.year - 1
        val lastYearsHistoryLastsUntil = LocalDate.of(lastYear, Month.JANUARY, 1).plusMonths(ChoresRepository.RETENTION_MONTHS)
        return listOfNotNull(today.year, lastYear.takeIf { today.isBefore(lastYearsHistoryLastsUntil) })
    }

    /** Whether [year]'s review on [today] covers only part of the year, because Christmas Eve hasn't come. */
    fun isSoFar(year: Int, today: LocalDate): Boolean = year == today.year && today.isBefore(unlocksOn(year))

    /** The year whose "The Clean Sweep is here" card shows on [today], from Christmas Eve through January. */
    fun cardYear(today: LocalDate): Int? = when {
        !today.isBefore(unlocksOn(today.year)) -> today.year
        today.month == Month.JANUARY -> today.year - 1
        else -> null
    }

    private const val UNLOCK_DAY = 24
}
