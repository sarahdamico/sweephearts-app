package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import java.time.LocalDate

/**
 * What goes on a kid's To do list: their chores due today or earlier, alphabetical. Whether one is
 * overdue isn't part of the list; the kid just sees what to do now.
 */
fun kidToDo(chores: List<HouseholdChore>, today: LocalDate): List<HouseholdChore> =
    chores.filter { it.active && !it.dueDate.isAfter(today) }
        .sortedWith(compareBy<HouseholdChore> { it.name.lowercase() }.thenBy { it.name })
