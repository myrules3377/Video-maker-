package com.shahzadmem.onvideostudio

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedStudioProject(val title: String, val createdAt: String, val videoPath: String)

/** Orchestrates the stages that are genuinely executable in this build. AI stages are not faked. */
object StudioPipeline {
    private const val PREFS = "studio_projects"
    private const val KEY = "items"

    suspend fun generate(context: Context, prompt: String, plan: PromptPlan, onStage: (String) -> Unit): SavedStudioProject {
        require(prompt.trim().length >= 8) { "Please enter a longer video prompt." }
        onStage("1/9 Prompt analysis: preparing local scene plan…")
        require(plan.sceneBeats.isNotEmpty()) { "No scenes were created from this prompt." }
        onStage("2/9 Image generation: AI image runtime is not installed; creating honest storyboard frames instead…")
        onStage("3/9 Image-to-video: motion model runtime is not connected; using still-frame sequence…")
        onStage("4/9 Voice: no local speech model is connected; narration is skipped.")
        onStage("5/9 Music: no local music model is connected; soundtrack is skipped.")
        onStage("6/9 Scene composer: assembling storyboard scenes…")
        onStage("7/9 MP4 renderer: exporting video on this device…")
        val path = OfflineVideoRenderer.export(context, plan, onStage)
        val file = java.io.File(path)
        check(file.isFile && file.length() > 1024L) { "Exported MP4 could not be verified." }
        onStage("8/9 Project manager: saving project record…")
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val project = SavedStudioProject(prompt.trim().take(72), stamp, path)
        save(context, project)
        onStage("9/9 One-click controller: workflow finished. AI image, motion, voice and music stages remain unavailable.")
        return project
    }

    private fun save(context: Context, project: SavedStudioProject) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrElse { JSONArray() }
        val next = JSONArray().put(JSONObject().put("title", project.title).put("createdAt", project.createdAt).put("videoPath", project.videoPath))
        for (i in 0 until minOf(old.length(), 49)) next.put(old.getJSONObject(i))
        prefs.edit().putString(KEY, next.toString()).apply()
    }

    fun savedProjects(context: Context): List<SavedStudioProject> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                SavedStudioProject(item.getString("title"), item.getString("createdAt"), item.getString("videoPath"))
            }.getOrNull()
        }.filter { java.io.File(it.videoPath).isFile }
    }
}