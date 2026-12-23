package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.thelaststudioonearth.sweephearts.ui.tour.tabTarget
import com.thelaststudioonearth.sweephearts.ui.tour.tourTarget

const val CENTER_TAB_TAG = "centerTab"

/** What a tab with a red dot says to accessibility services, and what tests look for. */
const val SOMETHING_NEW = "Something new"

fun centerMenuItemTag(label: String) = "centerMenu:$label"

/** One tab in [AppBottomBar]. [showsDot] puts a red dot on its icon for something new behind it. */
data class BottomBarTab(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val showsDot: Boolean = false,
    val onClick: () -> Unit,
)

/** A choice in the center tab's menu. */
data class CenterMenuItem(val label: String, val icon: ImageVector, val showsDot: Boolean = false, val onClick: () -> Unit)

/**
 * The bottom navigation: [leftTabs], then [center] when there is one, then [rightTabs]. The center
 * tab looks like the others; when [centerMenu] isn't empty, tapping it opens that menu instead of
 * going somewhere directly.
 */
@Composable
fun AppBottomBar(
    leftTabs: List<BottomBarTab>,
    rightTabs: List<BottomBarTab>,
    center: BottomBarTab? = null,
    centerMenu: List<CenterMenuItem> = emptyList(),
) {
    NavigationBar {
        leftTabs.forEach { tab -> TabItem(tab) }
        center?.let { tab ->
            var menuOpen by remember { mutableStateOf(false) }
            TabItem(
                tab.copy(onClick = { if (centerMenu.isEmpty()) tab.onClick() else menuOpen = true }),
                Modifier.testTag(CENTER_TAB_TAG),
            ) {
                // The menu is anchored to the icon, so it opens just above the tab.
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    centerMenu.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.label) },
                            leadingIcon = { DottedIcon(item.icon, item.showsDot) },
                            onClick = { menuOpen = false; item.onClick() },
                            modifier = Modifier.testTag(centerMenuItemTag(item.label)),
                        )
                    }
                }
            }
        }
        rightTabs.forEach { tab -> TabItem(tab) }
    }
}

@Composable
private fun RowScope.TabItem(tab: BottomBarTab, modifier: Modifier = Modifier, attached: @Composable () -> Unit = {}) {
    NavigationBarItem(
        selected = tab.selected,
        onClick = tab.onClick,
        icon = {
            Box {
                DottedIcon(tab.icon, tab.showsDot)
                attached()
            }
        },
        label = { Text(tab.label) },
        modifier = modifier.tourTarget(tabTarget(tab.label)).semantics { if (tab.showsDot) stateDescription = SOMETHING_NEW },
    )
}

@Composable
private fun DottedIcon(icon: ImageVector, showsDot: Boolean) {
    BadgedBox(badge = { if (showsDot) Badge() }) {
        Icon(icon, contentDescription = null)
    }
}
