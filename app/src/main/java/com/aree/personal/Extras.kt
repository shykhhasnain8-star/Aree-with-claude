package com.aree.personal

import android.app.DatePickerDialog
import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun extra(c: Context) = c.getSharedPreferences("aree_extra", Context.MODE_PRIVATE)

private val HIJRI_MONTHS = listOf(
    "Muharram", "Safar", "Rabi ul Awwal", "Rabi ul Akhir", "Jamadi ul Awwal", "Jamadi ul Akhir",
    "Rajab", "Shaban", "Ramazan", "Shawwal", "Zil Qadah", "Zil Hijjah",
)

/** Calculated calendar; [hijriShift] corrects it to the local moon sighting. */
fun hijriToday(c: Context): String {
    val d = HijrahDate.from(LocalDate.now().plusDays(extra(c).getInt("hijriShift", 0).toLong()))
    return "${d.get(ChronoField.DAY_OF_MONTH)} ${HIJRI_MONTHS[d.get(ChronoField.MONTH_OF_YEAR) - 1]} ${d.get(ChronoField.YEAR)}"
}

private data class Item(val id: Long, val text: String, val detail: String, val date: Long, val done: Boolean)

private fun items(c: Context, kind: String): List<Item> {
    val a = JSONArray(extra(c).getString(kind, "[]"))
    return (0 until a.length()).map { a.getJSONObject(it) }
        .map { Item(it.getLong("id"), it.getString("text"), it.getString("detail"), it.getLong("date"), it.getBoolean("done")) }
}

private fun save(c: Context, kind: String, list: List<Item>) {
    val a = JSONArray(list.map {
        JSONObject().put("id", it.id).put("text", it.text).put("detail", it.detail).put("date", it.date).put("done", it.done)
    })
    extra(c).edit().putString(kind, a.toString()).apply()
}

private fun day(time: Long) = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(time))

private val FEATURES = listOf(
    "Messages" to "Har reminder ke tayyar messages",
    "Music" to "Apne gaane, background mein bhi",
    "Backup" to "Google Drive par backup aur restore",
    "Namaz" to "Aaj ki namazein, streak, mahine ki report",
    "Calendar" to "Mahine ka namaz calendar",
    "Hifz" to "Sabaq, sabqi aur manzil",
    "Tasbeeh" to "Zikr counter",
    "Gym log" to "Workout ka record",
    "Reasons" to "Haftay ki report",
    "Mood" to "Aaj dil kaisa hai",
    "Goals" to "Apne maqasid",
    "Countdown" to "Khaas dinon ki ginti",
    "Khat" to "Future mein khulne wale khat",
    "Pani" to "Glass ginti aur reminders",
    "Hijri" to "Islami tareekh",
)

