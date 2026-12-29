package com.shahzadmem.onvideostudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.Spannable
import androidx.media3.transformer.Effects
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextOverlay
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class CaptionSegment(val id: Long, val text: String, val startMs: Long, val endMs: Long)

internal data class EditorClip(val uri: Uri, val name: String, val mime: String, val trimStartMs: Long = 0L, val trimEndMs: Long = 0L, val photoDurationMs: Long = 3_000L) {
    val isImage: Boolean get() = mime.startsWith("image/")
    val isVideo: Boolean get() = mime.startsWith("video/")
    val isAudio: Boolean get() = mime.startsWith("audio/")
}

@OptIn(UnstableApi::class)
@Composable
fun TimelineEditorScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var visualClips by remember { mutableStateOf(restoreVisualClips(context)) }
    var overlayClips by remember { mutableStateOf(restoreVisualClips(context, "overlayVisual")) }
    var extraOverlayTracks by remember { mutableStateOf(restoreOverlayTracks(context)) }
    var activeOverlayTrack by remember { mutableIntStateOf(0) }
    var audioClips by remember { mutableStateOf(restoreAudioClips(context)) }
    val editorSettings = remember { context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE) }
    var captions by remember { mutableStateOf(restoreCaptions(context)) }
    var captionDraft by remember { mutableStateOf("") }
    var captionStart by remember { mutableStateOf("0") }
    var captionEnd by remember { mutableStateOf("3000") }
    var visualEffect by remember { mutableStateOf(editorSettings.getString("effect", "None") ?: "None") }
    var dipToBlack by remember { mutableStateOf(editorSettings.getBoolean("dipToBlack", false)) }
    LaunchedEffect(visualClips, overlayClips, audioClips) { persistEditorProject(context, visualClips, overlayClips, audioClips) }
    LaunchedEffect(visualEffect, dipToBlack) { editorSettings.edit().putString("effect", visualEffect).putBoolean("dipToBlack", dipToBlack).apply() }
    LaunchedEffect(captions) { persistCaptions(context, captions) }
    LaunchedEffect(extraOverlayTracks) { persistOverlayTracks(context, extraOverlayTracks) }
    var status by remember { mutableStateOf("Import photos or videos to start an edit.") }
    var exporting by remember { mutableStateOf(false) }

    val visualPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val accepted = uris.mapNotNull { uri ->
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: ""
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) return@runCatching null
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                EditorClip(uri, displayName(context, uri), mime)
            }.getOrNull()
        }
        visualClips = (visualClips + accepted).distinctBy { it.uri }
        status = if (accepted.isEmpty()) "No supported photo/video files were selected." else "${accepted.size} media item(s) added."
    }
    val overlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val accepted = uris.mapNotNull { uri ->
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: ""
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) return@runCatching null
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                EditorClip(uri, displayName(context, uri), mime)
            }.getOrNull()
        }
        if (activeOverlayTrack == 0) overlayClips = (overlayClips + accepted).distinctBy { it.uri }
        else extraOverlayTracks = extraOverlayTracks.toMutableList().also { tracks ->
            while (tracks.size < activeOverlayTrack) tracks.add(emptyList())
            tracks[activeOverlayTrack - 1] = (tracks[activeOverlayTrack - 1] + accepted).distinctBy { it.uri }
        }
        status = if (accepted.isEmpty()) "No overlay media selected." else "${accepted.size} clip(s) added to visual layer ${activeOverlayTrack + 1}."
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val accepted = uris.mapNotNull { uri ->
            val mime = context.contentResolver.getType(uri) ?: ""
            if (!mime.startsWith("audio/")) null else {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                EditorClip(uri, displayName(context, uri), mime)
            }
        }
        audioClips = (audioClips + accepted).distinctBy { it.uri }
        status = if (accepted.isEmpty()) "No audio files selected." else "${accepted.size} audio track(s) added."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("MULTI-CLIP EDITOR", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Timeline Studio", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Arrange photos and videos, add a background audio track, then export an MP4.", color = Color(0xFF9CA5B4), fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { visualPicker.launch(arrayOf("image/*", "video/*")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD66B), contentColor = Color.Black)) {
                Text("＋ Add Media", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, Color(0xFF8C713D))) {
                Text("♫ Add Audio", color = Color(0xFFFFD66B), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Project: ${visualClips.size} clips", color = Color(0xFF9CA5B4), fontSize = 11.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                visualClips = emptyList()
                overlayClips = emptyList()
                extraOverlayTracks = emptyList()
                audioClips = emptyList()
                status = "Timeline cleared. Your next edit can start fresh."
            }, enabled = visualClips.isNotEmpty() || overlayClips.isNotEmpty() || extraOverlayTracks.any { it.isNotEmpty() } || audioClips.isNotEmpty()) {
                Text("Clear Project", color = Color(0xFFFF8C8C), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("VISUAL TRACK", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("${visualClips.size} clips", color = Color.Gray, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        if (visualClips.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF141922)).border(1.dp, Color(0xFF343B47), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Text("Your imported photos and videos will appear here.", color = Color.Gray, fontSize = 12.sp)
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visualClips, key = { it.uri.toString() }) { clip ->
                    val index = visualClips.indexOf(clip)
                    Surface(color = Color(0xFF151B25), shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, Color(0xFF3A4555)), modifier = Modifier.width(190.dp)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(if (clip.isImage) "PHOTO • 3 sec" else "VIDEO CLIP", color = Color(0xFFFFD66B), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(5.dp))
                            Text(clip.name, color = Color.White, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            if (clip.isVideo) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = clip.trimStartMs.toString(),
                                        onValueChange = { raw ->
                                            val value = raw.toLongOrNull() ?: return@OutlinedTextField
                                            visualClips = visualClips.map { if (it.uri == clip.uri) it.copy(trimStartMs = value.coerceAtLeast(0L)) else it }
                                        },
                                        label = { Text("In ms") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = clip.trimEndMs.toString(),
                                        onValueChange = { raw ->
                                            val value = raw.toLongOrNull() ?: return@OutlinedTextField
                                            visualClips = visualClips.map { if (it.uri == clip.uri) it.copy(trimEndMs = value.coerceAtLeast(0L)) else it }
                                        },
                                        label = { Text("Out ms (0=full)") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = (clip.photoDurationMs / 1000L).toString(),
                                    onValueChange = { raw ->
                                        val seconds = raw.toLongOrNull() ?: return@OutlinedTextField
                                        visualClips = visualClips.map { if (it.uri == clip.uri) it.copy(photoDurationMs = seconds.coerceIn(1L, 30L) * 1000L) else it }
                                    },
                                    label = { Text("Photo seconds (1–30)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { if (index > 0) visualClips = visualClips.toMutableList().also { val item = it.removeAt(index); it.add(index - 1, item) } }, enabled = index > 0, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) { Text("←", color = Color(0xFFFFD66B)) }
                                TextButton(onClick = { if (index < visualClips.lastIndex) visualClips = visualClips.toMutableList().also { val item = it.removeAt(index); it.add(index + 1, item) } }, enabled = index < visualClips.lastIndex, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) { Text("→", color = Color(0xFFFFD66B)) }
                                TextButton(onClick = { visualClips = visualClips.filterNot { it.uri == clip.uri } }, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) { Text("Remove", color = Color(0xFFFF8C8C), fontSize = 10.sp) }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("INDEPENDENT VISUAL LAYERS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text("Each layer is a separate composition sequence. Add more overlays as needed.", color = Color.Gray, fontSize = 10.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { activeOverlayTrack = 0; overlayPicker.launch(arrayOf("image/*", "video/*")) }, modifier = Modifier.weight(1f)) { Text("＋ Layer 2 Media", fontSize = 10.sp) }
            OutlinedButton(onClick = { extraOverlayTracks = extraOverlayTracks + listOf(emptyList()); activeOverlayTrack = extraOverlayTracks.size }, modifier = Modifier.weight(1f)) { Text("＋ Add Layer", fontSize = 10.sp) }
        }
        overlayClips.forEachIndexed { index, clip ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("LAYER 2 • ${index + 1}. ${clip.name}", color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                TextButton(onClick = { overlayClips = overlayClips.filterNot { it.uri == clip.uri } }) { Text("Remove", color = Color(0xFFFF8C8C), fontSize = 10.sp) }
            }
        }
        extraOverlayTracks.forEachIndexed { trackIndex, track ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("VISUAL LAYER ${trackIndex + 3} • ${track.size} clips", color = Color(0xFFFFD66B), fontSize = 10.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { activeOverlayTrack = trackIndex + 1; overlayPicker.launch(arrayOf("image/*", "video/*")) }) { Text("＋ Media") }
                TextButton(onClick = { extraOverlayTracks = extraOverlayTracks.filterIndexed { i, _ -> i != trackIndex }; activeOverlayTrack = 0 }) { Text("Delete", color = Color(0xFFFF8C8C)) }
            }
            track.forEach { clip ->
                Text("  • ${clip.name}", color = Color.LightGray, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("AUDIO TRACKS • MULTI-LAYER MIX", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        if (audioClips.isEmpty()) Text("Add multiple music / voice-over tracks; they are mixed together.", color = Color.Gray, fontSize = 10.sp)
        audioClips.forEachIndexed { index, track ->
            Surface(color = Color(0xFF141922), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Color(0xFF343B47)), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("TRACK ${index + 1}", color = Color(0xFFFFD66B), fontSize = 9.sp, modifier = Modifier.padding(end = 8.dp))
                    Text(track.name, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = { audioClips = audioClips.filterNot { it.uri == track.uri } }) { Text("Remove", color = Color(0xFFFF8C8C)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("TIMED CAPTIONS / SUBTITLES", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text("Set subtitle start and end on the project timeline (milliseconds).", color = Color.Gray, fontSize = 10.sp)
        OutlinedTextField(value = captionDraft, onValueChange = { captionDraft = it.take(180) }, modifier = Modifier.fillMaxWidth(), label = { Text("Subtitle text") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = captionStart, onValueChange = { captionStart = it.filter(Char::isDigit).take(8) }, modifier = Modifier.weight(1f), label = { Text("Start ms") }, singleLine = true)
            OutlinedTextField(value = captionEnd, onValueChange = { captionEnd = it.filter(Char::isDigit).take(8) }, modifier = Modifier.weight(1f), label = { Text("End ms") }, singleLine = true)
        }
        Button(onClick = {
            val start = captionStart.toLongOrNull()
            val end = captionEnd.toLongOrNull()
            if (captionDraft.isBlank() || start == null || end == null || end <= start) status = "Enter subtitle text and a valid end time."
            else { captions = captions + CaptionSegment(System.currentTimeMillis(), captionDraft.trim(), start, end); captionDraft = ""; status = "Timed subtitle added." }
        }, modifier = Modifier.fillMaxWidth()) { Text("＋ Add Timed Subtitle") }
        captions.forEach { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${item.startMs}–${item.endMs} ms  ${item.text}", color = Color.White, fontSize = 10.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { captions = captions.filterNot { it.id == item.id } }) { Text("Delete", color = Color(0xFFFF8C8C)) }
            }
        }
        Text("VIDEO EFFECTS & TRANSITIONS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Filter", color = Color.Gray, fontSize = 11.sp)
            listOf("None", "Bright", "High Contrast").forEach { option ->
                FilterChip(selected = visualEffect == option, onClick = { visualEffect = option }, label = { Text(option, fontSize = 10.sp) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = dipToBlack, onCheckedChange = { dipToBlack = it })
            Text("Dip-to-black between clips (0.25 sec)", color = Color.Gray, fontSize = 10.sp)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                if (visualClips.isEmpty() || exporting) return@Button
                val invalidTrim = visualClips.firstOrNull {
                    it.isVideo && it.trimEndMs > 0L && it.trimEndMs <= it.trimStartMs
                }
                if (invalidTrim != null) {
                    status = "Trim error: Out point must be greater than In point for ${invalidTrim.name}."
                    return@Button
                }
                exporting = true
                status = "Preparing the timeline export…"
                scope.launch {
                    try {
                        val result = exportTimeline(context, visualClips, listOf(overlayClips) + extraOverlayTracks, audioClips, captions, visualEffect, dipToBlack) { status = it }
                        status = "MP4 ready: $result"
                    } catch (error: Exception) {
                        status = "Export failed: ${error.message ?: "Unknown error"}"
                    } finally {
                        exporting = false
                    }
                }
            },
            enabled = visualClips.isNotEmpty() && !exporting,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD66B), contentColor = Color.Black, disabledContainerColor = Color(0xFF343943))
        ) { Text(if (exporting) "Exporting MP4…" else "Export Edited MP4", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(12.dp))
        Text(status, color = if (status.startsWith("MP4 ready")) Color(0xFF8EF0B0) else Color(0xFFB8C0CC), fontSize = 11.sp)
        Spacer(Modifier.height(18.dp))
        Text("Tip: video In/Out values are milliseconds. Keep Out at 0 to use the full source clip. Photo duration is adjustable from 1 to 30 seconds.", color = Color.Gray, fontSize = 10.sp)
    }
}


private const val EDITOR_PREFS = "timeline_editor_project"

private fun persistEditorProject(context: Context, clips: List<EditorClip>, overlay: List<EditorClip>, audio: List<EditorClip>) {
    runCatching {
        val visual = org.json.JSONArray()
        clips.forEach { clip ->
            visual.put(org.json.JSONObject().apply {
                put("uri", clip.uri.toString())
                put("name", clip.name)
                put("mime", clip.mime)
                put("in", clip.trimStartMs)
                put("out", clip.trimEndMs)
                put("photoDuration", clip.photoDurationMs)
            })
        }
        val audioJson = org.json.JSONArray().apply {
            audio.forEach { track ->
                put(org.json.JSONObject().apply {
                    put("uri", track.uri.toString())
                    put("name", track.name)
                    put("mime", track.mime)
                })
            }
        }.toString()
        context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).edit()
            .putString("visual", visual.toString())
            .putString("overlayVisual", editorClipsJson(overlay))
            .putString("audio", audioJson)
            .apply()
    }
}

private fun restoreVisualClips(context: Context, key: String = "visual"): List<EditorClip> = runCatching {
    val raw = context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).getString(key, "[]") ?: "[]"
    val json = org.json.JSONArray(raw)
    List(json.length()) { index ->
        val item = json.getJSONObject(index)
        EditorClip(
            uri = Uri.parse(item.getString("uri")),
            name = item.optString("name", "Imported media"),
            mime = item.optString("mime", ""),
            trimStartMs = item.optLong("in", 0L),
            trimEndMs = item.optLong("out", 0L),
            photoDurationMs = item.optLong("photoDuration", 3_000L).coerceIn(1_000L, 30_000L)
        )
    }
}.getOrDefault(emptyList())

private fun editorClipsJson(clips: List<EditorClip>): String = org.json.JSONArray().apply {
    clips.forEach { clip -> put(org.json.JSONObject().apply {
        put("uri", clip.uri.toString()); put("name", clip.name); put("mime", clip.mime)
        put("in", clip.trimStartMs); put("out", clip.trimEndMs); put("photoDuration", clip.photoDurationMs)
    }) }
}.toString()

private fun restoreAudioClips(context: Context): List<EditorClip> = runCatching {
    val raw = context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).getString("audio", null) ?: return emptyList()
    if (raw.trimStart().startsWith("{")) {
        val item = org.json.JSONObject(raw)
        listOf(EditorClip(Uri.parse(item.getString("uri")), item.optString("name", "Audio"), item.optString("mime", "audio/*")))
    } else {
        val json = org.json.JSONArray(raw)
        List(json.length()) { index ->
            val item = json.getJSONObject(index)
            EditorClip(Uri.parse(item.getString("uri")), item.optString("name", "Audio"), item.optString("mime", "audio/*"))
        }
    }
}.getOrDefault(emptyList())

private fun displayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "Imported media"
}

private fun createDipToBlackFrame(context: Context): File {
    val file = File(context.cacheDir, "timeline_dip_black.png")
    if (!file.exists()) {
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(AndroidColor.BLACK)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    return file
}

@OptIn(UnstableApi::class)
internal suspend fun exportTimeline(
    context: Context,
    clips: List<EditorClip>,
    overlayTracks: List<List<EditorClip>>,
    audio: List<EditorClip>,
    captions: List<CaptionSegment>,
    visualEffect: String,
    dipToBlack: Boolean,
    onStatus: (String) -> Unit
): String {
    val videoEffects = mutableListOf<androidx.media3.common.Effect>()
    if (visualEffect == "Bright") videoEffects += Brightness(0.12f)
    if (visualEffect == "High Contrast") videoEffects += Contrast(0.22f)
    val visualItems = mutableListOf<EditedMediaItem>()
    val blackFrame = if (dipToBlack && clips.size > 1) createDipToBlackFrame(context) else null
    var projectCursorMs = 0L
    clips.forEachIndexed { index, clip ->
        val sourceDurationMs = if (clip.isImage) clip.photoDurationMs else getVideoDurationMs(context, clip)
        val durationMs = if (clip.isImage) clip.photoDurationMs else ((if (clip.trimEndMs > 0L) clip.trimEndMs else sourceDurationMs) - clip.trimStartMs).coerceAtLeast(0L)
        val localOverlays = captions.mapNotNull { caption ->
            val localStart = (caption.startMs - projectCursorMs).coerceAtLeast(0L)
            val localEnd = (caption.endMs - projectCursorMs).coerceAtMost(durationMs)
            if (localEnd <= localStart || caption.startMs >= projectCursorMs + durationMs || caption.endMs <= projectCursorMs) null
            else createTimedCaptionOverlay(caption.text, localStart * 1000L, localEnd * 1000L)
        }
        val clipEffects = videoEffects.toMutableList()
        if (localOverlays.isNotEmpty()) clipEffects += OverlayEffect(localOverlays)
        val mediaItem = if (clip.isImage) {
            MediaItem.Builder().setUri(clip.uri).setImageDurationMs(clip.photoDurationMs).build()
        } else {
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clip.trimStartMs)
                .apply { if (clip.trimEndMs > 0L) setEndPositionMs(clip.trimEndMs) }
                .build()
            MediaItem.Builder().setUri(clip.uri).setClippingConfiguration(clipping).build()
        }
        visualItems += EditedMediaItem.Builder(mediaItem)
            .apply { if (clip.isImage) setFrameRate(30); if (clipEffects.isNotEmpty()) setEffects(Effects(emptyList(), clipEffects)) }
            .build()
        projectCursorMs += durationMs
        if (blackFrame != null && index < clips.lastIndex) {
            val dipItem = MediaItem.Builder().setUri(Uri.fromFile(blackFrame)).setImageDurationMs(250L).build()
            visualItems += EditedMediaItem.Builder(dipItem).setFrameRate(30).build()
        }
    }
    val visualSequence = EditedMediaItemSequence.Builder(visualItems).build()
    val sequences = mutableListOf(visualSequence)
    overlayTracks.forEach { overlayClips ->
      if (overlayClips.isNotEmpty()) {
        val overlayItems = overlayClips.map { clip ->
            val overlayMedia = if (clip.isImage) {
                MediaItem.Builder().setUri(clip.uri).setImageDurationMs(clip.photoDurationMs).build()
            } else {
                val trim = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.trimStartMs)
                    .apply { if (clip.trimEndMs > 0L) setEndPositionMs(clip.trimEndMs) }.build()
                MediaItem.Builder().setUri(clip.uri).setClippingConfiguration(trim).build()
            }
            EditedMediaItem.Builder(overlayMedia)
                .apply { if (clip.isImage) setFrameRate(30); if (videoEffects.isNotEmpty()) setEffects(Effects(emptyList(), videoEffects)) }
                .build()
        }
        sequences += EditedMediaItemSequence.Builder(overlayItems).build()
      }
    }
    audio.forEach { track ->
        val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(track.uri)).build()
        sequences += EditedMediaItemSequence.Builder(listOf(audioItem)).build()
    }
    val composition = Composition.Builder(sequences).build()
    val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "VideoStudio").apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val output = File(folder, "Timeline_${stamp}.mp4")
    val completed = CompletableDeferred<String>()
    val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            if (output.isFile && output.length() > 1_024L) completed.complete(output.absolutePath)
            else completed.completeExceptionally(IllegalStateException("MP4 output verification failed."))
        }
        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
            completed.completeExceptionally(exportException)
        }
    }).build()
    onStatus("Rendering ${clips.size} visual clips with Media3…")
    return try {
        transformer.start(composition, output.absolutePath)
        completed.await()
    } catch (error: Exception) {
        output.delete()
        throw error
    }
}

private fun persistCaptions(context: Context, captions: List<CaptionSegment>) {
    val json = org.json.JSONArray().apply { captions.forEach { item -> put(org.json.JSONObject().apply { put("id", item.id); put("text", item.text); put("start", item.startMs); put("end", item.endMs) }) } }
    context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).edit().putString("captions", json.toString()).apply()
}
private fun restoreCaptions(context: Context): List<CaptionSegment> = runCatching {
    val json = org.json.JSONArray(context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).getString("captions", "[]") ?: "[]")
    List(json.length()) { i -> json.getJSONObject(i).let { CaptionSegment(it.optLong("id"), it.optString("text"), it.optLong("start"), it.optLong("end")) } }
}.getOrDefault(emptyList())
private fun getVideoDurationMs(context: Context, clip: EditorClip): Long {
    val retriever = android.media.MediaMetadataRetriever()
    return try { retriever.setDataSource(context, clip.uri); retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: clip.trimEndMs }
    catch (_: Exception) { clip.trimEndMs } finally { runCatching { retriever.release() } }
}
private fun createTimedCaptionOverlay(text: String, startUs: Long, endUs: Long): TextOverlay {
    val styled = SpannableString(text).apply { setSpan(ForegroundColorSpan(AndroidColor.WHITE), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE) }
    val settings = OverlaySettings.Builder().setBackgroundFrameAnchor(0f, -0.82f).setOverlayFrameAnchor(0f, -0.82f).build()
    return object : TextOverlay() {
        override fun getText(presentationTimeUs: Long): SpannableString = if (presentationTimeUs in startUs until endUs) styled else SpannableString("")
        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = settings
    }
}


private fun restoreOverlayTracks(context: Context): List<List<EditorClip>> = runCatching {
    val raw = context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).getString("extraOverlayTracks", "[]") ?: "[]"
    val json = org.json.JSONArray(raw)
    List(json.length()) { index ->
        val row = json.getJSONArray(index)
        List(row.length()) { itemIndex ->
            val item = row.getJSONObject(itemIndex)
            EditorClip(Uri.parse(item.getString("uri")), item.optString("name", "Overlay"), item.optString("mime", ""))
        }
    }
}.getOrDefault(emptyList())

private fun persistOverlayTracks(context: Context, tracks: List<List<EditorClip>>) {
    val json = org.json.JSONArray().apply {
        tracks.forEach { track -> put(org.json.JSONArray().apply {
            track.forEach { clip -> put(org.json.JSONObject().apply {
                put("uri", clip.uri.toString()); put("name", clip.name); put("mime", clip.mime)
            }) }
        }) }
    }
    context.getSharedPreferences(EDITOR_PREFS, Context.MODE_PRIVATE).edit().putString("extraOverlayTracks", json.toString()).apply()
}
