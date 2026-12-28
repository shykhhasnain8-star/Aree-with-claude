package com.aree.personal

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.launch
import org.json.JSONObject

object Cloud {
    fun user() = FirebaseAuth.getInstance().currentUser

    /** Two-way merge of reminders and history. The newest change wins. */
    fun sync(c: Context, done: (String) -> Unit = {}) {
        val uid = user()?.uid ?: return
        val root = FirebaseFirestore.getInstance().collection("users").document(uid)
        val reminders = root.collection("reminders")
        val history = root.collection("history")
        val failed = { e: Exception -> done("Sync fail: ${e.localizedMessage}") }

        reminders.get().addOnSuccessListener { remote ->
            merge(c, remote)
            val times = remote.documents.associate { it.id to (it.getLong("updated") ?: 0L) }
            Store.reminders(c).forEach {
                if (times[it.key]?.let { t -> it.updated > t } != false) {
                    reminders.document(it.key)
                        .set(mapOf("json" to it.toJson().toString(), "updated" to it.updated, "deleted" to false))
                }
            }
            Store.deleted(c).forEach { (key, time) ->
                if (time > (times[key] ?: 0L)) {
                    reminders.document(key).set(mapOf("updated" to time, "deleted" to true))
                }
            }
            history.get().addOnSuccessListener { old ->
                val known = old.documents.map { it.id }.toSet()
                Store.history(c).filter { it.time.toString() !in known }.forEach {
                    history.document(it.time.toString()).set(
                        mapOf(
                            "title" to it.title, "category" to it.category, "time" to it.time,
                            "done" to it.done, "reason" to it.reason,
                        )
                    )
                }
                Store.addHistory(c, old.documents.mapNotNull {
                    Entry(
                        it.getString("title") ?: return@mapNotNull null,
                        it.getString("category").orEmpty(),
                        it.getLong("time") ?: return@mapNotNull null,
                        it.getBoolean("done") == true,
                        it.getString("reason").orEmpty(),
                    )
                })
                done("Sync ho gaya")
            }.addOnFailureListener(failed)
        }.addOnFailureListener(failed)
    }

    private fun merge(c: Context, remote: QuerySnapshot) {
        remote.documents.forEach { doc ->
            val time = doc.getLong("updated") ?: 0L
            val local = Store.reminders(c).firstOrNull { it.key == doc.id }
            if (doc.getBoolean("deleted") == true) {
                if (local != null && time > local.updated) {
                    Scheduler.cancel(c, local.id)
                    Store.delete(c, local.id, time)
                }
                return@forEach
            }
            val json = doc.getString("json") ?: return@forEach
            val deletedAt = Store.deleted(c)[doc.id]
            val wanted = if (local != null) time > local.updated else deletedAt == null || time > deletedAt
            if (wanted) {
                val incoming = Reminder.fromJson(JSONObject(json))
                    .copy(id = local?.id ?: Store.nextId(c), key = doc.id, updated = time)
                Store.save(c, incoming)
                Scheduler.schedule(c, incoming)
            }
        }
    }
}

@Composable
private fun SignInButton(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun fail(message: String?) {
        busy = false
        error = "Sign-in fail: $message"
    }

    MorphButton("Google se Sign in", busy) {
        busy = true
        error = ""
        scope.launch {
            try {
                val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = CredentialManager.create(context).getCredential(context, request).credential
                if (credential !is CustomCredential ||
                    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    fail("Google account nahi mila")
                    return@launch
                }
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                FirebaseAuth.getInstance()
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .addOnSuccessListener { busy = false; onDone() }
                    .addOnFailureListener { fail(it.localizedMessage) }
            } catch (e: Exception) {
                fail(e.localizedMessage)
            }
        }
    }
    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
}

/** First screen after the welcome. */
@Composable
fun SignInScreen(done: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.enter()) { Logo(128) }
        Spacer(Modifier.height(24.dp))
        Text("Pehle Sign in", style = MaterialTheme.typography.headlineLarge)
        Text("Taake aap ke reminders mehfooz rahein", textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        SignInButton { Cloud.sync(context); done() }
        TextButton(onClick = { Store.skipSignIn(context); done() }) { Text("Baad mein") }
    }
}

@Composable
fun Account(refresh: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(Cloud.user()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun sync() {
        busy = true
        status = ""
        Cloud.sync(context) { status = it; busy = false; refresh() }
    }

    Column {
        Heading("Account")
        val current = user
        if (current == null) {
            Text("Sign in karo taake reminders aur history cloud mein save hon.")
            Spacer(Modifier.height(16.dp))
            SignInButton { user = Cloud.user(); sync() }
        } else {
            Tile {
                Text(current.displayName.orEmpty(), style = MaterialTheme.typography.titleLarge)
                Text(current.email.orEmpty())
            }
            MorphButton("Abhi sync karo", busy) { sync() }
            TextButton(onClick = {
                FirebaseAuth.getInstance().signOut()
                scope.launch {
                    runCatching {
                        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                    }
                }
                user = null
                status = "Sign out ho gaya. Phone ka data mehfooz hai."
            }) { Text("Sign out") }
        }
        if (status.isNotEmpty()) Text(status, Modifier.padding(top = 12.dp))
    }
}
