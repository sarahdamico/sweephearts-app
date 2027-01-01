package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.thelaststudioonearth.sweephearts.data.shopping.BoughtItem
import com.thelaststudioonearth.sweephearts.data.shopping.FinishedTrip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class GroceryReviewTest {

    private val newYearsEve = LocalDate.of(2027, 12, 31)

    @Test
    fun aYearWithoutTripsHasNoReview() {
        assertNull(buildGroceryReview(2027, emptyList(), newYearsEve))
        assertNull(buildGroceryReview(2027, listOf(trip("2026-12-31"), trip("2028-01-01")), newYearsEve))
    }

    @Test
    fun onlyTheYearsTripsCountIncludingItsFirstAndLastDay() {
        val review = review(trip("2026-12-31", 9_900), trip("2027-01-01", 1_000), trip("2027-12-31", 3_000), trip("2028-01-01", 9_900))

        assertEquals(2, review.trips)
        assertEquals(4_000L, review.totalCents)
        assertEquals(2_000L, review.averageTripCents)
    }

    @Test
    fun theWeeklyAverageStartsAtTheFirstTripEverRecorded() {
        // Mar 1 through Mar 28 is exactly 4 weeks.
        val review = review(trip("2027-03-01", 10_000), trip("2027-03-20", 10_000), today = LocalDate.of(2027, 3, 28))

        assertEquals(5_000L, review.averageWeekCents)
    }

    @Test
    fun theWeeklyAverageStartsOnJanuary1WhenTripsWereRecordedBefore() {
        // Jan 1 through Jan 28 is exactly 4 weeks, though this year's first trip was on Jan 20.
        val review = review(trip("2026-11-10", 5_000), trip("2027-01-20", 20_000), today = LocalDate.of(2027, 1, 28))

        assertEquals(5_000L, review.averageWeekCents)
    }

    @Test
    fun aPastYearsWeeklyAverageStopsAtItsEnd() {
        // Dec 18 through Dec 31 is exactly 2 weeks, even when looked at in February.
        val review = review(trip("2027-12-18", 20_000), today = LocalDate.of(2028, 2, 1))

        assertEquals(10_000L, review.averageWeekCents)
    }

    @Test
    fun theFirstWeekCountsAsAWholeWeek() {
        assertEquals(8_000L, review(trip("2027-03-01", 8_000), today = LocalDate.of(2027, 3, 1)).averageWeekCents)
    }

    @Test
    fun averagesRoundToTheNearestCent() {
        val review = review(trip("2027-03-01", 100), trip("2027-03-01", 100), trip("2027-03-01", 101), today = LocalDate.of(2027, 3, 1))

        assertEquals(100L, review.averageTripCents)
        assertEquals(301L, review.averageWeekCents)
    }

    @Test
    fun tripsWithoutACostStayOutOfTheMoneyButCountAsTrips() {
        val review = review(trip("2027-03-01", 6_000), trip("2027-03-02", null), trip("2027-03-03", 2_000))

        assertEquals(3, review.trips)
        assertEquals(1, review.tripsWithoutCost)
        assertEquals(8_000L, review.totalCents)
        assertEquals(4_000L, review.averageTripCents)
    }

    @Test
    fun withNoCostsAtAllTheMoneyIsUnknownRatherThanZero() {
        val review = review(trip("2027-03-01", null))

        assertNull(review.totalCents)
        assertNull(review.averageWeekCents)
        assertNull(review.averageTripCents)
        assertNull(review.biggestTrip)
    }

    @Test
    fun theBiggestTripIsTheMostExpensiveOne() {
        val review = review(trip("2027-03-01", 6_000), trip("2027-04-01", 18_240), trip("2027-05-01", null))

        assertEquals(LocalDate.of(2027, 4, 1), review.biggestTrip?.boughtOn)
    }

    @Test
    fun timeShoppingLeavesOutForgottenAndUnknownTrips() {
        val review = review(
            trip("2027-03-01", minutes = 30),
            trip("2027-03-02", minutes = 60),
            trip("2027-03-03", minutes = 4 * 60 + 1),
            trip("2027-03-04", minutes = -5),
            trip("2027-03-05", minutes = null),
        )

        assertEquals(Duration.ofMinutes(90), review.timeShopping)
        assertEquals(Duration.ofMinutes(45), review.averageTripTime)
        assertEquals(5, review.trips)
    }

    @Test
    fun aTripOfExactlyTheLongestLengthCounts() {
        assertEquals(LONGEST_REAL_TRIP, review(trip("2027-03-01", minutes = LONGEST_REAL_TRIP.toMinutes())).timeShopping)
    }

    @Test
    fun withNoUsableTimesTheTimeIsUnknown() {
        val review = review(trip("2027-03-01", minutes = null))

        assertNull(review.timeShopping)
        assertNull(review.averageTripTime)
    }

    @Test
    fun theUsualDayNeedsAClearWinner() {
        // March 6 and 13, 2027 are Saturdays; March 7 and 14 are Sundays.
        val saturdays = listOf(trip("2027-03-06"), trip("2027-03-13"), trip("2027-03-07"))

        assertEquals(DayOfWeek.SATURDAY, review(*saturdays.toTypedArray()).usualDay)
        assertNull(review(*saturdays.toTypedArray(), trip("2027-03-14")).usualDay)
    }

    @Test
    fun theTopStoreCountsTripsNotItemsAndIgnoresAnyStore() {
        val review = review(
            trip("2027-03-01", items = listOf("Milk" to "Aldi")),
            trip("2027-03-08", items = listOf("Milk" to "Aldi", "Gum" to null)),
            trip("2027-03-15", items = listOf("Soap" to "Target", "Pens" to "Target", "Tape" to "Target")),
        )

        assertEquals("Aldi", review.topStore)
        assertNull(review(trip("2027-03-01", items = listOf("Gum" to null))).topStore)
        assertNull(review(trip("2027-03-01", items = listOf("Milk" to "Aldi", "Soap" to "Target"))).topStore)
    }

    @Test
    fun popularItemsMatchRegardlessOfCaseAndCountOncePerTrip() {
        val review = review(
            trip("2027-03-15", items = listOf("Oat Milk" to "Aldi", "oat milk" to "Target")),
            trip("2027-03-01", items = listOf("oat milk " to "Aldi", "Eggs" to null)),
        )

        // The latest trip's latest spelling is shown, whatever order the trips were read in.
        assertEquals(listOf(PopularItem("oat milk", 2), PopularItem("Eggs", 1)), review.popularItems)
    }

    @Test
    fun onlyTheMostBoughtItemsAreListedAndTiesAreAlphabetical() {
        val review = review(
            trip("2027-03-01", items = listOf("Zucchini", "bread", "Apples", "Dates", "Cheese", "Figs").map { it to null }),
            trip("2027-03-08", items = listOf("Zucchini" to null)),
        )

        assertEquals(listOf("Zucchini", "Apples", "bread", "Cheese", "Dates"), review.popularItems.map { it.name })
        assertEquals(MAX_POPULAR_ITEMS, review.popularItems.size)
    }

    private fun review(vararg trips: FinishedTrip, today: LocalDate = newYearsEve): GroceryReview =
        checkNotNull(buildGroceryReview(2027, trips.toList(), today))

    private fun trip(boughtOn: String, cents: Long? = null, minutes: Long? = null, items: List<Pair<String, String?>> = emptyList()): FinishedTrip {
        val started = Instant.parse("${boughtOn}T15:00:00Z")
        return FinishedTrip(
            id = boughtOn,
            boughtOn = LocalDate.parse(boughtOn),
            items = items.map { (name, store) -> BoughtItem(name, store) },
            totalCents = cents,
            startedAt = started,
            finishedAt = minutes?.let { started.plus(Duration.ofMinutes(it)) },
        )
    }
}
