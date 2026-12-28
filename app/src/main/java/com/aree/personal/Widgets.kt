package com.aree.personal

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

abstract class AreeWidget : AppWidgetProvider() {
    abstract fun content(c: Context): Triple<String, String, String>

    override fun onUpdate(c: Context, manager: AppWidgetManager, ids: IntArray) {
        val (label, big, small) = content(c)
        val views = RemoteViews(c.packageName, R.layout.widget)
        views.setTextViewText(R.id.widget_label, label)
        views.setTextViewText(R.id.widget_big, big)
        views.setTextViewText(R.id.widget_small, small)
        views.setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
        )
        manager.updateAppWidget(ids, views)
    }
}

class NextReminderWidget : AreeWidget() {
    override fun content(c: Context): Triple<String, String, String> {
        val next = Store.reminders(c).filter { it.enabled }
            .mapNotNull { r -> r.nextTrigger()?.let { it to r } }.minByOrNull { it.first }
            ?: return Triple("Agla reminder", "Koi nahi", "Aree kholo")
        return Triple("Agla reminder", next.second.title, SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(next.first)))
    }
}

class NamazWidget : AreeWidget() {
    override fun content(c: Context): Triple<String, String, String> {
        val day = prayerDay(c)
        val next = day.firstOrNull { !it.done }?.name
        return Triple("Aaj ki namaz", "${day.count { it.done }} / 5", next?.let { "Baqi: $it" } ?: "Sab poori")
    }
}

class DateWidget : AreeWidget() {
    override fun content(c: Context) = Triple(
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()),
        SimpleDateFormat("d MMMM", Locale.getDefault()).format(Date()),
        hijriToday(c),
    )
}

fun updateWidgets(c: Context) {
    val manager = AppWidgetManager.getInstance(c)
    listOf(NextReminderWidget(), NamazWidget(), DateWidget()).forEach {
        val ids = manager.getAppWidgetIds(ComponentName(c, it.javaClass))
        if (ids.isNotEmpty()) it.onUpdate(c, manager, ids)
    }
}
