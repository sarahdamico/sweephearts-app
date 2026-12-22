package com.thelaststudioonearth.sweephearts.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.thelaststudioonearth.sweephearts.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.ui.DataErrorBanner

const val NAME_FIELD_TAG = "nameField"

@Composable
fun LoadingScreen(dataErrors: DataErrors) {
    OnboardingLayout(dataErrors) {
        CircularProgressIndicator()
    }
}

const val SIGN_IN_ICON_TAG = "signInIcon"

/** The app icon as the launcher shows it: the broom-and-heart over its rose tile. */
@Composable
fun AppIcon(modifier: Modifier = Modifier) {
    Box(modifier.clip(MaterialTheme.shapes.extraLarge)) {
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.matchParentSize())
        // The foreground is drawn for a 108dp canvas with a margin for launcher masks, so it's scaled up to fill the tile.
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = "SweepHearts", modifier = Modifier.matchParentSize().scale(ICON_FOREGROUND_SCALE))
    }
}

private const val ICON_FOREGROUND_SCALE = 1.5f

@Composable
fun SignInScreen(state: SignInUiState, dataErrors: DataErrors, onSignIn: () -> Unit) {
    OnboardingLayout(dataErrors) {
        AppIcon(Modifier.size(112.dp).testTag(SIGN_IN_ICON_TAG))
        Spacer(Modifier.height(16.dp))
        Text("SweepHearts", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onSignIn, enabled = !state.isSigningIn) {
            if (state.isSigningIn) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
            }
            Text("Sign in with Google")
        }
        state.errorMessage?.let { message ->
            Spacer(Modifier.height(16.dp))
            Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun NameScreen(suggestedName: String, state: NameUiState, dataErrors: DataErrors, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(suggestedName) }
    OnboardingLayout(dataErrors) {
        Text("What should we call you?", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Your household sees this name on chores and lists.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Your name") },
            singleLine = true,
            isError = state.errorMessage != null,
            supportingText = state.errorMessage?.let { message -> { Text(message) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(name) }),
            modifier = Modifier.fillMaxWidth().testTag(NAME_FIELD_TAG),
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onSave(name) }, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
            Text("Save")
        }
    }
}

@Composable
private fun OnboardingLayout(dataErrors: DataErrors, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        DataErrorBanner(dataErrors)
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            // Scrolls so the buttons stay reachable when the keyboard takes up half the screen.
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}
