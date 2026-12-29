package com.shahzadmem.onvideostudio

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class StudioEndToEndTest {
    @Test
    fun timelineImportsTrimsCaptionsMixesAudioAndExportsPlayableMp4() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val fixtureDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "test-fixtures")
        val video = File(fixtureDir, "fixture-video.mp4")
        val audioOne = File(fixtureDir, "fixture-audio-440.wav")
        val audioTwo = File(fixtureDir, "fixture-audio-660.wav")
        assertTrue("Video fixture missing: ${video.absolutePath}", video.isFile && video.length() > 1024)
        assertTrue("First audio fixture missing", audioOne.isFile && audioOne.length() > 1024)
        assertTrue("Second audio fixture missing", audioTwo.isFile && audioTwo.length() > 1024)

        val outputPath = exportTimeline(
            context = context,
            clips = listOf(EditorClip(Uri.fromFile(video), video.name, "video/mp4", 500L, 2500L)),
            overlayTracks = emptyList(),
            audio = listOf(
                EditorClip(Uri.fromFile(audioOne), audioOne.name, "audio/wav"),
                EditorClip(Uri.fromFile(audioTwo), audioTwo.name, "audio/wav")
            ),
            captions = listOf(CaptionSegment(1L, "CAPTION TEST", 250L, 1750L)),
            visualEffect = "None",
            dipToBlack = false,
            onStatus = {}
        )
        val output = File(outputPath)
        assertTrue("Exported MP4 missing or empty", output.isFile && output.length() > 2048)

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(output.absolutePath)
            var videoTrack = -1
            var audioTracks = 0
            var videoDurationUs = 0L
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrack = i
                    videoDurationUs = format.getLong(MediaFormat.KEY_DURATION)
                }
                if (mime.startsWith("audio/")) audioTracks++
            }
            assertTrue("Export contains no video track", videoTrack >= 0)
            assertTrue("Export contains no mixed audio track", audioTracks >= 1)
            assertTrue("Trimmed video duration is not near 2 seconds: $videoDurationUs", videoDurationUs in 1_700_000L..2_500_000L)
            extractor.selectTrack(videoTrack)
            val sample = ByteArray(1024 * 1024)
            assertTrue("Exported video has no decodable samples", extractor.readSampleData(sample, 0) > 0)
        } finally {
            extractor.release()
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(output.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            assertNotNull("Exported MP4 cannot be decoded for playback", frame)
            frame!!.recycle()
        } finally {
            retriever.release()
        }
    }

    @Test
    fun allPrimaryTabsOpenWithoutCrashing() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        device.pressHome()
        val launch = instrumentation.context.packageManager.getLaunchIntentForPackage("com.shahzadmem.onvideostudio")
        assertNotNull("Launcher activity not found", launch)
        launch!!.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        instrumentation.context.startActivity(launch)
        assertTrue("Home screen did not load", device.wait(UntilCompat.hasText("Your ideas. Your next film."), 10000))

        val tabs = listOf(
            "Create" to "Describe your video",
            "Edit" to "Timeline Studio",
            "Models" to "Existing model files",
            "Projects" to "Your creative library",
            "Settings" to "Studio preferences"
        )
        tabs.forEach { (tab, heading) ->
            val tabObject = device.findObject(By.text(tab))
            assertNotNull("Missing navigation tab: $tab", tabObject)
            tabObject.click()
            assertTrue("$tab screen did not open", device.wait(UntilCompat.hasText(heading), 8000))
        }
        device.pressBack()
    }
}

private object UntilCompat {
    fun hasText(value: String): androidx.test.uiautomator.SearchCondition<Boolean> =
        object : androidx.test.uiautomator.SearchCondition<Boolean>() {
            override fun apply(device: UiDevice): Boolean = device.hasObject(By.text(value))
        }
}
