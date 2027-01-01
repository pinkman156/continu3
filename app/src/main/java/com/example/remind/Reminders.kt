package com.example.remind

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import com.example.MainActivity
import com.example.R
import com.example.data.ContinueDatabase
import com.example.data.ReminderEntity
import com.example.data.ReminderRules
import com.example.data.SlotEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Sets one alarm per reminder. Safe to call any time: it replaces whatever was set before. */
object Reminders {
    private const val CHANNEL = "reminders"
    const val SNOOZE_MS = 10 * 60_000L

    suspend fun setAll(context: Context) {
        val dao = ContinueDatabase.getInstance(context).continueDao()
        val active = dao.slots().filter { !it.isArchived }.map { it.id }.toSet()
        dao.reminders().forEach { if (it.slotId in active) set(context, it) else cancel(context, it.id) }
    }

    fun set(context: Context, reminder: ReminderEntity) {
        val at = if (reminder.enabled) ReminderRules.next(ZonedDateTime.now(), reminder.minuteOfDay, reminder.daysMask) else null
        if (at == null) return cancel(context, reminder.id)
        alarm(context, at.toInstant().toEpochMilli(), fire(context, reminder.id))
    }

    fun cancel(context: Context, reminderId: String) =
        context.getSystemService(AlarmManager::class.java).cancel(fire(context, reminderId))

    private fun alarm(context: Context, at: Long, what: PendingIntent) =
        context.getSystemService(AlarmManager::class.java)
            .setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, what)

    private fun fire(context: Context, reminderId: String) = broadcast(context, ReminderReceiver.FIRE, reminderId)

    private fun broadcast(context: Context, action: String, id: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ReminderReceiver::class.java).setAction(action).setData(Uri.fromParts("continue", id, null)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun snooze(context: Context, slotId: String) {
        clear(context, slotId)
        alarm(context, System.currentTimeMillis() + SNOOZE_MS, broadcast(context, ReminderReceiver.AGAIN, slotId))
    }

    fun clear(context: Context, slotId: String) =
        context.getSystemService(NotificationManager::class.java).cancel(slotId, 1)

    /** Only ever the slot's name. Nothing from a card may go in here. */
    fun notify(context: Context, slot: SlotEntity) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_SLOT)
                .setData(Uri.fromParts("continue", slot.id, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val again = Notification.Action.Builder(
            null, "In 10 minutes", broadcast(context, ReminderReceiver.SNOOZE, slot.id)
        ).build()
        manager.notify(
            slot.id, 1,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_continue)
                .setContentTitle(slot.title)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(again)
                .build()
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.schemeSpecificPart
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = ContinueDatabase.getInstance(context).continueDao()
                when (intent.action) {
                    FIRE -> dao.reminder(id.orEmpty())?.let { r ->
                        Reminders.set(context, r)
                        dao.slot(r.slotId)?.takeIf { r.enabled && !it.isArchived }?.let { Reminders.notify(context, it) }
                    }
                    SNOOZE -> Reminders.snooze(context, id.orEmpty())
                    AGAIN -> dao.slot(id.orEmpty())?.takeIf { !it.isArchived }?.let { Reminders.notify(context, it) }
                    // Restart, update, or the clock changed.
                    else -> Reminders.setAll(context)
                }
            } catch (e: Exception) {
                Log.e("Continue", "reminder", e)
            } finally {
                done.finish()
            }
        }
    }

    companion object {
        const val FIRE = "app.continu3.FIRE"
        const val SNOOZE = "app.continu3.SNOOZE"
        const val AGAIN = "app.continu3.AGAIN"
    }
}
