package com.lotta.android.playback

import android.content.Context
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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
        exoPlayer = engine
        mediaSession = MediaSession.Builder(this, engine).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_PLAY_QUEUE) {
            val ids = intent.getStringArrayListExtra(EXTRA_IDS).orEmpty()
            val urls = intent.getStringArrayListExtra(EXTRA_URLS).orEmpty()
            val titles = intent.getStringArrayListExtra(EXTRA_TITLES).orEmpty()
            val artists = intent.getStringArrayListExtra(EXTRA_ARTISTS).orEmpty()
            val artwork = intent.getStringArrayListExtra(EXTRA_ARTWORKS).orEmpty()
            if (ids.isNotEmpty() && ids.size == urls.size && urls.size == titles.size && titles.size == artists.size) {
                val items = urls.indices.map { index ->
                    val metadata = MediaMetadata.Builder()
                        .setTitle(titles[index])
                        .setArtist(artists[index])
                        .setArtworkUri(artwork.getOrNull(index)?.takeIf { it.isNotBlank() }?.let(android.net.Uri::parse))
                        .build()
                    MediaItem.Builder().setMediaId(ids[index]).setUri(urls[index])
                        .setMediaMetadata(metadata).build()
                }
                val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0).coerceIn(items.indices)
                exoPlayer?.setMediaItems(items, startIndex, 0L)
                exoPlayer?.prepare()
                exoPlayer?.play()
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
        private const val ACTION_PLAY_QUEUE = "com.lotta.android.action.PLAY_QUEUE"
        private const val EXTRA_IDS = "com.lotta.android.extra.IDS"
        private const val EXTRA_URLS = "com.lotta.android.extra.URLS"
        private const val EXTRA_TITLES = "com.lotta.android.extra.TITLES"
        private const val EXTRA_ARTISTS = "com.lotta.android.extra.ARTISTS"
        private const val EXTRA_ARTWORKS = "com.lotta.android.extra.ARTWORKS"
        private const val EXTRA_START_INDEX = "com.lotta.android.extra.START_INDEX"

        fun playQueue(context: Context, tracks: List<JellyfinItem>, startIndex: Int, client: JellyfinClient) {
            if (tracks.isEmpty()) return
            val intent = Intent(context, MediaPlaybackService::class.java).apply {
                action = ACTION_PLAY_QUEUE
                putStringArrayListExtra(EXTRA_IDS, ArrayList(tracks.map { it.id }))
                putStringArrayListExtra(EXTRA_URLS, ArrayList(tracks.map { client.audioUrl(it.id) }))
                putStringArrayListExtra(EXTRA_TITLES, ArrayList(tracks.map { it.name }))
                putStringArrayListExtra(EXTRA_ARTISTS, ArrayList(tracks.map { it.artistLine }))
                putStringArrayListExtra(EXTRA_ARTWORKS, ArrayList(tracks.map { client.imageUrl(it.albumId ?: it.id) }))
                putExtra(EXTRA_START_INDEX, startIndex)
            }
            context.startForegroundService(intent)
        }
    }
}