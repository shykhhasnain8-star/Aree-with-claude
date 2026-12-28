package com.aree.personal

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput

private const val FIRE = "com.aree.personal.FIRE"
private const val SNOOZED = "com.aree.personal.SNOOZED"
private const val DONE = "com.aree.personal.DONE"
private const val REASON = "com.aree.personal.REASON"
private const val SNOOZE = "com.aree.personal.SNOOZE"
private const val KEY_REASON = "reason"

object Scheduler {
    private fun pending(c: Context, id: Int, action: String, mutable: Boolean = false): PendingIntent {
        val intent = Intent(c, ReminderReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("aree://reminder/$id"))
            .putExtra("id", id)
        val mutability = when {
            !mutable -> PendingIntent.FLAG_IMMUTABLE
            Build.VERSION.SDK_INT >= 31 -> PendingIntent.FLAG_MUTABLE
            else -> 0
        }
        return PendingIntent.getBroadcast(c, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutability)
    }

    fun action(c: Context, id: Int, action: String) = pending(c, id, action, action == REASON)

    private fun set(c: Context, at: Long, pi: PendingIntent) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            // Treated like a clock alarm: not delayed by Doze or battery saving.
            val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun schedule(c: Context, r: Reminder) {
        val pi = pending(c, r.id, FIRE)
        c.getSystemService(AlarmManager::class.java).cancel(pi)
        val at = r.nextTrigger() ?: return
        if (r.enabled) set(c, at, pi)
    }

    fun snooze(c: Context, id: Int) =
        set(c, System.currentTimeMillis() + Store.snooze(c) * 60_000L, pending(c, id, SNOOZED))

    fun cancel(c: Context, id: Int) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.cancel(pending(c, id, FIRE))
        am.cancel(pending(c, id, SNOOZED))
        NotificationManagerCompat.from(c).cancel(id)
    }

    fun rescheduleAll(c: Context) = Store.reminders(c).forEach { schedule(c, it) }
}

private fun channel(c: Context, sound: Boolean, vibrate: Boolean, uri: String = ""): String {
    val custom = sound && uri.isNotEmpty()
    val id = "reminders_s${if (sound) 1 else 0}_v${if (vibrate) 1 else 0}" + if (custom) "_${uri.hashCode()}" else ""
    val name = "Reminders" + (if (custom) " (apni sound)" else "") + (if (sound) "" else " (silent)") + (if (vibrate) "" else " (no vibration)")
    val ch = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH)
    if (!sound) ch.setSound(null, null)
    if (custom) {
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
        ch.setSound(Uri.parse(uri), attributes)
    }
    ch.enableVibration(vibrate)
    c.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    return id
}

private fun show(c: Context, r: Reminder) {
    val list = r.messages.ifEmpty { presetMessages(r.category, r.title) }
    val text = if (list.isEmpty()) r.note.ifBlank { "${r.category} ka waqt ho gaya" }
    else list[if (r.rotate) r.messageIndex % list.size else 0]

    val open = PendingIntent.getActivity(
        c, r.id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )
    val input = RemoteInput.Builder(KEY_REASON).setLabel("Kyun nahi? Reason likho").build()
    val reason = NotificationCompat.Action.Builder(0, "Reason", Scheduler.action(c, r.id, REASON))
        .addRemoteInput(input)
        .setAllowGeneratedReplies(false)
        .build()

    val n = NotificationCompat.Builder(c, channel(c, r.sound, r.vibrate, r.soundUri))
        .setSmallIcon(R.drawable.ic_notify)
        .setContentTitle(r.title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(open)
        .setAutoCancel(true)
        .addAction(0, doneLabel(r.category), Scheduler.action(c, r.id, DONE))
        .addAction(reason)
        .addAction(0, "Baad", Scheduler.action(c, r.id, SNOOZE))
        .build()
    post(c, r.id, n)
}

private fun post(c: Context, id: Int, n: android.app.Notification) {
    try {
        NotificationManagerCompat.from(c).notify(id, n)
    } catch (_: SecurityException) {
        // Notification permission not granted.
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val r = Store.find(c, intent.getIntExtra("id", -1)) ?: return
        val manager = NotificationManagerCompat.from(c)
        when (intent.action) {
            FIRE -> {
                if (!r.enabled) return
                show(c, r)
                val updated = r.copy(
                    messageIndex = if (r.rotate) r.messageIndex + 1 else r.messageIndex,
                    enabled = r.repeat != "once",
                )
                Store.save(c, updated)
                Scheduler.schedule(c, updated)
            }
            // messageIndex already moved on, so step back to repeat the same message.
            SNOOZED -> show(c, r.copy(messageIndex = maxOf(0, r.messageIndex - 1)))
            DONE -> {
                Store.log(c, r, true, "")
                manager.cancel(r.id)
            }
            SNOOZE -> {
                manager.cancel(r.id)
                Scheduler.snooze(c, r.id)
            }
            REASON -> {
                val text = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_REASON)?.toString()?.trim().orEmpty()
                Store.log(c, r, false, text)
                // Replacing the notification stops the reply spinner.
                val saved = NotificationCompat.Builder(c, channel(c, false, false))
                    .setSmallIcon(R.drawable.ic_notify)
                    .setContentTitle(r.title)
                    .setContentText("Reason save ho gaya")
                    .setTimeoutAfter(4000)
                    .build()
                post(c, r.id, saved)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) = Scheduler.rescheduleAll(c)
}
