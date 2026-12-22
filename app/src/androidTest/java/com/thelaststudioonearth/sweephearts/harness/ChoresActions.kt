package com.thelaststudioonearth.sweephearts.harness

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.thelaststudioonearth.sweephearts.ui.chores.ChoreSwipeAction
import com.thelaststudioonearth.sweephearts.ui.chores.PEOPLE_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.TIME_FRAME_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.choreDoneTag
import com.thelaststudioonearth.sweephearts.ui.chores.swipeActionTag

/** Picks [label] ("Today", "All dates", and so on) from the Chores tab's time frame dropdown. */
fun ComposeTestRule.pickTimeFrame(label: String) = pickOption(TIME_FRAME_FILTER_TAG, label)

/** Picks "Mine" or "Everyone" from the Chores tab's people dropdown. */
fun ComposeTestRule.pickPeople(label: String) = pickOption(PEOPLE_FILTER_TAG, label)

/** Swipes the chore card for [choreName] left and taps the Done button it uncovers. */
fun ComposeTestRule.markChoreDone(choreName: String) {
    revealDone(choreName)
    onNode(hasTestTag(choreDoneTag(choreName))).performClick()
}

/** Swipes the chore card for [choreName] left, uncovering its Done button. */
fun ComposeTestRule.revealDone(choreName: String) {
    waitForInList(hasTestTag(choreCardTag(choreName))).performTouchInput { swipeLeft() }
    waitFor(hasTestTag(choreDoneTag(choreName)))
}

/** Swipes the chore card for [choreName] right, uncovering its reschedule actions. */
fun ComposeTestRule.revealSwipeActions(choreName: String) {
    waitForInList(hasTestTag(choreCardTag(choreName))).performTouchInput { swipeRight() }
    waitFor(hasTestTag(swipeActionTag(choreName, ChoreSwipeAction.Backdate)))
}
