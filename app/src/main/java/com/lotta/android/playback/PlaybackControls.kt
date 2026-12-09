package com.lotta.android.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Dialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay

/** Mini-player backed by the app MediaSession. Expands into Now Playing and queue. */
@Composable
fun PlaybackControls(context: Context, modifier: Modifier = Modifier) {
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var title by remember { mutableStateOf("Nada se está reproduciendo") }
    var artist by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var duration by remember { mutableFloatStateOf(0f) }
    var position by remember { mutableFloatStateOf(0f) }
    var connected by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var queueVersion by remember { mutableIntStateOf(0) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var shuffleEnabled by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, MediaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching {
                val player = future.get()
                controller = player
                connected = true
                fun refresh() {
                    title = player.mediaMetadata.title?.toString() ?: "Sin título"
                    artist = player.mediaMetadata.artist?.toString().orEmpty()
                    playing = player.isPlaying
                    duration = player.duration.coerceAtLeast(0L).toFloat()
                    position = player.currentPosition.coerceAtLeast(0L).toFloat()
                    currentIndex = player.currentMediaItemIndex
                    repeatMode = player.repeatMode
                    shuffleEnabled = player.shuffleModeEnabled
                    queueVersion++
                }
                refresh()
                player.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = refresh()
                    override fun onIsPlayingChanged(isPlaying: Boolean) = refresh()
                    override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = refresh()
                    override fun onRepeatModeChanged(repeatMode: Int) = refresh()
                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = refresh()
                })
            }.onFailure { connected = false }
        }, MoreExecutors.directExecutor())
        onDispose {
            controller?.release()
            controller = null
        }
    }

    LaunchedEffect(controller, playing) {
        while (controller != null && playing) {
            position = controller?.currentPosition?.coerceAtLeast(0L)?.toFloat() ?: 0f
            delay(500)
        }
    }

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable { showNowPlaying = true },
                horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("REPRODUCIENDO")
                    Text(title)
                    if (artist.isNotBlank()) Text(artist)
                }
                Text("Abrir")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Button(onClick = { controller?.seekToPreviousMediaItem() }, enabled = connected) { Text("Anterior") }
                Button(onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } }, enabled = connected) {
                    Text(if (playing) "Pausar" else "Reproducir")
                }
                Button(onClick = { controller?.seekToNextMediaItem() }, enabled = connected) { Text("Siguiente") }
            }
        }
    }

    if (showNowPlaying) {
        Dialog(onDismissRequest = { showNowPlaying = false }) {
            Surface {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("NOW PLAYING")
                    Text(title)
                    Text(artist)
                    Slider(
                        value = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { fraction -> position = fraction * duration },
                        onValueChangeFinished = { controller?.seekTo(position.toLong()) },
                        enabled = connected && duration > 0f
                    )
                    Text((position / 1000f).toInt().toString() + " s / " + (duration / 1000f).toInt() + " s")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Button(onClick = { controller?.seekToPreviousMediaItem() }, enabled = connected) { Text("Anterior") }
                        Button(onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } }, enabled = connected) {
                            Text(if (playing) "Pausar" else "Reproducir")
                        }
                        Button(onClick = { controller?.seekToNextMediaItem() }, enabled = connected) { Text("Siguiente") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Button(onClick = {
                            val next = when (repeatMode) {
                                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                else -> Player.REPEAT_MODE_OFF
                            }
                            controller?.repeatMode = next
                            repeatMode = next
                        }, enabled = connected) {
                            Text("Repetir: " + when (repeatMode) {
                                Player.REPEAT_MODE_ALL -> "Todo"
                                Player.REPEAT_MODE_ONE -> "Una"
                                else -> "No"
                            })
                        }
                        Button(onClick = {
                            val next = !shuffleEnabled
                            controller?.shuffleModeEnabled = next
                            shuffleEnabled = next
                        }, enabled = connected) { Text(if (shuffleEnabled) "Aleatorio: Sí" else "Aleatorio: No") }
                    }
                    Button(onClick = { showQueue = !showQueue }, enabled = connected && (controller?.mediaItemCount ?: 0) > 0) {
                        Text(if (showQueue) "Ocultar cola" else "Cola (" + (controller?.mediaItemCount ?: 0) + ")")
                    }
                    if (showQueue) {
                        Text("Cola de reproducción")
                        val activeController = controller
                        val count = activeController?.mediaItemCount ?: 0
                        if (count == 0) {
                            Text("La cola está vacía.")
                        } else {
                            val version = queueVersion
                            val queueItems = (0 until count).map { activeController!!.getMediaItemAt(it) }
                            LazyColumn {
                                itemsIndexed(queueItems) { index, item ->
                                    val itemTitle = item.mediaMetadata.title?.toString() ?: "Sin título"
                                    val itemArtist = item.mediaMetadata.artist?.toString().orEmpty()
                                    Row(
                                        Modifier.fillMaxWidth().clickable { activeController?.seekTo(index, 0L) }
                                            .padding(vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(if (index == currentIndex) "▶ " + itemTitle else itemTitle)
                                            if (itemArtist.isNotBlank()) Text(itemArtist)
                                        }
                                        if (index != currentIndex) {
                                            Button(onClick = { activeController?.removeMediaItem(index); queueVersion++ }) {
                                                Text("Quitar")
                                            }
                                        }
                                    }
                                }
                            }
                            if (version < 0) Text("")
                        }
                    }
                    Button(onClick = { showNowPlaying = false }) { Text("Cerrar") }
                }
            }
        }
    }
}
