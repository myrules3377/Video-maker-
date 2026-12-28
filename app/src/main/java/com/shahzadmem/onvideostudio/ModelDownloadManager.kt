package com.shahzadmem.onvideostudio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.database.Cursor

data class ModelDownloadState(val status: String, val progress: Int, val downloadedBytes: Long, val totalBytes: Long)

enum class StudioModel(
    val key: String,
    val fileName: String,
    val title: String,
    val url: String
) {
    PROMPT(
        "prompt_q4_download_id",
        "qwen2.5-1.5b-instruct-q4_k_m.gguf",
        "Qwen Prompt Model",
        "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf?download=true"
    ),
    IMAGE(
        "image_download_id",
        "v1-5-pruned-emaonly.safetensors",
        "Stable Diffusion 1.5 Image Model",
        "https://huggingface.co/sd-legacy/stable-diffusion-v1-5/resolve/main/v1-5-pruned-emaonly.safetensors?download=true"
    ),
    VIDEO(
        "video_download_id",
        "mobilei2v-hybrid_371.pth",
        "MobileI2V Image-to-Video Model",
        "https://huggingface.co/hustvl/MobileI2V/resolve/main/hybrid_371.pth?download=true"
    )
}

object ModelDownloadManager {
    private const val PREFS = "model_downloads"

    fun startDownload(context: Context, model: StudioModel): Long {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previousId = prefs.getLong(model.key, -1L)
        if (previousId != -1L) {
            val previous = state(context, model)
            if (previous.status == "Downloading" || previous.status == "Queued" || previous.status == "Downloaded") return previousId
        }
        val target = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.resolve(model.fileName)
        // Remove a partial file from a previous failed attempt before retrying.
        if (target?.exists() == true && previousId != -1L) runCatching { target.delete() }
        val request = DownloadManager.Request(Uri.parse(model.url))
            .setTitle(model.title)
            .setDescription("Downloading model weights to this device")
            .setMimeType("application/octet-stream")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, model.fileName)
        val id = manager.enqueue(request)
        prefs.edit().putLong(model.key, id).apply()
        return id
    }

    fun state(context: Context, model: StudioModel): ModelDownloadState {
        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(model.key, -1L)
        if (id == -1L) return ModelDownloadState("Not downloaded", 0, 0, 0)
        val result = query(context, id)
        if (result.status != "Downloaded") return result

        // DownloadManager success alone is not enough: verify the expected app-private file.
        val expected = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?.resolve(model.fileName)
        if (expected == null || !expected.isFile || expected.length() <= 0L) {
            return ModelDownloadState("File missing — retry", 0, result.downloadedBytes, result.totalBytes)
        }
        if (result.totalBytes > 0L && expected.length() != result.totalBytes) {
            return ModelDownloadState("File size mismatch — retry", 0, expected.length(), result.totalBytes)
        }
        // Reject HTML/error responses accidentally saved with a .gguf extension.
        if (model == StudioModel.PROMPT) {
            val isGguf = runCatching {
                expected.inputStream().use { input ->
                    val magic = ByteArray(4)
                    input.read(magic) == 4 && magic.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))
                }
            }.getOrDefault(false)
            if (!isGguf) return ModelDownloadState("Invalid GGUF file — retry", 0, expected.length(), result.totalBytes)
        }
        return result
    }

    fun qwenState(context: Context) = state(context, StudioModel.PROMPT)

    fun qwenModelPath(context: Context): String? {
        if (qwenState(context).status != "Downloaded") return null
        return context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.resolve(StudioModel.PROMPT.fileName)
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
