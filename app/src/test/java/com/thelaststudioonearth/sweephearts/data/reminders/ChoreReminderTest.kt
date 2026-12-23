package com.thelaststudioonearth.sweephearts.data.reminders

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ChoreReminderTest {

    private val zone = ZoneId.of("America/New_York")

    // Wednesday, Mar 17, 2027.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun itRingsLaterTodayWhenTodayIsOneOfItsDaysAndTheTimeIsAhead() {
        val reminder = reminder(time = LocalTime.of(18, 0), days = setOf(DayOfWeek.WEDNESDAY))
        assertEquals(at(today, 18, 0), reminder.nextRingAfter(at(today, 7, 0)))
    }

    @Test
    fun onceTodaysTimeHasPassedItRingsOnItsNextDay() {
        val weekdays = DayOfWeek.entries.toSet() - setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        val reminder = reminder(time = LocalTime.of(7, 0), days = weekdays)
        assertEquals(at(today.plusDays(1), 7, 0), reminder.nextRingAfter(at(today, 7, 0)))
        // Friday evening skips the weekend to Monday.
        assertEquals(at(LocalDate.of(2027, 3, 22), 7, 0), reminder.nextRingAfter(at(LocalDate.of(2027, 3, 19), 20, 0)))
    }

    @Test
    fun aOneDayReminderWhoseTimeHasPassedRingsAWeekLater() {
        val reminder = reminder(time = LocalTime.of(7, 0), days = setOf(DayOfWeek.WEDNESDAY))
        assertEquals(at(today.plusWeeks(1), 7, 0), reminder.nextRingAfter(at(today, 9, 0)))
    }

    @Test
    fun anOffReminderOrOneWithNoDaysNeverRings() {
        assertNull(reminder(enabled = false).nextRingAfter(at(today, 7, 0)))
        assertNull(reminder(days = emptySet()).nextRingAfter(at(today, 7, 0)))
    }

    @Test
    fun itRingsAtTheLocalTimeAcrossTheSpringClockChange() {
        // Clocks go forward on Sunday, Mar 14, 2027 in New York.
        val reminder = reminder(time = LocalTime.of(7, 0), days = setOf(DayOfWeek.SUNDAY))
        val ring = reminder.nextRingAfter(at(LocalDate.of(2027, 3, 13), 22, 0))
        assertEquals(LocalDateTime.of(2027, 3, 14, 7, 0), ring?.toLocalDateTime())
    }

    @Test
    fun itMentionsChoresDueTodayOrOverdueForItsPeopleAndAnyone() {
        val chores = listOf(
            chore("Dishes", "sarah", today),
            chore("Trash", "alex", today.minusDays(2)),
            chore("Mop", "mike", today),
            chore("Laundry", null, today),
            chore("Windows", "sarah", today.plusDays(1)),
            chore("Gutters", "sarah", today, active = false),
        )

        val mine = reminder(people = setOf("sarah", "alex"), includesAnyone = false).choresToMention(chores, today, emptyList())
        assertEquals(listOf("Dishes", "Trash"), mine.map { it.name })

        val withAnyone = reminder(people = setOf("sarah"), includesAnyone = true).choresToMention(chores, today, emptyList())
        assertEquals(listOf("Dishes", "Laundry"), withAnyone.map { it.name })
    }

    @Test
    fun aVacationDayHasNothingToMention() {
        val beach = HouseholdVacation("beach", "Beach", today.minusDays(1), today.plusDays(2), emptyMap(), emptyMap(), emptyMap(), emptyMap())
        assertEquals(emptyList<HouseholdChore>(), reminder(people = setOf("sarah")).choresToMention(listOf(chore("Dishes", "sarah", today)), today, listOf(beach)))
    }

    @Test
    fun timesAndDaysReadNaturally() {
        assertEquals("7:00 AM", ReminderText.time(LocalTime.of(7, 0)))
        assertEquals("12:30 PM", ReminderText.time(LocalTime.of(12, 30)))
        assertEquals("12:05 AM", ReminderText.time(LocalTime.of(0, 5)))
        assertEquals("6:45 PM", ReminderText.time(LocalTime.of(18, 45)))
        assertEquals("Every day", ReminderText.days(DayOfWeek.entries.toSet()))
        assertEquals("Weekdays", ReminderText.days(DayOfWeek.entries.toSet() - setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)))
        assertEquals("Weekends", ReminderText.days(setOf(DayOfWeek.SUNDAY, DayOfWeek.SATURDAY)))
        assertEquals("Mon, Wed, Fri", ReminderText.days(setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)))
    }

    @Test
    fun peopleAreNamedInTheHouseholdsOrderWithAnyoneLast() {
        val members = listOf("sarah" to "Sarah", "mike" to "Mike", "alex" to "Alex")
        assertEquals("Sarah, Alex, Anyone", ReminderText.people(reminder(people = setOf("alex", "sarah"), includesAnyone = true), members))
    }

    @Test
    fun theNotificationCountsAndNamesTheChores() {
        assertEquals("1 chore due today", ReminderText.title(1))
        assertEquals("3 chores due today", ReminderText.title(3))
        val seven = listOf("Dishes", "Dust", "Laundry", "Mop", "Trash", "Vacuum", "Windows").map { chore(it, null, today) }
        assertEquals("Dishes, Dust, Laundry, Mop, Trash, and 2 more", ReminderText.body(seven))
        assertEquals("Dishes, Dust", ReminderText.body(seven.take(2)))
    }

    private fun at(date: LocalDate, hour: Int, minute: Int) = ZonedDateTime.of(date, LocalTime.of(hour, minute), zone)

    private fun reminder(
        time: LocalTime = LocalTime.of(7, 0),
        days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
        people: Set<String> = setOf("sarah"),
        includesAnyone: Boolean = false,
        enabled: Boolean = true,
    ) = ChoreReminder("r1", "home", "sarah", time, days, people, includesAnyone, enabled)

    private fun chore(name: String, assignedTo: String?, dueDate: LocalDate, active: Boolean = true) =
        HouseholdChore(name, name, null, assignedTo, Schedule.EveryXDays(1), dueDate, active, VacationRule.Ask)
}
