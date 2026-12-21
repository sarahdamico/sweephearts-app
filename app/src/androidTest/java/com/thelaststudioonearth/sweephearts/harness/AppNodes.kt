package com.thelaststudioonearth.sweephearts.harness

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule

/** How long to wait for a server round trip, which Compose's idle detection doesn't track. */
const val SERVER_WAIT_MS = 10_000L

/** Matches the bottom navigation tab labelled [label]. */
fun isTab(label: String): SemanticsMatcher =
    hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

/**
 * The bottom navigation tab labelled [label]. Tabs are matched by role, because the same words
 * also appear as screen titles, and a tab's icon description is folded into the tab itself.
 */
fun SemanticsNodeInteractionsProvider.onTab(label: String): SemanticsNodeInteraction = onNode(isTab(label))

/**
 * Waits until something matching [matcher] is on screen. Use it before checking anything that
 * appears only after Firestore answers, such as the screen after sign-in: Compose considers the app
 * idle while it waits on the network.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.waitFor(matcher: SemanticsMatcher, timeoutMillis: Long = SERVER_WAIT_MS) {
    waitUntilAtLeastOneExists(matcher, timeoutMillis)
}

/** Waits until nothing matching [matcher] is on screen, such as a page that should have closed. */
@OptIn(ExperimentalTestApi::class)
fun ComposeTestRule.waitForGone(matcher: SemanticsMatcher, timeoutMillis: Long = SERVER_WAIT_MS) {
    waitUntilDoesNotExist(matcher, timeoutMillis)
}
