package com.lotta.android.playback

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.lotta.android.data.JellyfinClient
import com.lotta.android.data.JellyfinItem

class MediaPlaybackService : MediaSessionService() {
    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val engine = ExoPlayer.Builder(this).build()
        engine.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "Falló una pista durante la reproducción", error)
                runCatching {
                    if (engine.hasNextMediaItem()) engine.seekToNextMediaItem()
                }.onFailure { recoveryError ->
                    Log.e(TAG, "No se pudo continuar con la siguiente pista", recoveryError)
                }
            }
        })
        exoPlayer = engine
        mediaSession = MediaSession.Builder(this, engine).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_PLAY_QUEUE) {
            runCatching {
                val ids = intent.getStringArrayListExtra(EXTRA_IDS).orEmpty()
                val urls = intent.getStringArrayListExtra(EXTRA_URLS).orEmpty()
                val titles = intent.getStringArrayListExtra(EXTRA_TITLES).orEmpty()
                val artists = intent.getStringArrayListExtra(EXTRA_ARTISTS).orEmpty()
                val artwork = intent.getStringArrayListExtra(EXTRA_ARTWORKS).orEmpty()
                val durations = intent.getLongArrayExtra(EXTRA_DURATIONS) ?: LongArray(ids.size)

                require(ids.isNotEmpty()) { "La cola de reproducción está vacía." }
                require(ids.size == urls.size && urls.size == titles.size && titles.size == artists.size) {
                    "La información de la cola está incompleta."
                }

                val items = ids.indices.map { index ->
                    require(urls[index].isNotBlank()) { "La pista no tiene una dirección de audio válida." }
                    val metadata = MediaMetadata.Builder()
                        .setTitle(titles[index].ifBlank { "Sin título" })
                        .setArtist(artists[index])
                        .setArtworkUri(artwork.getOrNull(index)?.takeIf { it.isNotBlank() }?.let(android.net.Uri::parse))
                        .setExtras(Bundle().apply { putLong(EXTRA_DURATION_MS, durations.getOrElse(index) { 0L }) })
                        .build()
                    MediaItem.Builder()
                        .setMediaId(ids[index])
                        .setUri(urls[index])
                        .setMediaMetadata(metadata)
                        .build()
                }

                val player = exoPlayer ?: error("El reproductor no está inicializado.")
                val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0).coerceIn(0, items.lastIndex)
                player.stop()
                player.clearMediaItems()
                player.setMediaItems(items, startIndex, 0L)
                player.prepare()
                player.play()
            }.onFailure { error ->
                Log.e(TAG, "No se pudo iniciar la cola de reproducción", error)
            }
        }
        return START_NOT_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        exoPlayer?.release()
        mediaSession = null
        exoPlayer = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "LottaPlayback"
        private const val ACTION_PLAY_QUEUE = "com.lotta.android.action.PLAY_QUEUE"
        private const val EXTRA_IDS = "com.lotta.android.extra.IDS"
        private const val EXTRA_URLS = "com.lotta.android.extra.URLS"
        private const val EXTRA_TITLES = "com.lotta.android.extra.TITLES"
        private const val EXTRA_ARTISTS = "com.lotta.android.extra.ARTISTS"
        private const val EXTRA_ARTWORKS = "com.lotta.android.extra.ARTWORKS"
        private const val EXTRA_DURATIONS = "com.lotta.android.extra.DURATIONS"
        const val EXTRA_DURATION_MS = "com.lotta.android.extra.DURATION_MS"
        private const val EXTRA_START_INDEX = "com.lotta.android.extra.START_INDEX"

        fun playQueue(context: Context, tracks: List<JellyfinItem>, startIndex: Int, client: JellyfinClient) {
            if (tracks.isEmpty()) return
            val intent = Intent(context, MediaPlaybackService::class.java).apply {
                action = ACTION_PLAY_QUEUE
                putStringArrayListExtra(EXTRA_IDS, ArrayList(tracks.map { it.id }))
                putStringArrayListExtra(EXTRA_URLS, ArrayList(tracks.map { client.audioUrl(it.id, maxBitrate = 320_000, hls = true) }))
                putStringArrayListExtra(EXTRA_TITLES, ArrayList(tracks.map { it.name }))
                putStringArrayListExtra(EXTRA_ARTISTS, ArrayList(tracks.map { it.artistLine }))
                putStringArrayListExtra(EXTRA_ARTWORKS, ArrayList(tracks.map { client.imageUrl(it.albumId ?: it.id) }))
                putExtra(EXTRA_DURATIONS, tracks.map { it.runTimeTicks?.div(10_000L) ?: 0L }.toLongArray())
                putExtra(EXTRA_START_INDEX, startIndex)
            }
            context.startForegroundService(intent)
        }
    }
}