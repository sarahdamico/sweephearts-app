package com.thelaststudioonearth.sweephearts.data.kids

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.thelaststudioonearth.sweephearts.data.chores.ChoreDocument
import com.thelaststudioonearth.sweephearts.data.chores.ChoreHistoryRepository
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Date

/** Where a kid's sent chore stands (docs/features/kids-mode.md). [stored] is its `status` value. */
enum class SubmissionStatus(val stored: String) {
    Pending("pending"),
    Approved("approved"),
    Denied("denied"),
    DoneByParent("doneByParent"),
    ;

    companion object {
        fun fromStored(value: String?): SubmissionStatus? = entries.firstOrNull { it.stored == value }
    }
}

/** A chore a kid sent to their parents, and what became of it. */
data class Submission(
    val id: String,
    val choreId: String,
    val choreName: String,
    val kidUid: String,
    val kidName: String,
    val rewardCents: Long,
    /** The day the kid did it, which an approval records as the day it was done. */
    val doneOn: LocalDate,
    val sentAt: Instant?,
    val comment: String?,
    val status: SubmissionStatus,
    val decidedByName: String?,
    val decidedAt: Instant?,
    val decisionComment: String?,
)

/** The send was already decided by someone else, so there's nothing left to decide. */
class AlreadyDecided : Exception("This chore was already reviewed.")

/** Kids' sent chores, and the parents' decisions on them. */
class SubmissionsRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private fun household(householdId: String) = firestore.collection("households").document(householdId)
    private fun submissions(householdId: String) = household(householdId).collection("submissions")

    /** Sends [chore], done today by [kid], for review. */
    suspend fun send(householdId: String, chore: HouseholdChore, kid: HouseholdMember, doneOn: LocalDate, comment: String?) {
        submissions(householdId).document().set(
            mapOf(
                "choreId" to chore.id,
                "choreName" to chore.name,
                "kidUid" to kid.uid,
                "kidName" to kid.name,
                "rewardCents" to (chore.rewardCents ?: 0L),
                "doneOn" to doneOn.toString(),
                "sentAt" to FieldValue.serverTimestamp(),
                "comment" to comment?.trim()?.takeIf { it.isNotEmpty() },
                "status" to SubmissionStatus.Pending.stored,
                "expiresAt" to expiresAt(),
            ),
        ).await()
    }

    /** Everything [kidUid] sent, as the server has it. A kid may read only their own. */
    fun forKid(householdId: String, kidUid: String): Flow<List<Submission>> = listen(submissions(householdId).whereEqualTo("kidUid", kidUid))

    /** Everything every kid sent, for parents. */
    fun all(householdId: String): Flow<List<Submission>> = listen(submissions(householdId))

    /** The sends of [choreId] still waiting for a parent. */
    suspend fun pendingFor(householdId: String, choreId: String): List<DocumentReference> =
        submissions(householdId).whereEqualTo("choreId", choreId).whereEqualTo("status", SubmissionStatus.Pending.stored)
            .get(Source.SERVER).await().documents.map { it.reference }

    /**
     * Approves a send: the chore is completed as done on the day the kid did it, with the kid in its
     * history, and its amount goes into the kid's wallet, all in one transaction that first checks
     * nobody else decided it. [nextDueDate] works out where the chore goes after that completion.
     */
    suspend fun approve(
        householdId: String,
        submissionId: String,
        parent: HouseholdMember,
        comment: String?,
        nextDueDate: (HouseholdChore, doneOn: LocalDate) -> LocalDate?,
    ) {
        val submissionRef = submissions(householdId).document(submissionId)
        val history = ChoreHistoryRepository(firestore, clock)
        firestore.runTransaction { transaction ->
            val submission = transaction.get(submissionRef).toSubmission() ?: throw AlreadyDecided()
            if (submission.status != SubmissionStatus.Pending) throw AlreadyDecided()
            val choreRef = household(householdId).collection("chores").document(submission.choreId)
            val choreSnapshot = transaction.get(choreRef)
            val walletRef = household(householdId).collection("wallets").document(submission.kidUid)
            val balance = transaction.get(walletRef).getLong("balanceCents") ?: 0L

            transaction.update(submissionRef, decision(SubmissionStatus.Approved, parent, comment))
            // A chore deleted since it was sent still pays, but there's nothing left to move.
            ChoreDocument.decode(choreSnapshot.id, choreSnapshot.data.orEmpty())?.let { chore ->
                val newDue = nextDueDate(chore, submission.doneOn)
                val kid = HouseholdMember(submission.kidUid, submission.kidName)
                transaction.set(choreRef.collection("history").document(), history.historyEntryFields(HistoryType.Completed, kid, chore.dueDate, newDue, submission.doneOn))
                transaction.update(choreRef, history.choreChange(newDue))
            }
            val newBalance = balance + submission.rewardCents
            transaction.set(walletRef, mapOf("balanceCents" to newBalance), SetOptions.merge())
            transaction.set(
                walletRef.collection("entries").document(),
                mapOf(
                    "type" to WalletEntryType.Approved.stored,
                    "deltaCents" to submission.rewardCents,
                    "balanceAfterCents" to newBalance,
                    "choreName" to submission.choreName,
                    "submissionId" to submission.id,
                    "byUid" to parent.uid,
                    "byName" to parent.name,
                    "at" to FieldValue.serverTimestamp(),
                    "expiresAt" to expiresAt(),
                ),
            )
        }.await()
    }

    /** Denies a send: nothing about the chore changes, and the kid sees the decision and [comment]. */
    suspend fun deny(householdId: String, submissionId: String, parent: HouseholdMember, comment: String?) {
        val submissionRef = submissions(householdId).document(submissionId)
        firestore.runTransaction { transaction ->
            val submission = transaction.get(submissionRef).toSubmission() ?: throw AlreadyDecided()
            if (submission.status != SubmissionStatus.Pending) throw AlreadyDecided()
            transaction.update(submissionRef, decision(SubmissionStatus.Denied, parent, comment))
        }.await()
    }

    private fun listen(query: Query): Flow<List<Submission>> = callbackFlow {
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(snapshot.documents.mapNotNull { it.toSubmission() })
            }
        }
        awaitClose { registration.remove() }
    }

    private fun expiresAt() = Timestamp(Date.from(ZonedDateTime.now(clock).plusMonths(ChoresRepository.RETENTION_MONTHS).toInstant()))
}

