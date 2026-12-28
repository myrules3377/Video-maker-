package com.shahzadmem.onvideostudio

import android.content.Context
import android.app.ActivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private class QwenNative {
    external fun generate(modelPath: String, prompt: String, maxTokens: Int): String

    companion object {
        init { System.loadLibrary("qwen_runtime") }
    }
}

/** Runs the already-downloaded Qwen GGUF locally; it never calls a cloud API. */
object QwenPromptEngine {
    private val lock = Any()
    private val native = QwenNative()

    suspend fun createScenePlan(context: Context, prompt: String): List<String> = withContext(Dispatchers.IO) {
        val modelPath = ModelDownloadManager.qwenModelPath(context)
            ?: throw IllegalStateException("Qwen model file is missing or invalid. Existing download was not changed.")
        val memory = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
        if (memory.availMem < 850L * 1024L * 1024L) {
            throw IllegalStateException("Phone memory is busy. Close unused apps and try again; the model will not be downloaded again.")
        }
        val result = synchronized(lock) { native.generate(modelPath, prompt.take(2400), 160) }
        if (result.startsWith("ERROR:")) throw IllegalStateException(result.removePrefix("ERROR:").trim())
        val scenes = result.lineSequence()
            .map { it.trim().replace(Regex("^[\\d.、)）-]+\\s*"), "") }
            .filter { it.length >= 12 }
            .take(6)
            .toList()
        if (scenes.size < 3) throw IllegalStateException("Qwen output was not a usable scene plan. Please try a clearer prompt.")
        scenes
    }
}
