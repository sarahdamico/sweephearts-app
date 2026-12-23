package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdRoom
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ChoreMakerGroupsTest {

    private val kitchen = HouseholdRoom("kitchen", "Kitchen")
    private val bathroom = HouseholdRoom("bathroom", "bathroom")
    private val garage = HouseholdRoom("garage", "Garage")

    @Test
    fun roomsAreAlphabeticalIgnoringCaseThenNoRoom() {
        val groups = groupChores(
            listOf(chore("Sweep", roomId = "kitchen"), chore("Recycling")),
            listOf(kitchen, garage, bathroom),
        )
        assertEquals(listOf("bathroom", "Garage", "Kitchen", "No room"), groups.map { it.title })
        assertEquals(
            listOf(ChoreGroup.Kind.Room, ChoreGroup.Kind.Room, ChoreGroup.Kind.Room, ChoreGroup.Kind.NoRoom),
            groups.map { it.kind },
        )
    }

    @Test
    fun emptyRoomsStillAppearSoTheyCanBeManaged() {
        val groups = groupChores(emptyList(), listOf(garage))
        assertEquals(listOf("Garage"), groups.map { it.title })
        assertEquals(emptyList<HouseholdChore>(), groups.single().chores)
    }

    @Test
    fun noRoomAppearsOnlyWithChores() {
        assertEquals(emptyList<ChoreGroup>(), groupChores(emptyList(), emptyList()))
    }

    @Test
    fun choresAreAlphabeticalWithinAGroup() {
        val groups = groupChores(listOf(chore("wipe counters", "kitchen"), chore("Dishes", "kitchen"), chore("mop", "kitchen")), listOf(kitchen))
        assertEquals(listOf("Dishes", "mop", "wipe counters"), groups.single().chores.map { it.name })
    }

    @Test
    fun aChoreWhoseRoomIsGoneCountsAsNoRoom() {
        val groups = groupChores(listOf(chore("Sweep", roomId = "deleted-room")), listOf(kitchen))
        assertEquals(listOf("Sweep"), groups.single { it.kind == ChoreGroup.Kind.NoRoom }.chores.map { it.name })
    }

    @Test
    fun oneTimeChoresAreNotListedWhetherDoneOrNot() {
        val groups = groupChores(
            listOf(
                chore("Clean gutters", roomId = "garage", schedule = Schedule.Once),
                chore("Paint fence", schedule = Schedule.Once, active = false),
                chore("Sweep", roomId = "garage"),
            ),
            listOf(garage),
        )
        assertEquals(listOf("Garage"), groups.map { it.title })
        assertEquals(listOf("Sweep"), groups.single().chores.map { it.name })
    }

    @Test
    fun searchKeepsMatchingChoresIgnoringCaseAndDropsGroupsWithoutMatches() {
        val groups = groupChores(
            listOf(chore("Wipe counters", "kitchen"), chore("Dishes", "kitchen"), chore("Wipe mirror", "bathroom"), chore("Mop", "garage")),
            listOf(kitchen, bathroom, garage),
        )
        val found = searchChores(groups, "  wipe ")
        assertEquals(listOf("bathroom", "Kitchen"), found.map { it.title })
        assertEquals(listOf("Wipe mirror"), found[0].chores.map { it.name })
        assertEquals(listOf("Wipe counters"), found[1].chores.map { it.name })
    }

    @Test
    fun searchMatchesNoRoomChoresButNeverOneTimeChores() {
        val groups = groupChores(listOf(chore("Clean gutters", schedule = Schedule.Once), chore("Clean car")), emptyList())
        val found = searchChores(groups, "clean")
        assertEquals(listOf("No room"), found.map { it.title })
        assertEquals(listOf("Clean car"), found.single().chores.map { it.name })
    }

    @Test
    fun aBlankSearchChangesNothingAndANoMatchSearchFindsNothing() {
        val groups = groupChores(listOf(chore("Dishes", "kitchen")), listOf(kitchen, garage))
        assertEquals(groups, searchChores(groups, "   "))
        assertEquals(emptyList<ChoreGroup>(), searchChores(groups, "vacuum"))
    }

    @Test
    fun assigneeLabelsFollowTheChoresTabRule() {
        val names = mapOf("sarah" to "Sarah", "mike" to "Mike")
        assertEquals("You", assigneeLabel("sarah", "sarah", names))
        assertEquals("Mike", assigneeLabel("mike", "sarah", names))
        assertNull(assigneeLabel(null, "sarah", names))
    }

    private fun chore(name: String, roomId: String? = null, schedule: Schedule = Schedule.EveryXDays(7), active: Boolean = true) = HouseholdChore(
        id = name,
        name = name,
        roomId = roomId,
        assignedTo = null,
        schedule = schedule,
        dueDate = LocalDate.of(2027, 3, 15),
        active = active,
        vacationRule = VacationRule.Ask,
    )
}
