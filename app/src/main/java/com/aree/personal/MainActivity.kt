package com.aree.personal

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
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
            var entered by remember { mutableStateOf(Cloud.user() != null || Store.skippedSignIn(this)) }
            MaterialTheme(colorScheme = scheme(THEMES[theme.coerceIn(THEMES.indices)]), typography = rememberAreeType()) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Backdrop()
                    Box(Modifier.safeDrawingPadding()) {
                        val stage = if (!onboarded) 0 else if (!entered) 1 else 2
                        Crossfade(stage, animationSpec = tween(600), label = "stage") {
                            when (it) {
                                0 -> Welcome { Store.setOnboarded(this@MainActivity); onboarded = true }
                                1 -> SignInScreen { entered = true }
                                else -> Main(tick, theme, { tick++ }) { picked ->
                                    theme = picked
                                    Store.setTheme(this@MainActivity, picked)
                                }
                            }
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
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onStart() }
    var level by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { delay(300); level = 0.75f }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        LiquidHeart(level, Modifier.size(180.dp))
        Spacer(Modifier.height(32.dp))
        Text(
            "Everything for u my heart", Modifier.enter(), style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Text("Yaad dilane ke liye notification ki ijazat chahiye.", textAlign = TextAlign.Center)
        Spacer(Modifier.height(40.dp))
        MagneticButton("Get Started", Modifier.fillMaxWidth()) {
            if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else onStart()
        }
    }
}

private fun categoryIcon(category: String): ImageVector = when (category) {
    "Namaz" -> Icons.Rounded.Mosque
    "Gym" -> Icons.Rounded.FitnessCenter
    "Daily Routine" -> Icons.Rounded.Checklist
    "Madarsa" -> Icons.Rounded.School
    "Hifz" -> Icons.Rounded.AutoStories
    "Wake-up" -> Icons.Rounded.WbSunny
    "Sleep" -> Icons.Rounded.Bedtime
    else -> Icons.Rounded.Notifications
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        Modifier.size(52.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null) }
}

@Composable
fun Main(tick: Int, theme: Int, refresh: () -> Unit, onTheme: (Int) -> Unit) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var more by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val reminders = remember(tick) { Store.reminders(context).sortedBy { it.hour * 60 + it.minute } }

    fun newReminder() {
        val now = Calendar.getInstance()
        editing = Reminder(
            Store.nextId(context), "Gym", "", "", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
            "daily", emptySet(), now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH),
            true, emptyList(), true, 0, true, true,
        )
    }

    fun change(r: Reminder) {
        Store.edit(context, r)
        Scheduler.schedule(context, r)
        refresh()
        Cloud.sync(context)
    }

    fun remove(r: Reminder) {
        Scheduler.cancel(context, r.id)
        Store.delete(context, r.id)
        refresh()
        Cloud.sync(context)
    }

    AnimatedContent(
        editing,
        transitionSpec = {
            (slideInVertically(spring(0.8f, 300f)) { it / 4 } + fadeIn()) togetherWith fadeOut()
        },
        contentKey = { it?.id },
        label = "editor",
    ) { current ->
        if (current != null) {
            Editor(current, isNew = reminders.none { it.id == current.id }) { editing = null; refresh() }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    AnimatedContent(
                        tab,
                        transitionSpec = {
                            val side = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(spring(0.8f, 300f)) { side * it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -side * it / 3 } + fadeOut())
                        },
                        label = "tab",
                    ) { shown ->
                        when (shown) {
                            0 -> Home(reminders, refresh) { tab = it }
                            1 -> ReminderList(
                                reminders, { editing = it }, ::change, ::remove,
                                { change(it.copy(id = Store.nextId(context), key = java.util.UUID.randomUUID().toString())) },
                            )
                            2 -> Gallery()
                            3 -> Notes()
                            else -> Column(Modifier.fillMaxSize()) {
                                Spacer(Modifier.height(12.dp))
                                PillTabs(listOf("Themes", "History", "Settings", "Account"), more) { more = it }
                                Crossfade(more, label = "more") {
                                    when (it) {
                                        0 -> Themes(theme, onTheme)
                                        1 -> History(remember(tick) { Store.history(context) })
                                        2 -> Settings()
                                        else -> Account(refresh)
                                    }
                                }
                            }
                        }
                    }
                    if (tab < 2) {
                        MagneticButton(
                            "Naya", Modifier.align(Alignment.BottomEnd).padding(bottom = 12.dp), Icons.Rounded.Add,
                        ) { newReminder() }
                    }
                }
                Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    PillTabs(
                        listOf("Home", "Alarms", "Gallery", "Notes", "More"), tab,
                        listOf(
                            Icons.Rounded.Home, Icons.Rounded.Alarm, Icons.Rounded.PhotoLibrary,
                            Icons.Rounded.MenuBook, Icons.Rounded.Settings,
                        ),
                    ) { tab = it }
                }
            }
        }
    }
}

