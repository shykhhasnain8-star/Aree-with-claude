package com.aree.personal

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

object Lock {
    var unlocked by mutableStateOf(false)
    var diary by mutableStateOf(false)
    var picking = false
}

/** Photos are stored AES-GCM encrypted in the app's private folder. */
object Vault {
    private const val ALIAS = "aree_vault"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            generateKey()
        }
    }

    fun dir(c: Context) = File(c.filesDir, "vault").apply { mkdirs() }

    fun list(c: Context): List<File> = dir(c).listFiles().orEmpty().sortedByDescending { it.name }

    fun add(c: Context, uri: Uri) {
        val plain = c.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.doFinal(plain)
        File(dir(c), "${System.currentTimeMillis()}-${System.nanoTime()}").writeBytes(cipher.iv + sealed)
    }

    fun read(file: File): ByteArray {
        val data = file.readBytes()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        return cipher.doFinal(data, 12, data.size - 12)
    }

    fun write(file: File, plain: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.doFinal(plain)
        file.writeBytes(cipher.iv + sealed)
    }

    fun image(file: File, maxSide: Int): Bitmap? = runCatching {
        val data = file.readBytes()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        val plain = cipher.doFinal(data, 12, data.size - 12)
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(plain))) { d, info, _ ->
                val side = maxOf(info.size.width, info.size.height)
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetSampleSize(maxOf(1, side / maxSide))
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(plain, 0, plain.size, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / maxSide)
            }
            BitmapFactory.decodeByteArray(plain, 0, plain.size, options)
        }
    }.getOrNull()
}

private object Pin {
    private fun prefs(c: Context) = c.getSharedPreferences("aree_lock", Context.MODE_PRIVATE)

    private fun hash(pin: String, salt: ByteArray) = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)).encoded

    fun exists(c: Context) = prefs(c).contains("hash")

    fun set(c: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs(c).edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
            .apply()
    }

    fun waitSeconds(c: Context) =
        ((prefs(c).getLong("until", 0) - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)

    fun check(c: Context, pin: String): Boolean {
        val p = prefs(c)
        val salt = Base64.decode(p.getString("salt", ""), Base64.NO_WRAP)
        val ok = MessageDigest.isEqual(hash(pin, salt), Base64.decode(p.getString("hash", ""), Base64.NO_WRAP))
        val wrong = if (ok) 0 else p.getInt("wrong", 0) + 1
        val edit = p.edit().putInt("wrong", wrong)
        if (wrong >= 5) edit.putLong("until", System.currentTimeMillis() + 30_000)
        edit.apply()
        return ok
    }
}

@Composable
fun Gallery() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as Activity).window
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (!Lock.picking) Lock.unlocked = false
        }
    }
    var prayed by remember { mutableStateOf(allPrayed(prayerDay(context))) }
    LaunchedEffect(Unit) {
        while (true) {
            prayed = allPrayed(prayerDay(context))
            if (!prayed) Lock.unlocked = false
            delay(2000)
        }
    }
    when {
        !prayed -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Heading("Gallery band hai")
            Text("Aaj ki paanchon namaz poori karo. Fajr par gallery phir band ho jayegi.")
            Spacer(Modifier.height(16.dp))
            PrayerCard()
        }
        Lock.unlocked -> Photos()
        else -> PinScreen()
    }
}

@Composable
fun PinScreen(name: String = "Private Gallery", onOpen: () -> Unit = { Lock.unlocked = true }) {
    val context = LocalContext.current
    val creating = remember { !Pin.exists(context) }
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    fun submit() {
        if (pin.length < 4) {
            message = "Kam az kam 4 number"
        } else if (creating && first.isEmpty()) {
            first = pin
            message = "Wahi PIN dobara likho"
        } else if (creating) {
            if (pin == first) {
                Pin.set(context, pin)
                onOpen()
            } else {
                first = ""
                message = "PIN match nahi hua, dobara banao"
            }
        } else if (Pin.waitSeconds(context) > 0) {
            message = "${Pin.waitSeconds(context)} second ruko"
        } else if (Pin.check(context, pin)) {
            onOpen()
        } else {
            message = "Galat PIN"
        }
        pin = ""
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Logo(96)
        Spacer(Modifier.height(16.dp))
        Text(if (creating) "Naya PIN banao" else name, style = MaterialTheme.typography.headlineMedium)
        if (creating) Text("PIN bhool gaye to wapas nahi milega.", textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            pin, { pin = it.filter(Char::isDigit).take(8) }, label = { Text("PIN") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        )
        Spacer(Modifier.height(12.dp))
        MagneticButton("Kholo") { submit() }
        Text(message, Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Photo(file: File, maxSide: Int, scale: ContentScale, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { Vault.image(file, maxSide) }
    }
    Box(if (bitmap == null) modifier.shimmer() else modifier) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = scale) }
    }
}

@Composable
private fun Photos() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(Vault.list(context)) }
    var open by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        Lock.picking = false
        if (uris.isNotEmpty()) scope.launch {
            status = "Photos add ho rahi hain…"
            val failed = withContext(Dispatchers.IO) {
                uris.count { runCatching { Vault.add(context, it) }.isFailure }
            }
            files = Vault.list(context)
            status = if (failed > 0) "$failed photos add nahi huin" else ""
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Heading("Gallery") }
            MagneticButton("Photos add karo") {
                Lock.picking = true
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        Text("Encrypted copies. Uninstall karne par mit jayengi. Phone wali asal photos wahin rehti hain.",
            style = MaterialTheme.typography.bodySmall)
        if (status.isNotEmpty()) Text(status)
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(files, key = { it.name }) { file ->
                Photo(
                    file, 300, ContentScale.Crop,
                    Modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface).clickable { open = file },
                )
            }
        }
    }

    open?.let { file ->
        Dialog(
            onDismissRequest = { open = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn),
        ) {
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                Photo(file, 2000, ContentScale.Fit, Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Button(onClick = { open = null }) { Text("Band") }
                    HoldButton("Dabaye rakho") {
                        file.delete()
                        files = Vault.list(context)
                        open = null
                    }
                }
            }
        }
    }
}
