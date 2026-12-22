package com.thelaststudioonearth.sweephearts.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PullRefreshTest {

    @Test
    fun aRefreshRestartsTheListenersAndRetriesTheConnection() = runTest {
        var retries = 0
        var listenersStarted = 0
        val refresh = PullRefresh(backgroundScope, retryConnection = { retries++ })
        val data = refresh.restartOnRefresh(flowOf("home")).flatMapLatest {
            flow {
                listenersStarted++
                emit(listenersStarted)
            }
        }
        val seen = mutableListOf<Int>()
        backgroundScope.launch { data.collect { seen += it } }
        runCurrent()

        refresh.refresh()
        runCurrent()

        assertEquals(listOf(1, 2), seen)
        assertEquals(1, retries)
    }

    @Test
    fun freshDataStopsTheSpinner() = runTest {
        val refresh = PullRefresh(backgroundScope, retryConnection = {})
        val server = MutableSharedFlow<String>()
        backgroundScope.launch { refresh.endsRefresh(server).collect {} }
        runCurrent()

        refresh.refresh()
        assertTrue(refresh.isRefreshing.value)
        server.emit("fresh")
        runCurrent()

        assertFalse(refresh.isRefreshing.value)
    }

    @Test
    fun withNoFreshDataTheSpinnerStopsAfterAWhile() = runTest {
        val refresh = PullRefresh(backgroundScope, retryConnection = {}, maxWaitMs = 5_000)

        refresh.refresh()
        advanceTimeBy(4_999)
        assertTrue(refresh.isRefreshing.value)
        advanceTimeBy(2)

        assertFalse(refresh.isRefreshing.value)
    }

    @Test
    fun theKeysStillPassThroughUnchanged() = runTest {
        val refresh = PullRefresh(backgroundScope, retryConnection = {})
        val keys = MutableSharedFlow<String>()
        val seen = mutableListOf<String>()
        backgroundScope.launch { refresh.restartOnRefresh(keys).collect { seen += it } }
        runCurrent()

        keys.emit("home")
        keys.emit("cabin")
        runCurrent()
        refresh.refresh()
        runCurrent()

        assertEquals(listOf("home", "cabin", "cabin"), seen)
    }
}
