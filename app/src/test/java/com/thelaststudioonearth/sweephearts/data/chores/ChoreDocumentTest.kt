package com.thelaststudioonearth.sweephearts.data.chores

import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

class ChoreDocumentTest {

    private val everySchedule = listOf(
        Schedule.Once,
        Schedule.EveryXDays(3),
        Schedule.DaysOfWeek(setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY), intervalWeeks = 2),
        Schedule.DayOfMonth(15),
        Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY),
        Schedule.DayOfMonth(setOf(10, 20), lastDay = true),
        Schedule.DayOfMonth(setOf(1, 15)),
        Schedule.DayOfYear(Month.FEBRUARY, 29),
    )

    @Test
    fun everyScheduleRoundTrips() {
        for (schedule in everySchedule) {
            assertEquals(schedule, ChoreDocument.decodeSchedule(ChoreDocument.encodeSchedule(schedule)))
        }
    }

    @Test
    fun schedulesUseTheDataModelsFieldNames() {
        assertEquals(
            mapOf("type" to "daysOfWeek", "daysOfWeek" to listOf(1, 4), "intervalWeeks" to 2),
            ChoreDocument.encodeSchedule(Schedule.DaysOfWeek(setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY), 2)),
        )
        assertEquals(
            mapOf("type" to "dayOfYear", "month" to 3, "dayOfMonth" to 15),
            ChoreDocument.encodeSchedule(Schedule.DayOfYear(Month.MARCH, 15)),
        )
    }

    @Test
    fun severalDaysOfTheMonthAreStoredAsAListWithTheLastDayFlag() {
        assertEquals(
            mapOf("type" to "dayOfMonth", "daysOfMonth" to listOf(10, 20), "lastDay" to true),
            ChoreDocument.encodeSchedule(Schedule.DayOfMonth(setOf(20, 10), lastDay = true)),
        )
    }

    @Test
    fun aOneDayScheduleAlsoKeepsTheOneDayFieldForOlderVersionsOfTheApp() {
        assertEquals(
            mapOf("type" to "dayOfMonth", "daysOfMonth" to listOf(15), "lastDay" to false, "dayOfMonth" to 15),
            ChoreDocument.encodeSchedule(Schedule.DayOfMonth(15)),
        )
        assertEquals(
            mapOf("type" to "dayOfMonth", "daysOfMonth" to emptyList<Int>(), "lastDay" to true, "dayOfMonth" to 0),
            ChoreDocument.encodeSchedule(Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY)),
        )
    }

    @Test
    fun aDayOfTheMonthSavedBeforeSeveralDaysWereAllowedStillReads() {
        assertEquals(Schedule.DayOfMonth(15), ChoreDocument.decodeSchedule(mapOf("type" to "dayOfMonth", "dayOfMonth" to 15L)))
        assertEquals(Schedule.DayOfMonth(setOf(), lastDay = true), ChoreDocument.decodeSchedule(mapOf("type" to "dayOfMonth", "dayOfMonth" to 0L)))
        assertEquals(
            Schedule.DayOfMonth(setOf(10, 20), lastDay = true),
            ChoreDocument.decodeSchedule(mapOf("type" to "dayOfMonth", "daysOfMonth" to listOf(10L, 20L), "lastDay" to true)),
        )
        assertNull(ChoreDocument.decodeSchedule(mapOf("type" to "dayOfMonth", "daysOfMonth" to emptyList<Long>(), "lastDay" to false)))
    }

    @Test
    fun firestoreNumbersArriveAsLongsAndStillDecode() {
        val fields = mapOf("type" to "daysOfWeek", "daysOfWeek" to listOf(1L, 3L), "intervalWeeks" to 1L)
        assertEquals(Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)), ChoreDocument.decodeSchedule(fields))
    }

    @Test
    fun malformedSchedulesDecodeToNull() {
        assertNull(ChoreDocument.decodeSchedule(null))
        assertNull(ChoreDocument.decodeSchedule(mapOf("type" to "fortnightly")))
        assertNull(ChoreDocument.decodeSchedule(mapOf("type" to "everyXDays", "intervalDays" to 0)))
        assertNull(ChoreDocument.decodeSchedule(mapOf("type" to "daysOfWeek", "daysOfWeek" to emptyList<Int>())))
        assertNull(ChoreDocument.decodeSchedule(mapOf("type" to "dayOfYear", "month" to 4, "dayOfMonth" to 31)))
    }

    @Test
    fun decodesAWholeChore() {
        val chore = ChoreDocument.decode("dishes", choreFields())
        assertEquals(
            HouseholdChore(
                id = "dishes",
                name = "Dishes",
                roomId = "kitchen",
                assignedTo = "sarah",
                schedule = Schedule.EveryXDays(2),
                dueDate = LocalDate.of(2027, 3, 15),
                active = true,
                vacationRule = VacationRule.BeforeAndAfter,
            ),
            chore,
        )
    }

    @Test
    fun anyoneAndNoRoomAreNull() {
        val chore = ChoreDocument.decode("dishes", choreFields() + mapOf("roomId" to null, "assignedTo" to null))
        assertNull(chore?.roomId)
        assertNull(chore?.assignedTo)
    }

    @Test
    fun deletedChoresAreLeftOut() {
        assertNull(ChoreDocument.decode("dishes", choreFields() + ("deletedAt" to "any timestamp")))
    }

    @Test
    fun documentsFromTheOlderAppAreLeftOut() {
        val olderShape = mapOf("title" to "Dishes", "frequencyType" to "Every X days", "dueDate" to "2027-03-15")
        assertNull(ChoreDocument.decode("dishes", olderShape))
        assertNull(ChoreDocument.decode("dishes", choreFields() + ("dueDate" to "15/03/2027")))
    }

    @Test
    fun theSkipVacationRuleIsStoredAsSkip() {
        assertEquals(VacationRule.Skip, ChoreDocument.decode("dishes", choreFields() + ("vacationRule" to "skip"))?.vacationRule)
        val draft = ChoreDraft("Dishes", null, null, Schedule.Once, LocalDate.of(2027, 4, 12), VacationRule.Skip)
        assertEquals("skip", ChoreDocument.encodeDraft(draft)["vacationRule"])
    }

    @Test
    fun aMissingVacationRuleMeansAsk() {
        assertEquals(VacationRule.Ask, ChoreDocument.decode("dishes", choreFields() - "vacationRule")?.vacationRule)
    }

    @Test
    fun draftsEncodeTheFieldsAPersonChooses() {
        val draft = ChoreDraft("Dishes", null, "sarah", Schedule.Once, LocalDate.of(2027, 4, 12), VacationRule.After)
        assertEquals(
            mapOf(
                "name" to "Dishes",
                "roomId" to null,
                "assignedTo" to "sarah",
                "schedule" to mapOf("type" to "once"),
                "dueDate" to "2027-04-12",
                "vacationRule" to "after",
                // Written even when null, so reassigning a kid's chore to an adult clears the amount.
                "rewardCents" to null,
            ),
            ChoreDocument.encodeDraft(draft),
        )
    }

    private fun choreFields(): Map<String, Any?> = mapOf(
        "name" to "Dishes",
        "roomId" to "kitchen",
        "assignedTo" to "sarah",
        "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 2L),
        "dueDate" to "2027-03-15",
        "active" to true,
        "vacationRule" to "beforeAndAfter",
    )
}
