package com.thelaststudioonearth.sweephearts.data.kids

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.Instant
import java.time.ZonedDateTime
import java.util.Date

/** One change to a wallet. */
data class WalletEntry(
    val id: String,
    val type: WalletEntryType,
    /** Positive for money in, negative for money out. */
    val deltaCents: Long,
    val balanceAfterCents: Long,
    /** For an approval, the chore that paid it. */
    val choreName: String?,
    val byName: String,
    val at: Instant?,
)

/** The adjustment would take the wallet below zero. */
class BelowZero : Exception("A wallet can't go below zero.")

/**
 * The balance a wallet would have after adding (or, when [adding] is false, subtracting) the amount
 * typed as [amountText], or null while that isn't an amount. It may be negative, which is refused.
 */
fun previewBalance(balanceCents: Long, amountText: String, adding: Boolean): Long? {
    val amount = Money.parseCents(amountText)?.takeIf { it > 0 } ?: return null
    return if (adding) balanceCents + amount else balanceCents - amount
}

/** Kids' wallets: one per kid per household, changed by approvals and by parents. */
class WalletsRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private fun wallet(householdId: String, kidUid: String) =
        firestore.collection("households").document(householdId).collection("wallets").document(kidUid)

    /** The wallet's balance in cents; 0 until anything is added. */
    fun balance(householdId: String, kidUid: String): Flow<Long> = callbackFlow {
        val registration = wallet(householdId, kidUid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(snapshot.getLong("balanceCents") ?: 0L)
            }
        }
        awaitClose { registration.remove() }
    }

    /** What changed the wallet, newest first. */
    fun entries(householdId: String, kidUid: String): Flow<List<WalletEntry>> = callbackFlow {
        val registration = wallet(householdId, kidUid).collection("entries").addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(
                    snapshot.documents.mapNotNull { entry ->
                        val type = WalletEntryType.entries.firstOrNull { it.stored == entry.getString("type") } ?: return@mapNotNull null
                        WalletEntry(
                            id = entry.id,
                            type = type,
                            deltaCents = entry.getLong("deltaCents") ?: 0L,
                            balanceAfterCents = entry.getLong("balanceAfterCents") ?: 0L,
                            choreName = entry.getString("choreName"),
                            byName = entry.getString("byName").orEmpty(),
                            at = entry.getTimestamp("at")?.toDate()?.toInstant(),
                        )
                    }.sortedWith(compareByDescending<WalletEntry> { it.at ?: Instant.MAX }.thenByDescending { it.id }),
                )
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Adds [amountCents] to [kid]'s wallet, or subtracts it when [adding] is false, recording who did
     * it. Reads the balance and writes the new one in one transaction, so two parents changing it at
     * once can't lose an update. Throws [BelowZero] rather than go negative.
     */
    suspend fun adjust(householdId: String, kid: HouseholdMember, amountCents: Long, adding: Boolean, parent: HouseholdMember) {
        require(amountCents > 0) { "An adjustment must be more than zero, was $amountCents" }
        val walletRef = wallet(householdId, kid.uid)
        firestore.runTransaction { transaction ->
            val balance = transaction.get(walletRef).getLong("balanceCents") ?: 0L
            val delta = if (adding) amountCents else -amountCents
            val newBalance = balance + delta
            if (newBalance < 0) throw BelowZero()
            transaction.set(walletRef, mapOf("balanceCents" to newBalance), SetOptions.merge())
            transaction.set(
                walletRef.collection("entries").document(),
                mapOf(
                    "type" to (if (adding) WalletEntryType.Added else WalletEntryType.Subtracted).stored,
                    "deltaCents" to delta,
                    "balanceAfterCents" to newBalance,
                    "byUid" to parent.uid,
                    "byName" to parent.name,
                    "at" to FieldValue.serverTimestamp(),
                    "expiresAt" to Timestamp(Date.from(ZonedDateTime.now(clock).plusMonths(ChoresRepository.RETENTION_MONTHS).toInstant())),
                ),
            )
        }.await()
    }

    /** Deletes [kidUid]'s wallet and its entries in [householdId], for a kid leaving it. */
    suspend fun deleteFor(householdId: String, kidUid: String) {
        val walletRef = wallet(householdId, kidUid)
        val entries = walletRef.collection("entries").get(Source.SERVER).await().documents
        entries.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            firestore.batch().apply { chunk.forEach { delete(it.reference) } }.commit().await()
        }
        walletRef.delete().await()
    }

    private companion object {
        const val MAX_BATCH_WRITES = 500
    }
}
