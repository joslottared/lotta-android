package com.lotta.android.playback

import android.content.Context
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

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
        if (intent?.action == ACTION_PLAY) {
            val url = intent.getStringExtra(EXTRA_URL)
            if (!url.isNullOrBlank()) {
                val metadata = MediaMetadata.Builder()
                    .setTitle(intent.getStringExtra(EXTRA_TITLE) ?: "Sin título")
                    .setArtist(intent.getStringExtra(EXTRA_ARTIST) ?: "Artista desconocido")
                    .setArtworkUri(intent.getStringExtra(EXTRA_ARTWORK)?.let(android.net.Uri::parse))
                    .build()
                exoPlayer?.setMediaItem(MediaItem.Builder().setUri(url).setMediaMetadata(metadata).build())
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
        private const val ACTION_PLAY = "com.lotta.android.action.PLAY"
        private const val EXTRA_URL = "com.lotta.android.extra.URL"
        private const val EXTRA_TITLE = "com.lotta.android.extra.TITLE"
        private const val EXTRA_ARTIST = "com.lotta.android.extra.ARTIST"
        private const val EXTRA_ARTWORK = "com.lotta.android.extra.ARTWORK"
        fun play(context: Context, url: String, title: String, artist: String, artworkUrl: String?) {
            val intent = Intent(context, MediaPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_ARTWORK, artworkUrl)
            }
            context.startForegroundService(intent)
        }
    }
}
