package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.kids.Submission
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionStatus
import java.time.Instant
import java.time.LocalDate

/** A row on the kid's To do list. A pending one was sent and is waiting for a parent. */
data class KidToDoRow(val chore: HouseholdChore, val isPending: Boolean)

/**
 * What goes on a kid's To do list: their chores due today or earlier, alphabetical, with the ones
 * waiting for a parent greyed out at the bottom. Whether one is overdue isn't part of the list; the
 * kid just sees what to do now.
 */
fun kidToDo(chores: List<HouseholdChore>, submissions: List<Submission>, today: LocalDate): List<KidToDoRow> {
    val pendingChoreIds = submissions.filter { it.status == SubmissionStatus.Pending }.map { it.choreId }.toSet()
    return chores.filter { it.active && !it.dueDate.isAfter(today) }
        .map { KidToDoRow(it, isPending = it.id in pendingChoreIds) }
        .sortedWith(compareBy<KidToDoRow> { it.isPending }.thenBy { it.chore.name.lowercase() }.thenBy { it.chore.name })
}

/** The decisions a kid sees in Messages, newest first. Pending sends aren't messages yet. */
fun kidMessages(submissions: List<Submission>): List<Submission> =
    submissions.filter { it.status != SubmissionStatus.Pending }.sortedByDescending { it.decidedAt ?: Instant.MIN }

/** Whether any decision came after [seenAt], the last time the kid opened Messages. */
fun hasUnseen(submissions: List<Submission>, seenAt: Instant?): Boolean =
    kidMessages(submissions).any { decision -> seenAt == null || (decision.decidedAt?.isAfter(seenAt) ?: false) }

/** The sends a parent should look at: waiting ones first, oldest first, then decided ones, newest first. */
fun parentMessages(submissions: List<Submission>): List<Submission> {
    val (waiting, decided) = submissions.partition { it.status == SubmissionStatus.Pending }
    return waiting.sortedBy { it.sentAt ?: Instant.MAX } + decided.sortedByDescending { it.decidedAt ?: Instant.MIN }
}