package com.thelaststudioonearth.sweephearts.data.household

data class Household(
    val id: String,
    val name: String,
    val members: List<HouseholdMember>,
    /** The shopping trip in progress, or null when nobody is shopping. */
    val shoppingTrip: ShoppingTrip? = null,
)

/** Who is shopping right now. Only one member at a time can be. */
data class ShoppingTrip(val byUid: String, val byName: String)

data class HouseholdMember(val uid: String, val name: String)

/** The result of trying to join with an invite code. */
sealed interface JoinResult {
    data class Joined(val householdId: String) : JoinResult
    data class AlreadyMember(val householdId: String) : JoinResult
    data object ExpiredOrUnknown : JoinResult
}
