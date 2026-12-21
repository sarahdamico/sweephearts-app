package com.thelaststudioonearth.sweephearts.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Clock

/**
 * The clock screens use for "today". MainActivity provides the AppContainer's clock; the system
 * clock default exists only so previews render.
 */
val LocalAppClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }
