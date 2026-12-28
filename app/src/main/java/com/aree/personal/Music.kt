package com.aree.personal

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Plays in the background with notification and lock-screen controls. */
class MusicService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        session = MediaSession.Builder(this, player).setCallback(object : MediaSession.Callback {
            override fun onAddMediaItems(
                mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
            ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                mediaItems.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }.toMutableList()
            )
        }).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (session?.player?.playWhenReady != true) stopSelf()
    }

    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

private data class Song(val uri: String, val title: String, val artist: String, val favourite: Boolean)

private object Songs {
    private fun prefs(c: Context) = c.getSharedPreferences("aree_music", Context.MODE_PRIVATE)

    fun all(c: Context): List<Song> {
        val a = JSONArray(prefs(c).getString("songs", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }
            .map { Song(it.getString("uri"), it.getString("title"), it.getString("artist"), it.getBoolean("fav")) }
    }

    fun write(c: Context, list: List<Song>) {
        val a = JSONArray(list.map {
            JSONObject().put("uri", it.uri).put("title", it.title).put("artist", it.artist).put("fav", it.favourite)
        })
        prefs(c).edit().putString("songs", a.toString()).apply()
    }

    fun read(c: Context, uri: Uri): Song {
        runCatching { c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val meta = MediaMetadataRetriever()
        return try {
            meta.setDataSource(c, uri)
            Song(
                uri.toString(),
                meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: uri.lastPathSegment.orEmpty().substringAfterLast('/'),
                meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty(),
                false,
            )
        } catch (e: Exception) {
            Song(uri.toString(), uri.lastPathSegment.orEmpty(), "", false)
        } finally {
            meta.release()
        }
    }
}

private val sleepHandler = Handler(Looper.getMainLooper())

@Composable
fun MusicPage() {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaController?>(null) }
    var songs by remember { mutableStateOf(Songs.all(context)) }
    var search by remember { mutableStateOf("") }
    var onlyFavourites by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var position by remember { mutableLongStateOf(0) }
    var length by remember { mutableLongStateOf(0) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatAll by remember { mutableStateOf(false) }
    var sleep by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val future = MediaController.Builder(app, SessionToken(app, ComponentName(app, MusicService::class.java))).buildAsync()
        future.addListener({ runCatching { player = future.get() } }, ContextCompat.getMainExecutor(app))
        onDispose {
            player = null
            MediaController.releaseFuture(future)
        }
    }
    LaunchedEffect(player) {
        while (true) {
            player?.let {
                playing = it.isPlaying
                title = it.mediaMetadata.title?.toString().orEmpty()
                position = it.currentPosition
                length = it.duration.coerceAtLeast(0)
                shuffle = it.shuffleModeEnabled
                repeatAll = it.repeatMode != Player.REPEAT_MODE_OFF
            }
            delay(500)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            val known = songs.map { it.uri }.toSet()
            val added = withContext(Dispatchers.IO) { uris.filter { it.toString() !in known }.map { Songs.read(app, it) } }
            songs = (songs + added).sortedBy { it.title.lowercase() }
            Songs.write(app, songs)
        }
    }

    val shown = songs.filter {
        (!onlyFavourites || it.favourite) && (it.title + " " + it.artist).contains(search, true)
    }

    fun play(index: Int) {
        val p = player ?: return
        val items = shown.map {
            MediaItem.Builder().setMediaId(it.uri)
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(it.uri)).build())
                .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist).build())
                .build()
        }
        p.setMediaItems(items, index, 0)
        p.prepare()
        p.play()
    }

    MagneticButton("Phone se gaane add karo", Modifier.fillMaxWidth()) { picker.launch(arrayOf("audio/*")) }
    Spacer(Modifier.height(12.dp))
    Tile {
        Text(title.ifBlank { "Koi gaana nahi chal raha" }, style = MaterialTheme.typography.titleLarge, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Slider(
            position.coerceIn(0, length).toFloat(),
            { position = it.toLong(); player?.seekTo(it.toLong()) },
            valueRange = 0f..length.coerceAtLeast(1).toFloat(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconToggleButton(shuffle, { player?.shuffleModeEnabled = it }) {
                Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = { player?.seekToPrevious() }) { Icon(Icons.Rounded.SkipPrevious, "Pichla") }
            FilledIconButton(onClick = { player?.let { if (it.isPlaying) it.pause() else it.play() } }) {
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play")
            }
            IconButton(onClick = { player?.seekToNext() }) { Icon(Icons.Rounded.SkipNext, "Agla") }
            IconToggleButton(repeatAll, { player?.repeatMode = if (it) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF }) {
                Icon(Icons.Rounded.Repeat, "Repeat", tint = if (repeatAll) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Sleep")
            listOf(15, 30, 60).forEach { minutes ->
                FilterChip(sleep == "$minutes", {
                    sleep = "$minutes"
                    sleepHandler.removeCallbacksAndMessages(null)
                    sleepHandler.postDelayed({
                        val future = MediaController.Builder(app, SessionToken(app, ComponentName(app, MusicService::class.java))).buildAsync()
                        future.addListener({
                            runCatching { future.get().pause() }
                            MediaController.releaseFuture(future)
                        }, ContextCompat.getMainExecutor(app))
                    }, minutes * 60_000L)
                }, { Text("$minutes m") })
            }
        }
    }
    SearchExpand(search) { search = it }
    FilterChip(onlyFavourites, { onlyFavourites = !onlyFavourites }, { Text("Favourites") })
    shown.forEachIndexed { i, song ->
        Tile(onClick = { play(i) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    if (song.artist.isNotEmpty()) Text(song.artist, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = {
                    songs = songs.map { if (it.uri == song.uri) it.copy(favourite = !it.favourite) else it }
                    Songs.write(app, songs)
                }) { Icon(if (song.favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favourite") }
                IconButton(onClick = {
                    songs = songs.filter { it.uri != song.uri }
                    Songs.write(app, songs)
                }) { Icon(Icons.Rounded.Close, "Hatao") }
            }
        }
    }
}
