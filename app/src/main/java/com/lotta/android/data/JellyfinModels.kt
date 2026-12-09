package com.lotta.android.data

import org.json.JSONObject

data class JellyfinSession(val serverUrl:String,val userId:String,val userName:String,val accessToken:String)

data class JellyfinItem(
    val id:String,val name:String,val type:String,val album:String?,val albumId:String?,
    val albumArtist:String?,val artists:List<String>,val runTimeTicks:Long?,val indexNumber:Int?,
    val parentIndexNumber:Int?,val imageTag:String?,val childCount:Int?,val mediaType:String?,
    val playlistItemId:String?,val genres:List<String>,val isFavorite:Boolean
) {
    val isTrack:Boolean get()=type=="Audio"
    val durationSeconds:Double get()=(runTimeTicks?:0L)/10_000_000.0
    val artistLine:String get()=artists.takeIf{it.isNotEmpty()}?.joinToString(", ")?:albumArtist?:"Artista desconocido"
    companion object {
        fun fromJson(j:JSONObject)=JellyfinItem(
            j.optString("Id"),j.optString("Name","Sin título"),j.optString("Type"),
            j.optString("Album").takeIf{it.isNotBlank()},j.optString("AlbumId").takeIf{it.isNotBlank()},
            j.optString("AlbumArtist").takeIf{it.isNotBlank()},
            j.optJSONArray("Artists")?.let{a->(0 until a.length()).map{a.optString(it)}.filter{it.isNotBlank()}}?:emptyList(),
            j.optLong("RunTimeTicks").takeIf{it>0},j.optInt("IndexNumber").takeIf{it>0},
            j.optInt("ParentIndexNumber").takeIf{it>0},
            j.optJSONObject("ImageTags")?.optString("Primary")?.takeIf{it.isNotBlank()},
            j.optInt("ChildCount").takeIf{it>0},j.optString("MediaType").takeIf{it.isNotBlank()},
            j.optString("PlaylistItemId").takeIf{it.isNotBlank()},
            j.optJSONArray("Genres")?.let{a->(0 until a.length()).map{a.optString(it)}.filter{it.isNotBlank()}}?:emptyList(),
            j.optJSONObject("UserData")?.optBoolean("IsFavorite")?:false
        )
    }
}

data class JellyfinLyricLine(val text:String,val startSeconds:Double?)
data class JellyfinLyrics(val lines:List<JellyfinLyricLine>) {
    val isSynchronized:Boolean get()=lines.any{it.startSeconds!=null}
    fun currentLine(positionSeconds:Double):Int? {
        var current:Int?=null
        lines.forEachIndexed{index,line->val start=line.startSeconds?:return@forEachIndexed;if(start<=positionSeconds+0.15)current=index}
        return current
    }
}
