package com.thelaststudioonearth.sweephearts.data.household

/**
 * The household the app should open to: the stored choice while the person still belongs to it,
 * otherwise their first household, or null when they belong to none.
 */
fun resolveCurrentHousehold(storedCurrentId: String?, householdIds: List<String>): String? =
    storedCurrentId?.takeIf { it in householdIds } ?: householdIds.firstOrNull()

/** Where to go after leaving [leftId]: another household the person belongs to, or none. */
fun householdAfterLeaving(leftId: String, storedCurrentId: String?, householdIds: List<String>): String? {
    val remaining = householdIds - leftId
    return resolveCurrentHousehold(storedCurrentId?.takeIf { it != leftId }, remaining)
}
