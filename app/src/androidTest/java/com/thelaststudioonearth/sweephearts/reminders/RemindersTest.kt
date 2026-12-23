package com.thelaststudioonearth.sweephearts.reminders

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.pickOption
import com.thelaststudioonearth.sweephearts.harness.press
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.KID_SETTINGS_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.DELETE_REMINDER_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.REMINDER_AM_PM_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.REMINDER_ANYONE_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.REMINDER_HOUR_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.REMINDER_MINUTE_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.SAVE_REMINDER_TAG
import com.thelaststudioonearth.sweephearts.ui.reminders.addReminderTag
import com.thelaststudioonearth.sweephearts.ui.reminders.kidPhoneNoteTag
import com.thelaststudioonearth.sweephearts.ui.reminders.reminderCardTag
import com.thelaststudioonearth.sweephearts.ui.reminders.reminderDayTag
import com.thelaststudioonearth.sweephearts.ui.reminders.reminderSwitchTag
import com.thelaststudioonearth.sweephearts.ui.settings.OPEN_REMINDERS_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RemindersTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // Saving a reminder for yourself asks to allow notifications; granting it first keeps Android's
    // prompt from covering the screen under test.
    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @Test
    fun aParentAddsTurnsOffAndDeletesTheirOwnReminder() {
        val sarah = startAsParent()
        openReminders()

        compose.onNodeWithTag(addReminderTag(sarah)).performScrollTo().performClick()
        compose.pickOption(REMINDER_HOUR_TAG, "6")
        compose.pickOption(REMINDER_MINUTE_TAG, "30")
        compose.pickOption(REMINDER_AM_PM_TAG, "PM")
        compose.onNodeWithTag(reminderDayTag(DayOfWeek.SATURDAY)).performScrollTo().performClick()
        compose.onNodeWithTag(reminderDayTag(DayOfWeek.SUNDAY)).performScrollTo().performClick()
        compose.onNodeWithTag(REMINDER_ANYONE_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(SAVE_REMINDER_TAG).press()

        // The card opens its reminder when tapped, so its text belongs to the card itself.
        compose.waitFor(hasTestTag(reminderCardTag(sarah, "6:30 PM")) and hasText("Weekdays"))
        val saved = onlyReminder()
        assertEquals(sarah, saved.getString("forUid"))
        assertEquals(18L * 60 + 30, saved.getLong("minuteOfDay"))
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), saved.get("daysOfWeek"))
        assertEquals(listOf(sarah), saved.get("people"))
        assertEquals(false, saved.getBoolean("includesAnyone"))
        assertEquals(true, saved.getBoolean("enabled"))

        compose.onNodeWithTag(reminderSwitchTag(sarah, "6:30 PM")).performClick()
        compose.waitUntil(10_000) { onlyReminder().getBoolean("enabled") == false }

        compose.onNodeWithTag(reminderCardTag(sarah, "6:30 PM")).performClick()
        compose.onNodeWithTag(DELETE_REMINDER_TAG).performScrollTo().performClick()
        compose.waitForGone(hasTestTag(reminderCardTag(sarah, "6:30 PM")))
        assertTrue(reminders().isEmpty())
    }

    @Test
    fun aParentSetsUpAKidsReminderAndIsToldItRingsOnTheKidsPhone() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", alex.uid to "Alex"), kids = listOf(alex.uid))
        app.clock.setTo(today)
        launch()
        openReminders()

        compose.waitFor(hasTestTag(kidPhoneNoteTag(alex.uid)))
        compose.onNodeWithTag(kidPhoneNoteTag(alex.uid)).assertIsDisplayed()
        compose.onNodeWithTag(addReminderTag(alex.uid)).performScrollTo().performClick()
        compose.onNodeWithText("Alex's own chores").assertIsDisplayed()
        compose.onNodeWithTag(SAVE_REMINDER_TAG).press()

        compose.waitFor(hasTestTag(reminderCardTag(alex.uid, "7:00 AM")))
        val saved = onlyReminder()
        assertEquals(alex.uid, saved.getString("forUid"))
        assertEquals(listOf(alex.uid), saved.get("people"))
        assertEquals(false, saved.getBoolean("includesAnyone"))
    }

    @Test
    fun aKidSeesOnlyTheirOwnReminders() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.clock.setTo(today)
        seedReminder("kids", forUid = alex, people = listOf(alex), includesAnyone = false)
        seedReminder("parents", forUid = sarah.uid, people = listOf(sarah.uid), minuteOfDay = 20 * 60)
        app.launch()
        compose.waitFor(isTab("To do"))

        compose.onNodeWithTag(KID_SETTINGS_TAG).performClick()
        compose.waitFor(hasTestTag(OPEN_REMINDERS_TAG))
        compose.onNodeWithTag(OPEN_REMINDERS_TAG).performScrollTo().performClick()

        compose.waitFor(hasTestTag(reminderCardTag(alex, "7:00 AM")))
        compose.onNodeWithTag(reminderCardTag(sarah.uid, "8:00 PM")).assertDoesNotExist()
        compose.onNodeWithText("Sarah's reminders").assertDoesNotExist()
    }

    @Test
    fun aRingingReminderPostsOneNotificationAboutTheRightChores() {
        val sarah = startAsParent(launch = false)
        seedChore("dishes", "Dishes", assignedTo = sarah, dueDate = today)
        seedChore("trash", "Trash", assignedTo = null, dueDate = today.minusDays(2))
        seedChore("mop", "Mop", assignedTo = "mike", dueDate = today)
        seedChore("windows", "Windows", assignedTo = sarah, dueDate = today.plusDays(1))
        seedReminder("r1", forUid = sarah, people = listOf(sarah), includesAnyone = true)

        val message = runBlocking { ReminderDelivery().messageFor("home", "r1") }

        assertEquals(listOf("Dishes", "Trash"), message?.chores?.map { it.name })
        assertEquals("2 chores due today", message?.title)
        ReminderNotifications.post(context, checkNotNull(message))
        val manager = context.getSystemService(NotificationManager::class.java)
        // The system shows a notification a moment after it's posted, so wait for it.
        val id = ReminderNotifications.notificationId("home", "r1")
        val deadline = System.currentTimeMillis() + NOTIFICATION_WAIT_MS
        while (manager.activeNotifications.none { it.id == id } && System.currentTimeMillis() < deadline) Thread.sleep(100)
        val posted = manager.activeNotifications.single { it.id == id }
        assertEquals("2 chores due today", posted.notification.extras.getString("android.title"))
        manager.cancelAll()
    }

    @Test
    fun aKidsPhoneReadsOnlyTheKidsChores() {
        val alex = startAsKid()
        seedChore("cat", "Feed the cat", assignedTo = alex, dueDate = today)
        seedChore("dishes", "Dishes", assignedTo = "sarah", dueDate = today)
        seedReminder("kids", forUid = alex, people = listOf(alex), includesAnyone = false)

        val message = runBlocking { ReminderDelivery().messageFor("home", "kids") }

        assertEquals(listOf("Feed the cat"), message?.chores?.map { it.name })
    }

    @Test
    fun nothingIsPostedWhenNoChoresAreDue() {
        val alex = startAsKid()
        seedChore("cat", "Feed the cat", assignedTo = alex, dueDate = today.plusDays(1))
        seedReminder("kids", forUid = alex, people = listOf(alex), includesAnyone = false)

        assertNull(runBlocking { ReminderDelivery().messageFor("home", "kids") })
    }

    private fun startAsKid(): String {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.clock.setTo(today)
        return alex
    }

    @Test
    fun anOffReminderOrOneNotForTodayPostsNothing() {
        val sarah = startAsParent(launch = false)
        seedChore("dishes", "Dishes", assignedTo = sarah, dueDate = today)
        seedReminder("off", forUid = sarah, people = listOf(sarah), enabled = false)
        // Today is a Wednesday.
        seedReminder("weekends", forUid = sarah, people = listOf(sarah), daysOfWeek = listOf(6, 7))

        assertNull(runBlocking { ReminderDelivery().messageFor("home", "off") })
        assertNull(runBlocking { ReminderDelivery().messageFor("home", "weekends") })
        assertFalse(context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.notification.channelId == ReminderNotifications.CHANNEL_ID })
    }

    private fun startAsParent(launch: Boolean = true): String {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", "mike" to "Mike"))
        app.clock.setTo(today)
        if (launch) launch()
        return sarah
    }

    private fun launch() {
        app.launch()
        compose.waitFor(isTab("Settings"))
    }

    private fun openReminders() {
        compose.onTab("Settings").performClick()
        compose.waitFor(hasTestTag(OPEN_REMINDERS_TAG))
        compose.onNodeWithTag(OPEN_REMINDERS_TAG).performScrollTo().performClick()
        compose.waitFor(hasText("Reminders"))
    }

    private fun seedReminder(
        id: String,
        forUid: String,
        people: List<String>,
        includesAnyone: Boolean = false,
        enabled: Boolean = true,
        minuteOfDay: Int = 7 * 60,
        daysOfWeek: List<Int> = (1..7).toList(),
    ) = app.seed.document(
        "households/home/reminders/$id",
        mapOf(
            "forUid" to forUid, "minuteOfDay" to minuteOfDay, "daysOfWeek" to daysOfWeek, "people" to people,
            "includesAnyone" to includesAnyone, "enabled" to enabled,
        ),
    )

    private fun seedChore(id: String, name: String, assignedTo: String?, dueDate: LocalDate) =
        app.seed.document("households/home/chores/$id", choreFields(name, assignedTo, dueDate))

    private fun choreFields(name: String, assignedTo: String?, dueDate: LocalDate) = mapOf(
        "name" to name, "roomId" to null, "assignedTo" to assignedTo, "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 1),
        "dueDate" to dueDate.toString(), "active" to true, "vacationRule" to "ask",
    )

    private fun reminders(): List<DocumentSnapshot> {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.collection("households/home/reminders").get(Source.SERVER)).documents
    }

    private fun onlyReminder(): DocumentSnapshot = reminders().single()

    private companion object {
        const val NOTIFICATION_WAIT_MS = 5_000L
    }
}
