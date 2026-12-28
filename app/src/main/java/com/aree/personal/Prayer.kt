package com.aree.personal

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Calendar

val PRAYERS = listOf("Fajr", "Zuhr", "Asr", "Maghrib", "Isha")

data class Prayer(val name: String, val reminder: Reminder?, val reached: Boolean, val done: Boolean)

/** A prayer day runs from one Fajr to the next, using the person's own times. */
fun prayerDay(c: Context, now: Long = System.currentTimeMillis()): List<Prayer> {
    val reminders = Store.reminders(c).filter { it.category == "Namaz" }
    fun find(name: String) = reminders.firstOrNull { it.title.contains(name, ignoreCase = true) }
    val fajr = find("Fajr") ?: return PRAYERS.map { Prayer(it, find(it), false, false) }

    fun at(r: Reminder, day: Long) = Calendar.getInstance().apply {
        timeInMillis = day
        set(Calendar.HOUR_OF_DAY, r.hour)
        set(Calendar.MINUTE, r.minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = at(fajr, now).apply { if (timeInMillis > now) add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
    val history = Store.history(c)
    return PRAYERS.map { name ->
        val r = find(name) ?: return@map Prayer(name, null, false, false)
        val time = at(r, start).apply { if (timeInMillis < start) add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        val done = history.any {
            it.done && it.category == "Namaz" && it.title.contains(name, ignoreCase = true) && it.time >= time
        }
        Prayer(name, r, now >= time, done)
    }
}

fun allPrayed(day: List<Prayer>) = day.all { it.done }

/** Heart that fills with each prayer, plus a checklist to mark them. */
@Composable
fun PrayerCard(changed: () -> Unit = {}) {
    val context = LocalContext.current
    var day by remember { mutableStateOf(prayerDay(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            day = prayerDay(context)
            delay(2000)
        }
    }
    val count = day.count { it.done }
    Tile {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiquidHeart(count / 5f, Modifier.size(96.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("$count / 5 namaz", style = MaterialTheme.typography.headlineSmall)
                Text(if (count == 5) "Gallery Fajr tak khuli hai" else "Paanchon poori hon to gallery khulegi")
            }
        }
        day.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (p.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(p.name, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
                when {
                    p.reminder == null -> Text("Time set karo")
                    p.done -> Text("Parh li")
                    p.reached -> FilledTonalButton(onClick = {
                        Store.log(context, p.reminder, true, "")
                        day = prayerDay(context)
                        Cloud.sync(context)
                        changed()
                    }) { Text("Parh li") }
                    else -> Text("Abhi waqt nahi")
                }
            }
        }
    }
}
