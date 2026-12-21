package com.thelaststudioonearth.sweephearts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.household.resolveCurrentHousehold
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.ui.DataErrorBanner
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.chore.ChoreMakerScreen
import com.thelaststudioonearth.sweephearts.ui.chore.ChoreScreen
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdScreen
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewModel
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import com.thelaststudioonearth.sweephearts.ui.household.JoinHouseholdScreen
import com.thelaststudioonearth.sweephearts.ui.household.NewHouseholdScreen
import com.thelaststudioonearth.sweephearts.ui.household.StartOrJoinScreen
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

@Serializable
data object HouseholdRoute

@Serializable
data object NewHouseholdRoute

@Serializable
data object JoinHouseholdRoute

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
        is SessionState.Ready -> {
            val viewer = HouseholdViewer(
                uid = state.uid,
                name = state.profile.name.orEmpty(),
                householdIds = state.profile.householdIds,
                currentHouseholdId = state.profile.currentHouseholdId,
            )
            val currentHouseholdId = resolveCurrentHousehold(viewer.currentHouseholdId, viewer.householdIds)
            if (currentHouseholdId == null) {
                NoHouseholdFlow(viewer, dataErrors)
            } else {
                // Save the fallback when the stored choice no longer applies, so every phone agrees.
                LaunchedEffect(currentHouseholdId, viewer.currentHouseholdId) {
                    if (currentHouseholdId != viewer.currentHouseholdId) {
                        runCatching { HouseholdRepository().switchTo(viewer.uid, currentHouseholdId) }
                            .onFailure { dataErrors.report("save your current household", it) }
                    }
                }
                MainTabs(viewer, currentHouseholdId, dataErrors)
            }
        }
    }
}

private enum class NoHouseholdStep { Choose, Start, Join }

/** For someone signed in who belongs to no household: start one or join one. */
@Composable
private fun NoHouseholdFlow(viewer: HouseholdViewer, dataErrors: DataErrors, householdViewModel: HouseholdViewModel = viewModel()) {
    var step by rememberSaveable { mutableStateOf(NoHouseholdStep.Choose) }
    val ui by householdViewModel.ui.collectAsStateWithLifecycle()
    val backToChoose = { householdViewModel.clearMessages(); step = NoHouseholdStep.Choose }
    BackHandler(enabled = step != NoHouseholdStep.Choose, onBack = backToChoose)
    when (step) {
        NoHouseholdStep.Choose -> StartOrJoinScreen(
            dataErrors,
            onStart = { householdViewModel.clearMessages(); step = NoHouseholdStep.Start },
            onJoin = { householdViewModel.clearMessages(); step = NoHouseholdStep.Join },
        )
        NoHouseholdStep.Start -> NewHouseholdScreen(
            ui, dataErrors, onCreate = { name -> householdViewModel.create(name, viewer) {} }, onBack = backToChoose,
        )
        NoHouseholdStep.Join -> JoinHouseholdScreen(
            ui, dataErrors, onJoin = { code -> householdViewModel.join(code, viewer) {} }, onBack = backToChoose,
        )
    }
}

@Composable
private fun MainTabs(viewer: HouseholdViewer, currentHouseholdId: String, dataErrors: DataErrors) {
    val topLevelBackStack = remember { TopLevelBackStack<Any>(ChoreRoute) }
    // The older screens' repositories follow this to know which household's data to use.
    SideEffect { AppGraph.container.currentHousehold.value = currentHouseholdId }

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
                    val sessionViewModel: SessionViewModel = viewModel()
                    val account by sessionViewModel.account.collectAsStateWithLifecycle()
                    val activity = LocalActivity.current
                    SettingsScreen(
                        onOpenHousehold = { topLevelBackStack.add(HouseholdRoute) },
                        onSignOut = { activity?.let(sessionViewModel::signOut) },
                        onDeleteAccount = { activity?.let(sessionViewModel::deleteAccount) },
                        isDeletingAccount = account.isDeleting,
                        accountErrorMessage = account.errorMessage,
                    )
                }
                entry<HouseholdRoute> {
                    HouseholdPage(viewer, currentHouseholdId, dataErrors, onNavigate = topLevelBackStack::add, onBack = topLevelBackStack::removeLast)
                }
                entry<NewHouseholdRoute> {
                    val householdViewModel: HouseholdViewModel = viewModel()
                    val ui by householdViewModel.ui.collectAsStateWithLifecycle()
                    NewHouseholdScreen(
                        ui, dataErrors,
                        onCreate = { name -> householdViewModel.create(name, viewer) { topLevelBackStack.removeLast() } },
                        onBack = topLevelBackStack::removeLast,
                    )
                }
                entry<JoinHouseholdRoute> {
                    val householdViewModel: HouseholdViewModel = viewModel()
                    val ui by householdViewModel.ui.collectAsStateWithLifecycle()
                    JoinHouseholdScreen(
                        ui, dataErrors,
                        onJoin = { code -> householdViewModel.join(code, viewer) { topLevelBackStack.removeLast() } },
                        onBack = topLevelBackStack::removeLast,
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        }
    }
}

@Composable
private fun HouseholdPage(
    viewer: HouseholdViewer,
    currentHouseholdId: String,
    dataErrors: DataErrors,
    onNavigate: (Any) -> Unit,
    onBack: () -> Unit,
    householdViewModel: HouseholdViewModel = viewModel(),
) {
    LaunchedEffect(viewer.householdIds) { householdViewModel.showHouseholds(viewer.householdIds) }
    val households by householdViewModel.households.collectAsStateWithLifecycle()
    val ui by householdViewModel.ui.collectAsStateWithLifecycle()
    HouseholdScreen(
        household = households.find { it.id == currentHouseholdId },
        otherHouseholds = households.filter { it.id != currentHouseholdId },
        state = ui,
        dataErrors = dataErrors,
        onAddMember = { householdViewModel.createInvite(currentHouseholdId, viewer) },
        onDismissInvite = householdViewModel::dismissInvite,
        onNewInvite = { householdViewModel.createInvite(currentHouseholdId, viewer) },
        onJoin = { householdViewModel.clearMessages(); onNavigate(JoinHouseholdRoute) },
        onStartNew = { householdViewModel.clearMessages(); onNavigate(NewHouseholdRoute) },
        onSwitch = { householdViewModel.switchTo(it, viewer) },
        onRename = { name -> householdViewModel.rename(currentHouseholdId, name) {} },
        onLeave = { householdViewModel.leave(currentHouseholdId, viewer, onLeft = onBack) },
        onTestConnection = { householdViewModel.testConnection(currentHouseholdId, viewer) },
    )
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
