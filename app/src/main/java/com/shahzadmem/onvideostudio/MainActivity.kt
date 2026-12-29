package com.shahzadmem.onvideostudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.media3.common.util.UnstableApi

private data class CodeTheme(val name: String, val subtitle: String, val bg: Color, val ink: Color, val accent: Color)
private val themes = listOf(
    CodeTheme("White Code", "Minimal monochrome", Color(0xFFF4F5F7), Color(0xFF16191F), Color(0xFF525B6A)),
    CodeTheme("Matrix Green", "Classic digital rain", Color(0xFF030806), Color(0xFF16F58A), Color(0xFF00D978)),
    CodeTheme("Royal Gold", "Black and gold code", Color(0xFF090806), Color(0xFFFFD66B), Color(0xFFE9A928)),
    CodeTheme("Cyber Blue", "Electric blue network", Color(0xFF050B18), Color(0xFF6BCBFF), Color(0xFF168BFF)),
    CodeTheme("Neon Purple", "Violet cyber glow", Color(0xFF0B0614), Color(0xFFE1A0FF), Color(0xFFAD55F5)),
    CodeTheme("Digital Rain", "Cinematic code stream", Color(0xFF020504), Color(0xFF9BFFC1), Color(0xFF37E77A))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        setContent { StudioApp() }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun StudioApp() {
    var selectedTab by remember { mutableStateOf("Home") }
    var selectedTheme by remember { mutableIntStateOf(1) }
    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Cinematic") }
    var ratio by remember { mutableStateOf("16:9") }
    var duration by remember { mutableStateOf("30 sec") }
    var scene by remember { mutableStateOf("Futuristic city") }
    var camera by remember { mutableStateOf("Slow cinematic push") }
    var showPreview by remember { mutableStateOf(false) }
    var analyzedPlan by remember { mutableStateOf<PromptPlan?>(null) }
    val theme = themes[selectedTheme]
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var renderStatus by remember { mutableStateOf("") }
    var isRendering by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(primary = theme.accent, background = Color(0xFF07090D), surface = Color(0xFF11151D))) {
        Box(Modifier.fillMaxSize().background(Color(0xFF07090D))) {
            Column(Modifier.fillMaxSize()) {
                Header()
                Box(Modifier.weight(1f)) {
                    when {
                        showPreview -> PreviewScreen(onBack = { showPreview = false })
                        selectedTab == "Home" -> HomeScreen(theme, selectedTheme, onTheme = { selectedTheme = it }, onCreate = { selectedTab = "Create" }, onPreview = { showPreview = true })
                        selectedTab == "Create" -> CreateScreen(prompt, { prompt = it; analyzedPlan = null }, style, { style = it }, ratio, { ratio = it }, duration, { duration = it }, scene, { scene = it }, camera, { camera = it }, analyzedPlan, {
                            if (prompt.trim().length >= 8 && !isRendering) {
                                val plan = PromptPlanner.create(prompt, style, scene, camera, duration, ratio)
                                analyzedPlan = plan
                                scope.launch {
                                    isRendering = true
                                    try {
                                        val result = StudioPipeline.generate(context, prompt, plan) { stage -> renderStatus = stage }
                                        renderStatus = "MP4 ready: " + result.videoPath
                                    } catch (error: Exception) {
                                        renderStatus = "Generation failed: " + (error.message ?: "Unknown error")
                                    } finally { isRendering = false }
                                }
                            }
                        }, renderStatus, isRendering) { _ -> }
                        selectedTab == "Edit" -> TimelineEditorScreen()
                        selectedTab == "Models" -> ModelsScreen()
                        selectedTab == "Projects" -> ProjectsScreen()
                        else -> SettingsScreen(theme, selectedTheme, onTheme = { selectedTheme = it })
                    }
                }
                NavigationBar(containerColor = Color(0xFF0C1017), tonalElevation = 0.dp) {
                    listOf("Home", "Create", "Edit", "Models", "Projects", "Settings").forEach { item ->
                        NavigationBarItem(selected = selectedTab == item, onClick = { showPreview = false; selectedTab = item }, icon = { Text(when(item) { "Home" -> "⌂"; "Create" -> "✦"; "Projects" -> "▤"; "Edit" -> "✂"; "Models" -> "⬇"; else -> "⚙" }, fontSize = 19.sp) }, label = { Text(item, fontSize = 10.sp) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = theme.accent, selectedTextColor = theme.accent, indicatorColor = theme.accent.copy(alpha = .13f), unselectedIconColor = Color.LightGray, unselectedTextColor = Color.Gray))
                    }
                }
            }
        }
    }
}

