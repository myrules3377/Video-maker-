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
        onStage("1/9 Qwen AI: downloaded GGUF model load ho raha hai…")
        val qwenScenes = QwenPromptEngine.createScenePlan(context, prompt)
        val aiPlanned = plan.copy(sceneBeats = qwenScenes)
        require(aiPlanned.sceneBeats.isNotEmpty()) { "Qwen did not create any scenes." }
        onStage("2/9 Scene planning: Qwen ne " + aiPlanned.sceneBeats.size + " scenes plan kiye…")
        onStage("3/9 Visual stage: Stable Diffusion runtime abhi connect hona baqi hai; current export local storyboard frames use karega…")
        onStage("4/9 Motion stage: MobileI2V runtime abhi connect hona baqi hai; current export camera-keyframe draft use karega…")
        onStage("5/9 Narration: installed offline Android voice available ho to speech banegi…")
        onStage("6/9 Music: offline synthesized ambient soundtrack ban raha hai…")
        onStage("7/9 MP4 renderer: Qwen scene plan ka storyboard MP4 export ho raha hai…")
        val path = OfflineVideoRenderer.export(context, aiPlanned, onStage)
        val file = java.io.File(path)
        check(file.isFile && file.length() > 1024L) { "Exported MP4 could not be verified." }
        onStage("8/9 Project manager: saving project record…")
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val project = SavedStudioProject(prompt.trim().take(72), stamp, path)
        save(context, project)
        onStage("9/9 Complete: Qwen ne scene plan banaya aur MP4 storyboard export ho gaya. Full AI images aur AI motion ke liye Stable Diffusion aur MobileI2V runtimes abhi integrate karne hain.")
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