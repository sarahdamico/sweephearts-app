package com.thelaststudioonearth.sweephearts.schedule

import java.time.LocalDate

/**
 * Something done to a chore that moves it on to its next occurrence.
 *
 * Push and Due now aren't here: they set the due date to a date the user picks, with no calculation.
 */
sealed interface ChoreAction {

    /** Done on [doneOn]: today for the checkbox, or an earlier date for Backdate. */
    data class Completed(val doneOn: LocalDate) : ChoreAction

    /** Skipped today. */
    data object Skipped : ChoreAction
}
