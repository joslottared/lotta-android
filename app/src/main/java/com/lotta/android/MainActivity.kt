package com.lotta.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.lotta.android.data.JellyfinClient
import com.lotta.android.data.JellyfinItem
import com.lotta.android.data.OfflineDownloadRepository
import com.lotta.android.playback.MediaPlaybackService
import com.lotta.android.playback.PlaybackControls
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LottaApp() }
    }
}

private val LottaColors = darkColorScheme(
    primary = Color(0xFFB8A7FF),
    onPrimary = Color(0xFF21164A),
    secondary = Color(0xFF9CCBFF),
    background = Color(0xFF0B0B10),
    surface = Color(0xFF17171F),
    surfaceVariant = Color(0xFF242430),
    onBackground = Color(0xFFF4F1FA),
    onSurface = Color(0xFFF4F1FA),
    onSurfaceVariant = Color(0xFFB9B5C5)
)

@Composable
private fun LottaApp() {
    MaterialTheme(colorScheme = LottaColors, shapes = MaterialTheme.shapes.copy(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(26.dp)
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LottaScreen()
        }
    }
}

@Composable
private fun LottaScreen() {
    val context = LocalContext.current
    val client = remember { JellyfinClient(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var libraries by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var albums by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var artists by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var libraryMode by remember { mutableStateOf("Álbumes") }
    var selectedArtist by remember { mutableStateOf<JellyfinItem?>(null) }
    var selectedPlaylist by remember { mutableStateOf<JellyfinItem?>(null) }
    var tracks by remember { mutableStateOf<List<JellyfinItem>>(emptyList()) }
    var selectedAlbum by remember { mutableStateOf<JellyfinItem?>(null) }
    var connected by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    BackHandler(enabled = connected && (selectedAlbum != null || selectedArtist != null || selectedPlaylist != null || tab != 0)) {
        when {
            selectedAlbum != null -> { selectedAlbum = null; tracks = emptyList() }
            selectedArtist != null -> selectedArtist = null
            selectedPlaylist != null -> selectedPlaylist = null
            tab != 0 -> tab = 0
        }
    }


    LaunchedEffect(Unit) {
        val restored = runCatching { client.restoreSession() }.getOrNull()
        if (restored != null) {
            server = restored.serverUrl
            username = restored.userName
            loading = true
            runCatching {
                libraries = client.libraries()
                albums = client.albums()
                artists = client.artists()
                playlists = client.playlists()
                connected = true
            }.onFailure { error = it.message }
            loading = false
        }
    }

    if (!connected) {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.height(20.dp))
            Text("lotta", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
            Text("Toda tu música. En un solo lugar.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(server, { server = it }, label = { Text("Servidor") },
                placeholder = { Text("192.168.1.10:8096 o https://…") },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(username, { username = it }, label = { Text("Usuario") },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(password, { password = it }, label = { Text("Contraseña") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation())
            Button(onClick = {
                loading = true
                error = null
                scope.launch {
                    try {
                        client.signIn(server, username, password)
                        libraries = client.libraries()
                        albums = client.albums()
                        artists = client.artists()
                        playlists = client.playlists()
                        connected = true
                    } catch (e: Exception) {
                        error = e.message ?: "No se pudo conectar con Jellyfin."
                    } finally { loading = false }
                }
            }, enabled = !loading && server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                modifier = Modifier.fillMaxWidth()) {
                if (loading) CircularProgressIndicator() else Text("Conectar")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 840.dp
        Scaffold(bottomBar = {
            Column {
                PlaybackControls(context, client, Modifier.fillMaxWidth())
                if (!isTablet) {
                    NavigationBar {
                        listOf("Inicio", "Biblioteca", "Buscar", "Favoritos").forEachIndexed { index, label ->
                            NavigationBarItem(selected = tab == index, onClick = { tab = index },
                                icon = { Text(listOf("⌂", "▤", "⌕", "♡")[index]) }, label = { Text(label) })
                        }
                    }
                }
            }
        }) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (isTablet) {
                    NavigationRail {
                        listOf("Inicio", "Biblioteca", "Buscar", "Favoritos").forEachIndexed { index, label ->
                            NavigationRailItem(selected = tab == index, onClick = { tab = index },
                                icon = { Text(listOf("⌂", "▤", "⌕", "♡")[index]) },
                                label = { Text(label) }, alwaysShowLabel = true)
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxSize().padding(horizontal = if (isTablet) 30.dp else 18.dp, vertical = 18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("lotta", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                Button(onClick = {
                    client.signOut()
                    connected = false
                    albums = emptyList()
                    artists = emptyList()
                    playlists = emptyList()
                    libraries = emptyList()
                    tracks = emptyList()
                    selectedAlbum = null
                }) { Text("Salir") }
            }
            when (tab) {
                0 -> {
                    Text(
                        "Tu colección",
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        "${albums.size} álbumes",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val albumSelected = selectedAlbum
                    if (albumSelected == null) {
                        AlbumGrid(albums, client, isTablet) { album ->
                            selectedAlbum = album
                            loading = true
                            scope.launch {
                                runCatching { tracks = client.tracks(album.id) }
                                    .onFailure { error = it.message }
                                loading = false
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                Button(onClick = { selectedAlbum = null; tracks = emptyList() }) {
                                    Text("← Todos los álbumes")
                                }
                            }
                            AlbumArtwork(albumSelected, client, if (isTablet) 220.dp else 176.dp)
                            Text(
                                albumSelected.name,
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Text(
                                albumSelected.albumArtist ?: albumSelected.artistLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            TrackList(tracks, client, context)
                        }
                    }
                }
                1 -> {
                    Text("Biblioteca", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Álbumes", "Artistas", "Playlists").forEach { mode ->
                            Button(onClick = {
                                libraryMode = mode
                                selectedArtist = null
                                selectedPlaylist = null
                                loading = true
                                scope.launch {
                                    runCatching {
                                        when (mode) {
                                            "Artistas" -> artists = client.artists()
                                            "Playlists" -> playlists = client.playlists()
                                            else -> albums = client.albums()
                                        }
                                    }.onFailure { error = it.message }
                                    loading = false
                                }
                            }) { Text(mode) }
                        }
                    }
                    when {
                        selectedArtist != null -> {
                            Button(onClick = { selectedArtist = null }) { Text("← Artistas") }
                            Text(selectedArtist?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(albums, key = { it.id }) { album ->
                                    Card(Modifier.fillMaxWidth().clickable {
                                        selectedAlbum = album
                                        scope.launch { runCatching { tracks = client.tracks(album.id) }.onFailure { error = it.message } }
                                    }) {
                                        Column(Modifier.padding(14.dp)) {
                                            Text(album.name, style = MaterialTheme.typography.titleMedium)
                                            Text(album.albumArtist ?: album.artistLine)
                                        }
                                    }
                                }
                            }
                        }
                        selectedPlaylist != null -> {
                            Button(onClick = { selectedPlaylist = null }) { Text("← Playlists") }
                            Text(selectedPlaylist?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                            TrackList(tracks, client, context)
                        }
                        libraryMode == "Artistas" -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(artists, key = { it.id }) { artist ->
                                Card(Modifier.fillMaxWidth().clickable {
                                    selectedArtist = artist
                                    loading = true
                                    scope.launch {
                                        runCatching { albums = client.artistAlbums(artist.id) }.onFailure { error = it.message }
                                        loading = false
                                    }
                                }) { Text(artist.name, Modifier.padding(14.dp)) }
                            }
                        }
                        libraryMode == "Playlists" -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(playlists, key = { it.id }) { playlist ->
                                Card(Modifier.fillMaxWidth().clickable {
                                    selectedPlaylist = playlist
                                    loading = true
                                    scope.launch {
                                        runCatching { tracks = client.playlistTracks(playlist.id).filter { it.isTrack } }
                                            .onFailure { error = it.message }
                                        loading = false
                                    }
                                }) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(playlist.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${playlist.childCount ?: 0} canciones")
                                    }
                                }
                            }
                        }
                        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(albums, key = { it.id }) { album ->
                                Card(Modifier.fillMaxWidth().clickable {
                                    selectedAlbum = album
                                    loading = true
                                    scope.launch {
                                        runCatching { tracks = client.tracks(album.id) }.onFailure { error = it.message }
                                        loading = false
                                    }
                                }) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(album.name, style = MaterialTheme.typography.titleMedium)
                                        Text(album.albumArtist ?: album.artistLine)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    OutlinedTextField(search, { search = it }, label = { Text("Buscar música") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        loading = true
                        scope.launch {
                            runCatching { tracks = client.search(search).filter { it.isTrack } }
                                .onFailure { error = it.message }
                            loading = false
                        }
                    }, enabled = search.isNotBlank() && !loading) { Text("Buscar") }
                    TrackList(tracks, client, context)
                }
                3 -> {
                    Text("Favoritos", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = {
                        loading = true
                        scope.launch {
                            runCatching { tracks = client.favorites().filter { it.isTrack } }
                                .onFailure { error = it.message }
                            loading = false
                        }
                    }, enabled = !loading) { Text("Actualizar favoritos") }
                    TrackList(tracks, client, context)
                }
            }
            if (loading) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}


@Composable
private fun AlbumGrid(
    albums: List<JellyfinItem>,
    client: JellyfinClient,
    isTablet: Boolean,
    onAlbumClick: (JellyfinItem) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = if (isTablet) 176.dp else 148.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            top = 8.dp, bottom = 16.dp, start = 2.dp, end = 2.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        gridItems(albums, key = { it.id }, contentType = { "album" }) { album ->
            Card(
                Modifier.fillMaxWidth().clickable { onAlbumClick(album) }
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(client.imageUrl(album.id, 256))
                            .memoryCacheKey("album-thumb-${album.id}")
                            .diskCacheKey("album-thumb-${album.id}")
                            .size(256)
                            .crossfade(false)
                            .build(),
                        contentDescription = "Portada de ${album.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text(
                        album.name,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        album.albumArtist ?: album.artistLine,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumArtwork(item: JellyfinItem, client: JellyfinClient, size: Dp) {
    AsyncImage(
        model = client.imageUrl(item.id, 400),
        contentDescription = "Portada de ${item.name}",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
    )
}

@Composable
private fun TrackList(tracks: List<JellyfinItem>, client: JellyfinClient, context: android.content.Context) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(tracks, key = { _, track -> track.id }, contentType = { _, _ -> "track" }) { index, track ->
            var menuExpanded by remember(track.id) { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    Modifier.weight(1f).clickable {
                        MediaPlaybackService.playQueue(context, tracks, index, client)
                    }.padding(vertical = 8.dp)
                ) {
                    Text(track.name, style = MaterialTheme.typography.titleMedium)
                    Text(track.artistLine, style = MaterialTheme.typography.bodySmall)
                }
                androidx.compose.material3.TextButton(onClick = { menuExpanded = true }) {
                    Text("⋮")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Descargar") },
                        onClick = {
                            menuExpanded = false
                            runCatching {
                                OfflineDownloadRepository(context).enqueue(track, client.audioUrl(track.id))
                            }
                        }
                    )
                }
            }
        }
    }
}
