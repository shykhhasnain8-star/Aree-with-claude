package com.aree.personal

import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Satoshi for headings, Figtree for reading, Urbanist for buttons and labels. */
@Composable
fun rememberAreeType(): Typography {
    val assets = LocalContext.current.assets
    return remember {
        fun family(weight: Int, vararg names: String): FontFamily {
            for (name in names) {
                val face = runCatching {
                    Typeface.Builder(assets, "fonts/$name.ttf")
                        .setFontVariationSettings("'wght' $weight").build()
                }.getOrNull()
                if (face != null) return FontFamily(face)
            }
            return FontFamily.SansSerif
        }
        val head = family(900, "satoshi", "urbanist")
        val body = family(400, "figtree")
        val label = family(600, "urbanist")
        val t = Typography()
        Typography(
            displaySmall = t.displaySmall.copy(fontFamily = head, fontWeight = FontWeight.Bold),
            headlineLarge = t.headlineLarge.copy(fontFamily = head, fontWeight = FontWeight.Black),
            headlineMedium = t.headlineMedium.copy(fontFamily = head, fontWeight = FontWeight.Bold),
            headlineSmall = t.headlineSmall.copy(fontFamily = head, fontWeight = FontWeight.Bold),
            titleLarge = t.titleLarge.copy(fontFamily = head),
            titleMedium = t.titleMedium.copy(fontFamily = label),
            bodyLarge = t.bodyLarge.copy(fontFamily = body),
            bodyMedium = t.bodyMedium.copy(fontFamily = body),
            bodySmall = t.bodySmall.copy(fontFamily = body),
            labelLarge = t.labelLarge.copy(fontFamily = label),
            labelMedium = t.labelMedium.copy(fontFamily = label),
            labelSmall = t.labelSmall.copy(fontFamily = label),
        )
    }
}

/** The logo in its original colours on a white badge. */
@Composable
fun Logo(size: Int) {
    val context = LocalContext.current
    val own = remember(CustomLogo.version) { CustomLogo.load(context) }
    if (own != null) {
        Image(own.asImageBitmap(), "Aree", Modifier.size(size.dp).shadow(8.dp, CircleShape).clip(CircleShape))
        return
    }
    Box(Modifier.size(size.dp).shadow(8.dp, CircleShape).background(Color.White, CircleShape)) {
        Image(
            painterResource(R.drawable.logo), "Aree", Modifier.fillMaxSize().padding((size / 8).dp),
            colorFilter = ColorFilter.tint(Color(0xFF2A303C)),
        )
    }
}

/** Soft glows that drift slowly behind every screen. */
@Composable
fun Backdrop() {
    val colors = MaterialTheme.colorScheme
    val move by rememberInfiniteTransition(label = "bg").animateFloat(
        0f, 1f, infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Reverse), label = "move",
    )
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(colors.secondary.copy(alpha = 0.35f), size.width * 0.55f, Offset(size.width, size.height * 0.1f * move))
        drawCircle(colors.primary.copy(alpha = 0.14f), size.width * 0.6f, Offset(0f, size.height * (0.85f - 0.15f * move)))
    }
}
