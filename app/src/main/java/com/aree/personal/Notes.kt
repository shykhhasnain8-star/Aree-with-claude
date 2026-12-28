package com.aree.personal

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val KINDS = listOf("Shayari", "Notes", "Quotes", "Diary")

data class Note(val id: Long, val kind: String, val title: String, val body: String)

private object NoteStore {
    private fun prefs(c: Context) = c.getSharedPreferences("aree_notes", Context.MODE_PRIVATE)

    fun all(c: Context): List<Note> {
        val a = JSONArray(prefs(c).getString("notes", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
            .map { Note(it.getLong("id"), it.getString("kind"), it.getString("title"), it.getString("body")) }
    }

    fun write(c: Context, list: List<Note>) {
        val a = JSONArray(list.map {
            JSONObject().put("id", it.id).put("kind", it.kind).put("title", it.title).put("body", it.body)
        })
        prefs(c).edit().putString("notes", a.toString()).apply()
    }
}

@Composable
fun Notes() {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(NoteStore.all(context)) }
    var kind by remember { mutableStateOf(KINDS[0]) }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Note?>(null) }

    fun store(list: List<Note>) {
        notes = list
        NoteStore.write(context, list)
        editing = null
    }

    val current = editing
    if (current != null) {
        var title by remember(current.id) { mutableStateOf(current.title) }
        var body by remember(current.id) { mutableStateOf(current.body) }
        var confirm by remember { mutableStateOf(false) }
        fun save() {
            val others = notes.filter { it.id != current.id }
            store(if (title.isBlank() && body.isBlank()) others else listOf(current.copy(title = title, body = body)) + others)
        }
        BackHandler { save() }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Heading(current.kind)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Title") })
            OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text("Likho…") }, minLines = 10)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { save() }) { Text("Save") }
                OutlinedButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$title\n\n$body")
                    context.startActivity(Intent.createChooser(send, "Share"))
                }) { Text("Share") }
                TextButton(onClick = { confirm = true }) { Text("Delete") }
            }
        }
        if (confirm) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text("Delete karein?") },
                confirmButton = {
                    TextButton(onClick = { store(notes.filter { it.id != current.id }) }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
            )
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Heading("Dil ki baatein")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KINDS.forEach { FilterChip(it == kind, { kind = it }, { Text(it) }) }
        }
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { Text("Search") }, singleLine = true)
        Button(
            onClick = { editing = Note(System.currentTimeMillis(), kind, "", "") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        ) { Text("+ Naya $kind") }
        LazyColumn {
            items(notes.filter { it.kind == kind && (it.title + " " + it.body).contains(search, true) }, key = { it.id }) {
                Tile(onClick = { editing = it }) {
                    Text(it.title.ifBlank { "Bina title" }, style = MaterialTheme.typography.titleLarge)
                    Text(it.body, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it.id)),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}
