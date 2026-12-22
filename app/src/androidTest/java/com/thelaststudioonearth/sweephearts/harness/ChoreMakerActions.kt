package com.thelaststudioonearth.sweephearts.harness

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_SEARCH_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.choreRowTag
import com.thelaststudioonearth.sweephearts.ui.choremaker.groupHeaderTag
import com.thelaststudioonearth.sweephearts.ui.settings.OPEN_CHORE_MAKER_TAG

/** Opens the Chore Maker the way a parent does: Settings, then Chore Maker. */
fun ComposeTestRule.openChoreMaker() {
    waitFor(isTab("Settings"))
    onTab("Settings").performClick()
    waitFor(hasTestTag(OPEN_CHORE_MAKER_TAG))
    onNode(hasTestTag(OPEN_CHORE_MAKER_TAG)).performScrollTo().performClick()
    waitFor(hasTestTag(CHORE_SEARCH_TAG))
}

/**
 * Searches the Chore Maker for [name] and returns its row, scrolled into view. Groups start
 * collapsed, and a search opens every group with a match, so this finds a chore in any room.
 */
fun ComposeTestRule.findChoreInMaker(name: String): SemanticsNodeInteraction {
    onNode(hasTestTag(CHORE_SEARCH_TAG)).performTextReplacement(name)
    return waitForInList(hasTestTag(choreRowTag(name)))
}

/** Opens the Chore Maker group titled [title] if it's collapsed. */
fun ComposeTestRule.expandChoreGroup(title: String) {
    val header = hasTestTag(groupHeaderTag(title))
    waitForInList(header)
    if (onAllNodes(header and hasContentDescription("Expand")).fetchSemanticsNodes().isNotEmpty()) {
        onNode(header).performClick()
    }
    waitForInList(header and hasContentDescription("Collapse"))
}
