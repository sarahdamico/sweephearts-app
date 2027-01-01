package com.thelaststudioonearth.sweephearts.data.shopping

import com.thelaststudioonearth.sweephearts.data.Money
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Something bought on a trip. Names are copies, since the item leaves the list and stores can be renamed. */
data class BoughtItem(
    val name: String,
    /** Null for Any store. */
    val storeName: String?,
)

/** A finished shopping trip under `households/{id}/shoppingTrips`. */
data class FinishedTrip(
    val id: String,
    val boughtOn: LocalDate,
    val items: List<BoughtItem>,
    /** Null when whoever finished the trip didn't know what it cost. */
    val totalCents: Long?,
    val startedAt: Instant?,
    val finishedAt: Instant?,
) {
    companion object {
        /** The trip stored as [fields] under [id], or null when it doesn't fit the data model. */
        fun decode(id: String, fields: Map<String, Any?>, startedAt: Instant?, finishedAt: Instant?): FinishedTrip? {
            val boughtOn = try {
                LocalDate.parse(fields["boughtOn"] as? String ?: return null)
            } catch (invalid: DateTimeParseException) {
                return null
            }
            val items = (fields["items"] as? List<*>).orEmpty().mapNotNull { item ->
                val itemFields = item as? Map<*, *> ?: return@mapNotNull null
                BoughtItem(itemFields["name"] as? String ?: return@mapNotNull null, itemFields["storeName"] as? String)
            }
            return FinishedTrip(id, boughtOn, items, (fields["totalCents"] as? Number)?.toLong(), startedAt, finishedAt)
        }
    }
}

/** The checked items as a finished trip records them, in the order the list shows them. */
fun boughtItems(items: List<ShoppingListItem>, stores: List<ShoppingStore>): List<BoughtItem> =
    groupItems(items.filter { it.checked }, stores, StoreFilter.All)
        .flatMap { group -> group.items.map { BoughtItem(it.name, group.store?.name) } }

/** What someone typed as a trip's total cost. */
sealed interface TripCost {
    data class Known(val cents: Long) : TripCost
    data object Unknown : TripCost
    data object Invalid : TripCost

    companion object {
        /** The most one trip can cost, so a missing decimal point doesn't go unnoticed: $10,000.00. */
        const val MAX_CENTS = 1_000_000L

        fun parse(input: String): TripCost = when {
            input.isBlank() -> Unknown
            else -> Money.parseCents(input, MAX_CENTS)?.let(::Known) ?: Invalid
        }
    }
}

/** Whether a finished trip is worth keeping. One with nothing bought and no cost was started by accident. */
fun isWorthRecording(items: List<BoughtItem>, totalCents: Long?): Boolean = items.isNotEmpty() || totalCents != null
