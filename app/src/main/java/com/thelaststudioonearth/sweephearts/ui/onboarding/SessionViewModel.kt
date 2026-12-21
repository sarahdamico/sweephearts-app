package com.thelaststudioonearth.sweephearts.ui.onboarding

import android.app.Activity
import android.util.Log
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.thelaststudioonearth.sweephearts.auth.SignInProvider
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.user.AccountRepository
import com.thelaststudioonearth.sweephearts.data.user.DisplayName
import com.thelaststudioonearth.sweephearts.data.user.UserProfile
import com.thelaststudioonearth.sweephearts.data.user.UserRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Where the person is in getting into the app. */
sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class NeedsName(val suggestedName: String) : SessionState
    data class Ready(val uid: String, val profile: UserProfile) : SessionState
}

class SessionViewModel(
    private val auth: FirebaseAuth = AppGraph.container.auth,
    private val signInProvider: SignInProvider = AppGraph.container.signInProvider,
    private val userRepository: UserRepository = UserRepository(),
    private val accountRepository: AccountRepository = AccountRepository(),
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    // Signing in again as the same person, as account deletion does, reports a new sign-in. Only a
    // different person restarts the session, so the screen they were on stays put.
    private val signedInUser: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChangedBy { it?.uid }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<SessionState> = signedInUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(SessionState.SignedOut)
            } else {
                userRepository.profile(user.uid)
                    .map { profile -> sessionFor(user, profile) }
                    .onStart { emit(SessionState.Loading) }
                    .reportFailures("load your profile", SessionState.Loading, dataErrors)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SessionState.Loading)

    private val signInProgress = MutableStateFlow(SignInUiState())
    val signIn: StateFlow<SignInUiState> = signInProgress.asStateFlow()

    private val nameProgress = MutableStateFlow(NameUiState())
    val nameEntry: StateFlow<NameUiState> = nameProgress.asStateFlow()

    private val accountProgress = MutableStateFlow(AccountUiState())
    val account: StateFlow<AccountUiState> = accountProgress.asStateFlow()

    fun signOut(activity: Activity) {
        viewModelScope.launch {
            // Signing out must work even if Credential Manager can't be reached, so a failure to
            // forget the account choice is only logged.
            try {
                signInProvider.clearSavedCredentials(activity)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Couldn't clear saved credentials", error)
            }
            auth.signOut()
        }
    }

    fun deleteAccount(activity: Activity) {
        val ready = state.value as? SessionState.Ready ?: return
        if (accountProgress.value.isDeleting) return
        accountProgress.value = AccountUiState(isDeleting = true)
        viewModelScope.launch {
            val errorMessage = try {
                accountRepository.deleteAccount(activity, ready.profile)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Deleting the account failed", error)
                "Couldn't delete your account. Check your connection and try again."
            }
            accountProgress.value = AccountUiState(errorMessage = errorMessage)
        }
    }

    fun signIn(activity: Activity) {
        if (signInProgress.value.isSigningIn) return
        signInProgress.value = SignInUiState(isSigningIn = true)
        viewModelScope.launch {
            val errorMessage = try {
                signInProvider.signIn(activity)
                null
            } catch (cancelled: GetCredentialCancellationException) {
                "Sign-in was cancelled."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Sign-in failed", error)
                "Couldn't sign in. Check your connection and try again."
            }
            signInProgress.value = SignInUiState(errorMessage = errorMessage)
        }
    }

    fun saveName(input: String) {
        val user = auth.currentUser ?: return
        if (nameProgress.value.isSaving) return
        when (val validation = DisplayName.validate(input)) {
            DisplayName.Validation.Empty -> nameProgress.value = NameUiState(errorMessage = "Enter your name.")
            DisplayName.Validation.TooLong ->
                nameProgress.value = NameUiState(errorMessage = "Use ${DisplayName.MAX_LENGTH} characters or fewer.")
            is DisplayName.Validation.Valid -> {
                nameProgress.value = NameUiState(isSaving = true)
                viewModelScope.launch {
                    val errorMessage = try {
                        userRepository.saveName(user.uid, validation.name)
                        null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.e(TAG, "Saving the name failed", error)
                        "Couldn't save your name. Check your connection and try again."
                    }
                    nameProgress.value = NameUiState(errorMessage = errorMessage)
                }
            }
        }
    }

    private fun sessionFor(user: FirebaseUser, profile: UserProfile?): SessionState =
        if (profile == null || profile.name.isNullOrBlank()) {
            SessionState.NeedsName(suggestedName = user.displayName.orEmpty())
        } else {
            SessionState.Ready(user.uid, profile)
        }

    private companion object {
        const val TAG = "SweepHearts"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

data class SignInUiState(val isSigningIn: Boolean = false, val errorMessage: String? = null)

data class NameUiState(val isSaving: Boolean = false, val errorMessage: String? = null)

data class AccountUiState(val isDeleting: Boolean = false, val errorMessage: String? = null)
