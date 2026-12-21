package com.thelaststudioonearth.sweephearts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Task
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.ui.DataErrorBanner
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.chore.ChoreMakerScreen
import com.thelaststudioonearth.sweephearts.ui.chore.ChoreScreen
import com.thelaststudioonearth.sweephearts.ui.onboarding.LoadingScreen
import com.thelaststudioonearth.sweephearts.ui.onboarding.NameScreen
import com.thelaststudioonearth.sweephearts.ui.onboarding.SessionState
import com.thelaststudioonearth.sweephearts.ui.onboarding.SessionViewModel
import com.thelaststudioonearth.sweephearts.ui.onboarding.SignInScreen
import com.thelaststudioonearth.sweephearts.ui.settings.SettingsScreen
import com.thelaststudioonearth.sweephearts.ui.shopping.ShoppingScreen
import com.thelaststudioonearth.sweephearts.ui.theme.SweepHeartsTheme
import kotlinx.serialization.Serializable

@Serializable
sealed interface TopLevelRoute {
    val icon: ImageVector
    val label: String
}

@Serializable
data object ChoreRoute : TopLevelRoute {
    override val icon = Icons.Rounded.Task
    override val label = "Chores"
}

@Serializable
data object ChoreMakerRoute : TopLevelRoute {
    override val icon = Icons.Rounded.EditCalendar
    override val label = "Chore Maker"
}

@Serializable
data object ShoppingRoute : TopLevelRoute {
    override val icon = Icons.Rounded.ShoppingCart
    override val label = "Shopping"
}

@Serializable
data object SettingsRoute : TopLevelRoute {
    override val icon = Icons.Rounded.Settings
    override val label = "Settings"
}

private val TOP_LEVEL_ROUTES: List<TopLevelRoute> = listOf(
    ChoreRoute,
    ChoreMakerRoute,
    ShoppingRoute,
    SettingsRoute
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalAppClock provides AppGraph.container.clock) {
                SweepHeartsTheme {
                    AppRoot()
                }
            }
        }
    }
}

/** Shows sign-in, then the name step, then the app, depending on where the person is. */
@Composable
private fun AppRoot(sessionViewModel: SessionViewModel = viewModel()) {
    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    val dataErrors = AppGraph.container.dataErrors
    when (val state = session) {
        SessionState.Loading -> LoadingScreen(dataErrors)
        SessionState.SignedOut -> {
            val signIn by sessionViewModel.signIn.collectAsStateWithLifecycle()
            val activity = LocalActivity.current
            SignInScreen(signIn, dataErrors, onSignIn = { activity?.let(sessionViewModel::signIn) })
        }
        is SessionState.NeedsName -> {
            val nameEntry by sessionViewModel.nameEntry.collectAsStateWithLifecycle()
            NameScreen(state.suggestedName, nameEntry, dataErrors, onSave = sessionViewModel::saveName)
        }
        is SessionState.Ready -> MainTabs()
    }
}

@Composable
private fun MainTabs() {
    val topLevelBackStack = remember { TopLevelBackStack<Any>(ChoreRoute) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                TOP_LEVEL_ROUTES.forEach { topLevelRoute ->
                    val isSelected = topLevelRoute == topLevelBackStack.topLevelKey
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            topLevelBackStack.addTopLevel(topLevelRoute)
                        },
                        icon = {
                            Icon(
                                imageVector = topLevelRoute.icon,
                                contentDescription = topLevelRoute.label
                            )
                        },
                        label = { Text(topLevelRoute.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        DataErrorBanner(AppGraph.container.dataErrors)
        NavDisplay(
            backStack = topLevelBackStack.backStack,
            onBack = { topLevelBackStack.removeLast() },
            entryProvider = entryProvider {
                entry<ChoreRoute> {
                    ChoreScreen()
                }
                entry<ChoreMakerRoute> {
                    ChoreMakerScreen()
                }
                entry<ShoppingRoute> {
                    ShoppingScreen()
                }
                entry<SettingsRoute> {
                    SettingsScreen()
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        }
    }
}

class TopLevelBackStack<T : Any>(startKey: T) {
    private var topLevelStacks: LinkedHashMap<T, SnapshotStateList<T>> = linkedMapOf(
        startKey to mutableStateListOf(startKey)
    )

    var topLevelKey by mutableStateOf(startKey)
        private set

    val backStack = mutableStateListOf(startKey)

    private fun updateBackStack() =
        backStack.apply {
            clear()
            addAll(topLevelStacks.flatMap { it.value })
        }

    fun addTopLevel(key: T) {
        if (topLevelStacks[key] == null) {
            topLevelStacks[key] = mutableStateListOf(key)
        } else {
            topLevelStacks.apply {
                remove(key)?.let {
                    put(key, it)
                }
            }
        }
        topLevelKey = key
        updateBackStack()
    }

    fun add(key: T) {
        topLevelStacks[topLevelKey]?.add(key)
        updateBackStack()
    }

    fun removeLast() {
        val removedKey = topLevelStacks[topLevelKey]?.removeLastOrNull()
        topLevelStacks.remove(removedKey)
        if (topLevelStacks.isNotEmpty()) {
            topLevelKey = topLevelStacks.keys.last()
        }
        updateBackStack()
    }
}
