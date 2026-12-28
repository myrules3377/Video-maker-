package com.shahzadmem.onvideostudio

data class PromptPlan(
    val summary: String,
    val visualStyle: String,
    val environment: String,
    val cameraLanguage: String,
    val duration: String,
    val aspectRatio: String,
    val sceneBeats: List<String>
)

/** Lightweight on-device prompt organizer. This is not an LLM or video generation. */
object PromptPlanner {
    fun create(
        prompt: String,
        style: String,
        environment: String,
        camera: String,
        duration: String,
        aspectRatio: String
    ): PromptPlan {
        val cleanPrompt = prompt.trim().replace(Regex("\\s+"), " ")
        val sentences = cleanPrompt
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val targetScenes = when (duration) {
            "5 min" -> 8
            "1 min" -> 5
            "30 sec" -> 4
            else -> 3
        }
        val sourceParts = if (sentences.size > 1) sentences else {
            cleanPrompt.split(Regex(",|;| and then | then ", RegexOption.IGNORE_CASE))
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        val beats = if (sourceParts.isEmpty()) listOf(cleanPrompt) else sourceParts.take(targetScenes)
        val sceneNames = listOf(
            "Opening shot", "Establishing shot", "Main action",
            "Visual development", "Emotional close-up", "Climactic moment",
            "Final reveal", "Closing shot"
        )
        val sceneBeats = beats.mapIndexed { index, beat ->
            sceneNames.getOrElse(index) { "Scene " + (index + 1) } + ": " + beat
        }.toMutableList()

        while (sceneBeats.size < minOf(3, targetScenes)) {
            val index = sceneBeats.size
            sceneBeats += sceneNames[index] +
                ": Continue the same story, preserving character, setting and visual continuity."
        }

        return PromptPlan(
            summary = cleanPrompt.take(500),
            visualStyle = style,
            environment = environment,
            cameraLanguage = camera,
            duration = duration,
            aspectRatio = aspectRatio,
            sceneBeats = sceneBeats
        )
    }
}