@Composable private fun Header() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFFFFD66B), Color(0xFFB87818)))), contentAlignment = Alignment.Center) { Text("SM", color = Color.Black, fontWeight = FontWeight.Black) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text("SHAHZAD MEMON", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("VIDEO STUDIO", color = Color(0xFFB5BBC7), fontSize = 10.sp, letterSpacing = 2.2.sp)
        }
        Surface(color = Color(0xFF302414), shape = RoundedCornerShape(50), border = BorderStroke(1.dp, Color(0xFF99702F))) { Text("✦ VIP", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color(0xFFFFD66B), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable private fun HomeScreen(theme: CodeTheme, selected: Int, onTheme: (Int) -> Unit, onCreate: () -> Unit, onPreview: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        MatrixHero(theme)
        Spacer(Modifier.height(18.dp))
        Text("CREATE WITHOUT LIMITS", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Your ideas. Your next film.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Build a video concept with a prompt, style and scene direction.", color = Color(0xFF9CA5B4), fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD66B), contentColor = Color(0xFF17120A))) { Text("✦  Create a Video", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { Text("DIGITAL WALLPAPERS", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f)); Text("6 THEMES", color = Color.Gray, fontSize = 10.sp) }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), userScrollEnabled = false) {
            items(themes.size) { i ->
                val t = themes[i]
                Column(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp)).background(t.bg).border(if (i == selected) 2.dp else 1.dp, if (i == selected) t.accent else Color.White.copy(alpha=.12f), RoundedCornerShape(16.dp)).clickable { onTheme(i) }.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text("010101  101010", color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("1010 0101 1100", color = t.ink.copy(alpha=.7f), fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(t.name, color = t.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); if (i == selected) Text("✓", color = t.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onPreview, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF424B5A))) { Text("Open Preview Workspace", color = Color.White) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable private fun MatrixHero(theme: CodeTheme) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(180); tick++ } }
    Box(Modifier.fillMaxWidth().height(178.dp).clip(RoundedCornerShape(22.dp)).background(theme.bg).border(1.dp, theme.accent.copy(alpha=.35f), RoundedCornerShape(22.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val paint = android.graphics.Paint().apply { color = theme.ink.copy(alpha=.72f).toArgb(); textSize = 13f; typeface = android.graphics.Typeface.MONOSPACE }
            val columns = (size.width / 22f).toInt().coerceAtLeast(1)
            for (c in 0 until columns) {
                val x = c * 22f
                for (r in 0..7) {
                    val y = ((r * 29 + c * 17 + tick * (1 + c % 3)) % (size.height.toInt() + 60)).toFloat()
                    drawContext.canvas.nativeCanvas.drawText(if ((r+c+tick)%2==0) "1" else "0", x, y, paint)
                }
            }
        }
        Column(Modifier.align(Alignment.CenterStart).padding(20.dp)) {
            Text("PROMPT TO VIDEO", color = theme.ink, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Text("Imagine it.", color = theme.ink, fontSize = 29.sp, fontWeight = FontWeight.Black)
            Text("Create the story.", color = theme.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable private fun CreateScreen(prompt: String, onPrompt: (String) -> Unit, style: String, onStyle: (String) -> Unit, ratio: String, onRatio: (String) -> Unit, duration: String, onDuration: (String) -> Unit, scene: String, onScene: (String) -> Unit, camera: String, onCamera: (String) -> Unit, plan: PromptPlan?, onAnalyze: () -> Unit, renderStatus: String, isRendering: Boolean, onGenerate: (PromptPlan) -> Unit) {
    var showAdvanced by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("CREATE STUDIO", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Describe your video", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Write one idea. The studio prepares scenes and video direction automatically.", color = Color.Gray, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        Label("VIDEO IDEA / PROMPT")
        OutlinedTextField(value = prompt, onValueChange = onPrompt, modifier = Modifier.fillMaxWidth().height(142.dp), placeholder = { Text("A cinematic shot of a futuristic city at sunrise...", color = Color.Gray) }, shape = RoundedCornerShape(16.dp), colors = fieldColors(), maxLines = 5)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF151A23)).clickable { showAdvanced = !showAdvanced }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Advanced video settings", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (showAdvanced) "−" else "+", color = Color(0xFFFFD66B), fontSize = 20.sp)
        }
        if (showAdvanced) {
            Spacer(Modifier.height(12.dp))
            Label("VISUAL STYLE")
            ChoiceRow(listOf("Cinematic", "Realistic", "Anime", "3D"), style, onStyle)
            Spacer(Modifier.height(16.dp))
            Label("SCENE / ENVIRONMENT")
            ChoiceRow(listOf("Futuristic city", "Nature", "Studio", "Fantasy"), scene, onScene)
            Spacer(Modifier.height(16.dp))
            Label("CAMERA MOVEMENT")
            ChoiceRow(listOf("Slow cinematic push", "Pan", "Tracking", "Static"), camera, onCamera)
            Spacer(Modifier.height(16.dp))
            Label("VIDEO DURATION")
            ChoiceRow(listOf("15 sec", "30 sec", "1 min", "5 min"), duration, onDuration)
            Spacer(Modifier.height(16.dp))
            Label("VIDEO FORMAT")
            ChoiceRow(listOf("16:9", "9:16", "1:1"), ratio, onRatio)
            Spacer(Modifier.height(18.dp))
        } else {
            Text("Default: cinematic • 30 seconds • 16:9. Change these in advanced settings.", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
                Button(onClick = onAnalyze, enabled = prompt.length >= 8, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD66B), contentColor = Color.Black, disabledContainerColor = Color(0xFF343434))) {
            Text(if (isRendering) "Generating..." else "Generate Video • One Tap", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        if (plan != null) {
            Spacer(Modifier.height(14.dp))
            Surface(color = Color(0xFF121A20), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF42634F))) {
                Column(Modifier.padding(14.dp)) {
                    Text("PROMPT PLAN • LOCAL", color = Color(0xFF8EF0B0), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(7.dp))
                    Text(plan.summary, color = Color.White, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("${plan.visualStyle}  •  ${plan.environment}", color = Color(0xFFFFD66B), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("${plan.duration}  •  ${plan.aspectRatio}  •  ${plan.cameraLanguage}", color = Color.LightGray, fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    plan.sceneBeats.forEach { beat ->
                        Text(beat, color = Color(0xFFD6DCE5), fontSize = 11.sp, modifier = Modifier.padding(vertical = 3.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Generation is controlled by the single Generate Video button above.", color = Color(0xFFB8C0CC), fontSize = 11.sp)
                    if (renderStatus.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(renderStatus, color = if (renderStatus.startsWith("MP4 ready")) Color(0xFF8EF0B0) else Color.LightGray, fontSize = 11.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(color = Color(0xFF171A20), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF343B47))) {
            Column(Modifier.padding(14.dp)) {
                Text("ENGINE STATUS", color = Color(0xFFFFD66B), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(5.dp))
                Text("Offline storyboard-to-MP4 draft export is available. AI image generation, AI motion, voice and music runtimes are not connected yet.", color = Color(0xFFB8C0CC), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}


@Composable private fun ModelsScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var states by remember { mutableStateOf(StudioModel.entries.associateWith { ModelDownloadState("Not downloaded", 0, 0, 0) }) }
    var notice by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            states = withContext(Dispatchers.IO) {
                StudioModel.entries.associateWith { ModelDownloadManager.state(context, it) }
            }
            delay(1000)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("LOCAL AI MODEL CENTER", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Existing model files", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("App update model files ko isi installation se detect karegi. Jo file pehle se maujood hai usay dobara download nahi kiya jayega.", color = Color(0xFF9CA5B4), fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        val promptState = states[StudioModel.PROMPT] ?: ModelDownloadState("Not downloaded", 0, 0, 0)
        ModelCard("Qwen 2.5 • 1.5B", "1. PROMPT MODEL", "Approx. 1.1 GB • GGUF Q4_K_M • smaller prompt-model weights for mobile storage.", promptState.status, promptState.progress, promptState.status !in listOf("Downloading", "Queued") && !promptState.status.startsWith("Downloaded") && !promptState.status.startsWith("File found"), if (promptState.status.startsWith("Downloaded")) "Existing File Found" else if (promptState.status.startsWith("File found")) "File Check Needed" else "Download Prompt Model") {
            ModelDownloadManager.startDownload(context, StudioModel.PROMPT)
            notice = "Prompt model download started / queued."
        }
        Spacer(Modifier.height(12.dp))
        val imageState = states[StudioModel.IMAGE] ?: ModelDownloadState("Not downloaded", 0, 0, 0)
        ModelCard("Stable Diffusion 1.5", "2. IMAGE GENERATION MODEL", "Full checkpoint • large download. Weights only; a compatible Android image runtime is still required.", imageState.status, imageState.progress, imageState.status !in listOf("Downloading", "Queued") && !imageState.status.startsWith("Downloaded") && !imageState.status.startsWith("File found"), if (imageState.status.startsWith("Downloaded")) "Existing File Found" else if (imageState.status.startsWith("File found")) "File Check Needed" else "Download Image Model") {
            ModelDownloadManager.startDownload(context, StudioModel.IMAGE)
            notice = "Image model download started / queued."
        }
        Spacer(Modifier.height(12.dp))
        val videoState = states[StudioModel.VIDEO] ?: ModelDownloadState("Not downloaded", 0, 0, 0)
        ModelCard("MobileI2V • 0.27B", "3. IMAGE-TO-VIDEO MODEL", "MobileI2V checkpoint • raw weights only; ONNX components and Android runtime are still required.", videoState.status, videoState.progress, videoState.status !in listOf("Downloading", "Queued") && !videoState.status.startsWith("Downloaded") && !videoState.status.startsWith("File found"), if (videoState.status.startsWith("Downloaded")) "Existing File Found" else if (videoState.status.startsWith("File found")) "File Check Needed" else "Download Video Model") {
            ModelDownloadManager.startDownload(context, StudioModel.VIDEO)
            notice = "Image-to-video model download started / queued."
        }
        Spacer(Modifier.height(16.dp))
        Surface(color = Color(0xFF171A20), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF343B47))) {
            Column(Modifier.padding(14.dp)) {
                Text("DOWNLOAD INFORMATION", color = Color(0xFFFFD66B), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Spacer(Modifier.height(6.dp))
                Text("Files are saved in this app's private Downloads folder. Android Download Manager handles the internet download and notification. These are model weights only: the current app does not yet have the complete on-device inference runtimes connected, so a completed download does not mean generation is ready. Check available storage before starting the large image/video downloads.", color = Color(0xFFB8C0CC), fontSize = 12.sp)
                if (notice.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(notice, color = Color(0xFF8EF0B0), fontSize = 11.sp) }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable private fun ModelCard(title: String, kind: String, details: String, status: String, progress: Int, enabled: Boolean, button: String, onClick: () -> Unit) {
    Surface(color = Color(0xFF121722), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Color(0xFF343B47))) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text(kind, color = Color(0xFFFFD66B), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
            Spacer(Modifier.height(5.dp))
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(details, color = Color(0xFFADB6C4), fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(status, color = if (status == "Downloaded") Color(0xFF8EF0B0) else Color.LightGray, fontSize = 11.sp, modifier = Modifier.weight(1f))
                if (progress > 0) Text("$progress%", color = Color(0xFFFFD66B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (status == "Downloading" || status == "Queued" || progress > 0) {
                Spacer(Modifier.height(7.dp))
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(), color = Color(0xFFFFD66B), trackColor = Color(0xFF303744))
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD66B), contentColor = Color.Black, disabledContainerColor = Color(0xFF30343B), disabledContentColor = Color.LightGray)) {
                Text(button, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable private fun ProjectsScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var projects by remember { mutableStateOf(StudioPipeline.savedProjects(context)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MY PROJECTS", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Text("Your creative library", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { projects = StudioPipeline.savedProjects(context) }) { Text("Refresh", color = Color(0xFFFFD66B)) }
        }
        Spacer(Modifier.height(16.dp))
        if (projects.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF121722)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("▤", color = Color(0xFFFFD66B), fontSize = 34.sp); Text("No saved projects", color = Color.White, fontWeight = FontWeight.Bold); Text("Generated MP4 projects will appear here.", color = Color.Gray, fontSize = 12.sp) }
            }
        } else {
            projects.forEach { project ->
                Surface(color = Color(0xFF121722), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0xFF343B47)), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(project.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(project.createdAt, color = Color.Gray, fontSize = 11.sp)
                        Text(project.videoPath, color = Color(0xFFB8C0CC), fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable private fun SettingsScreen(theme: CodeTheme, selected: Int, onTheme: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("SETTINGS", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Studio preferences", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text("ACTIVE DIGITAL THEME", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        themes.forEachIndexed { i, t ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF141922)).clickable { onTheme(i) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(t.ink))
                Spacer(Modifier.width(12.dp)); Text(t.name, color = Color.White, modifier = Modifier.weight(1f), fontSize = 13.sp)
                if (i == selected) Text("SELECTED", color = Color(0xFFFFD66B), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Version 1.0.1 • Existing app update", color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable private fun PreviewScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("PREVIEW WORKSPACE", color = Color(0xFFFFD66B), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Video preview", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Color(0xFF18243A), Color(0xFF101018), Color(0xFF282016)))), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("▶", color = Color(0xFFFFD66B), fontSize = 44.sp); Text("PREVIEW CANVAS", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp); Text("Demo workspace • no generated video", color = Color.LightGray, fontSize = 11.sp) }
        }
        Spacer(Modifier.height(14.dp))
        Text("TIMELINE", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF202A39))) { Box(Modifier.fillMaxHeight().fillMaxWidth(.34f).background(Color(0xFFB88934))) }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to Studio", color = Color.White) }
    }
}

@Composable private fun Label(text: String) { Text(text, color = Color(0xFFD7DCE5), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp) }
@Composable private fun ChoiceRow(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
        items.forEach { item ->
            val active = item == selected
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (active) Color(0xFF4A391D) else Color(0xFF151A23)).border(1.dp, if (active) Color(0xFFFFD66B) else Color(0xFF303744), RoundedCornerShape(10.dp)).clickable { onSelect(item) }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) { Text(item, color = if (active) Color(0xFFFFD66B) else Color.LightGray, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, maxLines = 1) }
        }
    }
}
@Composable private fun fieldColors() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFFFD66B), unfocusedBorderColor = Color(0xFF38404D), focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color(0xFFFFD66B))
