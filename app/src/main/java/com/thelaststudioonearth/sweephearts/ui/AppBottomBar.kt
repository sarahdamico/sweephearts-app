package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

const val CENTER_BUTTON_TAG = "centerButton"
const val CENTER_BUTTON_DOT_TAG = "centerButtonDot"

/** One tab in [AppBottomBar]. */
data class BottomBarTab(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** The round button in the middle of [AppBottomBar], such as kids mode's Messages. */
data class CenterButton(val label: String, val icon: ImageVector, val showsDot: Boolean, val onClick: () -> Unit)

/**
 * The bottom navigation: [leftTabs], then [center] as a round button when there is one, then
 * [rightTabs]. A red dot on the button means something new is waiting behind it.
 */
@Composable
fun AppBottomBar(leftTabs: List<BottomBarTab>, rightTabs: List<BottomBarTab>, center: CenterButton? = null) {
    NavigationBar {
        leftTabs.forEach { tab -> TabItem(tab) }
        center?.let { button ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                BadgedBox(
                    badge = {
                        if (button.showsDot) Badge(Modifier.testTag(CENTER_BUTTON_DOT_TAG))
                    },
                ) {
                    FloatingActionButton(
                        onClick = button.onClick,
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(CENTER_BUTTON_SIZE)
                            .testTag(CENTER_BUTTON_TAG)
                            .semantics {
                                contentDescription = button.label
                                if (button.showsDot) stateDescription = "Something new"
                            },
                    ) {
                        Icon(button.icon, contentDescription = null)
                    }
                }
            }
        }
        rightTabs.forEach { tab -> TabItem(tab) }
    }
}

@Composable
private fun RowScope.TabItem(tab: BottomBarTab) {
    NavigationBarItem(
        selected = tab.selected,
        onClick = tab.onClick,
        icon = { Icon(tab.icon, contentDescription = tab.label) },
        label = { Text(tab.label) },
    )
}

private val CENTER_BUTTON_SIZE = 56.dp
