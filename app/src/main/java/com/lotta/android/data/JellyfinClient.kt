package com.lotta.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

data class JellyfinLibrary(val id: String, val name: String, val collectionType: String?)

class JellyfinClient {
    private val http = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val deviceId = UUID.randomUUID().toString()

    private fun authHeader(): String =
        "MediaBrowser Client=\"Lotta\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"0.1.0\""

    suspend fun signIn(server: String, username: String, password: String): List<JellyfinLibrary> =
        withContext(Dispatchers.IO) {
            val base = server.trim().trimEnd('/')
            require(base.startsWith("http://") || base.startsWith("https://")) {
                "La dirección debe comenzar con http:// o https://"
            }
            val payload = JSONObject().put("Username", username).put("Pw", password)
                .toString().toRequestBody(jsonType)
            val loginRequest = Request.Builder().url("$base/Users/AuthenticateByName")
                .header("Authorization", authHeader()).post(payload).build()
            val login = http.newCall(loginRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Jellyfin respondió " + response.code + ": " + body.take(180))
                }
                JSONObject(body)
            }
            val token = login.optString("AccessToken").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Jellyfin no devolvió un token de acceso.")
            val userId = login.getJSONObject("User").getString("Id")
            val request = Request.Builder().url("$base/Users/$userId/Views")
                .header("Authorization", authHeader() + ", Token=\"$token\"").get().build()
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("No se pudo cargar la biblioteca (" + response.code + ").")
                }
                val items = JSONObject(body).optJSONArray("Items")
                buildList {
                    if (items != null) for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        add(JellyfinLibrary(
                            item.optString("Id"),
                            item.optString("Name", "Biblioteca"),
                            item.optString("CollectionType").takeIf { it.isNotBlank() }
                        ))
                    }
                }
            }
        }
}
