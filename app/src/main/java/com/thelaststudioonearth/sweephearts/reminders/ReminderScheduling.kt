package com.thelaststudioonearth.sweephearts.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.reminders.ChoreReminder
import com.thelaststudioonearth.sweephearts.data.reminders.RemindersRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Keeps this phone's reminder alarms in step with the reminders stored for the person signed in. */
interface ReminderScheduler {
    /** Re-reads the signed-in person's reminders, when there's a connection, and sets this phone's alarms to match. */
    fun sync()

    /** For tests and anywhere reminders shouldn't touch the phone's alarms. */
    object None : ReminderScheduler {
        override fun sync() = Unit
    }
}

/**
 * The phone's [ReminderScheduler]: WorkManager runs the sync once there's a connection, and again
 * every few hours, so a reminder changed on another phone, like a parent setting one for a kid,
 * reaches this one even if the app isn't opened.
 */
class WorkReminderScheduler(private val context: Context) : ReminderScheduler {
    override fun sync() {
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(SYNC_NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ReminderSyncWorker>().setConstraints(online).build())
        workManager.enqueueUniquePeriodicWork(
            SYNC_PERIODICALLY,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderSyncWorker>(SYNC_EVERY_HOURS, TimeUnit.HOURS).setConstraints(online).build(),
        )
    }

    private companion object {
        const val SYNC_NOW = "reminderSync"
        const val SYNC_PERIODICALLY = "reminderPeriodicSync"
        const val SYNC_EVERY_HOURS = 6L
    }
}

/** Reads the signed-in person's reminders from the server and sets the phone's alarms to match, or clears them when nobody is signed in. */
class ReminderSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val container = AppGraph.container
        val uid = container.auth.currentUser?.uid
        val reminders = if (uid == null) {
            emptyList()
        } else {
            val profile = container.firestore.collection("users").document(uid).get(Source.SERVER).await()
            val householdIds = (profile.get("householdIds") as? List<*>).orEmpty().filterIsInstance<String>()
            RemindersRepository(container.firestore).remindersFor(uid, householdIds)
        }
        ReminderAlarms.setAll(applicationContext, reminders, ZonedDateTime.now(container.clock))
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w("SweepHearts", "Couldn't sync reminders; will try again", error)
        Result.retry()
    }
}

/** Posts a ringing reminder's notification when the ring itself couldn't, for want of a connection. */
class ReminderDeliveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val householdId = inputData.getString(EXTRA_HOUSEHOLD_ID) ?: return Result.failure()
        val reminderId = inputData.getString(EXTRA_REMINDER_ID) ?: return Result.failure()
        ReminderDelivery().messageFor(householdId, reminderId)?.let { ReminderNotifications.post(applicationContext, it) }
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w("SweepHearts", "Couldn't deliver a reminder; will try again", error)
        Result.retry()
    }
}

/** Sets and clears this phone's alarms for reminders. */
object ReminderAlarms {
    /** Replaces every reminder alarm on this phone with one for each of [reminders] that's on. */
    fun setAll(context: Context, reminders: List<ChoreReminder>, now: ZonedDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        store.getStringSet(KEYS, emptySet()).orEmpty().forEach { key ->
            val (householdId, reminderId) = key.split('/', limit = 2)
            alarms.cancel(ringIntent(context, householdId, reminderId))
        }
        val set = reminders.mapNotNull { reminder ->
            val ringAt = reminder.nextRingAfter(now) ?: return@mapNotNull null
            val millis = ringAt.toInstant().toEpochMilli()
            val intent = ringIntent(context, reminder.householdId, reminder.id)
            if (canRingOnTime(context)) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
            } else {
                alarms.setWindow(AlarmManager.RTC_WAKEUP, millis, LATE_WINDOW_MILLIS, intent)
            }
            "${reminder.householdId}/${reminder.id}"
        }
        store.edit().putStringSet(KEYS, set.toSet()).apply()
    }

    /** Whether alarms can ring at the exact minute; Android 12+ asks the person to allow it. */
    fun canRingOnTime(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun ringIntent(context: Context, householdId: String, reminderId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_RING)
            .putExtra(EXTRA_HOUSEHOLD_ID, householdId)
            .putExtra(EXTRA_REMINDER_ID, reminderId)
        return PendingIntent.getBroadcast(
            context,
            ReminderNotifications.notificationId(householdId, reminderId),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private const val STORE = "sweephearts_reminder_alarms"
    private const val KEYS = "alarmKeys"

    // Android's shortest allowed window for an alarm that may not ring at the exact minute.
    private val LATE_WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(10)
}

/**
 * Hears this app's reminder alarms ring; it isn't exported, so no other app can set one off. A
 * ringing reminder posts its notification right away while the alarm keeps the phone awake; with no
 * connection it hands off to [ReminderDeliveryWorker], which waits for one.
 */
class ReminderReceiver : BroadcastReceiver() {
    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RING) return
        val scheduler = AppGraph.container.reminderScheduler
        val householdId = intent.getStringExtra(EXTRA_HOUSEHOLD_ID) ?: return
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val pending = goAsync()
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val delivered = withTimeoutOrNull(DELIVER_WITHIN_MILLIS) {
                    ReminderDelivery().messageFor(householdId, reminderId)?.let { ReminderNotifications.post(context, it) }
                    true
                }
                if (delivered == null) deliverLater(context, householdId, reminderId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("SweepHearts", "Couldn't deliver a reminder now; trying again with a connection", error)
                deliverLater(context, householdId, reminderId)
            } finally {
                // The next ring is set from the latest reminders, which also picks up changes made elsewhere.
                scheduler.sync()
                pending.finish()
            }
        }
    }

    private fun deliverLater(context: Context, householdId: String, reminderId: String) {
        val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueue(
            OneTimeWorkRequestBuilder<ReminderDeliveryWorker>()
                .setConstraints(online)
                .setInputData(workDataOf(EXTRA_HOUSEHOLD_ID to householdId, EXTRA_REMINDER_ID to reminderId))
                .build(),
        )
    }

    private companion object {
        // Well inside the time Android gives a receiver to finish.
        const val DELIVER_WITHIN_MILLIS = 20_000L
    }
}

/**
 * Sets the alarms again after the phone restarts, the app updates, or the person changes whether
 * alarms may ring on time; each of those clears or changes them. Android sends these broadcasts
 * itself and other apps can't, so this receiver is exported only to hear them.
 */
class ReminderRestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in RESTART_ACTIONS) AppGraph.container.reminderScheduler.sync()
    }

    private companion object {
        val RESTART_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}

private const val ACTION_RING = "com.thelaststudioonearth.sweephearts.REMINDER_RING"
private const val EXTRA_HOUSEHOLD_ID = "householdId"
private const val EXTRA_REMINDER_ID = "reminderId"
