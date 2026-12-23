package com.thelaststudioonearth.sweephearts.ui.tour

import com.thelaststudioonearth.sweephearts.ui.design.SwipeReveal

/** The first chore card on the Chores tab. */
const val FIRST_CHORE_TARGET = "firstChore"
const val CHORE_FILTERS_TARGET = "choreFilters"
const val ADD_CHORE_TARGET = "addChore"
/** The Current household row in a parent's Settings, which opens the household page. */
const val HOUSEHOLD_TARGET = "household"
const val KID_SETTINGS_TARGET = "kidSettings"

/** The bottom bar tab labeled [label]. */
fun tabTarget(label: String) = "tab:$label"

/** Remembered per person on the phone, so each tour shows itself only once. */
const val PARENT_TOUR_SEEN_KEY = "parentTourSeen"
const val KID_TOUR_SEEN_KEY = "kidTourSeen"

/**
 * The parents' tour. It visits the tabs it describes through [showChores], [showHistory],
 * [showShopping], and [showSettings]. The Kids step points at the Kids tab when the household has
 * kids, and otherwise says that the tab appears once a kid joins.
 */
fun parentTour(
    hasKids: Boolean,
    showChores: () -> Unit,
    showHistory: () -> Unit,
    showShopping: () -> Unit,
    showSettings: () -> Unit,
): List<TourStep> = listOf(
    TourStep("Welcome to SweepHearts", "Here's a quick look around. It takes about a minute.", onShow = showChores),
    TourStep(
        "Finished a chore?",
        "Swipe it left and tap Done. It moves on to the next time it's due.",
        target = FIRST_CHORE_TARGET,
        demo = TourDemo(FIRST_CHORE_TARGET, SwipeReveal.End),
        onShow = showChores,
    ),
    TourStep(
        "Need to change plans?",
        "Swipe a chore right for more:\n" +
            "Backdate: it was done on an earlier day.\n" +
            "Push: move it to a later date.\n" +
            "Skip: skip it this time; it comes back on schedule.\n" +
            "Due now: bring a chore that isn't due yet into today.",
        target = FIRST_CHORE_TARGET,
        demo = TourDemo(FIRST_CHORE_TARGET, SwipeReveal.Start),
        onShow = showChores,
    ),
    TourStep("Make changes", "Tap or press and hold a chore to edit it or delete it.", target = FIRST_CHORE_TARGET, onShow = showChores),
    TourStep("Choose what you see", "Pick a time range and whose chores to show. SweepHearts remembers your choice.", target = CHORE_FILTERS_TARGET, onShow = showChores),
    TourStep("Add a chore", "Tap + to add one on the spot. Set up repeating chores and rooms in Settings, under Chore Maker.", target = ADD_CHORE_TARGET, onShow = showChores),
    TourStep("History", "See what got done this week, day by day and person by person.", target = tabTarget("History"), onShow = showHistory),
    TourStep("Shopping", "Shared lists for every store. Start shopping to check things off as you go.", target = tabTarget("Shopping"), onShow = showShopping),
    if (hasKids) {
        TourStep("Kids", "Check the chores your kids send in, and keep an eye on their wallets.", target = tabTarget("Kids"), onShow = showChores)
    } else {
        TourStep("Kids", "Add a kid to your household and a Kids tab appears at the bottom, for checking the chores they send in and their wallets.", onShow = showChores)
    },
    TourStep(
        "Your household",
        "To invite someone, tap Open household, then Add to household. Choose adult or kid, and they scan the QR code or type the code in their app. You can also join or switch households there.",
        target = HOUSEHOLD_TARGET,
        onShow = showSettings,
    ),
    TourStep("Settings", "Set up reminders and vacations, organize chores in the Chore Maker, and replay this tour any time.", target = tabTarget("Settings"), onShow = showSettings),
)

/** A kid's tour, visiting each tab it describes through [showToDo], [showMessages], and [showWallet]. */
fun kidTour(showToDo: () -> Unit, showMessages: () -> Unit, showWallet: () -> Unit): List<TourStep> = listOf(
    TourStep("Welcome to SweepHearts", "Here's a quick look around.", onShow = showToDo),
    TourStep("Your chores", "When you finish a chore, check it off and send it to your parents.", target = tabTarget("To do"), onShow = showToDo),
    TourStep("Messages", "Your parents' answers about the chores you send show up here.", target = tabTarget("Messages"), onShow = showMessages),
    TourStep("Your wallet", "Money you earn from paid chores adds up here.", target = tabTarget("Wallet"), onShow = showWallet),
    TourStep("Settings", "Set up chore reminders, and replay this tour any time.", target = KID_SETTINGS_TARGET, onShow = showToDo),
)