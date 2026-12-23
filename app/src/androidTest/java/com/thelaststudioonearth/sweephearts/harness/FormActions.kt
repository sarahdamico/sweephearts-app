package com.thelaststudioonearth.sweephearts.harness

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import java.time.LocalDate

/**
 * Opens the dropdown field tagged [fieldTag] and picks [option] from its menu. The option is looked
 * up inside the menu's popup, because the field itself also shows the selected text. The field and
 * the option are each scrolled into view when they sit in something that scrolls.
 */
fun ComposeTestRule.pickOption(fieldTag: String, option: String) {
    onNodeWithTag(fieldTag).scrollIntoViewIfScrollable().performClick()
    onNode(hasText(option) and hasAnyAncestor(isPopup())).scrollIntoViewIfScrollable().performClick()
}

// A node outside any scrolling container is already wherever it can be, so there's nothing to do.
private fun SemanticsNodeInteraction.scrollIntoViewIfScrollable(): SemanticsNodeInteraction = apply {
    try {
        performScrollTo()
    } catch (notInsideAScrollingContainer: AssertionError) {
        // Already on screen.
    }
}

/**
 * Types [date] into an open Material date picker in its text-entry mode, as MMDDYYYY digits, which
 * is the US format the test emulator uses. The field is found by Material's "Date" label, because
 * the picker can open over a form that is itself a dialog with text fields. It waits for the field,
 * because the picker can still be switching to text entry when this is called.
 */
fun ComposeTestRule.typeIntoDatePicker(date: LocalDate) {
    val dateField = hasSetTextAction() and hasText(DATE_FIELD_LABEL) and hasAnyAncestor(isDialog())
    waitFor(dateField)
    onNode(dateField).performTextReplacement(digitsOf(date))
}

/**
 * Types [start] and [end] into an open Material date range picker in its text-entry mode. The
 * fields are found by Material's "Start date" and "End date" labels. Both are cleared first,
 * because the picker refuses a start typed after the end it already has. Like [typeIntoDatePicker],
 * it waits for the fields to appear.
 */
fun ComposeTestRule.typeIntoDateRangePicker(start: LocalDate, end: LocalDate) {
    val startMatcher = hasSetTextAction() and hasText(START_DATE_FIELD_LABEL) and hasAnyAncestor(isDialog())
    val endMatcher = hasSetTextAction() and hasText(END_DATE_FIELD_LABEL) and hasAnyAncestor(isDialog())
    waitFor(startMatcher)
    waitFor(endMatcher)
    val startField = onNode(startMatcher)
    val endField = onNode(endMatcher)
    endField.performTextReplacement("")
    startField.performTextReplacement("")
    startField.performTextReplacement(digitsOf(start))
    endField.performTextReplacement(digitsOf(end))
}

/**
 * Selects the filter chip labelled [label]. Some chip rows scroll sideways when the screen is narrow,
 * so the chip is scrolled into view first when its row can scroll.
 */
fun ComposeTestRule.pickFilter(label: String) {
    onNode(hasText(label) and isSelectable()).scrollIntoViewIfScrollable().performClick()
}

/**
 * Presses a button through its click action rather than a touch. Right after typing, the keyboard is
 * still sliding in and a form making room for it is still moving, so a touch can land where the
 * button just was.
 */
fun SemanticsNodeInteraction.press(): SemanticsNodeInteraction = performSemanticsAction(SemanticsActions.OnClick)

private fun digitsOf(date: LocalDate) = "%02d%02d%04d".format(date.monthValue, date.dayOfMonth, date.year)

private const val DATE_FIELD_LABEL = "Date"
private const val START_DATE_FIELD_LABEL = "Start date"
private const val END_DATE_FIELD_LABEL = "End date"
