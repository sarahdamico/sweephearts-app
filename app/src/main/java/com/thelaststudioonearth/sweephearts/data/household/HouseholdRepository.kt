package com.thelaststudioonearth.sweephearts.data.household

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.thelaststudioonearth.sweephearts.data.kids.WalletsRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.Instant
import java.util.Date
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Households, membership, and invites. Multi-document changes are written in one batch so they
 * can't half-apply, as docs/data-model.md requires.
 */
class HouseholdRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private val households = firestore.collection("households")
    private val users = firestore.collection("users")
    private val invites = firestore.collection("invites")

    /**
     * The household as the server has it, or null if it doesn't exist or the caller can't see it.
     * The rules deny reads to non-members, so being removed or the household being deleted arrives
     * as a denied listener, which means the same as the household being gone.
     */
    fun household(householdId: String): Flow<Household?> = callbackFlow {
        val registration = households.document(householdId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                    error != null -> close(error)
                    snapshot != null && !snapshot.metadata.isFromCache -> trySend(snapshot.toHousehold())
                }
            }
        awaitClose { registration.remove() }
    }

    /** Creates a household with [creator] as its only member, makes it current, and returns its ID. */
    suspend fun create(name: String, creator: HouseholdMember): String {
        val household = households.document()
        firestore.batch().apply {
            set(
                household,
                mapOf(
                    "name" to name,
                    "members" to mapOf(creator.uid to mapOf("name" to creator.name, "joinedAt" to FieldValue.serverTimestamp())),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to creator.uid,
                    "shoppingTrip" to null,
                ),
            )
            addToUser(creator.uid, household.id)
        }.commit().await()
        return household.id
    }

    /**
     * Creates an invite to [householdId] lasting [InviteCode.LIFETIME] and returns its code. Whoever
     * joins with it gets [role].
     */
    suspend fun createInvite(householdId: String, createdBy: String, role: MemberRole = MemberRole.Parent): Invite {
        repeat(INVITE_CODE_ATTEMPTS) {
            val code = InviteCode.generate()
            val expiresAt = InviteCode.expiresAt(clock.instant())
            try {
                invites.document(code).set(
                    mapOf(
                        "householdId" to householdId,
                        "createdBy" to createdBy,
                        "expiresAt" to Timestamp(Date.from(expiresAt)),
                        "role" to role.stored,
                    ),
                ).await()
                return Invite(code, expiresAt, role)
            } catch (error: FirebaseFirestoreException) {
                // The rules forbid overwriting an invite, so a code another household is still
                // using comes back as denied. Pick another code and try again.
                if (error.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw error
            }
        }
        error("Couldn't find a free invite code after $INVITE_CODE_ATTEMPTS attempts")
    }

    /**
     * Joins the household [code] invites to and makes it current. Joining a household the person
     * already belongs to just switches to it.
     */
    suspend fun join(code: String, member: HouseholdMember, currentHouseholdIds: List<String>): JoinResult {
        val invite = invites.document(code).get(Source.SERVER).await()
        val householdId = invite.getString("householdId")
        val expiresAt = invite.getTimestamp("expiresAt")?.toDate()?.toInstant()
        if (householdId == null || expiresAt == null || !expiresAt.isAfter(clock.instant())) {
            return JoinResult.ExpiredOrUnknown
        }
        if (householdId in currentHouseholdIds) {
            switchTo(member.uid, householdId)
            return JoinResult.AlreadyMember(householdId)
        }
        val role = MemberRole.fromStored(invite.getString("role"))
        firestore.batch().apply {
            val entry = mapOf("name" to member.name, "joinedAt" to FieldValue.serverTimestamp(), "inviteCode" to code)
            if (role == MemberRole.Kid) {
                update(households.document(householdId), FieldPath.of("members", member.uid), entry, FieldPath.of("kids"), FieldValue.arrayUnion(member.uid))
            } else {
                update(households.document(householdId), FieldPath.of("members", member.uid), entry)
            }
            addToUser(member.uid, householdId)
        }.commit().await()
        return JoinResult.Joined(householdId)
    }

    suspend fun switchTo(uid: String, householdId: String) {
        users.document(uid).update("currentHouseholdId", householdId).await()
    }

    suspend fun rename(householdId: String, name: String) {
        households.document(householdId).update("name", name).await()
    }

    /**
     * Removes [uid] from [householdId]. Chores assigned to them become unassigned. When they are the
     * last parent, everything stored under the household is deleted, and then the household itself,
     * even if kids are still in it; their apps notice it's gone and forget it.
     */
    suspend fun leave(uid: String, householdId: String, storedCurrentId: String?, householdIds: List<String>) {
        val household = households.document(householdId)
        val current = household.get(Source.SERVER).await().toHousehold()
        val nextCurrent = householdAfterLeaving(householdId, storedCurrentId, householdIds)

        if (current == null) {
            forget(uid, householdId, storedCurrentId, householdIds)
            return
        }
        if (current.isOnlyParent(uid)) {
            deleteEverythingUnder(householdId)
            firestore.batch().apply {
                delete(household)
                removeFromUser(uid, householdId, nextCurrent)
            }.commit().await()
        } else {
            // A kid's wallet goes with them. It's deleted first, while the rules still see them as a member.
            if (current.roleOf(uid) == MemberRole.Kid) WalletsRepository(firestore, clock).deleteFor(householdId, uid)
            val assignedChores = household.collection("chores").whereEqualTo("assignedTo", uid).get(Source.SERVER).await()
            firestore.batch().apply {
                if (current.roleOf(uid) == MemberRole.Kid) {
                    update(household, FieldPath.of("members", uid), FieldValue.delete(), FieldPath.of("kids"), FieldValue.arrayRemove(uid))
                } else {
                    update(household, FieldPath.of("members", uid), FieldValue.delete())
                }
                assignedChores.documents.forEach { update(it.reference, "assignedTo", null) }
                removeFromUser(uid, householdId, nextCurrent)
            }.commit().await()
        }
    }

    /**
     * Drops [householdId] from [uid]'s own list after it was deleted by someone else, such as the last
     * parent leaving a household with kids in it.
     */
    suspend fun forget(uid: String, householdId: String, storedCurrentId: String?, householdIds: List<String>) {
        // Check with the server first: a listener can be refused for a moment, such as just before a
        // join is committed, and forgetting a household the person still belongs to would lose it.
        val stillBelongs = try {
            households.document(householdId).get(Source.SERVER).await().toHousehold()?.members?.any { it.uid == uid } == true
        } catch (error: FirebaseFirestoreException) {
            if (error.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw error
            false
        }
        if (stillBelongs) return
        firestore.batch().apply { removeFromUser(uid, householdId, householdAfterLeaving(householdId, storedCurrentId, householdIds)) }.commit().await()
    }

    /** Writes then reads back a document in the household from the server, and returns how long it took. */
    suspend fun testConnection(householdId: String, uid: String): Duration {
        val started = TimeSource.Monotonic.markNow()
        val document = households.document(householdId).collection("connectionTests").document(uid)
        document.set(mapOf("checkedAt" to FieldValue.serverTimestamp())).await()
        check(document.get(Source.SERVER).await().exists()) { "The test write wasn't found when read back" }
        return started.elapsedNow()
    }

    private fun WriteBatch.addToUser(uid: String, householdId: String) {
        update(
            users.document(uid),
            mapOf("householdIds" to FieldValue.arrayUnion(householdId), "currentHouseholdId" to householdId),
        )
    }

    private fun WriteBatch.removeFromUser(uid: String, householdId: String, nextCurrent: String?) {
        update(
            users.document(uid),
            mapOf("householdIds" to FieldValue.arrayRemove(householdId), "currentHouseholdId" to nextCurrent),
        )
    }

    // Firestore doesn't delete subcollections along with their parent, and the rules need the
    // household to exist while its children are deleted, so this runs before the household goes.
    private suspend fun deleteEverythingUnder(householdId: String) {
        val household = households.document(householdId)
        val chores = household.collection("chores").get(Source.SERVER).await()
        chores.documents.forEach { chore -> deleteAll(chore.reference.collection("history")) }
        val wallets = household.collection("wallets").get(Source.SERVER).await()
        wallets.documents.forEach { wallet -> deleteAll(wallet.reference.collection("entries")) }
        HOUSEHOLD_SUBCOLLECTIONS.forEach { name -> deleteAll(household.collection(name)) }
    }

    private suspend fun deleteAll(collection: CollectionReference) {
        val documents = collection.get(Source.SERVER).await().documents
        documents.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            firestore.batch().apply { chunk.forEach { delete(it.reference) } }.commit().await()
        }
    }

    private fun DocumentSnapshot.toHousehold(): Household? {
        if (!exists()) return null
        val kids = (get("kids") as? List<*>).orEmpty().filterIsInstance<String>().toSet()
        @Suppress("UNCHECKED_CAST")
        val members = (get("members") as? Map<String, Map<String, Any?>>).orEmpty()
            .map { (uid, entry) -> HouseholdMember(uid, entry["name"] as? String ?: "", if (uid in kids) MemberRole.Kid else MemberRole.Parent) }
            .sortedBy { it.name.lowercase() }
        @Suppress("UNCHECKED_CAST")
        val trip = (get("shoppingTrip") as? Map<String, Any?>)?.let { fields ->
            val byUid = fields["byUid"] as? String ?: return@let null
            ShoppingTrip(byUid, fields["byName"] as? String ?: "")
        }
        return Household(id = id, name = getString("name").orEmpty(), members = members, shoppingTrip = trip)
    }

    private companion object {
        const val INVITE_CODE_ATTEMPTS = 5
        const val MAX_BATCH_WRITES = 500

        // Every collection the data model keeps under a household. Chore history and wallet entries
        // are nested one level deeper and are deleted per chore and per wallet first.
        val HOUSEHOLD_SUBCOLLECTIONS = listOf(
            "chores", "rooms", "stores", "shoppingItems", "vacations", "cleanSweeps", "maintenance", "connectionTests",
            "submissions", "wallets", "shoppingTrips",
        )
    }
}

data class Invite(val code: String, val expiresAt: Instant, val role: MemberRole = MemberRole.Parent)
