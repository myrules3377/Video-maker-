package com.shahzadmem.onvideostudio

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.database.Cursor
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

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

    /** Existing app-private model location. Kept unchanged so app updates reuse current files. */
    fun modelFile(context: Context, model: StudioModel): File? =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.resolve(model.fileName)

    fun modelPath(context: Context, model: StudioModel): String? =
        modelFile(context, model)?.takeIf { it.isFile && it.length() > 0L && isValidModelFile(model, it) }?.absolutePath

    fun startDownload(context: Context, model: StudioModel): Long {
        val target = modelFile(context, model)
        // Never overwrite or delete a model already present on this installation.
        if (target?.exists() == true) return -1L

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previousId = prefs.getLong(model.key, -1L)
        if (previousId != -1L) {
            val previous = query(context, previousId)
            if (previous.status == "Downloading" || previous.status == "Queued") return previousId
        }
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
        val expected = modelFile(context, model)
        // File detection takes priority over DownloadManager history. This is essential
        // after an in-place app update or when the download record is unavailable.
        if (expected?.isFile == true && expected.length() > 0L) {
            return if (isValidModelFile(model, expected)) {
                ModelDownloadState("Downloaded • existing file", 100, expected.length(), expected.length())
            } else {
                ModelDownloadState("File found • format check needed", 0, expected.length(), 0)
            }
        }

        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(model.key, -1L)
        if (id == -1L) return ModelDownloadState("Not downloaded", 0, 0, 0)
        val result = query(context, id)
        if (result.status != "Downloaded") return result
        return ModelDownloadState("Downloaded record • file missing", 0, result.downloadedBytes, result.totalBytes)
    }

    fun qwenState(context: Context) = state(context, StudioModel.PROMPT)
    fun qwenModelPath(context: Context) = modelPath(context, StudioModel.PROMPT)

    fun allModelPaths(context: Context): Map<StudioModel, String?> =
        StudioModel.entries.associateWith { modelPath(context, it) }

    private fun isValidModelFile(model: StudioModel, file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            when (model) {
                StudioModel.PROMPT -> {
                    val magic = ByteArray(4)
                    input.read(magic) == 4 && magic.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))
                }
                StudioModel.IMAGE -> {
                    val prefix = ByteArray(8)
                    if (input.read(prefix) != 8) false else {
                        val headerSize = ByteBuffer.wrap(prefix).order(ByteOrder.LITTLE_ENDIAN).long
                        headerSize in 2..(100L * 1024L * 1024L) && headerSize <= file.length() - 8L
                    }
                }
                StudioModel.VIDEO -> {
                    val prefix = ByteArray(2)
                    input.read(prefix) == 2 && (
                        (prefix[0] == 0x50.toByte() && prefix[1] == 0x4B.toByte()) ||
                        (prefix[0] == 0x80.toByte())
                    )
                }
            }
        }
    }.getOrDefault(false)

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
        } finally {
            cursor?.close()
        }
    }
}
