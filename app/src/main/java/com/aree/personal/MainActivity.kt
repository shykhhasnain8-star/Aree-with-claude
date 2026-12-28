package com.aree.personal

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Palette(
    val name: String, val bg: Long, val card: Long, val primary: Long,
    val secondary: Long, val text: Long, val dark: Boolean = false,
)

val THEMES = listOf(
    Palette("Rose", 0xFFFFF1F3, 0xFFFFFFFF, 0xFFB8506B, 0xFFF2B5C4, 0xFF3D1F27),
    Palette("Warm Sand", 0xFFF7EFE2, 0xFFFFFBF4, 0xFF9C6B3C, 0xFFE3C9A0, 0xFF3B2B1B),
    Palette("Olive", 0xFFF1F2E4, 0xFFFCFCF4, 0xFF66702F, 0xFFCBD29A, 0xFF25290F),
    Palette("Lavender", 0xFFF3EEFC, 0xFFFFFFFF, 0xFF7457B3, 0xFFD3C3F2, 0xFF281C45),
    Palette("Peach", 0xFFFFF0E8, 0xFFFFFAF7, 0xFFC4623C, 0xFFFFC4A8, 0xFF43210F),
    Palette("Sky Blue", 0xFFEAF5FD, 0xFFFFFFFF, 0xFF2F77B0, 0xFFB5DBF5, 0xFF102E45),
    Palette("Teal", 0xFF0E2A2C, 0xFF17393C, 0xFF5CD0C5, 0xFF2D6A68, 0xFFE4F7F4, true),
    Palette("Burgundy", 0xFF2A0C15, 0xFF3E1521, 0xFFF09AAE, 0xFF7A2A41, 0xFFFDE9ED, true),
    Palette("Emerald", 0xFF08241A, 0xFF113527, 0xFF6FD9A4, 0xFF1F6347, 0xFFE6F8EE, true),
    Palette("Midnight", 0xFF0F1226, 0xFF1B2040, 0xFF9DB0FF, 0xFF3B4587, 0xFFECEEFF, true),
    Palette("Sunset Gold", 0xFF231708, 0xFF382611, 0xFFFFC35C, 0xFF7A531A, 0xFFFFF2DA, true),
    Palette("Charcoal Coral", 0xFF17181B, 0xFF25272C, 0xFFFF8A75, 0xFF5B3A36, 0xFFF4F1EF, true),
)

private fun scheme(p: Palette): ColorScheme {
    val onPrimary = if (p.dark) Color(p.bg) else Color.White
    val base = if (p.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = Color(p.primary), onPrimary = onPrimary,
        secondary = Color(p.secondary), secondaryContainer = Color(p.secondary),
        onSecondaryContainer = Color(p.text),
        primaryContainer = Color(p.secondary), onPrimaryContainer = Color(p.text),
        background = Color(p.bg), onBackground = Color(p.text),
        surface = Color(p.card), onSurface = Color(p.text), onSurfaceVariant = Color(p.text),
        surfaceVariant = Color(p.card),
        surfaceContainer = Color(p.card), surfaceContainerHigh = Color(p.card),
        surfaceContainerHighest = Color(p.card), surfaceContainerLow = Color(p.card),
    )
}

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var theme by remember { mutableIntStateOf(Store.theme(this)) }
            var onboarded by remember { mutableStateOf(Store.onboarded(this)) }
            MaterialTheme(colorScheme = scheme(THEMES[theme.coerceIn(THEMES.indices)]), typography = rememberAreeType()) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Backdrop()
                    Box(Modifier.safeDrawingPadding()) {
                        if (!onboarded) {
                            Welcome { Store.setOnboarded(this@MainActivity); onboarded = true }
                        } else {
                            Main(tick, theme, { tick++ }) { theme = it; Store.setTheme(this@MainActivity, it) }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!Lock.picking) Lock.unlocked = false
    }

    override fun onResume() {
        super.onResume()
        Scheduler.rescheduleAll(this)
        tick++ // reload data changed from notification buttons
        Cloud.sync(this) { tick++ }
    }
}

@Composable
fun Welcome(onStart: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onStart() }
    LaunchedEffect(Unit) { visible = true }
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(colors.background, colors.secondary))),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { it / 3 }) {
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Logo(140)
                Spacer(Modifier.height(24.dp))
                Text(
                    "Everything for u my heart", style = MaterialTheme.typography.displaySmall,
                    color = colors.primary, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Aap ke reminders, apne messages ke saath. Yaad dilane ke liye notification ki ijazat chahiye.",
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(32.dp))
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else onStart()
                }) { Text("Get Started") }
            }
        }
    }
}

