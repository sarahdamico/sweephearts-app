package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class KidToDoTest {

    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun onlyChoresDueTodayOrEarlierAppearAlphabetically() {
        val chores = listOf(
            chore("walk", "walk the dog", today),
            chore("cat", "Feed the cat", today.minusDays(3)),
            chore("bed", "Make the bed", today.plusDays(1)),
            chore("toys", "Pick up toys", today).copy(active = false),
        )

        assertEquals(listOf("Feed the cat", "walk the dog"), kidToDo(chores, today).map { it.name })
    }

    private fun chore(id: String, name: String, due: LocalDate) =
        HouseholdChore(id, name, null, "kid", Schedule.EveryXDays(1), due, true, VacationRule.Ask, rewardCents = 100)
}