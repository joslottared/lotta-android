package com.lotta.android.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    var isSeeking by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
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
                    val mediaDuration = player.currentMediaItem?.mediaMetadata?.extras
                        ?.getLong(MediaPlaybackService.EXTRA_DURATION_MS, 0L) ?: 0L
                    duration = (player.duration.takeIf { it > 0L } ?: mediaDuration).coerceAtLeast(0L).toFloat()
                    if (!isSeeking) position = player.currentPosition.coerceAtLeast(0L).toFloat()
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
                    override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) { isSeeking = false; refresh() }
                    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                        position = newPosition.positionMs.coerceAtLeast(0L).toFloat()
                        isSeeking = false
                    }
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
            if (!isSeeking) {
                position = controller?.currentPosition?.coerceAtLeast(0L)?.toFloat() ?: 0f
            }
            delay(250)
        }
    }

    val seekTo: (Long) -> Unit = { requestedMs ->
        val target = requestedMs.coerceAtLeast(0L).let { if (duration > 0f) it.coerceAtMost(duration.toLong()) else it }
        position = target.toFloat()
        isSeeking = true
        controller?.seekTo(target)
    }

    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable { showNowPlaying = true }.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (artworkUrl != null) {
                AsyncImage(artworkUrl, null, Modifier.size(54.dp).clip(RoundedCornerShape(9.dp)), contentScale = ContentScale.Fit)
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
        Dialog(
            onDismissRequest = { showNowPlaying = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BoxWithConstraints(
                Modifier.fillMaxSize().background(Color.Black)
            ) {
                val landscape = maxWidth > maxHeight
                val cardHeight = if (landscape) (maxHeight * 0.62f).coerceIn(220.dp, 420.dp)
                    else (maxHeight * 0.58f).coerceIn(300.dp, 560.dp)
                Box(Modifier.fillMaxSize()) {
                    if (artworkUrl != null) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().blur(42.dp),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.68f)))
                    Column(
                        Modifier.fillMaxSize().padding(
                            horizontal = if (landscape) 34.dp else 20.dp,
                            vertical = if (landscape) 18.dp else 24.dp
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("REPRODUCIENDO", style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.78f))
                            Text("⌄", Modifier.clickable { showNowPlaying = false }.padding(8.dp),
                                color = Color.White, style = MaterialTheme.typography.titleLarge)
                        }
                        Box(
                            Modifier.fillMaxWidth().weight(1f, fill = false)
                                .height(cardHeight).widthIn(max = if (landscape) 760.dp else 620.dp)
                                .clip(RoundedCornerShape(24.dp))
                        ) {
                            if (artworkUrl != null) {
                                AsyncImage(
                                    model = artworkUrl,
                                    contentDescription = "Portada de $title",
                                    modifier = Modifier.fillMaxSize().padding(12.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Box(Modifier.fillMaxSize().background(Color(0xFF25232D)))
                            }
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (showLyrics) 0.58f else 0.16f)))
                            val currentLyrics = lyrics
                            val currentLine = currentLyrics?.currentLine(position / 1000.0)
                            when {
                                lyricsLoading && showLyrics -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Buscando letras…", color = Color.White)
                                }
                                lyricsError != null && showLyrics -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text(lyricsError!!, color = Color.White, textAlign = TextAlign.Center)
                                }
                                lyrics == null && showLyrics -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text("No hay letras disponibles para esta canción.", color = Color.White,
                                        textAlign = TextAlign.Center)
                                }
                                showLyrics && currentLyrics != null -> {
                                    val displayedLyrics = currentLyrics
                                    val listState = rememberLazyListState()
                                    LaunchedEffect(trackId, currentLine, displayedLyrics) {
                                        if (currentLine != null && currentLine in displayedLyrics.lines.indices) {
                                            listState.animateScrollToItem((currentLine - 1).coerceAtLeast(0))
                                        }
                                    }
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize().padding(
                                            horizontal = if (landscape) 34.dp else 24.dp,
                                            vertical = 22.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        itemsIndexed(displayedLyrics.lines) { index, line ->
                                            val active = index == currentLine
                                            Text(
                                                line.text,
                                                modifier = Modifier.fillMaxWidth().clickable(enabled = line.startSeconds != null) { line.startSeconds?.let { seconds -> seekTo((seconds * 1000.0).toLong()) } },
                                                textAlign = TextAlign.Start,
                                                style = if (active) MaterialTheme.typography.headlineSmall
                                                    else MaterialTheme.typography.titleMedium,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = Color.White.copy(alpha = if (active) 1f else 0.58f)
                                            )
                                        }
                                    }
                                }
                                else -> Column(
                                    Modifier.fillMaxSize().padding(24.dp),
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold)
                                    Text(artist, color = Color.White.copy(alpha = 0.8f))
                                }
                            }
                        }
                        Column(
                            Modifier.fillMaxWidth().widthIn(max = 760.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (showLyrics) {
                                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(artist, color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            Slider(
                                value = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f,
                                onValueChange = { fraction ->
                                    isSeeking = true
                                    if (duration > 0f) position = fraction * duration
                                },
                                onValueChangeFinished = {
                                    if (duration > 0f) seekTo(position.toLong())
                                },
                                enabled = connected && duration > 0f
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatTime(position), color = Color.White.copy(alpha = 0.85f))
                                Text(formatTime(duration), color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().widthIn(max = 760.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { controller?.shuffleModeEnabled = !shuffleEnabled },
                                enabled = connected) {
                                Text(if (shuffleEnabled) "Aleatorio ✓" else "Aleatorio", color = Color.White)
                            }
                            Button(
                                onClick = { runCatching { controller?.let { p ->
                                    val i = p.currentMediaItemIndex - 1
                                    if (i >= 0 && i < p.mediaItemCount) { p.seekTo(i, 0L); if (p.playbackState == Player.STATE_IDLE) p.prepare(); p.play() }
                                } } },
                                enabled = connected && hasPreviousTrack
                            ) { Text("|◀") }
                            Button(onClick = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                                enabled = connected) { Text(if (playing) "Ⅱ" else "▶") }
                            Button(
                                onClick = { runCatching { controller?.let { p ->
                                    val i = p.currentMediaItemIndex + 1
                                    if (i >= 0 && i < p.mediaItemCount) { p.seekTo(i, 0L); if (p.playbackState == Player.STATE_IDLE) p.prepare(); p.play() }
                                } } },
                                enabled = connected && hasNextTrack
                            ) { Text("▶|") }
                            TextButton(onClick = {
                                repeatMode = when (repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                                controller?.repeatMode = repeatMode
                            }, enabled = connected) {
                                Text(when (repeatMode) {
                                    Player.REPEAT_MODE_ALL -> "Repetir todo"
                                    Player.REPEAT_MODE_ONE -> "Repetir 1"
                                    else -> "Repetir"
                                }, color = Color.White)
                            }
                        }
                        Row(Modifier.fillMaxWidth().widthIn(max = 760.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showLyrics = !showLyrics },
                                enabled = connected && trackId.isNotBlank()) {
                                Text(if (showLyrics) "▣ Ver portada" else "♫ Letras", color = Color.White)
                            }
                            TextButton(onClick = { showNowPlaying = false }) {
                                Text("Cerrar", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Float): String {
    val totalSeconds = (milliseconds / 1000f).toInt().coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}