@Composable
fun Main(tick: Int, theme: Int, refresh: () -> Unit, onTheme: (Int) -> Unit) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val reminders = remember(tick) { Store.reminders(context).sortedBy { it.hour * 60 + it.minute } }

    val current = editing
    if (current != null) {
        Editor(current, isNew = reminders.none { it.id == current.id }) { editing = null; refresh() }
        return
    }

    fun newReminder() {
        val now = Calendar.getInstance()
        editing = Reminder(
            Store.nextId(context), "Gym", "", "", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
            "daily", emptySet(), now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH),
            true, emptyList(), true, 0, true, true,
        )
    }

    var more by remember { mutableIntStateOf(0) }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                listOf("🏠" to "Home", "⏰" to "Alarms", "🖼" to "Gallery", "📖" to "Notes", "✨" to "More")
                    .forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(tab == i, { tab = i }, { Text(icon, fontSize = 20.sp) }, label = { Text(label) })
                    }
            }
        },
        floatingActionButton = {
            if (tab < 2) FloatingActionButton(onClick = { newReminder() }) { Text("+", fontSize = 28.sp) }
        },
    ) { padding ->
        Box(Modifier.padding(padding).padding(horizontal = 16.dp).fillMaxSize()) {
            Crossfade(tab, label = "tab") { shown ->
                when (shown) {
                    0 -> Home(reminders) { tab = it }
                    1 -> ReminderList(reminders, { editing = it }) {
                        Store.edit(context, it); Scheduler.schedule(context, it); refresh(); Cloud.sync(context)
                    }
                    2 -> Gallery()
                    3 -> Notes()
                    else -> Column {
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Themes", "History", "Account").forEachIndexed { i, label ->
                                FilterChip(more == i, { more = i }, { Text(label) })
                            }
                        }
                        when (more) {
                            0 -> Themes(theme, onTheme)
                            1 -> History(remember(tick) { Store.history(context) })
                            else -> Account(refresh)
                        }
                    }
                }
            }
        }
    }
}

private fun time(h: Int, m: Int): String {
    val hour = if (h % 12 == 0) 12 else h % 12
    return String.format(Locale.US, "%d:%02d %s", hour, m, if (h < 12) "AM" else "PM")
}

@Composable
fun Heading(text: String) =
    Text(text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(vertical = 16.dp))

@Composable
fun Tile(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val base = Modifier.fillMaxWidth().padding(bottom = 12.dp).animateContentSize()
    Card(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun Home(reminders: List<Reminder>, open: (Int) -> Unit) {
    val upcoming = reminders.filter { it.enabled }
        .mapNotNull { r -> r.nextTrigger()?.let { it to r } }.sortedBy { it.first }
    val colors = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 16.dp).clip(RoundedCornerShape(32.dp))
                    .background(Brush.linearGradient(listOf(colors.primary, colors.secondary)))
                    .padding(24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), color = colors.onPrimary)
                        Text("Assalam o Alaikum", style = MaterialTheme.typography.headlineMedium, color = colors.onPrimary)
                    }
                    Logo(56, colors.onPrimary)
                }
                Spacer(Modifier.height(20.dp))
                val next = upcoming.firstOrNull()
                Text(if (next == null) "Koi reminder nahi" else "Agla reminder", color = colors.onPrimary)
                if (next != null) {
                    Text(next.second.title, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimary)
                    Text(SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(next.first)), color = colors.onPrimary)
                }
            }
            val tiles = listOf(
                Triple("⏰", "Reminders", 1), Triple("🖼", "Private Gallery", 2),
                Triple("📖", "Shayari & Notes", 3), Triple("🎨", "Themes", 4),
            )
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (icon, label, target) ->
                        Box(Modifier.weight(1f)) {
                            Tile(onClick = { open(target) }) {
                                Text(icon, fontSize = 32.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
            if (upcoming.size > 1) Heading("Aage kya hai")
        }
        items(upcoming.drop(1).take(5)) { (at, r) ->
            Tile {
                Text(r.title, style = MaterialTheme.typography.titleLarge)
                Text(r.category + " • " + SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(at)))
            }
        }
    }
}

@Composable
fun ReminderList(reminders: List<Reminder>, onEdit: (Reminder) -> Unit, onChange: (Reminder) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
        item { Heading("Reminders") }
        items(reminders, key = { it.id }) { r ->
            Tile(onClick = { onEdit(r) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(time(r.hour, r.minute), fontSize = 24.sp)
                        Text("${r.title} • ${r.category}")
                    }
                    Switch(r.enabled, { onChange(r.copy(enabled = it)) })
                }
            }
        }
    }
}

