package com.example.sypayy

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.sypayy.data.ProjectBackupManager
import com.example.sypayy.data.ProjectRepository
import com.example.sypayy.database.SypayyDatabase
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.CustomColorPreset
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.KeyframeInterpolation
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.MotionTrackPoint
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.SpeedCurvePreset
import com.example.sypayy.domain.StickerAnimationType
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.StickerSourceType
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.gl.CubeLutParser
import com.example.sypayy.keyframe.KeyframeEvaluator
import com.example.sypayy.keyframe.MotionTrackerEngine
import com.example.sypayy.speed.SpeedCurveEngine
import com.example.sypayy.stickers.StickerAnimationEvaluator
import com.example.sypayy.text.TextAnimationEvaluator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SypayyPhase7Test {

    private lateinit var context: Context
    private lateinit var db: SypayyDatabase
    private lateinit var repository: ProjectRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SypayyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProjectRepository(
            projectDao = db.projectDao(),
            exportedVideoDao = db.exportedVideoDao(),
            presetDao = db.studioPresetDao(),
            snapshotDao = db.projectSnapshotDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `keyframe interpolation upsert move delete and paste`() {
        var tracks = KeyframeEvaluator.upsertKeyframe(
            tracks = emptyList(),
            property = KeyframeProperty.SCALE,
            timeMs = 0L,
            value = 1.0f,
            interpolation = KeyframeInterpolation.EASE_IN_OUT
        )
        tracks = KeyframeEvaluator.upsertKeyframe(
            tracks = tracks,
            property = KeyframeProperty.SCALE,
            timeMs = 1000L,
            value = 2.0f,
            interpolation = KeyframeInterpolation.LINEAR
        )

        val midValue = KeyframeEvaluator.evaluate(tracks, KeyframeProperty.SCALE, 500L, 1.0f)
        assertEquals(1.5f, midValue, 0.02f)

        val easeInVal = KeyframeEvaluator.applyInterpolation(0.5f, KeyframeInterpolation.EASE_IN)
        val easeOutVal = KeyframeEvaluator.applyInterpolation(0.5f, KeyframeInterpolation.EASE_OUT)
        assertTrue(easeInVal < 0.5f)
        assertTrue(easeOutVal > 0.5f)

        val secondId = tracks.first().keyframes.last().id
        tracks = KeyframeEvaluator.moveKeyframe(tracks, KeyframeProperty.SCALE, secondId, 2000L)
        assertEquals(1.125f, KeyframeEvaluator.evaluate(tracks, KeyframeProperty.SCALE, 630L, 1.0f), 0.02f)
        assertEquals(1.5f, KeyframeEvaluator.evaluate(tracks, KeyframeProperty.SCALE, 1000L, 1.0f), 0.02f)

        val pasted = KeyframeEvaluator.pasteKeyframeTrack(emptyList(), tracks.first(), timeOffsetMs = 100L)
        assertEquals(2, pasted.first().keyframes.size)
        assertEquals(100L, pasted.first().keyframes.first().timeMs)

        tracks = KeyframeEvaluator.deleteKeyframe(tracks, KeyframeProperty.SCALE, secondId)
        assertEquals(1, tracks.first().keyframes.size)
    }

    @Test
    fun `speed curve engine presets ramp evaluation and duration calculation`() {
        val heroPoints = SpeedCurveEngine.presetPoints(SpeedCurvePreset.HERO)
        assertTrue(heroPoints.size >= 4)

        val startSpeed = SpeedCurveEngine.evaluateSpeed(heroPoints, 1.0f, 0f)
        val midSpeed = SpeedCurveEngine.evaluateSpeed(heroPoints, 1.0f, 0.5f)
        assertTrue(startSpeed > 1.5f)
        assertTrue(midSpeed < 0.5f)

        val edited = SpeedCurveEngine.moveOrAddPoint(heroPoints, 0.5f, 3.0f)
        assertTrue(SpeedCurveEngine.evaluateSpeed(edited, 1.0f, 0.5f) > 2.5f)

        val clip = VideoClip(
            uriString = "file:///tmp/sample.mp4",
            name = "Sample",
            sourceDurationMs = 4000L,
            trimStartMs = 0L,
            trimEndMs = 4000L,
            speed = 1.0f,
            speedPreset = SpeedCurvePreset.HERO,
            speedCurve = heroPoints
        )
        assertTrue(clip.timelineDurationMs in 1500L..12000L)
    }

    @Test
    fun `motion tracker path interpolates cleanly between keyframes`() {
        val path = MotionTrackPath(
            clipId = "clip_1",
            targetLabel = "Runner",
            points = listOf(
                MotionTrackPoint(timeMs = 0L, normX = 0.2f, normY = 0.4f),
                MotionTrackPoint(timeMs = 1000L, normX = 0.8f, normY = 0.6f)
            )
        )
        val pos = MotionTrackerEngine.evaluatePosition(path, 500L)
        assertNotNull(pos)
        assertEquals(0.5f, pos!!.first, 0.01f)
        assertEquals(0.5f, pos.second, 0.01f)
    }

    @Test
    fun `cube 3d lut parser decodes valid 2x2x2 cube file`() {
        val cubeText = """
            TITLE "Warm Studio"
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()

        val parsed = CubeLutParser.parseCubeText(cubeText)
        assertNotNull(parsed)
        assertEquals("Warm Studio", parsed!!.title)
        assertEquals(2, parsed.size)
        val sampleRed = parsed.sampleRgb(1f, 0f, 0f)
        assertEquals(1f, sampleRed[0], 0.02f)
        assertEquals(0f, sampleRed[1], 0.02f)
        assertEquals(0f, sampleRed[2], 0.02f)
    }

    @Test
    fun `advanced text and sticker animations evaluate properly`() {
        val textItem = TextOverlayItem(
            text = "Hello Sypayy Studio",
            timelineStartMs = 0L,
            durationMs = 2000L,
            animation = TextAnimationType.WORD_BY_WORD,
            animationDurationMs = 1000L
        )
        val halfFrame = TextAnimationEvaluator.evaluate(textItem, 400L)
        assertTrue(halfFrame.visibleText.startsWith("Hello"))
        assertTrue(halfFrame.visibleText.length < textItem.text.length)

        val slideLeft = TextAnimationEvaluator.evaluate(
            textItem.copy(animation = TextAnimationType.SLIDE_LEFT),
            200L
        )
        assertTrue(slideLeft.offsetXFraction > 0f)

        val sticker = StickerOverlayItem(
            label = "REC",
            sourceType = StickerSourceType.BUILT_IN_BADGE,
            assetKey = "badge_rec",
            timelineStartMs = 0L,
            durationMs = 3000L,
            animation = StickerAnimationType.POP
        )
        val stickerFrame = StickerAnimationEvaluator.evaluate(sticker, 250L)
        assertTrue(stickerFrame.scale > 0.3f)
        assertTrue(stickerFrame.alpha > 0f)
    }

    @Test
    fun `backup relink replaces missing uri across clips overlays and stickers`() {
        val oldUri = "content://media/missing/123"
        val newUri = "content://media/restored/999"
        val timeline = TimelineState(
            mainClips = listOf(VideoClip(uriString = oldUri, name = "Missing", sourceDurationMs = 2000L, trimEndMs = 2000L)),
            imageOverlays = listOf(OverlayClip(uriString = oldUri, name = "Logo", isVideo = false)),
            stickers = listOf(
                StickerOverlayItem(
                    label = "Custom",
                    sourceType = StickerSourceType.CUSTOM_IMAGE,
                    customUriString = oldUri
                )
            )
        )
        val relinked = ProjectBackupManager(context).relinkMediaInTimeline(timeline, oldUri, newUri, "Restored")
        assertEquals(newUri, relinked.mainClips.first().uriString)
        assertEquals("Restored", relinked.mainClips.first().name)
        assertEquals(newUri, relinked.imageOverlays.first().uriString)
        assertEquals(newUri, relinked.stickers.first().customUriString)
    }

    @Test
    fun `room v2 persists text presets color presets templates and recovery snapshots`() = runTest {
        val project = repository.createProject("Phase 7 Project")
        repository.saveRecoverySnapshot(project, "Test Checkpoint")
        repository.saveCustomTextPreset("Neon Title", TextOverlayItem(text = "NEON", neonGlowEnabled = true))
        repository.saveCustomColorPreset(CustomColorPreset(name = "Moody Teal", filter = FilterPreset.CINEMATIC, adjustments = ColorAdjustments(contrast = 0.2f)))
        repository.saveCustomTemplate("Reel Starter", project)

        val snapshots = repository.observeProjectSnapshots(project.id)!!.first()
        val textPresets = repository.customTextPresetsFlow!!.first()
        val colorPresets = repository.customColorPresetsFlow!!.first()
        val customTemplates = repository.customTemplatesFlow!!.first()

        assertEquals(1, snapshots.size)
        assertEquals("Test Checkpoint", snapshots.first().reason)
        assertEquals("Neon Title", textPresets.first().name)
        assertEquals("Moody Teal", colorPresets.first().name)
        assertEquals("Reel Starter", customTemplates.first().title)
    }
}
