package com.aree.personal

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private data class LogoStyle(val alias: String, val name: String, val bg: Long, val fg: Long)

private val LOGOS = listOf(
    LogoStyle("LogoClassic", "Original", 0xFFFFFFFF, 0xFF2A303C),
    LogoStyle("LogoNoir", "Noir", 0xFF101115, 0xFFFF7A59),
    LogoStyle("LogoRose", "Rose", 0xFFB8506B, 0xFFFFF4F0),
    LogoStyle("LogoSand", "Sand", 0xFFF3E4CB, 0xFF6B4526),
    LogoStyle("LogoEmerald", "Emerald", 0xFF0F3B2C, 0xFFA8F0CB),
    LogoStyle("LogoNight", "Night", 0xFF1B2040, 0xFFB9C6FF),
)

private fun chosenLogo(c: Context) =
    c.getSharedPreferences("aree", Context.MODE_PRIVATE).getString("logo", "LogoClassic")!!

/** Changes the launcher icon by switching which alias is enabled. */
private fun applyLogo(c: Context, alias: String) {
    fun set(name: String, on: Boolean) = c.packageManager.setComponentEnabledSetting(
        ComponentName(c.packageName, "com.aree.personal.$name"),
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )
    set(alias, true)
    LOGOS.filter { it.alias != alias }.forEach { set(it.alias, false) }
    c.getSharedPreferences("aree", Context.MODE_PRIVATE).edit().putString("logo", alias).apply()
}

@Composable
fun Looks(selected: Int, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    var preview by remember { mutableIntStateOf(selected.coerceIn(THEMES.indices)) }
    var logo by remember { mutableStateOf(chosenLogo(context)) }
    val p = THEMES[preview]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Heading("Themes")
        // Live preview of the theme before applying it.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Color(p.bg)).padding(20.dp)) {
            Text(p.name, color = Color(p.text), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(p.card)).padding(16.dp)) {
                Text("Agla reminder", color = Color(p.text))
                Text("Maghrib", color = Color(p.primary), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(p.secondary)))
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.clip(CircleShape).background(Color(p.primary)).padding(horizontal = 24.dp, vertical = 10.dp)) {
                Text("Button", color = if (p.dark) Color(p.bg) else Color.White)
            }
        }
        MagneticButton(
            if (preview == selected) "Lagi hui hai" else "Ye theme lagao", Modifier.fillMaxWidth().padding(vertical = 14.dp),
        ) { onSelect(preview) }
        THEMES.indices.chunked(2).forEach { row ->
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { i ->
                    val t = THEMES[i]
                    val grow by animateFloatAsState(if (i == preview) 1f else 0.95f, spring(0.5f), label = "g")
                    Column(
                        Modifier.weight(1f).graphicsLayer(scaleX = grow, scaleY = grow).clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(Color(t.bg), Color(t.secondary))))
                            .border(if (i == preview) 3.dp else 1.dp, Color(t.primary), RoundedCornerShape(24.dp))
                            .clickable { preview = i }.padding(14.dp),
                    ) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Color(t.primary)))
                        Spacer(Modifier.height(20.dp))
                        Text(t.name, color = Color(t.text), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(if (i == selected) "Lagi hui" else if (t.dark) "Dark" else "Light", color = Color(t.text),
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Heading("App logo")
        CustomLogoPicker()
        LOGOS.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { l ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                        applyLogo(context, l.alias); logo = l.alias
                    }) {
                        Box(
                            Modifier.size(84.dp).clip(RoundedCornerShape(24.dp)).background(Color(l.bg))
                                .border(if (logo == l.alias) 4.dp else 0.dp, if (logo == l.alias) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painterResource(R.drawable.logo), l.name, Modifier.size(52.dp),
                                colorFilter = ColorFilter.tint(Color(l.fg)),
                            )
                        }
                        Text(l.name)
                    }
                }
            }
        }
        Text("Icon badalne mein phone kuch second le sakta hai.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))
    }
}
