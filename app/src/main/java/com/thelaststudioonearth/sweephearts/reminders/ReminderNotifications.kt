package com.thelaststudioonearth.sweephearts.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.thelaststudioonearth.sweephearts.MainActivity
import com.thelaststudioonearth.sweephearts.R

/** Posts chore reminder notifications on their own channel, which people can silence in Android's settings. */
object ReminderNotifications {
    const val CHANNEL_ID = "chore_reminders"

    /** Whether this app may post notifications: allowed by the person, and on Android 13+ granted. */
    fun canPost(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Posts [message], replacing this reminder's earlier one if it's still showing. Tapping it opens the app. */
    fun post(context: Context, message: ReminderMessage) {
        if (!canPost(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.chores.joinToString("\n") { it.name }))
            .setSubText(message.householdName)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId(message.reminder.householdId, message.reminder.id), notification)
        } catch (permissionWithdrawn: SecurityException) {
            // Notifications were turned off between the check and the post; there's nothing to show.
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Chore reminders", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun notificationId(householdId: String, reminderId: String): Int = "$householdId/$reminderId".hashCode()
}
