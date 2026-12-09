package com.lotta.android.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID

class JellyfinClient(context:Context) {
    private val http=OkHttpClient()
    private val jsonType="application/json; charset=utf-8".toMediaType()
    private val deviceId=UUID.randomUUID().toString()
    private val securePrefs by lazy {
        val key=MasterKey.Builder(context.applicationContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(context.applicationContext,"lotta_secure_session",key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }
    @Volatile private var session:JellyfinSession?=null
    private fun authHeader(token:String?=session?.accessToken):String {
        val base="MediaBrowser Client=\"Lotta\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"0.2.0\""
        return if(token.isNullOrBlank())base else "$base, Token=\"$token\""
    }
    fun restoreSession():JellyfinSession? {
        val p=securePrefs
        val restored=p.getString("server",null)?.let{s->
            val uid=p.getString("userId",null)?:return@let null
            val name=p.getString("userName",null)?:return@let null
            val token=p.getString("token",null)?:return@let null
            JellyfinSession(s,uid,name,token)
        }
        session=restored
        return restored
    }
    fun signOut(){session=null;securePrefs.edit().clear().apply()}
    fun currentSession()=session

    suspend fun signIn(server:String,username:String,password:String):JellyfinSession=withContext(Dispatchers.IO){
        val base=normalizeServer(server)
        val body=JSONObject().put("Username",username).put("Pw",password).toString().toRequestBody(jsonType)
        val req=Request.Builder().url("$base/Users/AuthenticateByName").header("Authorization",authHeader(null)).post(body).build()
        val json=executeJson(req);val user=json.getJSONObject("User")
        val value=JellyfinSession(base,user.getString("Id"),user.optString("Name",username),json.getString("AccessToken"))
        session=value
        securePrefs.edit().putString("server",value.serverUrl).putString("userId",value.userId)
            .putString("userName",value.userName).putString("token",value.accessToken).apply()
        value
    }
    suspend fun libraries()=getItems("Users/${requireSession().userId}/Views")
    suspend fun albums()=getItems("Users/${requireSession().userId}/Items",mapOf(
        "IncludeItemTypes" to "MusicAlbum","Recursive" to "true","SortBy" to "SortName",
        "SortOrder" to "Ascending","Fields" to "ChildCount,Genres,ImageTags,UserData"))
    suspend fun artists()=getItems("Artists/AlbumArtists",mapOf("SortBy" to "SortName","SortOrder" to "Ascending"))
    suspend fun artistAlbums(id:String)=getItems("Artists/$id/Albums",mapOf("SortBy" to "ProductionYear,SortName","SortOrder" to "Descending","Fields" to "ChildCount,Genres,ImageTags"))
    suspend fun tracks(albumId:String)=getItems("Users/${requireSession().userId}/Items",mapOf(
        "ParentId" to albumId,"IncludeItemTypes" to "Audio","Recursive" to "true",
        "SortBy" to "ParentIndexNumber,IndexNumber,SortName","Fields" to "MediaSources,Genres,ImageTags,UserData"))
    suspend fun playlists()=getItems("Users/${requireSession().userId}/Items",mapOf(
        "IncludeItemTypes" to "Playlist","Recursive" to "true","SortBy" to "SortName","SortOrder" to "Ascending",
        "Fields" to "ChildCount")).filter{it.mediaType==null||it.mediaType=="Audio"}
    suspend fun playlistTracks(id:String)=getItems("Playlists/$id/Items")
    suspend fun search(term:String)=getItems("Users/${requireSession().userId}/Items",mapOf(
        "searchTerm" to term,"IncludeItemTypes" to "MusicArtist,MusicAlbum,Audio,Playlist",
        "Recursive" to "true","Limit" to "60","Fields" to "ChildCount,Genres,ImageTags"))
    suspend fun favorites()=getItems("Users/${requireSession().userId}/Items",mapOf(
        "Filters" to "IsFavorite","IncludeItemTypes" to "Audio,MusicAlbum,MusicArtist","Recursive" to "true",
        "SortBy" to "SortName","SortOrder" to "Ascending","Fields" to "ChildCount,Genres,ImageTags,UserData"))
    suspend fun setFavorite(id:String,on:Boolean)=withContext(Dispatchers.IO){
        val method=if(on)"POST" else "DELETE"
        try{execute(Request.Builder().url(buildUrl("UserFavoriteItems/$id",mapOf("userId" to requireSession().userId)))
            .header("Authorization",authHeader()).method(method,null).build())}
        catch(e:JellyfinHttpException){if(e.statusCode!=404)throw e
            execute(Request.Builder().url(buildUrl("Users/${requireSession().userId}/FavoriteItems/$id"))
                .header("Authorization",authHeader()).method(method,null).build())}
    }
    suspend fun createPlaylist(name:String,ids:List<String>)=withContext(Dispatchers.IO){
        val body=JSONObject().put("Name",name).put("Ids",ids).put("UserId",requireSession().userId)
            .put("MediaType","Audio").toString().toRequestBody(jsonType)
        execute(Request.Builder().url(buildUrl("Playlists")).header("Authorization",authHeader()).post(body).build())
    }
    suspend fun addToPlaylist(id:String,ids:List<String>)=withContext(Dispatchers.IO){
        execute(Request.Builder().url(buildUrl("Playlists/$id/Items",mapOf("ids" to ids.joinToString(","),"userId" to requireSession().userId)))
            .header("Authorization",authHeader()).post(ByteArray(0).toRequestBody(null)).build())
    }
    suspend fun removeFromPlaylist(id:String,entryIds:List<String>)=withContext(Dispatchers.IO){
        execute(Request.Builder().url(buildUrl("Playlists/$id/Items",mapOf("entryIds" to entryIds.joinToString(","))))
            .header("Authorization",authHeader()).delete().build())
    }
    suspend fun lyrics(item:JellyfinItem):JellyfinLyrics? = lyrics(item.id) ?: LRCLibClient().lyricsFor(item)

    suspend fun lyrics(id:String):JellyfinLyrics?=withContext(Dispatchers.IO){
        try{
            val json=executeJson(Request.Builder().url(buildUrl("Audio/$id/Lyrics")).header("Authorization",authHeader()).get().build())
            val array=json.optJSONArray("Lyrics")?:return@withContext null
            val lines=(0 until array.length()).mapNotNull{i->val line=array.getJSONObject(i);val text=line.optString("Text").trim()
                if(text.isEmpty())null else JellyfinLyricLine(text,if(line.has("Start")&&!line.isNull("Start"))line.optLong("Start")/10_000_000.0 else null)}
            lines.takeIf{it.isNotEmpty()}?.let(::JellyfinLyrics)
        }catch(e:JellyfinHttpException){if(e.statusCode==404)null else throw e}
    }
    fun audioUrl(id:String,maxBitrate:Int=999_999_999,hls:Boolean=false):String {
        val s=requireSession()
        val q=mutableMapOf("UserId" to s.userId,"DeviceId" to deviceId,"ApiKey" to s.accessToken,
            "MaxStreamingBitrate" to maxBitrate.toString(),"Container" to "mp3,aac,m4a|aac,m4b|aac,m4a|alac,flac,alac,wav")
        if(hls){q["TranscodingContainer"]="ts";q["TranscodingProtocol"]="hls";q["AudioCodec"]="aac"}
        else{q["TranscodingContainer"]="mp3";q["TranscodingProtocol"]="http";q["AudioCodec"]="mp3"}
        return buildUrl("Audio/$id/universal",q)
    }
    fun imageUrl(id:String,width:Int=640)=buildUrl("Items/$id/Images/Primary",mapOf("maxWidth" to width.toString(),"quality" to "90","ApiKey" to requireSession().accessToken))
    suspend fun markPlayed(id:String)=withContext(Dispatchers.IO){
        try{execute(Request.Builder().url(buildUrl("UserPlayedItems/$id",mapOf("userId" to requireSession().userId)))
            .header("Authorization",authHeader()).post(ByteArray(0).toRequestBody(null)).build())}
        catch(e:JellyfinHttpException){if(e.statusCode!=404)throw e
            execute(Request.Builder().url(buildUrl("Users/${requireSession().userId}/PlayedItems/$id"))
                .header("Authorization",authHeader()).post(ByteArray(0).toRequestBody(null)).build())}
    }
    private suspend fun getItems(path:String,query:Map<String,String> = emptyMap())=withContext(Dispatchers.IO){
        val params=query+("userId" to requireSession().userId)
        val json=executeJson(Request.Builder().url(buildUrl(path,params)).header("Authorization",authHeader()).get().build())
        val array=json.optJSONArray("Items")?:return@withContext emptyList()
        (0 until array.length()).map{JellyfinItem.fromJson(array.getJSONObject(it))}
    }
    private fun normalizeServer(raw:String):String{
        var value=raw.trim().trimEnd('/')
        require(value.isNotEmpty()){"Escribe la dirección de tu servidor."}
        if(!value.startsWith("http://",true)&&!value.startsWith("https://",true))value="http://$value"
        return value.toHttpUrlOrNull()?.toString()?.trimEnd('/')
            ?:throw IllegalArgumentException("La dirección del servidor no es válida.")
    }
    private fun requireSession()=session?:throw IllegalStateException("Primero conecta tu servidor Jellyfin.")
    private fun buildUrl(path:String,query:Map<String,String> = emptyMap()):String{
        val builder=requireSession().serverUrl.toHttpUrl().newBuilder()
        path.trimStart('/').split('/').forEach{builder.addPathSegment(it)}
        query.toSortedMap().forEach{(key,value)->builder.addQueryParameter(key,value)}
        return builder.build().toString()
    }
    private fun executeJson(request:Request):JSONObject{val body=execute(request);return if(body.isBlank())JSONObject() else JSONObject(body)}
    private fun execute(request:Request):String{
        http.newCall(request).execute().use{response->val body=response.body?.string().orEmpty()
            if(!response.isSuccessful)throw JellyfinHttpException(response.code,body.take(200));return body}
    }
}
class JellyfinHttpException(val statusCode:Int,detail:String):IllegalStateException("Jellyfin respondió $statusCode${if(detail.isNotBlank())": $detail" else ""}.")
