package com.thelaststudioonearth.sweephearts.data.household

data class Household(
    val id: String,
    val name: String,
    val members: List<HouseholdMember>,
    /** The shopping trip in progress, or null when nobody is shopping. */
    val shoppingTrip: ShoppingTrip? = null,
) {
    fun roleOf(uid: String): MemberRole? = members.firstOrNull { it.uid == uid }?.role

    val hasKids: Boolean get() = members.any { it.role == MemberRole.Kid }

    /** Whether [uid] is the only parent, so their leaving deletes the household. */
    fun isOnlyParent(uid: String): Boolean = members.filter { it.role == MemberRole.Parent }.map { it.uid } == listOf(uid)
}

/**
 * A member's role, fixed when they join (docs/features/kids-mode.md). [stored] is how invites record
 * it; on the household, kids are listed in `kids` and everyone else is a parent.
 */
enum class MemberRole(val stored: String) {
    Parent("parent"),
    Kid("kid"),
    ;

    companion object {
        /** A missing or unknown role means parent, which is what every member was before kids mode. */
        fun fromStored(value: String?): MemberRole = entries.firstOrNull { it.stored == value } ?: Parent
    }
}

/** Who is shopping right now. Only one member at a time can be. */
data class ShoppingTrip(val byUid: String, val byName: String)

data class HouseholdMember(val uid: String, val name: String, val role: MemberRole = MemberRole.Parent)

/** The result of trying to join with an invite code. */
sealed interface JoinResult {
    data class Joined(val householdId: String) : JoinResult
    data class AlreadyMember(val householdId: String) : JoinResult
    data object ExpiredOrUnknown : JoinResult
}
