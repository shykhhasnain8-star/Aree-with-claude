package com.aree.personal

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Magnetic button: leans toward the finger and springs back. */
@Composable
fun MagneticButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    var pull by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    val x by animateFloatAsState(pull.x, spring(0.4f, 400f), label = "x")
    val y by animateFloatAsState(pull.y, spring(0.4f, 400f), label = "y")
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(0.5f, 600f), label = "s")
    val click by rememberUpdatedState(onClick)
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(10.dp, CircleShape, spotColor = colors.primary)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(colors.primary, lerp(colors.primary, colors.secondary, 0.45f))))
            .semantics {
                role = Role.Button
                onClick { click(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pressed = true
                    var at = down.position
                    var cancelled = false
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) { cancelled = true; break }
                        at = change.position
                        pull = Offset((at.x - size.width / 2) * 0.08f, (at.y - size.height / 2) * 0.15f)
                        if (!change.pressed) break
                    }
                    pressed = false
                    pull = Offset.Zero
                    if (!cancelled && at.x in 0f..size.width.toFloat() && at.y in 0f..size.height.toFloat()) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        click()
                    }
                }
            }
            .padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.onPrimary)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = colors.onPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Button to progress: collapses into a bar while working, then morphs back. */
@Composable
fun MorphButton(text: String, busy: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val height by animateDpAsState(if (busy) 8.dp else 54.dp, spring(0.7f, 300f), label = "h")
    Box(modifier.fillMaxWidth().height(58.dp), contentAlignment = Alignment.Center) {
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(height).clip(CircleShape))
        } else {
            MagneticButton(text, Modifier.fillMaxWidth(), onClick = onClick)
        }
    }
}

