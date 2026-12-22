package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.data.kids.Submission
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionStatus
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class KidToDoTest {

    private val today = LocalDate.of(2027, 3, 17)
    private val noon = Instant.parse("2027-03-17T12:00:00Z")

    @Test
    fun onlyChoresDueTodayOrEarlierAppearAlphabetically() {
        val chores = listOf(
            chore("walk", "walk the dog", today),
            chore("cat", "Feed the cat", today.minusDays(3)),
            chore("bed", "Make the bed", today.plusDays(1)),
            chore("toys", "Pick up toys", today).copy(active = false),
        )

        assertEquals(listOf("Feed the cat", "walk the dog"), kidToDo(chores, emptyList(), today).map { it.chore.name })
    }

    @Test
    fun pendingChoresMoveToTheBottom() {
        val chores = listOf(chore("cat", "Feed the cat", today), chore("walk", "Walk the dog", today))

        val rows = kidToDo(chores, listOf(submission("cat", SubmissionStatus.Pending)), today)

        assertEquals(listOf("Walk the dog" to false, "Feed the cat" to true), rows.map { it.chore.name to it.isPending })
    }

    @Test
    fun aDeniedSendPutsTheChoreBackAsItWas() {
        val rows = kidToDo(listOf(chore("cat", "Feed the cat", today)), listOf(submission("cat", SubmissionStatus.Denied)), today)

        assertFalse(rows.single().isPending)
    }

    @Test
    fun kidsSeeDecisionsNewestFirstButNotWhatsStillPending() {
        val older = submission("cat", SubmissionStatus.Approved, decidedAt = noon)
        val newer = submission("walk", SubmissionStatus.Denied, decidedAt = noon.plusSeconds(60))
        val pending = submission("bed", SubmissionStatus.Pending)

        assertEquals(listOf("walk", "cat"), kidMessages(listOf(older, pending, newer)).map { it.choreId })
    }

    @Test
    fun aDecisionAfterTheLastLookIsUnseen() {
        val decided = listOf(submission("cat", SubmissionStatus.Approved, decidedAt = noon))

        assertTrue(hasUnseen(decided, seenAt = null))
        assertTrue(hasUnseen(decided, seenAt = noon.minusSeconds(1)))
        assertFalse(hasUnseen(decided, seenAt = noon.plusSeconds(1)))
        assertFalse(hasUnseen(listOf(submission("cat", SubmissionStatus.Pending)), seenAt = null))
    }

    @Test
    fun parentsSeeWaitingSendsFirstOldestFirstThenDecidedNewestFirst() {
        val waitingLater = submission("walk", SubmissionStatus.Pending, sentAt = noon.plusSeconds(60))
        val waitingEarlier = submission("cat", SubmissionStatus.Pending, sentAt = noon)
        val decidedOld = submission("bed", SubmissionStatus.Approved, decidedAt = noon)
        val decidedNew = submission("toys", SubmissionStatus.Denied, decidedAt = noon.plusSeconds(120))

        assertEquals(
            listOf("cat", "walk", "toys", "bed"),
            parentMessages(listOf(decidedOld, waitingLater, decidedNew, waitingEarlier)).map { it.choreId },
        )
    }

    private fun chore(id: String, name: String, due: LocalDate) =
        HouseholdChore(id, name, null, "kid", Schedule.EveryXDays(1), due, true, VacationRule.Ask, rewardCents = 100)

    private fun submission(choreId: String, status: SubmissionStatus, sentAt: Instant = noon, decidedAt: Instant? = null) = Submission(
        id = "s-$choreId", choreId = choreId, choreName = choreId, kidUid = "kid", kidName = "Kid", rewardCents = 100,
        doneOn = today, sentAt = sentAt, comment = null, status = status, decidedByName = null, decidedAt = decidedAt, decisionComment = null,
    )
}