@Composable
fun Features(open: String?, onOpen: (String?) -> Unit) {
    if (open == null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Heading("Aur bhi bohat kuch")
            FEATURES.forEach { (name, text) ->
                Tile(onClick = { onOpen(name) }) {
                    Text(name, style = MaterialTheme.typography.titleLarge)
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        return
    }
    BackHandler { onOpen(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TextButton(onClick = { onOpen(null) }) { Text("Wapas") }
        Heading(open)
        when (open) {
            "Messages" -> MessagesPage()
            "Music" -> MusicPage()
            "Backup" -> BackupPage()
            "Namaz" -> NamazPage()
            "Calendar" -> CalendarPage()
            "Hifz" -> ItemsPage("hifz", "Kya parha", listOf("Sabaq", "Sabqi", "Manzil"))
            "Tasbeeh" -> Tasbeeh()
            "Gym log" -> ItemsPage("gym", "Exercise, sets, weight", listOf("Chest", "Back", "Legs", "Arms", "Cardio"))
            "Reasons" -> Reasons()
            "Mood" -> ItemsPage("mood", "Kyun? (likho)", listOf("Khush", "Sukoon", "Thaka hua", "Udaas", "Ghussa"))
            "Goals" -> ItemsPage("goals", "Naya goal", checkable = true)
            "Countdown" -> ItemsPage("countdown", "Kis din ki ginti", pickDate = true)
            "Khat" -> ItemsPage("letters", "Apna khat likho", pickDate = true, sealed = true)
            "Pani" -> Water()
            else -> Hijri()
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun dayKey(c: Calendar): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)

/** Prayers marked per day, from history. A day runs from Fajr to the next Fajr. */
private fun namazDays(c: Context): Map<String, Set<String>> {
    val fajr = Store.reminders(c).firstOrNull { it.category == "Namaz" && it.title.contains("Fajr", true) }
    val shift = fajr?.let { (it.hour * 60 + it.minute) * 60_000L } ?: 0L
    return Store.history(c).filter { it.done && it.category == "Namaz" }
        .groupBy { dayKey(Calendar.getInstance().apply { timeInMillis = it.time - shift }) }
        .mapValues { (_, list) -> PRAYERS.filter { p -> list.any { it.title.contains(p, true) } }.toSet() }
}

@Composable
private fun NamazPage() {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    PrayerCard { version++ }
    val days = remember(version) { namazDays(context) }
    val cursor = Calendar.getInstance()
    if (days[dayKey(cursor)]?.size != 5) cursor.add(Calendar.DAY_OF_YEAR, -1)
    var streak = 0
    while (days[dayKey(cursor)]?.size == 5) {
        streak++
        cursor.add(Calendar.DAY_OF_YEAR, -1)
    }
    val month = dayKey(Calendar.getInstance()).take(7)
    val marks = days.filterKeys { it.startsWith(month) }.values.map { it.size }
    Tile {
        Text("Streak: $streak din", style = MaterialTheme.typography.headlineSmall)
        Text("Is mahine ${marks.sum()} namazein, ${marks.count { it == 5 }} poore din")
    }
}

@Composable
private fun CalendarPage() {
    val context = LocalContext.current
    var offset by remember { mutableIntStateOf(0) }
    val days = remember { namazDays(context) }
    val month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, offset) }
    val blanks = month.get(Calendar.DAY_OF_WEEK) - 1
    val cells = List(blanks) { 0 } + (1..month.getActualMaximum(Calendar.DAY_OF_MONTH)).toList()
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { offset-- }) { Text("Pichla") }
        Text(SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.time), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { offset++ }) { Text("Agla") }
    }
    cells.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            (week + List(7 - week.size) { 0 }).forEach { d ->
                val count = if (d == 0) 0 else
                    days[dayKey((month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, d) })]?.size ?: 0
                Box(
                    Modifier.weight(1f).aspectRatio(1f).padding(3.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = count / 6f)),
                    contentAlignment = Alignment.Center,
                ) { if (d > 0) Text("$d") }
            }
        }
    }
    Text("Jitna gehra rang, utni zyada namazein.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ItemsPage(
    kind: String, hint: String, tags: List<String> = emptyList(),
    checkable: Boolean = false, pickDate: Boolean = false, sealed: Boolean = false,
) {
    val context = LocalContext.current
    var list by remember(kind) { mutableStateOf(items(context, kind)) }
    var text by remember(kind) { mutableStateOf("") }
    var tag by remember(kind) { mutableStateOf(tags.firstOrNull().orEmpty()) }
    var date by remember(kind) { mutableLongStateOf(System.currentTimeMillis() + 86_400_000L) }
    fun store(new: List<Item>) { list = new; save(context, kind, new) }

    if (tags.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tags.forEach { FilterChip(it == tag, { tag = it }, { Text(it) }) }
        }
    }
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(hint) }, minLines = if (sealed) 5 else 1)
    if (pickDate) {
        OutlinedButton(onClick = {
            val c = Calendar.getInstance().apply { timeInMillis = date }
            DatePickerDialog(context, { _, y, m, d ->
                date = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }.timeInMillis
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }) { Text((if (sealed) "Khulne ki date: " else "Date: ") + day(date)) }
    }
    MagneticButton("Save", Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        if (text.isBlank() && tags.isEmpty()) return@MagneticButton
        val now = System.currentTimeMillis()
        store(listOf(Item(now, text.trim(), tag, if (pickDate) date else now, false)) + list)
        text = ""
    }
    list.forEach { item ->
        val locked = sealed && System.currentTimeMillis() < item.date
        val daysLeft = (item.date - System.currentTimeMillis() + 86_399_999L) / 86_400_000L
        Tile {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (item.detail.isNotEmpty()) Text(item.detail, style = MaterialTheme.typography.titleMedium)
                    Text(if (locked) "Band khat" else item.text)
                    Text(day(item.date), style = MaterialTheme.typography.labelSmall)
                    if (kind == "countdown" || locked) {
                        Text(if (daysLeft > 0) "$daysLeft din baqi" else "Aa gaya!", style = MaterialTheme.typography.titleLarge)
                    }
                }
                if (checkable) SquashToggle(item.done) { on -> store(list.map { if (it.id == item.id) it.copy(done = on) else it }) }
                TextButton(onClick = { store(list.filter { it.id != item.id }) }) { Text("Hatao") }
            }
        }
    }
}