/** Hold to confirm: the fill must reach the end before anything is deleted. */
@Composable
fun HoldButton(text: String, modifier: Modifier = Modifier, onConfirm: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val confirm by rememberUpdatedState(onConfirm)
    val error = MaterialTheme.colorScheme.error
    Box(
        modifier.clip(CircleShape).background(error.copy(alpha = 0.18f))
            .semantics {
                role = Role.Button
                onClick { confirm(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val job = scope.launch {
                        progress.animateTo(1f, tween(1000, easing = LinearEasing))
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        confirm()
                    }
                    tryAwaitRelease()
                    if (progress.value < 1f) job.cancel()
                    scope.launch { progress.animateTo(0f) }
                })
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(error.copy(alpha = 0.75f), size = size.copy(width = size.width * progress.value))
        }
        Row(Modifier.padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Delete, null)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Toggle squash: the thumb stretches while sliding and snaps back round. */
@Composable
fun SquashToggle(value: Boolean, onChange: (Boolean) -> Unit) {
    val left by animateDpAsState(if (value) 30.dp else 4.dp, spring(0.7f, if (value) 250f else 900f), label = "l")
    val right by animateDpAsState(if (value) 56.dp else 30.dp, spring(0.7f, if (value) 900f else 250f), label = "r")
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(60.dp, 34.dp).clip(CircleShape)
            .background(if (value) colors.primary else colors.onSurface.copy(alpha = 0.2f))
            .clickable { onChange(!value) },
    ) {
        Box(
            Modifier.offset(x = left, y = 4.dp).size((right - left).coerceAtLeast(20.dp), 26.dp)
                .shadow(3.dp, CircleShape).background(Color.White, CircleShape),
        )
    }
}

/** Tab pill glide: the front edge of the pill moves first. */
@Composable
fun PillTabs(labels: List<String>, selected: Int, icons: List<ImageVector>? = null, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(32.dp))
            .background(colors.surface, RoundedCornerShape(32.dp)).padding(6.dp),
    ) {
        val cell = maxWidth / labels.size
        var previous by remember { mutableIntStateOf(selected) }
        val forward = selected >= previous
        SideEffect { previous = selected }
        val left by animateDpAsState(cell * selected, spring(0.75f, if (forward) 250f else 800f), label = "l")
        val right by animateDpAsState(cell * (selected + 1), spring(0.75f, if (forward) 800f else 250f), label = "r")
        val height = if (icons == null) 40.dp else 56.dp
        Box(
            Modifier.offset(x = left).size((right - left).coerceAtLeast(12.dp), height)
                .background(colors.primary, RoundedCornerShape(26.dp)),
        )
        Row {
            labels.forEachIndexed { i, label ->
                val tint = if (i == selected) colors.onPrimary else colors.onSurface
                Column(
                    Modifier.width(cell).height(height).clip(RoundedCornerShape(26.dp)).clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (icons != null) Icon(icons[i], null, tint = tint)
                    Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Skeleton handoff: a shimmer shown until real content is ready. */
fun Modifier.shimmer(): Modifier = composed {
    val x by rememberInfiniteTransition(label = "sh").animateFloat(
        -300f, 900f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "x",
    )
    val base = MaterialTheme.colorScheme.onSurface
    background(
        Brush.linearGradient(
            listOf(base.copy(0.06f), base.copy(0.18f), base.copy(0.06f)),
            start = Offset(x, x), end = Offset(x + 300f, x + 300f),
        )
    )
}

/** Search expand: an icon that grows into a search field. */
@Composable
fun SearchExpand(query: String, onQuery: (String) -> Unit) {
    var open by remember { mutableStateOf(query.isNotEmpty()) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        val width by animateDpAsState(if (open) maxWidth else 56.dp, spring(0.75f, 350f), label = "w")
        Row(
            Modifier.width(width).height(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { open = !open; if (!open) onQuery("") }, modifier = Modifier.size(56.dp)) {
                Icon(if (open) Icons.Rounded.Close else Icons.Rounded.Search, "Search")
            }
            if (open) {
                TextField(
                    query, onQuery, Modifier.weight(1f), singleLine = true, placeholder = { Text("Talash karo") },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

/** Velocity tilt: the value bubble swings with the speed of the drag. */
@Composable
fun TiltSlider(value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    var current by remember { mutableFloatStateOf(value.toFloat()) }
    var speed by remember { mutableFloatStateOf(0f) }
    val tilt by animateFloatAsState(speed, spring(0.25f, 200f), label = "tilt")
    Column {
        BoxWithConstraints(Modifier.fillMaxWidth().height(48.dp)) {
            val fraction = (current - range.first) / (range.last - range.first)
            Box(
                Modifier.offset(x = (maxWidth - 80.dp) * fraction).width(80.dp)
                    .graphicsLayer { rotationZ = tilt }
                    .background(MaterialTheme.colorScheme.primary, CircleShape).padding(8.dp),
                contentAlignment = Alignment.Center,
            ) { Text("${current.roundToInt()} $unit", color = MaterialTheme.colorScheme.onPrimary) }
        }
        Slider(
            current,
            {
                speed = (-(it - current) * 8f).coerceIn(-30f, 30f)
                current = it
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            onValueChangeFinished = { speed = 0f; onChange(current.roundToInt()) },
        )
    }
}

/** Liquid heart: fills and sloshes. */
@Composable
fun LiquidHeart(level: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val fill by animateFloatAsState(level.coerceIn(0f, 1f), spring(0.35f, 60f), label = "fill")
    val phase by rememberInfiniteTransition(label = "w").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "p",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w / 2, h * 0.93f)
            cubicTo(-w * 0.18f, h * 0.52f, w * 0.08f, -h * 0.08f, w / 2, h * 0.27f)
            cubicTo(w * 0.92f, -h * 0.08f, w * 1.18f, h * 0.52f, w / 2, h * 0.93f)
            close()
        }
        drawPath(heart, color.copy(alpha = 0.15f))
        clipPath(heart) {
            val top = h * (1f - fill)
            val wave = Path().apply {
                moveTo(0f, h)
                lineTo(0f, top)
                for (i in 0..40) {
                    lineTo(w * i / 40f, top + sin(phase + i / 40f * 2 * PI.toFloat()) * h * 0.035f)
                }
                lineTo(w, h)
                close()
            }
            if (fill > 0f) drawPath(wave, color)
        }
        drawPath(heart, color, style = Stroke(w * 0.025f))
    }
}

/** Cards and rows slide up as they appear. */
fun Modifier.enter(): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(0.75f, 200f)) }
    graphicsLayer {
        alpha = a.value.coerceIn(0f, 1f)
        translationY = (1f - a.value) * 80f
    }
}

@Composable
fun Heading(text: String) =
    Text(text, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(vertical = 16.dp))

@Composable
fun Tile(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    var modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).enter()
        .shadow(6.dp, shape, spotColor = colors.primary).clip(shape).background(colors.surface)
    if (onClick != null) modifier = modifier.clickable(onClick = onClick)
    Column(modifier.padding(18.dp), content = content)
}