private fun time(h: Int, m: Int): String {
    val hour = if (h % 12 == 0) 12 else h % 12
    return String.format(Locale.US, "%d:%02d %s", hour, m, if (h < 12) "AM" else "PM")
}

private fun whenText(at: Long) = SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(at))

@Composable
fun Home(reminders: List<Reminder>, refresh: () -> Unit, open: (Int) -> Unit) {
    val upcoming = reminders.filter { it.enabled }
        .mapNotNull { r -> r.nextTrigger()?.let { it to r } }.sortedBy { it.first }
    val colors = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 16.dp).enter().clip(RoundedCornerShape(36.dp))
                    .background(Brush.linearGradient(listOf(colors.primary, colors.secondary)))
                    .padding(24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), color = colors.onPrimary)
                        Text("Assalam o Alaikum", style = MaterialTheme.typography.headlineMedium, color = colors.onPrimary)
                    }
                    Logo(60)
                }
                Spacer(Modifier.height(24.dp))
                val next = upcoming.firstOrNull()
                Text(if (next == null) "Koi reminder nahi" else "Agla reminder", color = colors.onPrimary)
                if (next != null) {
                    Text(next.second.title, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimary)
                    Text(whenText(next.first), color = colors.onPrimary)
                }
            }
        }
        item { PrayerCard(refresh) }
        item {
            val tiles = listOf(
                Triple(Icons.Rounded.Alarm, "Reminders", 1), Triple(Icons.Rounded.PhotoLibrary, "Gallery", 2),
                Triple(Icons.Rounded.MenuBook, "Shayari", 3), Triple(Icons.Rounded.Palette, "Themes", 4),
            )
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { (icon, label, target) ->
                        Box(Modifier.weight(1f)) {
                            Tile(onClick = { open(target) }) {
                                IconBadge(icon)
                                Spacer(Modifier.height(12.dp))
                                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        if (upcoming.size > 1) item { Heading("Aage kya hai") }
        items(upcoming.drop(1).take(5)) { (at, r) ->
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(categoryIcon(r.category))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(r.title, style = MaterialTheme.typography.titleLarge)
                        Text(whenText(at))
                    }
                }
            }
        }
    }
}

@Composable
fun ReminderList(
    reminders: List<Reminder>,
    onEdit: (Reminder) -> Unit,
    onChange: (Reminder) -> Unit,
    onDelete: (Reminder) -> Unit,
    onCopy: (Reminder) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 90.dp)) {
        item {
            Heading("Reminders")
            if (reminders.isEmpty()) Text("Neeche Naya dabao aur pehla reminder banao.")
        }
        items(reminders, key = { it.id }) { r ->
            var menu by remember { mutableStateOf(false) }
            Tile(onClick = { onEdit(r) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(categoryIcon(r.category))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(time(r.hour, r.minute), style = MaterialTheme.typography.headlineSmall)
                        Text(r.title, maxLines = 1)
                    }
                    SquashToggle(r.enabled) { onChange(r.copy(enabled = it)) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Menu") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(
                                { Text("Edit") }, { menu = false; onEdit(r) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            )
                            DropdownMenuItem(
                                { Text("Copy banao") }, { menu = false; onCopy(r) },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                            )
                            HoldButton("Dabaye rakho", Modifier.padding(8.dp)) { menu = false; onDelete(r) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun History(entries: List<Entry>) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Heading("History")
            if (entries.isEmpty()) Text("Notification ke buttons dabaoge to yahan record aayega.")
        }
        items(entries) { e ->
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(if (e.done) Icons.Rounded.CheckCircle else Icons.Rounded.Edit)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(e.title, style = MaterialTheme.typography.titleLarge)
                        Text(SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(e.time)))
                        if (!e.done) Text("Reason: " + e.reason.ifBlank { "(khali)" })
                    }
                }
            }
        }
    }
}

@Composable
fun Themes(selected: Int, onSelect: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { Heading("Themes") }
        itemsIndexed(THEMES) { i, p ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp).enter().clip(RoundedCornerShape(28.dp))
                    .background(Color(p.bg)).clickable { onSelect(i) }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(p.name, color = Color(p.text), modifier = Modifier.weight(1f))
                listOf(p.card, p.secondary, p.primary).forEach {
                    Box(Modifier.padding(start = 6.dp).size(26.dp).clip(CircleShape).background(Color(it)))
                }
                Box(Modifier.padding(start = 10.dp).size(24.dp)) {
                    if (i == selected) Icon(Icons.Rounded.CheckCircle, "Chuna hua", tint = Color(p.text))
                }
            }
        }
    }
}

