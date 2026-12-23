package com.thelaststudioonearth.sweephearts

import com.thelaststudioonearth.sweephearts.reminders.ReminderNotifications
import com.thelaststudioonearth.sweephearts.data.reminders.RemindersRepository
import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Task
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.thelaststudioonearth.sweephearts.ui.reminders.RemindersScreen
import com.thelaststudioonearth.sweephearts.ui.kids.ParentWalletsViewModel
import com.thelaststudioonearth.sweephearts.ui.chores.ChoresViewModel
import com.thelaststudioonearth.sweephearts.ui.PullToRefreshArea
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepCalendar
import com.thelaststudioonearth.sweephearts.data.connection.ConnectionStatus
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.household.Household
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.data.household.resolveCurrentHousehold
import com.thelaststudioonearth.sweephearts.data.maintenance.DailyCleanup
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.ui.AppBottomBar
import com.thelaststudioonearth.sweephearts.ui.BottomBarTab
import com.thelaststudioonearth.sweephearts.ui.CantConnectScreen
import com.thelaststudioonearth.sweephearts.ui.CenterMenuItem
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreDetailsScreen
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerScreen
import com.thelaststudioonearth.sweephearts.ui.chores.ChoresScreen
import com.thelaststudioonearth.sweephearts.ui.cleansweep.CleanSweepScreen
import com.thelaststudioonearth.sweephearts.ui.settings.CleanSweepLink
import com.thelaststudioonearth.sweephearts.ui.DataErrorBanner
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdScreen
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewModel
import com.thelaststudioonearth.sweephearts.ui.household.JoinHouseholdScreen
import com.thelaststudioonearth.sweephearts.ui.household.NewHouseholdScreen
import com.thelaststudioonearth.sweephearts.ui.household.StartOrJoinScreen
import com.thelaststudioonearth.sweephearts.ui.kids.KidMessagesScreen
import com.thelaststudioonearth.sweephearts.ui.kids.ParentMessagesViewModel
import com.thelaststudioonearth.sweephearts.ui.kids.ParentWalletsScreen
import com.thelaststudioonearth.sweephearts.ui.kids.ParentMessagesScreen
import com.thelaststudioonearth.sweephearts.ui.kids.KidViewModel
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Insights
import com.thelaststudioonearth.sweephearts.ui.kids.KidToDoScreen
import com.thelaststudioonearth.sweephearts.ui.kids.KidWalletScreen
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.OfflineBanner
import com.thelaststudioonearth.sweephearts.ui.onboarding.LoadingScreen
import com.thelaststudioonearth.sweephearts.ui.onboarding.NameScreen
import com.thelaststudioonearth.sweephearts.ui.onboarding.SessionState
import com.thelaststudioonearth.sweephearts.ui.onboarding.SessionViewModel
import com.thelaststudioonearth.sweephearts.ui.onboarding.SignInScreen
import com.thelaststudioonearth.sweephearts.ui.settings.SettingsScreen
import com.thelaststudioonearth.sweephearts.ui.shopping.ShoppingScreen
import androidx.compose.foundation.layout.safeDrawingPadding
import com.thelaststudioonearth.sweephearts.ui.shopping.ShoppingViewModel
import com.thelaststudioonearth.sweephearts.ui.theme.SweepHeartsTheme
import com.thelaststudioonearth.sweephearts.ui.history.HistoryScreen
import com.thelaststudioonearth.sweephearts.ui.vacations.VacationSetupScreen
import com.thelaststudioonearth.sweephearts.ui.vacations.VacationsScreen
import kotlinx.serialization.Serializable
import java.time.LocalDate
import com.thelaststudioonearth.sweephearts.ui.tour.TourTargets
import com.thelaststudioonearth.sweephearts.ui.tour.LocalTourTargets
import com.thelaststudioonearth.sweephearts.ui.tour.TourOverlay
import com.thelaststudioonearth.sweephearts.ui.tour.parentTour
import com.thelaststudioonearth.sweephearts.ui.tour.kidTour
import com.thelaststudioonearth.sweephearts.ui.tour.PARENT_TOUR_SEEN_KEY
import com.thelaststudioonearth.sweephearts.ui.tour.KID_TOUR_SEEN_KEY
import com.thelaststudioonearth.sweephearts.ui.tour.KID_SETTINGS_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.tourTarget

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
data object HistoryRoute : TopLevelRoute {
    override val icon = Icons.Rounded.Insights
    override val label = "History"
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
data object ChoreMakerRoute

@Serializable
data object RemindersRoute

@Serializable
data class ChoreDetailsRoute(val choreId: String)

@Serializable
data object NewHouseholdRoute

@Serializable
data object JoinHouseholdRoute

@Serializable
data object VacationsRoute

/** Setting up a new vacation, or editing the one with [vacationId]. */
@Serializable
data class VacationSetupRoute(val vacationId: String? = null)

@Serializable
data class CleanSweepRoute(val year: Int)

@Serializable
data object KidToDoRoute

@Serializable
data object KidWalletRoute

@Serializable
data object KidMessagesRoute

@Serializable
data object ParentMessagesRoute

@Serializable
data object ParentWalletsRoute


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

const val CHORES_REFRESH_TAG = "choresRefresh"
const val SHOPPING_REFRESH_TAG = "shoppingRefresh"

/**
 * Asks to allow notifications when the person has a reminder on but this phone won't show it, such as
 * a kid whose reminders a parent set up. Android stops offering the prompt after it's declined twice,
 * so asking only when a reminder is waiting keeps those chances for when they matter.
 */
@Composable
private fun AskForReminderNotificationsIfNeeded(viewer: HouseholdViewer) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(viewer.uid, viewer.householdIds) {
        if (ReminderNotifications.canPost(context)) return@LaunchedEffect
        val hasReminderOn = runCatching { RemindersRepository().remindersFor(viewer.uid, viewer.householdIds).any { it.enabled } }.getOrDefault(false)
        if (hasReminderOn) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** A kid's page with pull to refresh; the kid's pages share one set of listeners. */
@Composable
private fun KidRefreshArea(kidViewModel: KidViewModel, content: @Composable () -> Unit) {
    val refreshing by kidViewModel.isRefreshing.collectAsStateWithLifecycle()
    PullToRefreshArea(refreshing, kidViewModel::refresh, Modifier.fillMaxSize()) { content() }
}

/** Shows sign-in, then the name step, then the app, depending on where the person is. */
@Composable
private fun AppRoot(sessionViewModel: SessionViewModel = viewModel()) {
    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    // This phone's reminder alarms follow whoever is signed in, and clear when nobody is.
    val signedInUid = (session as? SessionState.Ready)?.uid
    LaunchedEffect(signedInUid, session is SessionState.SignedOut) { AppGraph.container.reminderScheduler.sync() }
    val connectionMonitor = AppGraph.container.connection
    val connection by connectionMonitor.status.collectAsStateWithLifecycle(initialValue = ConnectionStatus.Connecting)
    val dataErrors = AppGraph.container.dataErrors
    when (val state = session) {
        SessionState.Loading ->
            if (connection == ConnectionStatus.Offline) CantConnectScreen(onRetry = connectionMonitor::retry) else LoadingScreen(dataErrors)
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
                MainTabs(viewer, currentHouseholdId, dataErrors, isOnline = connection != ConnectionStatus.Offline)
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

/**
 * The signed-in app for the current household: the parents' tabs, or the kid's simpler ones. It waits
 * for the household to load, so a kid never sees the parents' tabs first.
 */
@Composable
private fun MainTabs(viewer: HouseholdViewer, currentHouseholdId: String, dataErrors: DataErrors, isOnline: Boolean) {
    AskForReminderNotificationsIfNeeded(viewer)
    val householdViewModel: HouseholdViewModel = viewModel()
    LaunchedEffect(viewer.householdIds) { householdViewModel.showHouseholds(viewer.householdIds) }
    val households by householdViewModel.households.collectAsStateWithLifecycle()
    val goneHouseholdIds by householdViewModel.goneHouseholdIds.collectAsStateWithLifecycle()
    // A household can be deleted by someone else, such as the last parent leaving while kids remain.
    // Only this person can edit their own list, so their app takes it off.
    LaunchedEffect(goneHouseholdIds) { goneHouseholdIds.forEach { householdViewModel.forget(it, viewer) } }

    // The current household can briefly be one that isn't loaded, such as while a join is written
    // and then refused, so the last known role keeps the same tabs, and their place, until it settles.
    var lastKnownRole by remember { mutableStateOf<MemberRole?>(null) }
    val role = households.find { it.id == currentHouseholdId }?.roleOf(viewer.uid) ?: lastKnownRole
    SideEffect { if (role != null) lastKnownRole = role }
    when (role) {
        null -> LoadingScreen(dataErrors)
        MemberRole.Kid -> KidTabs(viewer, currentHouseholdId, households, householdViewModel, dataErrors, isOnline)
        MemberRole.Parent -> ParentTabs(viewer, currentHouseholdId, households, householdViewModel, dataErrors, isOnline)
    }
}

@Composable
private fun ParentTabs(
    viewer: HouseholdViewer,
    currentHouseholdId: String,
    households: List<Household>,
    householdViewModel: HouseholdViewModel,
    dataErrors: DataErrors,
    isOnline: Boolean,
) {
    val topLevelBackStack = remember { TopLevelBackStack<Any>(ChoreRoute) }
    // Expired history and deleted chores are removed by the app itself, at most once a day.
    LaunchedEffect(currentHouseholdId) { DailyCleanup().runIfDue(currentHouseholdId) }
    val hasKids = households.find { it.id == currentHouseholdId }?.hasKids == true
    val parentMessages: ParentMessagesViewModel = viewModel()
    LaunchedEffect(currentHouseholdId) { parentMessages.show(currentHouseholdId) }
    val reviewsWaiting by parentMessages.hasWaiting.collectAsStateWithLifecycle()
    fun tab(route: TopLevelRoute) =
        BottomBarTab(route.label, route.icon, selected = topLevelBackStack.topLevelKey == route) { topLevelBackStack.addTopLevel(route) }

    // While you're the one shopping, shopping mode takes the whole screen, tabs and all. The tabs'
    // places are kept, so finishing the trip returns to them as they were.
    val shopping: ShoppingViewModel = viewModel()
    LaunchedEffect(currentHouseholdId) { shopping.show(currentHouseholdId) }
    val trip by shopping.trip.collectAsStateWithLifecycle()
    if (trip?.byUid == viewer.uid) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (!isOnline) OfflineBanner()
            DataErrorBanner(AppGraph.container.dataErrors)
            CompositionLocalProvider(LocalCanWrite provides isOnline) {
                ShoppingScreen(viewer, currentHouseholdId, shopping)
            }
        }
        return
    }

    // The welcome tour shows once per person on this phone, and Settings can replay it.
    val tourTargets = remember { TourTargets() }
    val phonePreferences = AppGraph.container.phonePreferences
    var touring by rememberSaveable(viewer.uid) {
        mutableStateOf(AppGraph.container.showsWelcomeTour && phonePreferences.get(viewer.uid, PARENT_TOUR_SEEN_KEY) == null)
    }
    fun showTour() {
        topLevelBackStack.addTopLevel(ChoreRoute)
        touring = true
    }
    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // With kids in the household, a Kids tab sits after Chores and opens their pages.
            AppBottomBar(
                leftTabs = listOf(tab(ChoreRoute)),
                rightTabs = listOf(tab(HistoryRoute), tab(ShoppingRoute), tab(SettingsRoute)),
                center = if (hasKids) {
                    val onKidsPage = topLevelBackStack.topLevelKey == ParentMessagesRoute || topLevelBackStack.topLevelKey == ParentWalletsRoute
                    BottomBarTab("Kids", Icons.Rounded.Face, selected = onKidsPage, showsDot = reviewsWaiting) {}
                } else {
                    null
                },
                centerMenu = listOf(
                    CenterMenuItem("Messages", Icons.Rounded.Mail, showsDot = reviewsWaiting) { topLevelBackStack.addTopLevel(ParentMessagesRoute) },
                    CenterMenuItem("Wallets", Icons.Rounded.AccountBalanceWallet) { topLevelBackStack.addTopLevel(ParentWalletsRoute) },
                ),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        if (!isOnline) OfflineBanner()
        DataErrorBanner(AppGraph.container.dataErrors)
        HouseholdSwitcherBar(
            households = households,
            currentHouseholdId = currentHouseholdId,
            enabled = isOnline,
            onSwitch = { householdViewModel.switchTo(it, viewer) },
        )
        CompositionLocalProvider(LocalCanWrite provides isOnline) {
        Box(Modifier.weight(1f)) {
        NavDisplay(
            backStack = topLevelBackStack.backStack,
            onBack = { topLevelBackStack.removeLast() },
            entryProvider = entryProvider {
                entry<ChoreRoute> {
                    val choresViewModel: ChoresViewModel = viewModel()
                    val refreshing by choresViewModel.isRefreshing.collectAsStateWithLifecycle()
                    PullToRefreshArea(refreshing, choresViewModel::refresh, Modifier.fillMaxSize().testTag(CHORES_REFRESH_TAG)) {
                        ChoresScreen(viewer, currentHouseholdId, onOpenCleanSweep = { year -> topLevelBackStack.add(CleanSweepRoute(year)) }, viewModel = choresViewModel)
                    }
                }
                entry<RemindersRoute> {
                    RemindersScreen(viewer, currentHouseholdId)
                }
                entry<ChoreMakerRoute> {
                    ChoreMakerScreen(viewer, currentHouseholdId, onOpenChore = { topLevelBackStack.add(ChoreDetailsRoute(it)) })
                }
                entry<HistoryRoute> {
                    HistoryScreen(viewer, currentHouseholdId)
                }
                entry<ShoppingRoute> {
                    val refreshing by shopping.isRefreshing.collectAsStateWithLifecycle()
                    PullToRefreshArea(refreshing, shopping::refresh, Modifier.fillMaxSize().testTag(SHOPPING_REFRESH_TAG)) {
                        ShoppingScreen(viewer, currentHouseholdId, shopping)
                    }
                }
                entry<SettingsRoute> {
                    val sessionViewModel: SessionViewModel = viewModel()
                    val account by sessionViewModel.account.collectAsStateWithLifecycle()
                    val activity = LocalActivity.current
                    val today = LocalDate.now(LocalAppClock.current)
                    SettingsScreen(
                        viewer = viewer,
                        householdName = households.find { it.id == currentHouseholdId }?.name.orEmpty(),
                        onOpenHousehold = { topLevelBackStack.add(HouseholdRoute) },
                        onOpenChoreMaker = { topLevelBackStack.add(ChoreMakerRoute) },
                        onOpenReminders = { topLevelBackStack.add(RemindersRoute) },
                        onShowTour = ::showTour,
                        onOpenVacations = { topLevelBackStack.add(VacationsRoute) },
                        cleanSweeps = CleanSweepCalendar.openableYears(today).map { year ->
                            CleanSweepLink(year, if (CleanSweepCalendar.isSoFar(year, today)) "$year so far" else year.toString())
                        },
                        onOpenCleanSweep = { year -> topLevelBackStack.add(CleanSweepRoute(year)) },
                        onSignOut = { activity?.let(sessionViewModel::signOut) },
                        onDeleteAccount = { activity?.let(sessionViewModel::deleteAccount) },
                        isDeletingAccount = account.isDeleting,
                        accountErrorMessage = account.errorMessage,
                    )
                }
                entry<ParentMessagesRoute> {
                    val refreshing by parentMessages.isRefreshing.collectAsStateWithLifecycle()
                    PullToRefreshArea(refreshing, parentMessages::refresh, Modifier.fillMaxSize()) {
                        ParentMessagesScreen(viewer, currentHouseholdId, parentMessages)
                    }
                }
                entry<ParentWalletsRoute> {
                    val kids = households.find { it.id == currentHouseholdId }?.members.orEmpty().filter { it.role == MemberRole.Kid }
                    val walletsViewModel: ParentWalletsViewModel = viewModel()
                    val refreshing by walletsViewModel.isRefreshing.collectAsStateWithLifecycle()
                    PullToRefreshArea(refreshing, walletsViewModel::refresh, Modifier.fillMaxSize()) {
                        ParentWalletsScreen(viewer, currentHouseholdId, kids, walletsViewModel)
                    }
                }
                entry<ChoreDetailsRoute> { route ->
                    ChoreDetailsScreen(viewer, currentHouseholdId, route.choreId, onClose = topLevelBackStack::removeLast)
                }
                entry<CleanSweepRoute> { route ->
                    CleanSweepScreen(currentHouseholdId, route.year)
                }
                entry<VacationsRoute> {
                    VacationsScreen(
                        currentHouseholdId,
                        onNew = { topLevelBackStack.add(VacationSetupRoute()) },
                        onEdit = { vacation -> topLevelBackStack.add(VacationSetupRoute(vacation.id)) },
                    )
                }
                entry<VacationSetupRoute> { route ->
                    VacationSetupScreen(viewer, currentHouseholdId, route.vacationId, onDone = topLevelBackStack::removeLast)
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
    }
    if (touring) {
        TourOverlay(
            steps = parentTour(
                hasKids = hasKids,
                showChores = { topLevelBackStack.addTopLevel(ChoreRoute) },
                showHistory = { topLevelBackStack.addTopLevel(HistoryRoute) },
                showShopping = { topLevelBackStack.addTopLevel(ShoppingRoute) },
                showSettings = { topLevelBackStack.addTopLevel(SettingsRoute) },
            ),
            onFinish = {
                phonePreferences.set(viewer.uid, PARENT_TOUR_SEEN_KEY, "seen")
                touring = false
                topLevelBackStack.addTopLevel(ChoreRoute)
            },
        )
    }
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
        viewerUid = viewer.uid,
        otherHouseholds = households.filter { it.id != currentHouseholdId },
        state = ui,
        dataErrors = dataErrors,
        onAddMember = { role -> householdViewModel.createInvite(currentHouseholdId, viewer, role) },
        onDismissInvite = householdViewModel::dismissInvite,
        onNewInvite = { role -> householdViewModel.createInvite(currentHouseholdId, viewer, role) },
        onJoin = { householdViewModel.clearMessages(); onNavigate(JoinHouseholdRoute) },
        onStartNew = { householdViewModel.clearMessages(); onNavigate(NewHouseholdRoute) },
        onSwitch = { householdViewModel.switchTo(it, viewer) },
        onRename = { name -> householdViewModel.rename(currentHouseholdId, name) {} },
        onLeave = { householdViewModel.leave(currentHouseholdId, viewer, onLeft = onBack) },
        onTestConnection = { householdViewModel.testConnection(currentHouseholdId, viewer) },
    )
}

/**
 * A kid's app (docs/features/kids-mode.md): To do and Wallet, the round Messages button between them,
 * and Settings behind a gear in the top bar.
 */
@Composable
private fun KidTabs(
    viewer: HouseholdViewer,
    currentHouseholdId: String,
    households: List<Household>,
    householdViewModel: HouseholdViewModel,
    dataErrors: DataErrors,
    isOnline: Boolean,
) {
    val backStack = remember { TopLevelBackStack<Any>(KidToDoRoute) }
    val kidViewModel: KidViewModel = viewModel()
    LaunchedEffect(currentHouseholdId, viewer.uid) { kidViewModel.show(currentHouseholdId, viewer.asMember) }
    val unseenMessages by kidViewModel.hasUnseenMessages.collectAsStateWithLifecycle()
    fun tab(label: String, icon: ImageVector, route: Any, showsDot: Boolean = false) =
        BottomBarTab(label, icon, selected = backStack.topLevelKey == route, showsDot = showsDot) { backStack.addTopLevel(route) }

    // The welcome tour shows once per person on this phone, and Settings can replay it.
    val tourTargets = remember { TourTargets() }
    val phonePreferences = AppGraph.container.phonePreferences
    var touring by rememberSaveable(viewer.uid) {
        mutableStateOf(AppGraph.container.showsWelcomeTour && phonePreferences.get(viewer.uid, KID_TOUR_SEEN_KEY) == null)
    }
    fun showTour() {
        backStack.addTopLevel(KidToDoRoute)
        touring = true
    }
    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            AppBottomBar(
                leftTabs = listOf(tab("To do", Icons.Rounded.Checklist, KidToDoRoute)),
                rightTabs = listOf(tab("Wallet", Icons.Rounded.AccountBalanceWallet, KidWalletRoute)),
                center = tab("Messages", Icons.Rounded.Mail, KidMessagesRoute, showsDot = unseenMessages),
            )
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            if (!isOnline) OfflineBanner()
            DataErrorBanner(AppGraph.container.dataErrors)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    HouseholdSwitcherBar(households, currentHouseholdId, enabled = isOnline, onSwitch = { householdViewModel.switchTo(it, viewer) })
                }
                IconButton(onClick = { backStack.add(SettingsRoute) }, modifier = Modifier.tourTarget(KID_SETTINGS_TARGET).testTag(KID_SETTINGS_TAG)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                }
            }
            CompositionLocalProvider(LocalCanWrite provides isOnline) {
                NavDisplay(
                    backStack = backStack.backStack,
                    onBack = { backStack.removeLast() },
                    entryProvider = entryProvider {
                        entry<KidToDoRoute> { KidRefreshArea(kidViewModel) { KidToDoScreen(viewer, currentHouseholdId, kidViewModel) } }
                        entry<KidWalletRoute> { KidRefreshArea(kidViewModel) { KidWalletScreen(viewer, currentHouseholdId, kidViewModel) } }
                        entry<KidMessagesRoute> { KidRefreshArea(kidViewModel) { KidMessagesScreen(viewer, currentHouseholdId, kidViewModel) } }
                        entry<RemindersRoute> { RemindersScreen(viewer, currentHouseholdId) }
                        entry<SettingsRoute> {
                            val sessionViewModel: SessionViewModel = viewModel()
                            val account by sessionViewModel.account.collectAsStateWithLifecycle()
                            val householdUi by householdViewModel.ui.collectAsStateWithLifecycle()
                            val activity = LocalActivity.current
                            SettingsScreen(
                                viewer = viewer,
                                householdName = households.find { it.id == currentHouseholdId }?.name.orEmpty(),
                                onOpenHousehold = null,
                                onOpenReminders = { backStack.add(RemindersRoute) },
                                onShowTour = ::showTour,
                                onLeaveHousehold = { householdViewModel.leave(currentHouseholdId, viewer) {} },
                                onSignOut = { activity?.let(sessionViewModel::signOut) },
                                onDeleteAccount = { activity?.let(sessionViewModel::deleteAccount) },
                                isDeletingAccount = account.isDeleting,
                                accountErrorMessage = account.errorMessage ?: householdUi.errorMessage,
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    if (touring) {
        TourOverlay(
            steps = kidTour(
                showToDo = { backStack.addTopLevel(KidToDoRoute) },
                showMessages = { backStack.addTopLevel(KidMessagesRoute) },
                showWallet = { backStack.addTopLevel(KidWalletRoute) },
            ),
            onFinish = {
                phonePreferences.set(viewer.uid, KID_TOUR_SEEN_KEY, "seen")
                touring = false
                backStack.addTopLevel(KidToDoRoute)
            },
        )
    }
    }
    }
}

const val KID_SETTINGS_TAG = "kidSettings"

/** The current household's name, which opens a menu to switch to another household. */
@Composable
private fun HouseholdSwitcherBar(households: List<Household>, currentHouseholdId: String, enabled: Boolean, onSwitch: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val currentName = households.find { it.id == currentHouseholdId }?.name.orEmpty()
    val others = households.filter { it.id != currentHouseholdId }
    Box {
        TextButton(
            onClick = { expanded = true },
            enabled = enabled && others.isNotEmpty(),
            modifier = Modifier.padding(horizontal = 8.dp).testTag(HOUSEHOLD_SWITCHER_TAG),
        ) {
            Text(currentName, style = MaterialTheme.typography.titleMedium)
            if (others.isNotEmpty()) Icon(Icons.Default.ArrowDropDown, contentDescription = "Switch household")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            others.forEach { household ->
                DropdownMenuItem(text = { Text(household.name) }, onClick = { expanded = false; onSwitch(household.id) })
            }
        }
    }
}

const val HOUSEHOLD_SWITCHER_TAG = "householdSwitcher"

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

    /**
     * Shows the tab [key] where it was left. Choosing the tab that is already showing goes back to
     * its first page instead, the way most apps treat a second tap on a tab.
     */
    fun addTopLevel(key: T) {
        val stack = topLevelStacks[key]
        if (key == topLevelKey && stack != null) {
            while (stack.size > 1) stack.removeAt(stack.lastIndex)
        } else if (stack == null) {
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
