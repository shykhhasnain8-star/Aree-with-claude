package com.aree.personal

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import java.io.File

object CustomLogo {
    var version by mutableIntStateOf(0)

    private fun file(c: Context) = File(c.filesDir, "custom_logo.png")

    fun load(c: Context): Bitmap? = file(c).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    fun save(c: Context, bitmap: Bitmap) {
        file(c).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        version++
    }

    fun reset(c: Context) {
        file(c).delete()
        version++
    }

    /** Android cannot change the app icon to a photo, so this adds a home screen icon instead. */
    fun pin(c: Context): Boolean {
        val crop = load(c) ?: return false
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(c)) return false
        // Adaptive icons show only the middle two thirds, so pad around the crop.
        val icon = Bitmap.createBitmap(768, 768, Bitmap.Config.ARGB_8888)
        Canvas(icon).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(crop, null, RectF(128f, 128f, 640f, 640f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val shortcut = ShortcutInfoCompat.Builder(c, "aree_custom_${System.currentTimeMillis()}")
            .setShortLabel("Aree")
            .setIcon(IconCompat.createWithAdaptiveBitmap(icon))
            .setIntent(Intent(c, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        return ShortcutManagerCompat.requestPinShortcut(c, shortcut, null)
    }

    fun decode(c: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 2000))
            }
        } else {
            c.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
            }
        }
    }.getOrNull()
}

/** Where the photo sits inside a square of [side], for both preview and saved crop. */
private fun place(b: Bitmap, side: Float, zoom: Float, x: Float, y: Float): RectF {
    val scale = maxOf(side / b.width, side / b.height) * zoom
    val w = b.width * scale
    val h = b.height * scale
    val left = (side - w) / 2 + x * side
    val top = (side - h) / 2 + y * side
    return RectF(left, top, left + w, top + h)
}

@Composable
private fun Cropper(photo: Bitmap, done: (Bitmap?) -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    AlertDialog(
        onDismissRequest = { done(null) },
        title = { Text("Crop karo") },
        text = {
            Column {
                Text("Ungli se hilao, do ungliyon se bara chota karo.")
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.Canvas(
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp))
                        .pointerInput(photo) {
                            detectTransformGestures { _, pan, change, _ ->
                                zoom = (zoom * change).coerceIn(1f, 6f)
                                val side = size.width.toFloat()
                                val r = place(photo, side, zoom, 0f, 0f)
                                val maxX = (r.width() - side) / 2 / side
                                val maxY = (r.height() - side) / 2 / side
                                x = (x + pan.x / side).coerceIn(-maxX, maxX)
                                y = (y + pan.y / side).coerceIn(-maxY, maxY)
                            }
                        },
                ) {
                    drawIntoCanvas {
                        it.nativeCanvas.drawBitmap(photo, null, place(photo, size.width, zoom, x, y), Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
                Canvas(out).drawBitmap(photo, null, place(photo, 512f, zoom, x, y), Paint(Paint.FILTER_BITMAP_FLAG))
                done(out)
            }) { Text("Lagao") }
        },
        dismissButton = { TextButton(onClick = { done(null) }) { Text("Cancel") } },
    )
}

@Composable
fun CustomLogoPicker() {
    val context = LocalContext.current
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            photo = CustomLogo.decode(context, uri)
            if (photo == null) message = "Yeh image nahi khuli"
        }
    }
    val own = remember(CustomLogo.version) { CustomLogo.load(context) }

    Tile {
        Text("Apni image se logo", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        if (own != null) Logo(84)
        MagneticButton("Gallery se chuno", Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        if (own != null) {
            OutlinedButton(onClick = {
                message = if (CustomLogo.pin(context)) "Phone poochay to Add dabao." else "Is launcher par yeh nahi ho sakta."
            }) { Text("Home screen par yeh icon lagao") }
            TextButton(onClick = { CustomLogo.reset(context); message = "" }) { Text("Default logo wapas") }
        }
        if (message.isNotEmpty()) Text(message)
    }

    photo?.let { picked ->
        Cropper(picked) { cropped ->
            if (cropped != null) CustomLogo.save(context, cropped)
            photo = null
        }
    }
}
