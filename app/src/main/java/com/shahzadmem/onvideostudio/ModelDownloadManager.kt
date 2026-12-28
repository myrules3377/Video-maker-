package com.shahzadmem.onvideostudio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.database.Cursor

data class ModelDownloadState(val status: String, val progress: Int, val downloadedBytes: Long, val totalBytes: Long)

object ModelDownloadManager {
    const val QWEN_FILE = "qwen2.5-1.5b-instruct-q5_k_m.gguf"
    private const val PREFS = "model_downloads"
    private const val QWEN_ID = "qwen_download_id"
    private const val QWEN_URL = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q5_k_m.gguf?download=true"

    fun startQwenDownload(context: Context): Long {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previousId = prefs.getLong(QWEN_ID, -1L)
        if (previousId != -1L) {
            val previous = query(context, previousId)
            if (previous.status == "Downloading" || previous.status == "Queued" || previous.status == "Downloaded") return previousId
        }
        val request = DownloadManager.Request(Uri.parse(QWEN_URL))
            .setTitle("Qwen Prompt Model")
            .setDescription("Downloading the local prompt-planning model")
            .setMimeType("application/octet-stream")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, QWEN_FILE)
        val id = manager.enqueue(request)
        prefs.edit().putLong(QWEN_ID, id).apply()
        return id
    }

    fun qwenState(context: Context): ModelDownloadState {
        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(QWEN_ID, -1L)
        return if (id == -1L) ModelDownloadState("Not downloaded", 0, 0, 0) else query(context, id)
    }

    fun qwenModelPath(context: Context): String? {
        if (qwenState(context).status != "Downloaded") return null
        return context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.resolve(QWEN_FILE)
            ?.takeIf { it.exists() && it.length() > 0L }?.absolutePath
    }

    private fun query(context: Context, id: Long): ModelDownloadState {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        var cursor: Cursor? = null
        return try {
            cursor = manager.query(DownloadManager.Query().setFilterById(id))
            if (cursor == null || !cursor.moveToFirst()) return ModelDownloadState("Not downloaded", 0, 0, 0)
            val statusValue = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val status = when (statusValue) {
                DownloadManager.STATUS_PENDING -> "Queued"
                DownloadManager.STATUS_RUNNING -> "Downloading"
                DownloadManager.STATUS_PAUSED -> "Paused"
                DownloadManager.STATUS_SUCCESSFUL -> "Downloaded"
                DownloadManager.STATUS_FAILED -> "Download failed"
                else -> "Preparing"
            }
            val progress = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
            ModelDownloadState(status, progress, downloaded, total)
        } catch (_: Exception) {
            ModelDownloadState("Not downloaded", 0, 0, 0)
        } finally { cursor?.close() }
    }
}
