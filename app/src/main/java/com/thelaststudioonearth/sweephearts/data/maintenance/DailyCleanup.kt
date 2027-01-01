package com.thelaststudioonearth.sweephearts.data.maintenance

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.Date

/** Whether the cleanup still needs to run today, given the day it last ran ("YYYY-MM-DD" or null). */
fun isCleanupDue(lastRunOn: String?, today: LocalDate): Boolean = lastRunOn != today.toString()

/** Whether a document with this `expiresAt` should go. Documents without one never expire. */
fun hasExpired(expiresAt: Instant?, now: Instant): Boolean = expiresAt != null && expiresAt < now

/**
 * The app's stand-in for TTL policies, which the free plan doesn't offer (docs/adr/0003): once a day
 * per household it deletes whatever is past its `expiresAt`: chore history, deleted chores, kids' sent
 * chores and wallet entries, and finished shopping trips.
 */
class DailyCleanup(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    /** Runs the cleanup for [householdId] if no phone has run it today. Never throws; failures are logged. */
    suspend fun runIfDue(householdId: String) {
        val claim = try {
            claimToday(householdId) ?: return
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Couldn't check whether the daily cleanup is due for household $householdId", error)
            return
        }
        try {
            deleteExpired(householdId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // Hand the day back so the next launch tries again. Nothing here is worth interrupting
            // someone for, so failures are only logged.
            Log.w(TAG, "The daily cleanup failed for household $householdId", error)
            runCatching { marker(householdId).set(mapOf("lastRunOn" to claim.previousLastRunOn)).await() }
        }
    }

    private data class Claim(val previousLastRunOn: String?)

    // Setting lastRunOn inside a transaction means two phones opening at once can't both run it.
    // Returns null when the cleanup already ran today.
    private suspend fun claimToday(householdId: String): Claim? {
        val marker = marker(householdId)
        val today = LocalDate.now(clock)
        return firestore.runTransaction { transaction ->
            val lastRunOn = transaction.get(marker).getString("lastRunOn")
            if (isCleanupDue(lastRunOn, today)) {
                transaction.set(marker, mapOf("lastRunOn" to today.toString()))
                Claim(lastRunOn)
            } else {
                null
            }
        }.await()
    }

    private fun marker(householdId: String) = household(householdId).collection("maintenance").document("cleanup")

    private suspend fun deleteExpired(householdId: String) {
        val now = clock.instant()
        val nowTimestamp = Timestamp(Date.from(now))
        val chores = household(householdId).collection("chores").get(Source.SERVER).await().documents
        for (chore in chores) {
            val history = chore.reference.collection("history")
            if (chore.get("deletedAt") != null && hasExpired(chore.expiresAt(), now)) {
                deleteAll(history.get(Source.SERVER).await().documents.map { it.reference })
                chore.reference.delete().await()
            } else {
                val expired = history.whereLessThan("expiresAt", nowTimestamp).get(Source.SERVER).await()
                deleteAll(expired.documents.map { it.reference })
            }
        }
        // Kids' sent chores and wallet entries are kept for 18 months too. Wallet balances stay.
        val expiredSubmissions = household(householdId).collection("submissions").whereLessThan("expiresAt", nowTimestamp).get(Source.SERVER).await()
        deleteAll(expiredSubmissions.documents.map { it.reference })
        val expiredTrips = household(householdId).collection("shoppingTrips").whereLessThan("expiresAt", nowTimestamp).get(Source.SERVER).await()
        deleteAll(expiredTrips.documents.map { it.reference })
        val wallets = household(householdId).collection("wallets").get(Source.SERVER).await().documents
        for (wallet in wallets) {
            val expiredEntries = wallet.reference.collection("entries").whereLessThan("expiresAt", nowTimestamp).get(Source.SERVER).await()
            deleteAll(expiredEntries.documents.map { it.reference })
        }
    }

    private suspend fun deleteAll(documents: List<DocumentReference>) {
        documents.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            firestore.batch().apply { chunk.forEach(::delete) }.commit().await()
        }
    }

    private fun household(householdId: String) = firestore.collection("households").document(householdId)

    private fun DocumentSnapshot.expiresAt(): Instant? = getTimestamp("expiresAt")?.toDate()?.toInstant()

    private companion object {
        const val TAG = "SweepHearts"
        const val MAX_BATCH_WRITES = 500
    }
}
