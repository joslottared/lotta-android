package com.lotta.android.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

data class DownloadStatus(val itemId: String, val downloadId: Long, val status: Int, val downloadedBytes: Long, val totalBytes: Long)

class OfflineDownloadRepository(context: Context) {
    private val app = context.applicationContext
    private val manager = app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val prefs = app.getSharedPreferences("lotta_downloads", Context.MODE_PRIVATE)

    fun enqueue(item: JellyfinItem, url: String): Long {
        val safeName = item.name.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(80)
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(item.name)
            .setDescription(item.artistLine)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_MUSIC, "Lotta/" + safeName + "-" + item.id + ".mp3")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
        val id = manager.enqueue(request)
        prefs.edit().putLong(item.id, id).apply()
        return id
    }

    fun allStatuses(): List<DownloadStatus> = prefs.all.mapNotNull { (itemId, value) ->
        val id = value as? Long ?: return@mapNotNull null
        manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            DownloadStatus(
                itemId = itemId,
                downloadId = id,
                status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                downloadedBytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                totalBytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            )
        }
    }

    fun remove(itemId: String): Boolean {
        val id = prefs.getLong(itemId, -1L)
        if (id < 0) return false
        manager.remove(id)
        prefs.edit().remove(itemId).apply()
        return true
    }

    fun localFile(itemId: String): File? {
        val id = prefs.getLong(itemId, -1L)
        if (id < 0) return null
        manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
            if (!cursor.moveToFirst()) return null
            if (cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_SUCCESSFUL) return null
            val uri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)) ?: return null
            return Uri.parse(uri).path?.let(::File)
        }
    }
}
