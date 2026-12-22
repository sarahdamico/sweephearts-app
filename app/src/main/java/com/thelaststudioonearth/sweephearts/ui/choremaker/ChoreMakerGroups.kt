package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdRoom

/** One collapsible heading in the Chore Maker list and the chores under it. */
data class ChoreGroup(val kind: Kind, val title: String, val room: HouseholdRoom?, val chores: List<HouseholdChore>) {
    enum class Kind { Room, NoRoom, Finished }
}

/**
 * Groups chores the way the Chore Maker lists them: rooms alphabetically (including empty ones, so
 * they can be renamed or deleted), then No room, then Finished for retired one-time chores. Chores
 * are alphabetical within a group. No room and Finished appear only when they have chores.
 */
fun groupChores(chores: List<HouseholdChore>, rooms: List<HouseholdRoom>): List<ChoreGroup> {
    val byName = compareBy<HouseholdChore> { it.name.lowercase() }.thenBy { it.name }
    val (active, finished) = chores.partition { it.active }
    val roomIds = rooms.map { it.id }.toSet()
    val roomGroups = rooms.sortedWith(compareBy<HouseholdRoom> { it.name.lowercase() }.thenBy { it.name }).map { room ->
        ChoreGroup(ChoreGroup.Kind.Room, room.name, room, active.filter { it.roomId == room.id }.sortedWith(byName))
    }
    // A chore whose room was deleted elsewhere counts as having no room.
    val noRoom = active.filter { it.roomId == null || it.roomId !in roomIds }.sortedWith(byName)
    return buildList {
        addAll(roomGroups)
        if (noRoom.isNotEmpty()) add(ChoreGroup(ChoreGroup.Kind.NoRoom, "No room", null, noRoom))
        if (finished.isNotEmpty()) add(ChoreGroup(ChoreGroup.Kind.Finished, "Finished", null, finished.sortedWith(byName)))
    }
}

/**
 * [groups] narrowed to the chores whose names contain [query], ignoring case and surrounding spaces.
 * Groups left with no chores are dropped. A blank query changes nothing.
 */
fun searchChores(groups: List<ChoreGroup>, query: String): List<ChoreGroup> {
    val wanted = query.trim()
    if (wanted.isEmpty()) return groups
    return groups
        .map { group -> group.copy(chores = group.chores.filter { it.name.contains(wanted, ignoreCase = true) }) }
        .filter { it.chores.isNotEmpty() }
}

/** What to show for who a chore is assigned to: "You", the member's name, or nothing for Anyone. */
fun assigneeLabel(assignedTo: String?, viewerUid: String, memberNames: Map<String, String>): String? = when (assignedTo) {
    null -> null
    viewerUid -> "You"
    else -> memberNames[assignedTo]
}
