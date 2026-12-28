package com.aree.personal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun voiceDir(c: Context) = File(c.filesDir, "voice").apply { mkdirs() }

@Composable
fun VoiceNotes() {
    val context = LocalContext.current
    fun list() = voiceDir(context).listFiles().orEmpty().sortedByDescending { it.lastModified() }
    var files by remember { mutableStateOf(list()) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf<File?>(null) }
    var renaming by remember { mutableStateOf<File?>(null) }
    var message by remember { mutableStateOf("") }

    fun stopPlaying() {
        player?.release()
        player = null
        playing = null
    }

    fun stopRecording() {
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
        files = list()
    }

    fun record() {
        stopPlaying()
        val name = SimpleDateFormat("d MMM HH-mm-ss", Locale.US).format(Date()) + ".m4a"
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(File(voiceDir(context), name).absolutePath)
            r.prepare()
            r.start()
            recorder = r
            message = ""
        } catch (e: Exception) {
            r.release()
            message = "Recording shuru nahi hui"
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) record() else message = "Mic ki ijazat chahiye"
    }
    DisposableEffect(Unit) { onDispose { stopRecording(); stopPlaying() } }

    Column(Modifier.fillMaxSize()) {
        MagneticButton(if (recorder == null) "Record karo" else "Rok kar save karo", Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            if (recorder != null) stopRecording()
            else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) record()
            else permission.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (recorder != null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
        LazyColumn {
            items(files.filter { recorder == null || it != files.firstOrNull() }, key = { it.name }) { file ->
                Tile {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledIconButton(onClick = {
                            val same = playing == file
                            stopPlaying()
                            if (!same && recorder == null) runCatching {
                                player = MediaPlayer().apply {
                                    setDataSource(file.absolutePath)
                                    setOnCompletionListener { stopPlaying() }
                                    prepare()
                                    start()
                                }
                                playing = file
                            }
                        }) { Icon(if (playing == file) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, "Play") }
                        Text(file.nameWithoutExtension, Modifier.weight(1f).padding(start = 8.dp))
                        IconButton(onClick = { renaming = file }) { Icon(Icons.Rounded.Edit, "Naam badlo") }
                    }
                    HoldButton("Delete ke liye dabaye rakho", Modifier.padding(top = 8.dp)) {
                        stopPlaying()
                        file.delete()
                        files = list()
                    }
                }
            }
        }
    }

    renaming?.let { file ->
        var name by remember(file) { mutableStateOf(file.nameWithoutExtension) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Naya naam") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val clean = name.replace("/", " ").trim()
                    val target = File(voiceDir(context), "$clean.m4a")
                    if (clean.isNotEmpty() && !target.exists()) {
                        stopPlaying()
                        file.renameTo(target)
                        files = list()
                    }
                    renaming = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
}