@Composable
fun History(entries: List<Entry>) {
    LazyColumn {
        item {
            Heading("History")
            if (entries.isEmpty()) Text("Notification ke buttons dabaoge to yahan record aayega.")
        }
        items(entries) { e ->
            Tile {
                Text((if (e.done) "✅ " else "✍️ ") + e.title, fontSize = 18.sp)
                Text(SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(e.time)))
                if (!e.done) Text("Reason: " + e.reason.ifBlank { "(khali)" })
            }
        }
    }
}

@Composable
fun Themes(selected: Int, onSelect: (Int) -> Unit) {
    LazyColumn {
        item { Heading("Themes") }
        itemsIndexed(THEMES) { i, p ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(24.dp))
                    .background(Color(p.bg)).clickable { onSelect(i) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(p.name, color = Color(p.text), modifier = Modifier.weight(1f))
                listOf(p.card, p.secondary, p.primary).forEach {
                    Box(Modifier.padding(start = 6.dp).size(24.dp).clip(CircleShape).background(Color(it)))
                }
                Text(if (i == selected) "  ✓" else "     ", color = Color(p.text))
            }
        }
    }
}

@Composable
private fun Chips(options: List<String>, selected: (String) -> Boolean, onClick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(selected(it), { onClick(it) }, { Text(it) }) }
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

@Composable
fun Editor(initial: Reminder, isNew: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    var r by remember { mutableStateOf(initial) }
    var messages by remember { mutableStateOf(initial.messages.joinToString("\n")) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val repeats = mapOf("Daily" to "daily", "Aik baar" to "once", "Chune hue din" to "days")
    val week = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    BackHandler(onBack = close)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Heading(if (isNew) "Naya reminder" else "Reminder edit karo")
        Chips(CATEGORIES, { it == r.category }) { r = r.copy(category = it) }
        if (r.category == "Namaz") {
            Chips(listOf("Fajr", "Zuhr", "Asr", "Maghrib", "Isha"), { it == r.title }) { r = r.copy(title = it) }
        }
        OutlinedTextField(r.title, { r = r.copy(title = it) }, Modifier.fillMaxWidth(), label = { Text("Title") })
        OutlinedTextField(r.note, { r = r.copy(note = it) }, Modifier.fillMaxWidth(), label = { Text("Description") })
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            TimePickerDialog(context, { _, h, m -> r = r.copy(hour = h, minute = m) }, r.hour, r.minute, false).show()
        }) { Text("Time: " + time(r.hour, r.minute)) }
        Chips(repeats.keys.toList(), { repeats[it] == r.repeat }) { r = r.copy(repeat = repeats.getValue(it)) }
        if (r.repeat == "once") {
            OutlinedButton(onClick = {
                DatePickerDialog(context, { _, y, m, d -> r = r.copy(year = y, month = m, day = d) }, r.year, r.month, r.day).show()
            }) { Text("Date: ${r.day}/${r.month + 1}/${r.year}") }
        }
        if (r.repeat == "days") {
            Chips(week, { (week.indexOf(it) + 1) in r.days }) {
                val d = week.indexOf(it) + 1
                r = r.copy(days = if (d in r.days) r.days - d else r.days + d)
            }
        }
        OutlinedTextField(
            messages, { messages = it }, Modifier.fillMaxWidth(), minLines = 3,
            label = { Text("Apne messages (khali = tayyar messages)") },
        )
        Toggle("Messages badal badal kar aayen", r.rotate) { r = r.copy(rotate = it) }
        Toggle("Sound", r.sound) { r = r.copy(sound = it) }
        Toggle("Vibration", r.vibrate) { r = r.copy(vibrate = it) }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            val saved = r.copy(
                title = r.title.trim().ifBlank { r.category },
                messages = messages.lines().map { it.trim() }.filter { it.isNotEmpty() },
                enabled = true,
            )
            if (saved.nextTrigger() == null) {
                error = if (saved.repeat == "days") "Kam az kam aik din chuno." else "Aane wala date/time chuno."
            } else {
                Store.edit(context, saved)
                Scheduler.schedule(context, saved)
                Cloud.sync(context)
                close()
            }
        }) { Text("Save") }
        TextButton(onClick = close) { Text("Cancel") }
        if (!isNew) TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Reminder delete karein?") },
            confirmButton = {
                TextButton(onClick = {
                    Scheduler.cancel(context, initial.id)
                    Store.delete(context, initial.id)
                    Cloud.sync(context)
                    close()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
