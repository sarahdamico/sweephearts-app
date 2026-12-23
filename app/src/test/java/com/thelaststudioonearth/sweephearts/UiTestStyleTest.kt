package com.thelaststudioonearth.sweephearts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Checks the UI tests themselves for a pattern that makes them flaky on CI: touching a button on the
 * line right after typing. The keyboard is still sliding in then and the screen is moving, so the
 * touch can miss, as it did for household joins; such a button is pressed with press() instead.
 */
class UiTestStyleTest {

    @Test
    fun noUiTestTouchesAButtonRightAfterTyping() {
        // Unit tests run from the app module's directory.
        val sources = File("src/androidTest").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("No UI test sources found under ${File("src/androidTest").absolutePath}", sources.isNotEmpty())

        val offenders = sources.flatMap { file ->
            file.readLines().zipWithNext().withIndex()
                .filter { (_, lines) -> "performTextReplacement(" in lines.first && lines.second.trimEnd().endsWith(".performClick()") }
                .map { (index, _) -> "${file.name}:${index + 2}" }
        }

        assertEquals("Press these buttons with press(), since they're touched right after typing", emptyList<String>(), offenders)
    }
}
