package com.thelaststudioonearth.sweephearts.ui.household

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.household.Household
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.household.Invite
import com.thelaststudioonearth.sweephearts.data.household.InviteCode
import com.thelaststudioonearth.sweephearts.data.household.JoinResult
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.user.DisplayName
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Who is using the household screens: their ID, name, and the households they belong to. */
data class HouseholdViewer(
    val uid: String,
    val name: String,
    val householdIds: List<String>,
    val currentHouseholdId: String?,
) {
    val asMember get() = HouseholdMember(uid, name)
}

data class HouseholdUiState(
    val isWorking: Boolean = false,
    val errorMessage: String? = null,
    val invite: Invite? = null,
    val connectionResult: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HouseholdViewModel(
    private val repository: HouseholdRepository = HouseholdRepository(),
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val shownHouseholdIds = MutableStateFlow<List<String>>(emptyList())

    // Each listed household as the server has it, null for one that no longer exists or that the
    // viewer can no longer see. One set of listeners feeds both views below.
    private val listed: StateFlow<List<Pair<String, Household?>>?> = shownHouseholdIds
        .flatMapLatest { ids ->
            if (ids.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(ids.map { id -> repository.household(id).map { id to it } }) { it.toList() }
            }
        }
        .reportFailures("load your households", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Every household the viewer belongs to, in the order of their list, once each has loaded. */
    val households: StateFlow<List<Household>> = listed
        .map { pairs -> pairs.orEmpty().mapNotNull { it.second } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Households still on the viewer's list that are gone, such as one the last parent deleted. */
    val goneHouseholdIds: StateFlow<List<String>> = listed
        .map { pairs -> pairs.orEmpty().filter { it.second == null }.map { it.first } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val progress = MutableStateFlow(HouseholdUiState())
    val ui: StateFlow<HouseholdUiState> = progress.asStateFlow()

    fun showHouseholds(ids: List<String>) {
        shownHouseholdIds.value = ids
    }

    fun household(householdId: String): Flow<Household?> = repository.household(householdId)

    fun clearMessages() = progress.update { it.copy(errorMessage = null, connectionResult = null) }

    fun create(name: String, viewer: HouseholdViewer, onCreated: () -> Unit) {
        val validName = validName(name) ?: return
        run("start the household") {
            repository.create(validName, viewer.asMember)
            onCreated()
        }
    }

    fun createInvite(householdId: String, viewer: HouseholdViewer, role: MemberRole = MemberRole.Parent) {
        progress.update { it.copy(invite = null) }
        run("create an invite") {
            val invite = repository.createInvite(householdId, viewer.uid, role)
            progress.update { it.copy(invite = invite) }
        }
    }

    fun dismissInvite() = progress.update { it.copy(invite = null) }

    fun join(codeInput: String, viewer: HouseholdViewer, onJoined: () -> Unit) {
        val code = InviteCode.normalize(codeInput)
        if (code == null) {
            progress.update { it.copy(errorMessage = EXPIRED_OR_UNKNOWN) }
            return
        }
        run("join the household") {
            when (repository.join(code, viewer.asMember, viewer.householdIds)) {
                is JoinResult.Joined, is JoinResult.AlreadyMember -> onJoined()
                JoinResult.ExpiredOrUnknown -> progress.update { it.copy(errorMessage = EXPIRED_OR_UNKNOWN) }
            }
        }
    }

    fun switchTo(householdId: String, viewer: HouseholdViewer) = run("switch households") {
        repository.switchTo(viewer.uid, householdId)
    }

    fun rename(householdId: String, name: String, onRenamed: () -> Unit) {
        val validName = validName(name) ?: return
        run("rename the household") {
            repository.rename(householdId, validName)
            onRenamed()
        }
    }

    fun leave(householdId: String, viewer: HouseholdViewer, onLeft: () -> Unit) = run("leave the household") {
        repository.leave(viewer.uid, householdId, viewer.currentHouseholdId, viewer.householdIds)
        onLeft()
    }

    /** Takes a household that's gone off the viewer's list. Quiet unless it fails, since nothing else is shown. */
    fun forget(householdId: String, viewer: HouseholdViewer) {
        viewModelScope.launch {
            try {
                repository.forget(viewer.uid, householdId, viewer.currentHouseholdId, viewer.householdIds)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                dataErrors.report("update your households", error)
            }
        }
    }

    fun testConnection(householdId: String, viewer: HouseholdViewer) {
        progress.update { it.copy(connectionResult = null) }
        run("test the connection") {
            val elapsed = repository.testConnection(householdId, viewer.uid)
            progress.update { it.copy(connectionResult = "Connected. Saved and read back in ${elapsed.inWholeMilliseconds} ms.") }
        }
    }

    private fun validName(input: String): String? = when (val validation = DisplayName.validate(input)) {
        is DisplayName.Validation.Valid -> validation.name
        DisplayName.Validation.Empty -> null.also { progress.update { it.copy(errorMessage = "Enter a name for the household.") } }
        DisplayName.Validation.TooLong ->
            null.also { progress.update { it.copy(errorMessage = "Use ${DisplayName.MAX_LENGTH} characters or fewer.") } }
    }

    // Runs one household operation, showing it as in progress and turning a failure into a message
    // the person sees, since every one of these needs the server.
    private fun run(action: String, block: suspend () -> Unit) {
        if (progress.value.isWorking) return
        progress.update { it.copy(isWorking = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't $action", error)
                progress.update { it.copy(errorMessage = "Couldn't $action. Check your connection and try again.") }
            } finally {
                progress.update { it.copy(isWorking = false) }
            }
        }
    }

    companion object {
        const val EXPIRED_OR_UNKNOWN = "This code has expired or doesn't exist. Ask for a new one."
        private const val TAG = "SweepHearts"
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
