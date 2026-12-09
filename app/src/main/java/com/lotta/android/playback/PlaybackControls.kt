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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay

/**
 * Playback surface backed by the MediaSession used by the notification and lock screen.
 * It intentionally owns no second player.
 */
@Composable
fun PlaybackControls(context: Context, modifier: Modifier = Modifier) {
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var title by remember { mutableStateOf("Nada se está reproduciendo") }
    var artist by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var duration by remember { mutableFloatStateOf(0f) }
    var position by remember { mutableFloatStateOf(0f) }
    var connected by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var queueVersion by remember { mutableIntStateOf(0) }
    var currentIndex by remember { mutableIntStateOf(-1) }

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
                    queueVersion++
                }
                refresh()
                player.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = refresh()
                    override fun onIsPlayingChanged(isPlaying: Boolean) = refresh()
                    override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = refresh()
                })
            }.onFailure { connected = false }
        }, MoreExecutors.directExecutor())
        onDispose {
            controller?.release()
            controller = null
        }
    }

    // Media3 does not emit a position callback for every playback tick.
    LaunchedEffect(controller, playing) {
        while (controller != null && playing) {
            position = controller?.currentPosition?.coerceAtLeast(0L)?.toFloat() ?: 0f
            delay(500)
        }
    }

    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("REPRODUCIENDO")
            Text(title)
            if (artist.isNotBlank()) Text(artist)
            Slider(
                value = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f,
                onValueChange = { fraction ->
                    position = fraction * duration
                    controller?.seekTo(position.toLong())
                },
                enabled = connected && duration > 0f
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Button(onClick = { controller?.seekToPreviousMediaItem() }, enabled = connected) { Text("Anterior") }
                Button(onClick = {
                    controller?.let { if (it.isPlaying) it.pause() else it.play() }
                }, enabled = connected) { Text(if (playing) "Pausar" else "Reproducir") }
                Button(onClick = { controller?.seekToNextMediaItem() }, enabled = connected) { Text("Siguiente") }
            }
            Button(onClick = { showQueue = !showQueue }, enabled = connected && (controller?.mediaItemCount ?: 0) > 0) {
                Text(if (showQueue) "Ocultar cola" else "Ver cola (\${controller?.mediaItemCount ?: 0})")
            }
            if (showQueue) {
                Text("Cola de reproducción")
                val activeController = controller
                val count = activeController?.mediaItemCount ?: 0
                if (count == 0) {
                    Text("La cola está vacía.")
                } else {
                    val queueItems = (0 until count).map { activeController!!.getMediaItemAt(it) }
                    LazyColumn {
                        itemsIndexed(queueItems) { index, item ->
                            val itemTitle = item.mediaMetadata.title?.toString() ?: "Sin título"
                            val itemArtist = item.mediaMetadata.artist?.toString().orEmpty()
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    activeController?.seekTo(index, 0L)
                                }.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (index == currentIndex) "▶ $itemTitle" else itemTitle)
                                    if (itemArtist.isNotBlank()) Text(itemArtist)
                                }
                                Button(onClick = {
                                    activeController?.removeMediaItem(index)
                                    queueVersion++
                                }) { Text("Quitar") }
                            }
                        }
                    }
                }
            }
        }
    }
}
