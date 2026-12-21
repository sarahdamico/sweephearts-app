package com.thelaststudioonearth.sweephearts.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.ui.DATA_ERROR_BANNER_TAG
import com.thelaststudioonearth.sweephearts.ui.DataErrorBanner
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataErrorBannerTest {

    @get:Rule
    val compose = createComposeRule()

    private val dataErrors = DataErrors()

    @Test
    fun showsNothingUntilSomethingFails() {
        compose.setContent { DataErrorBanner(dataErrors) }

        compose.onNodeWithTag(DATA_ERROR_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun showsTheLatestFailureUntilDismissed() {
        compose.setContent { DataErrorBanner(dataErrors) }

        dataErrors.report("load chores", IllegalStateException("denied"))
        dataErrors.report("save your change", IllegalStateException("denied"))

        compose.onNodeWithText("Couldn't save your change.").assertIsDisplayed()
        compose.onNodeWithText("Dismiss").performClick()
        compose.onNodeWithTag(DATA_ERROR_BANNER_TAG).assertDoesNotExist()
    }
}
