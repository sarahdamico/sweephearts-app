package com.thelaststudioonearth.sweephearts.data

import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch

/**
 * Collects failures reading or writing Firestore, such as a request the security rules deny, so
 * the app tells the user instead of crashing. The details go to the log; the user sees a short
 * message. Only the latest failure is kept.
 */
class DataErrors {
    private val latestMessage = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = latestMessage.asStateFlow()

    fun report(action: String, error: Throwable) {
        Log.e(TAG, "Couldn't $action", error)
        latestMessage.value = "Couldn't $action."
    }

    fun dismiss() {
        latestMessage.value = null
    }

    /** For coroutines that write data: reports a failure as "Couldn't [action]." */
    fun handlerFor(action: String) = CoroutineExceptionHandler { _, error -> report(action, error) }

    private companion object {
        const val TAG = "SweepHearts"
    }
}

/** Reports a failed listener to [dataErrors] and carries on with [fallback] instead of crashing. */
fun <T> Flow<T>.reportFailures(action: String, fallback: T, dataErrors: DataErrors): Flow<T> =
    catch { error ->
        dataErrors.report(action, error)
        emit(fallback)
    }
