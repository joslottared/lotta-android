package com.lotta.android.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.lotta.android.data.JellyfinClient
import com.lotta.android.data.JellyfinItem
import com.lotta.android.data.JellyfinLyrics
import kotlinx.coroutines.delay

@Composable
fun LyricsDialog(item: JellyfinItem, client: JellyfinClient, context: Context, onDismiss: () -> Unit) {
    var lyrics by remember(item.id) { mutableStateOf<JellyfinLyrics?>(null) }
    var loading by remember(item.id) { mutableStateOf(true) }
    var error by remember(item.id) { mutableStateOf<String?>(null) }
    var positionSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(item.id) {
        runCatching { lyrics = client.lyrics(item) }
            .onFailure { error = it.message ?: "No se pudieron cargar las letras." }
        loading = false
    }

    LaunchedEffect(item.id) {
        val token = SessionToken(context, ComponentName(context, MediaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        var controller: MediaController? = null
        future.addListener({
            runCatching { controller = future.get() }
        }, MoreExecutors.directExecutor())
        try {
            while (true) {
                positionSeconds = (controller?.currentPosition ?: 0L) / 1000f
                delay(250)
            }
        } finally {
            controller?.release()
        }
    }

    val activeLine = lyrics?.currentLine(positionSeconds.toDouble())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Letras · " + item.name) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (loading) CircularProgressIndicator()
                error?.let { Text(it) }
                if (!loading && lyrics == null && error == null) Text("No hay letras disponibles.")
                lyrics?.let { value ->
                    if (!value.isSynchronized) Text("Letras sin sincronización")
                    LazyColumn {
                        itemsIndexed(value.lines) { index, line ->
                            Text(
                                line.text,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                color = if (index == activeLine) androidx.compose.material3.MaterialTheme.colorScheme.primary
                                    else androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}
