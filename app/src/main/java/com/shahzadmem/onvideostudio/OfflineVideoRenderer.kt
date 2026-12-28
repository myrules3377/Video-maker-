package com.shahzadmem.onvideostudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Local storyboard renderer. This is not generative image/video AI. */
@UnstableApi
object OfflineVideoRenderer {
    suspend fun export(context: Context, plan: PromptPlan, onStatus: (String) -> Unit): String {
        require(plan.sceneBeats.isNotEmpty()) { "Pehle video plan tayyar karein." }
        val workDir = File(context.cacheDir, "studio_storyboard").apply { deleteRecursively(); mkdirs() }
        val sceneFiles = mutableListOf<File>()
        plan.sceneBeats.take(8).forEachIndexed { index, beat ->
            onStatus("Scene ${index + 1}/${plan.sceneBeats.size}: local visual keyframes tayyar ho rahe hain…")
            val renderedFrames = withContext(Dispatchers.IO) {
                (0 until 4).map { frame ->
                    val file = File(workDir, "scene_${index + 1}_frame_${frame + 1}.png")
                    renderSceneCard(file, index, beat, plan, frame, 4)
                    file
                }
            }
            sceneFiles += renderedFrames
        }
        val totalMs = when (plan.duration) {
            "15 sec" -> 15_000L
            "1 min" -> 60_000L
            "5 min" -> 300_000L
            else -> 30_000L
        }
        val perFrameMs = (totalMs / sceneFiles.size).coerceAtLeast(250L)
        val editedItems = sceneFiles.map { file ->
            val item = MediaItem.Builder().setUri(file.toUri()).setImageDurationMs(perFrameMs).build()
            EditedMediaItem.Builder(item).setFrameRate(24).build()
        }
        val videoSequence = EditedMediaItemSequence.Builder(editedItems).build()

        // A locally synthesized ambient bed is always available. Narration is added only
        // when Android reports an installed voice that does not require a network connection.
        onStatus("Offline music: soundtrack tayyar ho raha hai…")
        val musicFile = withContext(Dispatchers.IO) {
            OfflineAudioTracks.createAmbientMusic(File(workDir, "ambient_music.wav"), 24)
        }
        val musicItem = EditedMediaItem.Builder(MediaItem.fromUri(musicFile.toUri())).build()
        val musicSequence = EditedMediaItemSequence.Builder(listOf(musicItem))
            .setIsLooping(true)
            .build()

        onStatus("Offline voice: installed offline speech voice check ho rahi hai…")
        val narrationText = (listOf(plan.summary) + plan.sceneBeats).joinToString(". ").take(700)
        val narrationFile = OfflineAudioTracks.createNarration(
            context,
            narrationText,
            File(workDir, "narration.wav")
        )
        val sequences = mutableListOf(videoSequence, musicSequence)
        if (narrationFile != null) {
            val narrationItem = EditedMediaItem.Builder(MediaItem.fromUri(narrationFile.toUri())).build()
            sequences += EditedMediaItemSequence.Builder(listOf(narrationItem)).build()
            onStatus("Offline voice: narration MP4 mein add ho rahi hai…")
        } else {
            onStatus("Offline voice: is device par offline TTS voice available nahi; music aur scene captions continue honge.")
        }
        val composition = Composition.Builder(sequences).build()
        val movies = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES), "VideoStudio").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val output = File(movies, "Studio_${stamp}.mp4")
        val completed = CompletableDeferred<String>()
        onStatus("MP4 render shuru ho raha hai…")
        val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                if (output.isFile && output.length() > 1_024L) completed.complete(output.absolutePath)
                else completed.completeExceptionally(IllegalStateException("MP4 output verify nahi ho saka."))
            }
            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                completed.completeExceptionally(exportException)
            }
        }).build()
        return try {
            transformer.start(composition, output.absolutePath)
            onStatus("Video render ho raha hai…")
            completed.await()
        } catch (error: Exception) {
            output.delete()
            throw error
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun renderSceneCard(file: File, index: Int, text: String, plan: PromptPlan, frameIndex: Int, frameCount: Int) {
        val bitmap = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val colors = intArrayOf(0xFF081220.toInt(), 0xFF18122A.toInt(), 0xFF0D2327.toInt(), 0xFF2B1B10.toInt())
        canvas.drawColor(colors[index % colors.size])
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
        val progress = frameIndex.toFloat() / (frameCount - 1).coerceAtLeast(1)
        canvas.drawCircle(900f + progress * 230f, 120f + progress * 100f, 205f + progress * 45f, glow)
        glow.color = 0x18FFD66B
        canvas.drawCircle(100f + progress * 190f, 690f - progress * 110f, 250f + progress * 55f, glow)
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD66B.toInt(); strokeWidth = 5f; style = Paint.Style.STROKE }
        canvas.drawRoundRect(RectF(58f, 58f, 1222f, 662f), 30f, 30f, accent)
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD66B.toInt(); textSize = 25f; typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD) }
        canvas.drawText("SHAHZAD MEMON VIDEO STUDIO", 92f, 125f, small)
        canvas.drawText("SCENE ${index + 1}", 92f, 190f, small)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 48f; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD) }
        drawWrapped(canvas, text, 92f, 300f, 1060f, title, 3)
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCFD5DF.toInt(); textSize = 23f; typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL) }
        canvas.drawText("${plan.visualStyle}  •  ${plan.environment}  •  ${plan.aspectRatio}", 92f, 595f, footer)
        canvas.drawText("Storyboard draft — generated locally from your text", 92f, 630f, footer)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun drawWrapped(canvas: Canvas, value: String, x: Float, startY: Float, maxWidth: Float, paint: Paint, maxLines: Int) {
        val words = value.split(Regex("\\s+"))
        var line = StringBuilder()
        var y = startY
        var lines = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), x, y, paint)
                y += 66f
                lines++
                line = StringBuilder(word)
                if (lines >= maxLines) break
            } else line = StringBuilder(candidate)
        }
        if (lines < maxLines && line.isNotEmpty()) canvas.drawText(line.toString(), x, y, paint)
    }
}
