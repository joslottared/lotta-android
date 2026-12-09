package com.lotta.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.lotta.android.data.JellyfinClient
import com.lotta.android.data.JellyfinLibrary
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LottaApp() }
    }
}

@Composable
private fun LottaApp() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LottaScreen()
        }
    }
}

@Composable
private fun LottaScreen() {
    val client = remember { JellyfinClient() }
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf("http://") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var libraries by remember { mutableStateOf<List<JellyfinLibrary>>(emptyList()) }
    var connected by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Lotta", style = MaterialTheme.typography.displaySmall)
        Text("Tu música, desde tu servidor Jellyfin.", style = MaterialTheme.typography.bodyLarge)
        if (!connected) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(server, { server = it }, label = { Text("Servidor Jellyfin") },
                placeholder = { Text("https://jellyfin.example.com") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(username, { username = it }, label = { Text("Usuario") },
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(password, { password = it }, label = { Text("Contraseña") },
                modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
            Button(onClick = {
                loading = true
                error = null
                scope.launch {
                    try {
                        libraries = client.signIn(server, username, password)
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
            Text("La conexión inicial valida tus credenciales y consulta las bibliotecas disponibles.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            Button(onClick = { connected = false; libraries = emptyList() }) { Text("Desconectar") }
            Text("Biblioteca", style = MaterialTheme.typography.headlineMedium)
            if (libraries.isEmpty()) {
                Text("Conectado. No se encontraron bibliotecas visibles para este usuario.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(libraries, key = { it.id }) { library ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(library.name, style = MaterialTheme.typography.titleMedium)
                                Text(library.collectionType ?: "Biblioteca Jellyfin",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
