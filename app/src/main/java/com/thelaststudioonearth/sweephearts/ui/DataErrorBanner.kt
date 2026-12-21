package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thelaststudioonearth.sweephearts.data.DataErrors

/** Shows the latest data failure across the top of the app until the user dismisses it. */
@Composable
fun DataErrorBanner(dataErrors: DataErrors, modifier: Modifier = Modifier) {
    val message by dataErrors.message.collectAsStateWithLifecycle()
    val currentMessage = message ?: return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier.fillMaxWidth().testTag(DATA_ERROR_BANNER_TAG),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp)) {
            Text(currentMessage, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            TextButton(onClick = dataErrors::dismiss) { Text("Dismiss") }
        }
    }
}

const val DATA_ERROR_BANNER_TAG = "dataErrorBanner"
