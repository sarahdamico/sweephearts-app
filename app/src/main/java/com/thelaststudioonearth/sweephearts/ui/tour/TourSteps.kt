package com.thelaststudioonearth.sweephearts.ui.tour

/** The first chore card on the Chores tab. */
const val FIRST_CHORE_TARGET = "firstChore"
const val CHORE_FILTERS_TARGET = "choreFilters"
const val ADD_CHORE_TARGET = "addChore"
const val KID_SETTINGS_TARGET = "kidSettings"

/** The bottom bar tab labeled [label]. */
fun tabTarget(label: String) = "tab:$label"

/** Remembered per person on the phone, so each tour shows itself only once. */
const val PARENT_TOUR_SEEN_KEY = "parentTourSeen"
const val KID_TOUR_SEEN_KEY = "kidTourSeen"

/**
 * The parents' tour. It visits the tabs it describes through [showChores], [showHistory],
 * [showShopping], and [showSettings], and covers the Kids tab only when the household has kids.
 */
fun parentTour(
    hasKids: Boolean,
    showChores: () -> Unit,
    showHistory: () -> Unit,
    showShopping: () -> Unit,
    showSettings: () -> Unit,
): List<TourStep> = buildList {
    add(TourStep("Welcome to SweepHearts", "Here's a quick look around. It takes about a minute.", onShow = showChores))
    add(
        TourStep(
            "Your chores",
            "Swipe a chore left when it's done. Swipe right to backdate, push, or skip it. Tap one to edit it.",
            target = FIRST_CHORE_TARGET,
            onShow = showChores,
        ),
    )
    add(TourStep("Choose what you see", "Pick a time range and whose chores to show. SweepHearts remembers your choice.", target = CHORE_FILTERS_TARGET, onShow = showChores))
    add(TourStep("Add a chore", "Tap + to add one on the spot. Set up repeating chores and rooms in Settings, under Chore Maker.", target = ADD_CHORE_TARGET, onShow = showChores))
    add(TourStep("History", "See what got done this week, day by day and person by person.", target = tabTarget("History"), onShow = showHistory))
    add(TourStep("Shopping", "Shared lists for every store. Start shopping to check things off as you go.", target = tabTarget("Shopping"), onShow = showShopping))
    if (hasKids) add(TourStep("Kids", "Check the chores your kids send in, and keep an eye on their wallets.", target = tabTarget("Kids"), onShow = showChores))
    add(TourStep("Settings", "Set up reminders and vacations, organize your chores, and replay this tour any time.", target = tabTarget("Settings"), onShow = showSettings))
}

/** A kid's tour, visiting each tab it describes through [showToDo], [showMessages], and [showWallet]. */
fun kidTour(showToDo: () -> Unit, showMessages: () -> Unit, showWallet: () -> Unit): List<TourStep> = listOf(
    TourStep("Welcome to SweepHearts", "Here's a quick look around.", onShow = showToDo),
    TourStep("Your chores", "When you finish a chore, check it off and send it to your parents.", target = tabTarget("To do"), onShow = showToDo),
    TourStep("Messages", "Your parents' answers about the chores you send show up here.", target = tabTarget("Messages"), onShow = showMessages),
    TourStep("Your wallet", "Money you earn from paid chores adds up here.", target = tabTarget("Wallet"), onShow = showWallet),
    TourStep("Settings", "Set up chore reminders, and replay this tour any time.", target = KID_SETTINGS_TARGET, onShow = showToDo),
)
