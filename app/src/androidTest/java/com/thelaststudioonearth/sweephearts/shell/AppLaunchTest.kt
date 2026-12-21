package com.thelaststudioonearth.sweephearts.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.onTab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLaunchTest {

    @get:Rule
    val app = SweepHeartsTestRule()

    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun signedInMemberOpensToTheChoresTab() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))

        app.launch()

        compose.onTab("Chores").assertIsDisplayed().assertIsSelected()
        compose.onTab("Shopping").assertIsDisplayed().assertIsNotSelected()
    }
}
