package com.example.sypayy

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.sypayy.data.ProjectRepository
import com.example.sypayy.database.SypayyDatabase
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.ExportConfig
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TransitionSpec
import com.example.sypayy.domain.TransitionType
import com.example.sypayy.export.ExportEvent
import com.example.sypayy.export.VideoExportEngine
import com.example.sypayy.text.SrtParser
import com.example.sypayy.timeline.LambdaEditCommand
import com.example.sypayy.timeline.TimelineEngine
import com.example.sypayy.timeline.TimelineHistoryManager
import com.example.sypayy.utils.StorageUtils
import com.example.sypayy.utils.TimeFormatters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SypayyTimelineAndWorkflowTest {

    private lateinit var context: Context
    private lateinit var db: SypayyDatabase
    private lateinit var repository: ProjectRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SypayyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProjectRepository(db.projectDao(), db.exportedVideoDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `complete editing workflow timeline operations and undo redo`() {
        val history = TimelineHistoryManager()

        val video1 = MediaAsset(
            uriString = "file:///tmp/clip1.mp4",
            displayName = "Clip 1",
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            durationMs = 6000L,
            width = 1080,
            height = 1920,
            hasAudio = true
        )
        val video2 = MediaAsset(
            uriString = "file:///tmp/clip2.mp4",
            displayName = "Clip 2",
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            durationMs = 8000L,
            width = 1080,
            height = 1920,
            hasAudio = true
        )
        val photoOverlay = MediaAsset(
            uriString = "file:///tmp/logo.png",
            displayName = "Logo Overlay",
            mimeType = "image/png",
            mediaType = MediaType.IMAGE,
            durationMs = 4000L
        )
        val bgMusic = MediaAsset(
            uriString = "file:///tmp/bgm.wav",
            displayName = "Midnight Synth",
            mimeType = "audio/wav",
            mediaType = MediaType.AUDIO,
            durationMs = 12000L,
            hasAudio = true
        )

        // 1. Import two videos, photo overlay, and background music
        var state = history.execute(LambdaEditCommand("Import media") { s ->
            var next = TimelineEngine.addAssetToTimeline(s, video1)
            next = TimelineEngine.addAssetToTimeline(next, video2)
            next = TimelineEngine.addAssetToTimeline(next, photoOverlay, atMs = 500L, asOverlay = true)
            next = TimelineEngine.addAssetToTimeline(next, bgMusic, atMs = 0L)
            next
        })
        assertEquals(2, state.mainClips.size)
        assertEquals(1, state.imageOverlays.size)
        assertEquals(1, state.audioClips.size)
        assertEquals(14000L, state.mainClips.sumOf { it.timelineDurationMs })

        // 2. Trim both videos
        val clip1Id = state.mainClips[0].id
        val clip2Id = state.mainClips[1].id
        state = history.execute(LambdaEditCommand("Trim clips") { s ->
            val t1 = TimelineEngine.trimMainClip(s, clip1Id, 1000L, 5000L) // 4000ms
            TimelineEngine.trimMainClip(t1, clip2Id, 0L, 4000L) // 4000ms
        })
        assertEquals(4000L, state.mainClips[0].timelineDurationMs)
        assertEquals(4000L, state.mainClips[1].timelineDurationMs)
        assertEquals(4000L, state.mainClips[1].timelineStartMs)

        // 3. Split clip 1 at playhead (2000ms)
        state = history.execute(LambdaEditCommand("Split clip 1") { s ->
            TimelineEngine.splitMainClipAtPlayhead(s, 2000L)
        })
        assertEquals(3, state.mainClips.size)
        assertEquals(2000L, state.mainClips[0].timelineDurationMs)
        assertEquals(2000L, state.mainClips[1].timelineDurationMs)

        // 4. Move clip and add transition, text, and audio volume adjustment
        val secondId = state.mainClips[1].id
        state = history.execute(LambdaEditCommand("Transition, text, audio") { s ->
            var next = TimelineEngine.reorderMainClip(s, secondId, 0)
            next = TimelineEngine.updateMainClip(next, next.mainClips[0].id) {
                it.copy(
                    transitionOut = TransitionSpec(TransitionType.DISSOLVE, 600L),
                    filter = FilterPreset.CINEMATIC
                )
            }
            next = next.copy(
                textOverlays = listOf(TextOverlayItem(text = "Sypayy Studio", timelineStartMs = 0L, durationMs = 3000L)),
                audioClips = next.audioClips.map { it.copy(volume = 1.5f, category = AudioTrackCategory.MUSIC) }
            )
            next
        })
        assertEquals(TransitionType.DISSOLVE, state.mainClips[0].transitionOut.type)
        assertEquals(1, state.textOverlays.size)
        assertEquals(1.5f, state.audioClips[0].volume, 0.001f)

        // 5. Undo and Redo verification
        assertTrue(history.canUndo)
        val undone = history.undo()
        assertEquals(0, undone.textOverlays.size)
        assertTrue(history.canRedo)
        val redone = history.redo()
        assertEquals(1, redone.textOverlays.size)
    }

    @Test
    fun `project persistence save load duplicate rename delete`() = runTest {
        val created = repository.createProject(
            name = "Cinema Cut",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            fps = 60
        )
        val loaded = repository.loadProject(created.id)
        assertNotNull(loaded)
        assertEquals("Cinema Cut", loaded!!.name)
        assertEquals(AspectRatioPreset.RATIO_16_9, loaded.timeline.aspectRatio)
        assertEquals(60, loaded.timeline.projectFps)

        repository.renameProject(created.id, "Cinema Final")
        assertEquals("Cinema Final", repository.loadProject(created.id)?.name)

        val copy = repository.duplicateProject(created.id)
        assertNotNull(copy)
        assertEquals("Cinema Final (Copy)", copy!!.name)

        repository.deleteProject(created.id)
        val remaining = repository.allProjectsFlow.first()
        assertEquals(1, remaining.size)
        assertEquals(copy.id, remaining[0].id)
    }

    @Test
    fun `srt subtitle parsing and exporting roundtrip`() {
        val sampleSrt = """
            1
            00:00:01,000 --> 00:00:03,500
            Welcome to Sypayy Studio

            2
            00:00:04,000 --> 00:00:06,250
            Multi-track video editing
        """.trimIndent()

        val cues = SrtParser.parse(sampleSrt)
        assertEquals(2, cues.size)
        assertEquals(1000L, cues[0].startTimeMs)
        assertEquals(3500L, cues[0].endTimeMs)
        assertEquals("Welcome to Sypayy Studio", cues[0].text)

        val exported = SrtParser.export(cues)
        assertTrue(exported.contains("00:00:01,000 --> 00:00:03,500"))
        assertTrue(exported.contains("Multi-track video editing"))
    }

    @Test
    fun `empty timeline export fails gracefully and storage cache clears`() = runTest {
        val engine = VideoExportEngine(context)
        val result = engine.exportTimeline("EmptyTest", TimelineState(), ExportConfig()).first()
        assertTrue(result is ExportEvent.Failed)

        assertTrue(StorageUtils.clearCache(context))
        assertEquals("00:05.0", TimeFormatters.formatMs(5000L))
        assertFalse(TimeFormatters.formatSrtTimestamp(1250L).isBlank())
    }
}