@Composable
fun Settings() {
    val context = LocalContext.current
    Column {
        Heading("Settings")
        Tile {
            Text("\"Baad\" button kitni der baad yaad dilaye", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            TiltSlider(Store.snooze(context), 1..60, "min") { Store.setSnooze(context, it) }
        }
        Text("Notification sound har reminder ke andar se badalti hai.")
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
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        SquashToggle(value, onChange)
    }
}

private fun soundName(context: android.content.Context, uri: String): String =
    if (uri.isEmpty()) "Default"
    else runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri)).getTitle(context) }.getOrDefault("Apni sound")

@Composable
fun Editor(initial: Reminder, isNew: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    var r by remember { mutableStateOf(initial) }
    // null means "not edited": show the ready-made messages for this category.
    var typed by remember { mutableStateOf(initial.messages.takeIf { it.isNotEmpty() }?.joinToString("\n")) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val repeats = mapOf("Daily" to "daily", "Aik baar" to "once", "Chune hue din" to "days")
    val week = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val presets = presetMessages(r.category, r.title).joinToString("\n")
    BackHandler(onBack = close)

    val sound = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            r = r.copy(soundUri = uri?.toString().orEmpty(), sound = uri != null)
        }
    }

    if (saving) {
        LaunchedEffect(Unit) { delay(600); close() }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Heading(if (isNew) "Naya reminder" else "Edit reminder")
        Chips(CATEGORIES, { it == r.category }) { r = r.copy(category = it) }
        if (r.category == "Namaz") {
            Chips(PRAYERS, { it == r.title }) { r = r.copy(title = it) }
        }
        OutlinedTextField(r.title, { r = r.copy(title = it) }, Modifier.fillMaxWidth(), label = { Text("Title") })
        OutlinedTextField(r.note, { r = r.copy(note = it) }, Modifier.fillMaxWidth(), label = { Text("Description") })
        Spacer(Modifier.height(16.dp))
        MagneticButton("Time: " + time(r.hour, r.minute), Modifier.fillMaxWidth(), Icons.Rounded.Schedule) {
            TimePickerDialog(context, { _, h, m -> r = r.copy(hour = h, minute = m) }, r.hour, r.minute, false).show()
        }
        Spacer(Modifier.height(12.dp))
        PillTabs(repeats.keys.toList(), repeats.values.indexOf(r.repeat)) { r = r.copy(repeat = repeats.values.elementAt(it)) }
        AnimatedVisibility(r.repeat == "once") {
            OutlinedButton(onClick = {
                DatePickerDialog(context, { _, y, m, d -> r = r.copy(year = y, month = m, day = d) }, r.year, r.month, r.day).show()
            }) { Text("Date: ${r.day}/${r.month + 1}/${r.year}") }
        }
        AnimatedVisibility(r.repeat == "days") {
            Chips(week, { (week.indexOf(it) + 1) in r.days }) {
                val d = week.indexOf(it) + 1
                r = r.copy(days = if (d in r.days) r.days - d else r.days + d)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            typed ?: presets, { typed = it }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 10,
            label = { Text("Messages (har line aik message)") },
        )
        Toggle("Messages badal badal kar aayen", r.rotate) { r = r.copy(rotate = it) }
        Toggle("Sound", r.sound) { r = r.copy(sound = it) }
        OutlinedButton(onClick = {
            sound.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(
                        RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        r.soundUri.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) },
                    )
            )
        }) {
            Icon(Icons.Rounded.MusicNote, null)
            Text("  Sound: " + soundName(context, r.soundUri), maxLines = 1)
        }
        Toggle("Vibration", r.vibrate) { r = r.copy(vibrate = it) }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        MorphButton("Save", saving) {
            val own = typed?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
            val saved = r.copy(
                title = r.title.trim().ifBlank { r.category },
                messages = if (own.joinToString("\n") == presets) emptyList() else own,
                enabled = true,
            )
            if (saved.nextTrigger() == null) {
                error = if (saved.repeat == "days") "Kam az kam aik din chuno." else "Aane wala date/time chuno."
            } else {
                Store.edit(context, saved)
                Scheduler.schedule(context, saved)
                Cloud.sync(context)
                saving = true
            }
        }
        TextButton(onClick = close) { Text("Cancel") }
        if (!isNew) {
            HoldButton("Delete ke liye dabaye rakho") {
                Scheduler.cancel(context, initial.id)
                Store.delete(context, initial.id)
                Cloud.sync(context)
                close()
            }
        }
    }
}
