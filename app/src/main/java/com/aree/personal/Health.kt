package com.aree.personal

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay
import java.util.Calendar

private fun unrestricted(c: Context) =
    c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)

private fun open(c: Context, intent: Intent) {
    runCatching { c.startActivity(intent) }
}

@SuppressLint("BatteryLife")
private fun askBattery(c: Context) =
    open(c, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}")))

@Composable
private fun rememberUnrestricted(): Boolean {
    val context = LocalContext.current
    var ok by remember { mutableStateOf(unrestricted(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            ok = unrestricted(context)
            delay(1500)
        }
    }
    return ok
}

/** Shown on Home until the phone allows Aree to ring in the background. */
@Composable
fun BatteryWarning() {
    val context = LocalContext.current
    if (rememberUnrestricted()) return
    Tile {
        Text("Reminders ruk sakte hain", style = MaterialTheme.typography.titleLarge)
        Text("Phone ki battery saving Aree ko background mein band kar sakti hai.")
        Spacer(Modifier.height(10.dp))
        MagneticButton("Ijazat do", Modifier.fillMaxWidth()) { askBattery(context) }
    }
}

@Composable
fun NotificationCheck() {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    val battery = rememberUnrestricted()
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    val app = Uri.parse("package:${context.packageName}")
    Tile {
        Text("Notification check", style = MaterialTheme.typography.titleLarge)
        Text("Notifications: " + if (NotificationManagerCompat.from(context).areNotificationsEnabled()) "on" else "BAND")
        Text("Background battery: " + if (battery) "ijazat hai" else "ROKI HUI")
        Spacer(Modifier.height(10.dp))
        if (!battery) OutlinedButton(onClick = { askBattery(context) }) { Text("Battery ijazat do") }
        OutlinedButton(onClick = {
            open(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }) { Text("Pop-up / floating on karo") }
        OutlinedButton(onClick = { open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)) }) {
            Text("Autostart (app settings)")
        }
        MagneticButton("2 minute baad test reminder", Modifier.fillMaxWidth().padding(top = 8.dp)) {
            val at = Calendar.getInstance().apply { add(Calendar.MINUTE, 2) }
            val r = Reminder(
                Store.nextId(context), "Gym", "Test reminder", "", at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE),
                "once", emptySet(), at.get(Calendar.YEAR), at.get(Calendar.MONTH), at.get(Calendar.DAY_OF_MONTH),
                true, emptyList(), false, 0, true, true,
            )
            Store.edit(context, r)
            Scheduler.schedule(context, r)
            message = "Lag gaya. Ab app band karke koi aur app kholo."
        }
        if (message.isNotEmpty()) Text(message)
        Text("Aree version $version", style = MaterialTheme.typography.labelMedium)
    }
}
