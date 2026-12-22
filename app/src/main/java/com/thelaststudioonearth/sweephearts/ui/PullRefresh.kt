package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pull to refresh for a screen of live Firestore data. The data already updates on its own, so a
 * refresh restarts the screen's listeners, which read everything again from the server, and asks the
 * connection check to try again, which brings things back after a dropped connection.
 *
 * Build each listener's flow from [restartOnRefresh] so it restarts, and wrap the screen's main data
 * in [endsRefresh] so the spinner stops when fresh data arrives. Offline, no fresh data comes, so the
 * spinner stops on its own after [maxWaitMs].
 */
class PullRefresh(
    private val scope: CoroutineScope,
    private val retryConnection: () -> Unit,
    private val maxWaitMs: Long = MAX_WAIT_MS,
) {
    private val requests = MutableStateFlow(0)
    private val refreshing = MutableStateFlow(false)
    private var giveUp: Job? = null

    val isRefreshing: StateFlow<Boolean> = refreshing.asStateFlow()

    fun refresh() {
        refreshing.value = true
        retryConnection()
        giveUp?.cancel()
        giveUp = scope.launch {
            delay(maxWaitMs)
            refreshing.value = false
        }
        requests.update { it + 1 }
    }

    /** [keys], sent again on every refresh, so a `flatMapLatest` after it starts its listener over. */
    fun <T> restartOnRefresh(keys: Flow<T>): Flow<T> = combine(keys, requests) { key, _ -> key }

    /** [data], which stops the refresh spinner as soon as it delivers. */
    fun <T> endsRefresh(data: Flow<T>): Flow<T> = data.onEach {
        if (refreshing.value) {
            refreshing.value = false
            giveUp?.cancel()
        }
    }

    private companion object {
        const val MAX_WAIT_MS = 10_000L
    }
}

/** What a refreshing [PullToRefreshArea] tells accessibility services, and what tests look for. */
const val REFRESHING = "Refreshing"

/**
 * Pull down on [content], which must scroll, to call [onRefresh]. Offline there is nothing to wait for,
 * so the spinner doesn't start; the Not connected banner already says why.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToRefreshArea(isRefreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val showsSpinner = isRefreshing && LocalCanWrite.current
    PullToRefreshBox(
        isRefreshing = showsSpinner,
        onRefresh = onRefresh,
        modifier = modifier.semantics { if (showsSpinner) stateDescription = REFRESHING },
        content = content,
    )
}