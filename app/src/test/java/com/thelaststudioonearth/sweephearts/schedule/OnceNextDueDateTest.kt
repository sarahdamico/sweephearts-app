package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** One-time chores: any completion or skip retires them, so there is never a next date. */
@RunWith(Parameterized::class)
class OnceNextDueDateTest(private val case: NextDueCase) {

    @Test
    fun nextDueDate() = case.assertNextDueDate()

    companion object {
        private val once = Schedule.Once

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf(
            completed(
                "completed on its due date is retired",
                once, due = date("2027-04-12"), doneOn = date("2027-04-12"), expected = null,
            ),
            completed(
                "completed early is retired",
                once, due = date("2027-04-12"), doneOn = date("2027-04-01"), expected = null,
            ),
            completed(
                "completed late is retired",
                once, due = date("2027-04-12"), doneOn = date("2027-05-20"), expected = null,
            ),
            completed(
                "backdated completion is retired",
                once, due = date("2027-04-12"), doneOn = date("2027-04-10"),
                today = date("2027-04-14"), expected = null,
            ),
            skipped(
                "skipped before its due date is retired",
                once, due = date("2027-04-12"), today = date("2027-04-11"), expected = null,
            ),
            skipped(
                "skipped when overdue is retired",
                once, due = date("2027-04-12"), today = date("2027-06-01"), expected = null,
            ),
        )
    }
}
