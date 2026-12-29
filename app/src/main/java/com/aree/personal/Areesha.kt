package com.aree.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Calendar

private val LINES = listOf(
    "Areesha, aap ka din utna hi khoobsurat ho jitni aap ki muskurahat.",
    "Yeh app sirf aap ke liye hai, Areesha.",
    "Areesha, apna khayal rakhna. Yeh sab se zaroori reminder hai.",
    "Har namaz ke saath aik dua apne liye bhi, Areesha.",
    "Thak jao to ruk jao, Areesha. Aap kaafi ho.",
    "Areesha, aaj pani peena mat bhoolna.",
    "Aap ki har choti koshish qeemti hai, Areesha.",
)

/** A different line each day; tap the button for another. */
@Composable
fun ForAreesha(features: () -> Unit) {
    var index by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_YEAR)) }
    Tile {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LiquidHeart(0.85f, Modifier.size(64.dp))
            Text("Areesha ke liye", style = MaterialTheme.typography.titleLarge)
            Text(LINES[index % LINES.size], Modifier.padding(vertical = 8.dp), textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { index++ }) { Text("Aur sunao") }
                OutlinedButton(onClick = features) { Text("Features") }
            }
        }
    }
}

@Composable
fun MessagesPage() {
    var category by remember { mutableStateOf("Gym") }
    val tabs = listOf("Gym", "Daily Routine", "Madarsa", "Wake-up", "Sleep") + PRAYERS
    tabs.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { FilterChip(it == category, { category = it }, { Text(it) }) }
        }
    }
    val list = if (category in PRAYERS) presetMessages("Namaz", category) else presetMessages(category, "")
    list.forEach { message -> Tile { Text(message) } }
}
