package com.lotta.android.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.MoreExecutors
import com.lotta.android.data.JellyfinClient
import com.lotta.android.data.JellyfinLyrics
import kotlinx.coroutines.delay

@Composable
fun PlaybackControls(context: Context, client: JellyfinClient, modifier: Modifier = Modifier) {
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var title by remember { mutableStateOf("Nada se está reproduciendo") }
    var artist by remember { mutableStateOf("") }
    var artworkUrl by remember { mutableStateOf<String?>(null) }
    var trackId by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var duration by remember { mutableFloatStateOf(0f) }
    var position by remember { mutableFloatStateOf(0f) }
    var connected by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(true) }
    var lyrics by remember { mutableStateOf<JellyfinLyrics?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsError by remember { mutableStateOf<String?>(null) }
    var queueVersion by remember { mutableIntStateOf(0) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var hasNextTrack by remember { mutableStateOf(false) }
    var hasPreviousTrack by remember { mutableStateOf(false) }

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
                    artworkUrl = player.currentMediaItem?.mediaMetadata?.artworkUri?.toString()
                    trackId = player.currentMediaItem?.mediaId.orEmpty()
                    playing = player.isPlaying
                    duration = player.duration.coerceAtLeast(0L).toFloat()
                    position = player.currentPosition.coerceAtLeast(0L).toFloat()
                    currentIndex = player.currentMediaItemIndex
                    repeatMode = player.repeatMode
                    shuffleEnabled = player.shuffleModeEnabled
                    hasNextTrack = player.hasNextMediaItem()
                    hasPreviousTrack = player.hasPreviousMediaItem()
                    queueVersion++
                }
                refresh()
                player.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = refresh()
                    override fun onIsPlayingChanged(isPlaying: Boolean) = refresh()
                    override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = refresh()
                    override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) = refresh()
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

    LaunchedEffect(trackId) {
        lyrics = null
        lyricsError = null
        if (trackId.isNotBlank()) {
            lyricsLoading = true
            runCatching {
                val lyricItem = com.lotta.android.data.JellyfinItem(
                    id = trackId, name = title, type = "Audio", album = null, albumId = null,
                    albumArtist = artist, artists = artist.split(",").map { it.trim() }.filter { it.isNotBlank() },
                    runTimeTicks = duration.toLong().takeIf { it > 0L }?.times(10_000L),
                    indexNumber = null, parentIndexNumber = null, imageTag = null, childCount = null,
                    mediaType = "Audio", playlistItemId = null, genres = emptyList(), isFavorite = false
                )
                client.lyrics(lyricItem)
            }
                .onSuccess { lyrics = it }
                .onFailure { lyricsError = it.message ?: "No se pudieron cargar las letras." }
            lyricsLoading = false
        }
    }

    LaunchedEffect(controller, playing) {
        while (controller != null && playing) {
            position = controller?.currentPosition?.coerceAtLeast(0L)?.toFloat() ?: 0f
            delay(250)
        }
    }

    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable { showNowPlaying = true }.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (artworkUrl != null) {
                AsyncImage(artworkUrl, null, Modifier.size(54.dp).clip(RoundedCornerShape(9.dp)), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f)) {
                Text(if (playing) "SONANDO AHORA" else "REPRODUCTOR", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary)
                Text(title, maxLines = 1, fontWeight = FontWeight.SemiBold)
                Text(artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(
                onClick = { showNowPlaying = true; showLyrics = true },
                enabled = connected && trackId.isNotBlank()
            ) { Text("♫ Letras") }
            Button(onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } }, enabled = connected) {
                Text(if (playing) "Ⅱ" else "▶")
            }
        }
    }

    if (showNowPlaying) {
        Dialog(onDismissRequest = { showNowPlaying = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("REPRODUCIENDO", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text("⌄", Modifier.clickable { showNowPlaying = false })
                    }
                    if (artworkUrl != null) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = "Portada de $title",
                            modifier = Modifier.fillMaxWidth(0.78f).aspectRatio(1f).clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(Modifier.fillMaxWidth(0.78f).aspectRatio(1f), shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text("♪", Modifier.fillMaxSize(), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.displayLarge)
                        }
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2)
                        Text(artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Slider(
                        value = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { fraction -> position = fraction * duration },
                        onValueChangeFinished = { controller?.seekTo(position.toLong()) },
                        enabled = connected && duration > 0f
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(position))
                        Text(formatTime(duration))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { controller?.shuffleModeEnabled = !shuffleEnabled }, enabled = connected) {
                            Text(if (shuffleEnabled) "Aleatorio ✓" else "Aleatorio")
                        }
                        Button(
                            onClick = { runCatching { controller?.let { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() } } },
                            enabled = connected && hasPreviousTrack
                        ) { Text("|◀") }
                        Button(onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } }, enabled = connected) {
                            Text(if (playing) "Ⅱ" else "▶")
                        }
                        Button(
                            onClick = { runCatching { controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() } } },
                            enabled = connected && hasNextTrack
                        ) { Text("▶|") }
                        Button(onClick = {
                            val next = when (repeatMode) {
                                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                else -> Player.REPEAT_MODE_OFF
                            }
                            controller?.repeatMode = next
                            repeatMode = next
                        }, enabled = connected) {
                            Text(when (repeatMode) {
                                Player.REPEAT_MODE_ALL -> "Repetir todo"
                                Player.REPEAT_MODE_ONE -> "Repetir 1"
                                else -> "Repetir"
                            })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("LETRAS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showLyrics = !showLyrics }) {
                            Text(if (showLyrics) "Ocultar" else "♫ Mostrar letras")
                        }
                    }
                    if (showLyrics) {
                        when {
                            lyricsLoading -> Text("Buscando letras…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            lyricsError != null -> Text(lyricsError!!, color = MaterialTheme.colorScheme.error)
                            lyrics == null -> Text("No hay letras disponibles para esta canción.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else -> {
                                val currentLine = lyrics?.currentLine(position / 1000.0)
                                val lyricsListState = rememberLazyListState()
                                LaunchedEffect(currentLine) {
                                    if (currentLine != null) lyricsListState.animateScrollToItem((currentLine - 2).coerceAtLeast(0))
                                }
                                LazyColumn(state = lyricsListState, modifier = Modifier.fillMaxWidth().height(190.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    itemsIndexed(lyrics!!.lines) { index, line ->
                                        Text(
                                            line.text,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            textAlign = TextAlign.Center,
                                            style = if (index == currentLine) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (index == currentLine) FontWeight.Bold else FontWeight.Normal,
                                            color = if (index == currentLine) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Button(onClick = { showNowPlaying = false }, modifier = Modifier.fillMaxWidth()) { Text("Cerrar") }
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Float): String {
    val totalSeconds = (milliseconds / 1000f).toInt().coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}