/** Closes a pending send because a parent completed, skipped, or moved its chore themselves. Pays nothing. */
internal fun WriteBatch.closeAsDoneByParent(submission: DocumentReference, parent: HouseholdMember) {
    update(submission, decision(SubmissionStatus.DoneByParent, parent, comment = null))
}

private fun decision(status: SubmissionStatus, parent: HouseholdMember, comment: String?): Map<String, Any?> = mapOf(
    "status" to status.stored,
    "decidedByUid" to parent.uid,
    "decidedByName" to parent.name,
    "decidedAt" to FieldValue.serverTimestamp(),
    "decisionComment" to comment?.trim()?.takeIf { it.isNotEmpty() },
)

private fun DocumentSnapshot.toSubmission(): Submission? {
    if (!exists()) return null
    return Submission(
        id = id,
        choreId = getString("choreId") ?: return null,
        choreName = getString("choreName").orEmpty(),
        kidUid = getString("kidUid") ?: return null,
        kidName = getString("kidName").orEmpty(),
        rewardCents = getLong("rewardCents") ?: 0L,
        doneOn = getString("doneOn")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null,
        sentAt = getTimestamp("sentAt")?.toDate()?.toInstant(),
        comment = getString("comment"),
        status = SubmissionStatus.fromStored(getString("status")) ?: return null,
        decidedByName = getString("decidedByName"),
        decidedAt = getTimestamp("decidedAt")?.toDate()?.toInstant(),
        decisionComment = getString("decisionComment"),
    )
}

/** What changed a wallet. [stored] is a wallet entry's `type`. */
enum class WalletEntryType(val stored: String) {
    Approved("approved"),
    Added("added"),
    Subtracted("subtracted"),
}
