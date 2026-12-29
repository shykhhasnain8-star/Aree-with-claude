package com.aree.personal

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

private val Cream = Color(0xFFFFF1EA)
private val Ember = Color(0xFFFF7A59)

/** A fixed night look, so the first impression never depends on the theme. */
@Composable
private fun NightSky() {
    val t by rememberInfiniteTransition(label = "sky").animateFloat(
        0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t",
    )
    Canvas(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07070C), Color(0xFF1C0C16), Color(0xFF3A1220))))) {
        val centre = Offset(size.width / 2, size.height * 0.3f)
        drawCircle(Brush.radialGradient(listOf(Ember.copy(alpha = 0.35f), Color.Transparent), centre, size.width * 0.8f), size.width * 0.8f, centre)
        for (i in 0 until 3) {
            val p = (t * 2 + i / 3f) % 1f
            drawCircle(Ember.copy(alpha = (1f - p) * 0.35f), size.width * (0.2f + p * 0.55f), centre, style = Stroke(1.dp.toPx()))
        }
        for (i in 0 until 34) {
            val y = 1f - ((i * 0.137f + t) % 1f)
            val x = (i * 0.618f) % 1f + sin((t * 2 * PI + i).toFloat()) * 0.02f
            drawCircle(Cream.copy(alpha = 0.12f + (i % 5) * 0.07f), (1 + i % 3).dp.toPx(), Offset(x * size.width, y * size.height))
        }
    }
}

@Composable
fun Welcome(onStart: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onStart() }
    val beat by rememberInfiniteTransition(label = "beat").animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
    )
    val title = "Everything for u\nmy heart"
    val typed = remember { Animatable(0f) }
    LaunchedEffect(Unit) { typed.animateTo(title.length.toFloat(), tween(2200, delayMillis = 400, easing = LinearEasing)) }

    Box(Modifier.fillMaxSize()) {
        NightSky()
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.6f))
            Image(
                painterResource(R.drawable.logo), "Aree",
                Modifier.size(150.dp).graphicsLayer(scaleX = beat, scaleY = beat), colorFilter = ColorFilter.tint(Cream),
            )
            Spacer(Modifier.weight(0.5f))
            AnimatedContent(
                page,
                transitionSpec = { (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut()) },
                label = "page",
            ) { shown ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    val heading = if (shown == 0) title.take(typed.value.toInt()) else "Waqt par yaad"
                    val text = if (shown == 0) "Aree, sirf Areesha ke liye" else "Namaz, gym, sabaq aur neend. Har reminder aap ke apne andaz mein."
                    Text(heading, color = Cream, style = MaterialTheme.typography.displaySmall, lineHeight = 44.sp, textAlign = TextAlign.Center, minLines = 2)
                    Spacer(Modifier.height(14.dp))
                    Text(text, color = Cream.copy(alpha = 0.7f), textAlign = TextAlign.Center, minLines = 2)
                }
            }
            Spacer(Modifier.weight(0.6f))
            if (page == 0) MagneticButton("Get Started", Modifier.fillMaxWidth()) { page = 1 }
            else MagneticButton("Notifications on karo", Modifier.fillMaxWidth()) {
                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else onStart()
            }
        }
    }
}