@Composable
private fun Tasbeeh() {
    val context = LocalContext.current
    val view = LocalView.current
    val names = listOf("SubhanAllah", "Alhamdulillah", "Allahu Akbar", "Astaghfirullah", "Durood")
    var zikr by remember { mutableStateOf(names[0]) }
    var count by remember(zikr) { mutableIntStateOf(extra(context).getInt("zikr_$zikr", 0)) }
    fun set(value: Int) { count = value; extra(context).edit().putInt("zikr_$zikr", value).apply() }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { FilterChip(it == zikr, { zikr = it }, { Text(it) }) }
    }
    Box(
        Modifier.fillMaxWidth().padding(24.dp).aspectRatio(1f).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable {
                set(count + 1)
                view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= 30 && count % 33 == 0) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP
                )
            },
        contentAlignment = Alignment.Center,
    ) { Text("$count", style = MaterialTheme.typography.displayLarge) }
    HoldButton("Reset karne ke liye dabaye rakho") { set(0) }
}

@Composable
private fun Reasons() {
    val context = LocalContext.current
    val week = Store.history(context).filter { it.time > System.currentTimeMillis() - 7 * 86_400_000L }
    val missed = week.filter { !it.done }
    Tile {
        Text("Pichle 7 din", style = MaterialTheme.typography.titleLarge)
        Text("${week.size - missed.size} kiye, ${missed.size} par reason diya")
    }
    missed.groupBy { it.category }.forEach { (category, entries) ->
        Tile {
            Text("$category: ${entries.size}", style = MaterialTheme.typography.titleLarge)
            entries.forEach { Text("${day(it.time)}: ${it.reason}") }
        }
    }
}

@Composable
private fun Water() {
    val context = LocalContext.current
    val key = "water_" + dayKey(Calendar.getInstance())
    var glasses by remember { mutableIntStateOf(extra(context).getInt(key, 0)) }
    var message by remember { mutableStateOf("") }
    LiquidHeart((glasses / 8f).coerceAtMost(1f), Modifier.size(200.dp).padding(8.dp))
    Text("$glasses / 8 glass", style = MaterialTheme.typography.titleLarge)
    MagneticButton("Aik glass piya", Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        glasses++
        extra(context).edit().putInt(key, glasses).apply()
    }
    MagneticButton("Har 2 ghante reminder lagao", Modifier.fillMaxWidth()) {
        if (Store.reminders(context).none { it.title == "Pani piyo" }) {
            val now = Calendar.getInstance()
            (10..20 step 2).forEach { hour ->
                val r = Reminder(
                    Store.nextId(context), "Daily Routine", "Pani piyo", "", hour, 0, "daily", emptySet(),
                    now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH),
                    true, listOf("Pani pee lo"), false, 0, true, true,
                )
                Store.edit(context, r)
                Scheduler.schedule(context, r)
            }
            message = "10 AM se 8 PM tak lag gaye. Alarms mein badal sakte ho."
        } else message = "Pehle se lage hue hain."
    }
    Text(message, Modifier.padding(top = 8.dp))
}

@Composable
private fun Hijri() {
    val context = LocalContext.current
    var shift by remember { mutableIntStateOf(extra(context).getInt("hijriShift", 0)) }
    Tile { Text(remember(shift) { hijriToday(context) }, style = MaterialTheme.typography.headlineMedium) }
    Text("Chand ke mutabiq theek karo:")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(-2, -1, 0, 1).forEach {
            FilterChip(it == shift, {
                extra(context).edit().putInt("hijriShift", it).apply()
                shift = it
            }, { Text("$it din") })
        }
    }
}
