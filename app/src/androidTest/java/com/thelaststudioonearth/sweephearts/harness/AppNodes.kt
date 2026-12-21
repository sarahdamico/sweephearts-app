package com.thelaststudioonearth.sweephearts.harness

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasText

/**
 * The bottom navigation tab labelled [label]. Tabs are matched by role, because the same words
 * also appear as screen titles, and a tab's icon description is folded into the tab itself.
 */
fun SemanticsNodeInteractionsProvider.onTab(label: String): SemanticsNodeInteraction =
    onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
