package com.thelaststudioonearth.sweephearts.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelaststudioonearth.sweephearts.ui.theme.Tone

/**
 * The app's card: white, a hairline border, and a soft shadow. Pass [onClick] for a card that opens
 * something.
 */
@Composable
fun SweepCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    shape: Shape = MaterialTheme.shapes.medium,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    val body: @Composable ColumnScope.() -> Unit = { Column(Modifier.padding(contentPadding), content = content) }
    if (onClick == null) {
        Card(modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, elevation = elevation, content = body)
    } else {
        Card(onClick, modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, elevation = elevation, content = body)
    }
}

/**
 * A small rounded label, tinted with [tone]: a room, a person, an amount. [icon] goes before the
 * text when there is one.
 */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, tone: Color = Tone.Gray, icon: ImageVector? = null) {
    Surface(modifier, shape = CircleShape, color = tone.copy(alpha = PILL_TINT), contentColor = tone) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A row of pills that wraps onto more lines when it runs out of room. */
@Composable
fun PillRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

/**
 * A quiet heading over a group of cards. It is drawn in capitals, but screen readers get [text] as
 * written, because some of them spell out all-caps words letter by letter.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp).clearAndSetSemantics {
            this.text = AnnotatedString(text)
            heading()
        },
    )
}

/** Something to do from a [FilterDropdown]'s menu rather than an option to filter by, like "Add store". */
data class MenuAction(val label: String, val icon: ImageVector, val enabled: Boolean = true, val tag: String? = null, val onClick: () -> Unit)

/**
 * A pill that shows the chosen [selected] option and opens a menu of [options] to change it, for
 * filtering a list. [label] gives each option's text. [actions] follow the options, below a line.
 * Put a test tag on [modifier] to find the pill.
 */
@Composable
fun <T> FilterDropdown(
    selected: T,
    options: List<T>,
    label: (T) -> String,
    icon: ImageVector,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    actions: List<MenuAction> = emptyList(),
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier.semantics { role = Role.DropdownList },
        ) {
            Row(
                Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(label(selected), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = { open = false; onSelect(option) },
                    trailingIcon = if (option == selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = "Selected") }
                    } else {
                        null
                    },
                )
            }
            if (actions.isNotEmpty()) HorizontalDivider()
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = { Icon(action.icon, contentDescription = null) },
                    enabled = action.enabled,
                    onClick = { open = false; action.onClick() },
                    modifier = action.tag?.let { Modifier.testTag(it) } ?: Modifier,
                )
            }
        }
    }
}

/** A page's title, the same size and spacing on every screen. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, modifier = modifier.fillMaxWidth())
}

// How strongly a pill is tinted with its tone, so the text on it stays readable.
private const val PILL_TINT = 0.12f
