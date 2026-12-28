package com.aree.personal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

val CATEGORIES = listOf("Namaz", "Gym", "Daily Routine", "Madarsa", "Hifz", "Wake-up", "Sleep", "Custom")

fun doneLabel(category: String) = when (category) {
    "Namaz" -> "Parh li ✅"
    "Gym", "Madarsa" -> "Chale gaye ✅"
    "Wake-up" -> "Uth gaye ✅"
    "Sleep" -> "So rahe hain ✅"
    else -> "Ho gaya ✅"
}

data class Reminder(
    val id: Int,
    val category: String,
    val title: String,
    val note: String,
    val hour: Int,
    val minute: Int,
    val repeat: String,          // once | daily | days
    val days: Set<Int>,          // Calendar.SUNDAY..SATURDAY
    val year: Int,
    val month: Int,
    val day: Int,
    val enabled: Boolean,
    val messages: List<String>,
    val rotate: Boolean,
    val messageIndex: Int,
    val sound: Boolean,
    val vibrate: Boolean,
) {
    /** Next time this reminder should ring after [now], or null if never. */
    fun nextTrigger(now: Long = System.currentTimeMillis()): Long? {
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            if (repeat == "once") set(year, month, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (repeat == "once") return c.timeInMillis.takeIf { it > now }
        repeat(8) {
            val allowed = repeat == "daily" || c.get(Calendar.DAY_OF_WEEK) in days
            if (allowed && c.timeInMillis > now) return c.timeInMillis
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    fun toJson() = JSONObject()
        .put("id", id).put("category", category).put("title", title).put("note", note)
        .put("hour", hour).put("minute", minute).put("repeat", repeat)
        .put("days", JSONArray(days.toList()))
        .put("year", year).put("month", month).put("day", day)
        .put("enabled", enabled).put("messages", JSONArray(messages))
        .put("rotate", rotate).put("messageIndex", messageIndex)
        .put("sound", sound).put("vibrate", vibrate)

    companion object {
        fun fromJson(o: JSONObject): Reminder {
            val d = o.getJSONArray("days")
            val m = o.getJSONArray("messages")
            return Reminder(
                o.getInt("id"), o.getString("category"), o.getString("title"), o.getString("note"),
                o.getInt("hour"), o.getInt("minute"), o.getString("repeat"),
                (0 until d.length()).map { d.getInt(it) }.toSet(),
                o.getInt("year"), o.getInt("month"), o.getInt("day"),
                o.getBoolean("enabled"), (0 until m.length()).map { m.getString(it) },
                o.getBoolean("rotate"), o.getInt("messageIndex"),
                o.getBoolean("sound"), o.getBoolean("vibrate"),
            )
        }
    }
}

data class Entry(val title: String, val category: String, val time: Long, val done: Boolean, val reason: String)

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("aree", Context.MODE_PRIVATE)

    private fun array(c: Context, key: String) = JSONArray(prefs(c).getString(key, "[]"))

    @Synchronized
    fun reminders(c: Context): List<Reminder> {
        val a = array(c, "reminders")
        return (0 until a.length()).map { Reminder.fromJson(a.getJSONObject(it)) }
    }

    fun find(c: Context, id: Int) = reminders(c).firstOrNull { it.id == id }

    @Synchronized
    fun save(c: Context, r: Reminder) = write(c, reminders(c).filter { it.id != r.id } + r)

    @Synchronized
    fun delete(c: Context, id: Int) = write(c, reminders(c).filter { it.id != id })

    private fun write(c: Context, list: List<Reminder>) {
        prefs(c).edit().putString("reminders", JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    @Synchronized
    fun nextId(c: Context): Int {
        val id = prefs(c).getInt("nextId", 1)
        prefs(c).edit().putInt("nextId", id + 1).apply()
        return id
    }

    @Synchronized
    fun log(c: Context, r: Reminder, done: Boolean, reason: String) {
        val a = array(c, "history")
        a.put(
            JSONObject().put("title", r.title).put("category", r.category)
                .put("time", System.currentTimeMillis()).put("done", done).put("reason", reason)
        )
        while (a.length() > 500) a.remove(0)
        prefs(c).edit().putString("history", a.toString()).apply()
    }

    @Synchronized
    fun history(c: Context): List<Entry> {
        val a = array(c, "history")
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Entry(it.getString("title"), it.getString("category"), it.getLong("time"), it.getBoolean("done"), it.getString("reason"))
        }.reversed()
    }

    fun theme(c: Context) = prefs(c).getInt("theme", 0)
    fun setTheme(c: Context, i: Int) = prefs(c).edit().putInt("theme", i).apply()
    fun onboarded(c: Context) = prefs(c).getBoolean("onboarded", false)
    fun setOnboarded(c: Context) = prefs(c).edit().putBoolean("onboarded", true).apply()
}
