package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Whether screens may change data right now. False while the app can't reach Firebase; write
 * controls should use it for their `enabled` state.
 */
val LocalCanWrite = staticCompositionLocalOf { true }

const val OFFLINE_BANNER_TAG = "offlineBanner"
const val OFFLINE_INPUT_BLOCKER_TAG = "offlineInputBlocker"

/** Shown instead of the app when it launches without a connection. */
@Composable
fun CantConnectScreen(onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Can't connect to SweepHearts", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "Check that Wi-Fi or mobile data is on, then try again.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

/** Shown across the top while the connection is lost. */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
        modifier = modifier.fillMaxWidth().testTag(OFFLINE_BANNER_TAG),
    ) {
        Text("Not connected. Changes are paused.", modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
    }
}

/**
 * Covers screens that don't yet disable their own write controls, swallowing touches so nothing can
 * be changed while offline. Screens that read [LocalCanWrite] don't need it.
 */
@Composable
fun OfflineInputBlocker(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .testTag(OFFLINE_INPUT_BLOCKER_TAG)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    )
}
