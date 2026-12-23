package com.thelaststudioonearth.sweephearts.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf

/** Which side of a [SwipeRevealCard] to slide open, as a demonstration rather than a swipe. */
enum class SwipeReveal { Start, End }

/** The colored button a [SwipeRevealCard] uncovers on its right edge, such as Done or Delete. */
data class RevealedButton(val label: String, val icon: ImageVector, val color: Color, val tag: String, val onClick: () -> Unit)

/**
 * A card that drags sideways to uncover what's behind it. Dragged left, it uncovers [endButton] on its
 * right edge; dragged right, it uncovers [startActions], [startActionsWidth] wide, on its left. While it
 * is open toward [endButton], the card's right corners are square, so card and button meet flush.
 *
 * [startActions] get a close that shuts the card at once rather than sliding it back, because their
 * actions open a dialog or change the card, and a slide running alongside that stutters.
 *
 * Given [onOpen], a tap or a press and hold on the closed card opens it, such as an editor; a tap on an
 * open card closes it instead. It's a gesture rather than a click, so the card's text stays separate
 * nodes for screen readers and tests, and it's offered to accessibility services as [openLabel].
 *
 * [reveal] slides the card open on that side to show what's behind it, as the welcome tour does, and
 * slides it shut again when it goes back to null.
 *
 * Accessibility services get [endButton] and [otherActions] as actions on the card. Nothing opens while
 * [enabled] is false. [resetKey] identifies what the card shows, so a reused card starts closed.
 */
@Composable
fun SwipeRevealCard(
    endButton: RevealedButton,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    resetKey: Any? = null,
    startActionsWidth: Dp = 0.dp,
    startActions: @Composable RowScope.(close: () -> Unit) -> Unit = {},
    otherActions: List<Pair<String, () -> Unit>> = emptyList(),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onOpen: (() -> Unit)? = null,
    openLabel: String = "Edit",
    reveal: SwipeReveal? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val startWidth = with(density) { startActionsWidth.toPx() }
    val endWidth = with(density) { REVEALED_BUTTON_WIDTH.toPx() }
    val offset = remember(resetKey) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { offset.animateTo(0f) } }
    val closeAtOnce: () -> Unit = { scope.launch { offset.snapTo(0f) } }
    val pressEnd: () -> Unit = { close(); endButton.onClick() }
    val shape = MaterialTheme.shapes.medium
    val haptics = LocalHapticFeedback.current
    var revealedForDemo by remember { mutableStateOf(false) }
    LaunchedEffect(reveal, startWidth, endWidth) {
        when (reveal) {
            SwipeReveal.Start -> { revealedForDemo = true; offset.animateTo(startWidth) }
            SwipeReveal.End -> { revealedForDemo = true; offset.animateTo(-endWidth) }
            null -> if (revealedForDemo) { revealedForDemo = false; offset.animateTo(0f) }
        }
    }

    Box(modifier.fillMaxWidth().clip(shape)) {
        // What's behind the card exists only while the card is pulled aside, so a tap on a closed
        // card can't reach a hidden button underneath it.
        if (offset.value > 0f) {
            Row(Modifier.matchParentSize(), verticalAlignment = Alignment.CenterVertically) { startActions(closeAtOnce) }
        }
        if (offset.value < 0f) {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
                Surface(
                    onClick = pressEnd,
                    enabled = enabled,
                    color = endButton.color,
                    contentColor = Color.White,
                    modifier = Modifier.width(REVEALED_BUTTON_WIDTH).fillMaxHeight().testTag(endButton.tag),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(endButton.icon, contentDescription = null)
                        Text(endButton.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        SweepCard(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .pointerInput(enabled, startWidth, endWidth) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val settleAt = when {
                                startWidth > 0f && offset.value > startWidth / 2 -> startWidth
                                offset.value < -endWidth / 2 -> -endWidth
                                else -> 0f
                            }
                            scope.launch { offset.animateTo(settleAt) }
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch { offset.snapTo((offset.value + dragAmount).coerceIn(-endWidth, startWidth)) }
                    }
                }
                .pointerInput(onOpen) {
                    val open = onOpen ?: return@pointerInput
                    detectTapGestures(
                        onTap = { if (offset.value != 0f) close() else open() },
                        onLongPress = {
                            if (offset.value == 0f) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                open()
                            }
                        },
                    )
                }
                .semantics {
                    if (onOpen != null) {
                        onClick(label = openLabel) { onOpen(); true }
                        onLongClick(label = openLabel) { onOpen(); true }
                    }
                    if (enabled) {
                        customActions = listOf(CustomAccessibilityAction(endButton.label) { pressEnd(); true }) +
                            otherActions.map { (label, action) -> CustomAccessibilityAction(label) { close(); action(); true } }
                    }
                },
            shape = cardShape(shape, isOpenAtEnd = offset.value < 0f),
            contentPadding = contentPadding,
            content = content,
        )
    }
}

/** [base], with its right corners squared off while the card is open toward its end button. */
internal fun cardShape(base: CornerBasedShape, isOpenAtEnd: Boolean): CornerBasedShape =
    if (isOpenAtEnd) base.copy(topEnd = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)) else base

private val REVEALED_BUTTON_WIDTH = 88.dp
