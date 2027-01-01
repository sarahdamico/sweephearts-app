package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.thelaststudioonearth.sweephearts.data.shopping.FinishedTrip
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

// The Groceries section of docs/features/clean-sweep.md, computed on the phone from finished trips.

/** An item and how many of the year's trips it was bought on. */
data class PopularItem(val name: String, val trips: Int)

data class GroceryReview(
    val trips: Int,
    /** Trips finished without a cost. They count everywhere except in the money. */
    val tripsWithoutCost: Int,
    /** This and the averages are null when no trip has a cost. */
    val totalCents: Long?,
    val averageWeekCents: Long?,
    val averageTripCents: Long?,
    val biggestTrip: FinishedTrip?,
    /** Null when no trip's length is known. */
    val timeShopping: Duration?,
    val averageTripTime: Duration?,
    /** The weekday with the most trips, or null when several tie. */
    val usualDay: DayOfWeek?,
    /** The store bought from on the most trips, or null when several tie or no item had a store. */
    val topStore: String?,
    /** Most bought first, at most [MAX_POPULAR_ITEMS]. */
    val popularItems: List<PopularItem>,
)

const val MAX_POPULAR_ITEMS = 5

/** A trip longer than this was left open by mistake, so it doesn't count toward time spent shopping. */
val LONGEST_REAL_TRIP: Duration = Duration.ofHours(4)

private const val DAYS_PER_WEEK = 7.0

/** [year]'s grocery numbers as of [today], from every trip still kept, or null when the year has none. */
fun buildGroceryReview(year: Int, allTrips: List<FinishedTrip>, today: LocalDate): GroceryReview? {
    val trips = allTrips.filter { it.boughtOn.year == year }.sortedBy { it.boughtOn }
    if (trips.isEmpty()) return null
    val costs = trips.mapNotNull { it.totalCents }
    val total = costs.sum().takeIf { costs.isNotEmpty() }
    val times = trips.mapNotNull(::timeSpent)
    val time = times.takeIf { it.isNotEmpty() }?.fold(Duration.ZERO, Duration::plus)
    return GroceryReview(
        trips = trips.size,
        tripsWithoutCost = trips.size - costs.size,
        totalCents = total,
        averageWeekCents = total?.let { (it / weeksCovered(year, allTrips, today)).roundToLong() },
        averageTripCents = total?.let { (it.toDouble() / costs.size).roundToLong() },
        biggestTrip = trips.filter { it.totalCents != null }.maxByOrNull { it.totalCents ?: 0L },
        timeShopping = time,
        averageTripTime = time?.dividedBy(times.size.toLong()),
        usualDay = soleLeader(trips.map { it.boughtOn.dayOfWeek }),
        topStore = soleLeader(trips.flatMap { trip -> trip.items.mapNotNull { it.storeName }.distinct() }),
        popularItems = popularItems(trips),
    )
}

/**
 * How many weeks the average is spread over: from January 1, or the first trip ever recorded if that
 * came later, through [today] or the end of the year. At least one, so a first trip isn't multiplied
 * into a whole week of them.
 */
private fun weeksCovered(year: Int, allTrips: List<FinishedTrip>, today: LocalDate): Double {
    val start = maxOf(LocalDate.of(year, Month.JANUARY, 1), allTrips.minOf { it.boughtOn })
    val end = minOf(LocalDate.of(year, Month.DECEMBER, 31), today)
    return ((ChronoUnit.DAYS.between(start, end) + 1) / DAYS_PER_WEEK).coerceAtLeast(1.0)
}

private fun timeSpent(trip: FinishedTrip): Duration? {
    val started = trip.startedAt ?: return null
    val finished = trip.finishedAt ?: return null
    return Duration.between(started, finished).takeIf { !it.isNegative && it <= LONGEST_REAL_TRIP }
}

// Names match regardless of case and surrounding spaces, as duplicates on the list do. An item is
// counted once per trip and shown as it was last spelled.
private fun popularItems(tripsOldestFirst: List<FinishedTrip>): List<PopularItem> {
    fun key(name: String) = name.trim().lowercase()
    val latestSpelling = tripsOldestFirst.flatMap { it.items }.associate { key(it.name) to it.name.trim() }
    return tripsOldestFirst.flatMap { trip -> trip.items.map { key(it.name) }.distinct() }
        .groupingBy { it }.eachCount()
        .map { (key, count) -> PopularItem(latestSpelling.getValue(key), count) }
        .sortedWith(compareByDescending<PopularItem> { it.trips }.thenBy { it.name.lowercase() })
        .take(MAX_POPULAR_ITEMS)
}

private fun <T> soleLeader(values: List<T>): T? {
    val counts = values.groupingBy { it }.eachCount()
    val most = counts.values.maxOrNull() ?: return null
    return counts.filterValues { it == most }.keys.singleOrNull()
}
