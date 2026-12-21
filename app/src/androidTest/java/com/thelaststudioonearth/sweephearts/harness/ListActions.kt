package com.thelaststudioonearth.sweephearts.harness

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertTrue

// A lazy list only creates the rows on screen. On a small screen, such as CI's emulator, a row
// further down doesn't exist until the list scrolls to it, so these helpers scroll first.

/**
 * Waits for a row matching [matcher] in the screen's lazy list and scrolls it into view. Like
 * [waitFor], it keeps trying while the list's data arrives from the server.
 */
fun ComposeTestRule.waitForInList(matcher: SemanticsMatcher, timeoutMillis: Long = SERVER_WAIT_MS): SemanticsNodeInteraction {
    waitUntil(timeoutMillis) { scrollListTo(matcher) }
    return onNode(matcher)
}

/** Checks that rows matching [matchers] appear in the screen's lazy list in that order. */
fun ComposeTestRule.assertInListOrder(vararg matchers: SemanticsMatcher) {
    matchers.toList().zipWithNext().forEach { (first, second) ->
        val firstPosition = positionOf(first)
        val secondPosition = positionOf(second)
        assertTrue("$first should come before $second", firstPosition < secondPosition)
    }
}

/** Where a row sits in the list: how far the list is scrolled when it's in view, then its height on screen. */
private data class ListPosition(val scrolled: Float, val top: Float) : Comparable<ListPosition> {
    override fun compareTo(other: ListPosition) = compareValuesBy(this, other, { it.scrolled }, { it.top })
}

private fun ComposeTestRule.positionOf(matcher: SemanticsMatcher): ListPosition {
    val row = waitForInList(matcher)
    val scrolled = list().fetchSemanticsNode().config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: 0f
    return ListPosition(scrolled, row.fetchSemanticsNode().boundsInRoot.top)
}

private fun ComposeTestRule.list(): SemanticsNodeInteraction = onAllNodes(hasScrollToIndexAction()).onFirst()

private fun ComposeTestRule.scrollListTo(matcher: SemanticsMatcher): Boolean {
    if (onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isEmpty()) return false
    return try {
        list().performScrollToNode(matcher)
        true
    } catch (notInTheListYet: AssertionError) {
        false
    }
}
