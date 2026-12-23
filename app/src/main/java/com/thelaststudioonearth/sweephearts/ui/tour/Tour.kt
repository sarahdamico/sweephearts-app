package com.thelaststudioonearth.sweephearts.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.thelaststudioonearth.sweephearts.ui.design.SwipeReveal
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt

const val TOUR_TAG = "tour"
const val TOUR_NEXT_TAG = "tourNext"
const val TOUR_SKIP_TAG = "tourSkip"

/** What a tour step highlights, by key, so tests can tell which part of the screen it's on. */
fun tourHighlightDescription(target: String) = "Tour highlight: $target"

/**
 * Where each part of the screen a tour can point at sits, in window coordinates, by key, and which
 * swipe card the current step has slid open, if any.
 */
class TourTargets {
    internal val bounds = mutableStateMapOf<String, Rect>()
    internal var demo by mutableStateOf<TourDemo?>(null)
}

/** A step's demonstration: the swipe card marked [target] slid open on its [reveal] side. */
data class TourDemo(val target: String, val reveal: SwipeReveal)

/** The side the current tour step has slid the swipe card marked [target] open on, or null. */
@Composable
fun tourReveal(target: String): SwipeReveal? = LocalTourTargets.current?.demo?.takeIf { it.target == target }?.reveal

/** The targets of the tour that may run over this part of the app; null where no tour runs. */
val LocalTourTargets = staticCompositionLocalOf<TourTargets?> { null }

/** Marks this element as something a tour can highlight under [key]. Outside a tour's reach it does nothing. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val targets = LocalTourTargets.current ?: return@composed Modifier
    DisposableEffect(targets, key) { onDispose { targets.bounds.remove(key) } }
    Modifier.onGloballyPositioned { targets.bounds[key] = it.boundsInWindow() }
}

/**
 * One step of a tour: a [title] and a short [body], pointing at the element marked [target], or at
 * nothing for a step about the app as a whole. [onShow] runs when the step starts, such as opening
 * the tab it talks about, and [demo] slides a swipe card open while the step shows.
 */
data class TourStep(
    val title: String,
    val body: String,
    val target: String? = null,
    val demo: TourDemo? = null,
    val onShow: () -> Unit = {},
)

/**
 * A tour over the screen: everything dims except the current step's target, with the step's note
 * beside it and Next to move on. Skip, Done, and Back end it with [onFinish]. The screen underneath
 * can't be used while it runs, so a tap meant for Next can't land on the app.
 */
@Composable
fun TourOverlay(steps: List<TourStep>, onFinish: () -> Unit) {
    if (steps.isEmpty()) return
    val targets = LocalTourTargets.current
    val density = LocalDensity.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index.coerceIn(steps.indices)]
    val isLast = index >= steps.lastIndex
    LaunchedEffect(index) {
        targets?.demo = step.demo
        step.onShow()
    }
    DisposableEffect(targets) { onDispose { targets?.demo = null } }
    BackHandler(onBack = onFinish)

    var origin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var cardHeight by remember { mutableIntStateOf(0) }
    val margin = with(density) { HIGHLIGHT_MARGIN.toPx() }
    val highlight = step.target?.let { targets?.bounds?.get(it) }?.translate(-origin)?.inflate(margin)

    Box(
        Modifier
            .fillMaxSize()
            .testTag(TOUR_TAG)
            .onGloballyPositioned { origin = it.positionInWindow(); overlaySize = it.size },
    ) {
        // Taps outside the card are caught here, so nothing underneath reacts to them.
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(SCRIM)
            highlight?.let { hole ->
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = hole.topLeft,
                    size = hole.size,
                    cornerRadius = CornerRadius(HIGHLIGHT_CORNER.toPx()),
                    blendMode = BlendMode.Clear,
                )
            }
        }
        step.target?.takeIf { highlight != null }?.let { target ->
            Box(Modifier.semantics { contentDescription = tourHighlightDescription(target) })
        }

        val gap = with(density) { CARD_GAP.roundToPx() }
        val cardTop = when {
            highlight == null -> (overlaySize.height - cardHeight) / 2
            // Below the highlight when it's in the top half of the screen, above it otherwise.
            highlight.center.y < overlaySize.height / 2 -> (highlight.bottom.roundToInt() + gap)
            else -> (highlight.top.roundToInt() - gap - cardHeight)
        }.coerceIn(0, (overlaySize.height - cardHeight).coerceAtLeast(0))
        Card(
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, cardTop) }
                .padding(horizontal = 24.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .onSizeChanged { cardHeight = it.height },
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${index + 1} of ${steps.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(step.title, style = MaterialTheme.typography.titleLarge)
                Text(step.body, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!isLast) TextButton(onClick = onFinish, modifier = Modifier.testTag(TOUR_SKIP_TAG)) { Text("Skip") }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { if (isLast) onFinish() else index++ }, modifier = Modifier.testTag(TOUR_NEXT_TAG)) {
                        Text(if (isLast) "Done" else "Next")
                    }
                }
            }
        }
    }
}

private val SCRIM = Color.Black.copy(alpha = 0.62f)
private val HIGHLIGHT_MARGIN = 6.dp
private val HIGHLIGHT_CORNER = 16.dp
private val CARD_GAP = 12.dp
