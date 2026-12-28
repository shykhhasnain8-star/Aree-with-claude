package com.aree.personal

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Backup into the hidden app folder of the person's own Google Drive. */
private class Drive(private val token: String) {
    private fun open(url: String, method: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        setRequestProperty("Authorization", "Bearer $token")
        connectTimeout = 30_000
        readTimeout = 60_000
    }

    private fun HttpURLConnection.bytes(): ByteArray {
        if (responseCode !in 200..299) error("Drive error $responseCode")
        return inputStream.use { it.readBytes() }
    }

    /** name -> file id */
    fun list(): Map<String, String> {
        val found = mutableMapOf<String, String>()
        var page = ""
        do {
            val url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&pageSize=1000" +
                "&fields=nextPageToken,files(id,name)" + if (page.isEmpty()) "" else "&pageToken=$page"
            val json = JSONObject(String(open(url, "GET").bytes()))
            val files = json.getJSONArray("files")
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                found[f.getString("name")] = f.getString("id")
            }
            page = json.optString("nextPageToken")
        } while (page.isNotEmpty())
        return found
    }

    fun upload(name: String, data: ByteArray) {
        val boundary = "aree-boundary-7f3a"
        val meta = JSONObject().put("name", name).put("parents", JSONArray().put("appDataFolder"))
        val head = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n"
        val connection = open("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart", "POST")
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        connection.outputStream.use {
            it.write(head.toByteArray())
            it.write(data)
            it.write("\r\n--$boundary--".toByteArray())
        }
        connection.bytes()
    }

    fun download(id: String) = open("https://www.googleapis.com/drive/v3/files/$id?alt=media", "GET").bytes()

    fun delete(id: String) {
        open("https://www.googleapis.com/drive/v3/files/$id", "DELETE").bytes()
    }
}

private val SAVED = listOf("aree_notes", "aree_extra")

private fun exportData(c: Context): ByteArray {
    val root = JSONObject()
    SAVED.forEach { name ->
        val o = JSONObject()
        c.getSharedPreferences(name, Context.MODE_PRIVATE).all.forEach { (k, v) -> o.put(k, v) }
        root.put(name, o)
    }
    return root.toString().toByteArray()
}

/** Adds what is missing; what is already on this phone is never overwritten. */
private fun importData(c: Context, data: ByteArray) {
    val root = JSONObject(String(data))
    SAVED.forEach { name ->
        val o = root.optJSONObject(name) ?: return@forEach
        val prefs = c.getSharedPreferences(name, Context.MODE_PRIVATE)
        val edit = prefs.edit()
        o.keys().forEach { key ->
            val value = o.get(key)
            val mine = prefs.all[key]
            if (value is String && value.startsWith("[")) {
                val merged = JSONArray((mine as? String) ?: "[]")
                val ids = (0 until merged.length()).map { merged.getJSONObject(it).getLong("id") }.toSet()
                val theirs = JSONArray(value)
                for (i in 0 until theirs.length()) {
                    if (theirs.getJSONObject(i).getLong("id") !in ids) merged.put(theirs.getJSONObject(i))
                }
                edit.putString(key, merged.toString())
            } else if (mine == null) {
                when (value) {
                    is Int -> edit.putInt(key, value)
                    is Boolean -> edit.putBoolean(key, value)
                    is String -> edit.putString(key, value)
                }
            }
        }
        edit.apply()
    }
}

private fun backup(c: Context, drive: Drive): String {
    val remote = drive.list()
    val photos = Vault.list(c)
    val voices = voiceDir(c).listFiles().orEmpty()
    photos.filter { "photo_${it.name}" !in remote }.forEach { drive.upload("photo_${it.name}", Vault.read(it)) }
    voices.filter { "voice_${it.name}" !in remote }.forEach { drive.upload("voice_${it.name}", it.readBytes()) }
    drive.upload("data.json", exportData(c))
    remote["data.json"]?.let { drive.delete(it) }
    // Verify against what Drive actually holds now.
    val now = drive.list()
    val ok = photos.count { "photo_${it.name}" in now } + voices.count { "voice_${it.name}" in now }
    return "Backup verify ho gaya: $ok / ${photos.size + voices.size} files aur notes."
}

private fun restore(c: Context, drive: Drive): String {
    val remote = drive.list()
    var count = 0
    remote.forEach { (name, id) ->
        if (name.startsWith("photo_")) {
            val file = File(Vault.dir(c), File(name.removePrefix("photo_")).name)
            if (!file.exists()) { Vault.write(file, drive.download(id)); count++ }
        } else if (name.startsWith("voice_")) {
            val file = File(voiceDir(c), File(name.removePrefix("voice_")).name)
            if (!file.exists()) { file.writeBytes(drive.download(id)); count++ }
        }
    }
    remote["data.json"]?.let { importData(c, drive.download(it)) }
    return if (remote.isEmpty()) "Drive par koi backup nahi mila." else "Restore ho gaya: $count files aur notes."
}

@Composable
fun BackupPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }

    fun fail(message: String?) {
        busy = false
        status = "Fail: $message"
    }

    fun run(token: String?) {
        if (token == null) return fail("Drive ki ijazat nahi mili")
        scope.launch {
            status = if (restoring) "Restore ho raha hai…" else "Backup ho raha hai… app band mat karo."
            try {
                status = withContext(Dispatchers.IO) {
                    val drive = Drive(token)
                    if (restoring) restore(context.applicationContext, drive) else backup(context.applicationContext, drive)
                }
                busy = false
            } catch (e: Exception) {
                fail(e.localizedMessage)
            }
        }
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        try {
            run(Identity.getAuthorizationClient(context as Activity).getAuthorizationResultFromIntent(it.data).accessToken)
        } catch (e: Exception) {
            fail(e.localizedMessage)
        }
    }

    fun start(wantRestore: Boolean) {
        busy = true
        restoring = wantRestore
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
            .build()
        Identity.getAuthorizationClient(context as Activity).authorize(request)
            .addOnSuccessListener {
                val pending = it.pendingIntent
                if (it.hasResolution() && pending != null) consent.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                else run(it.accessToken)
            }
            .addOnFailureListener { fail(it.localizedMessage) }
    }

    Text("Private photos, voice notes, notes aur features ka data aap ki apni Google Drive ke chhupe app folder mein.")
    Spacer(Modifier.height(16.dp))
    MorphButton("Drive par backup", busy) { start(false) }
    Spacer(Modifier.height(8.dp))
    if (!busy) OutlinedButton(onClick = { start(true) }, modifier = Modifier.fillMaxWidth()) { Text("Drive se restore") }
    Text(status, Modifier.padding(top = 12.dp))
}
