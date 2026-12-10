package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.sypayy.ai.AiProviderRegistry
import com.example.sypayy.ai.AiProviderType
import com.example.sypayy.ai.FirebaseGeminiImageProvider
import com.example.sypayy.ai.ProviderStatus
import com.example.sypayy.data.ProjectRepository
import com.example.sypayy.database.SypayyDatabase
import com.example.sypayy.director.AiDirectorEngine
import com.example.sypayy.director.AiMusicAssistant
import com.example.sypayy.director.EditorCommandValidator
import com.example.sypayy.director.SmartVideoAnalyzer
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.CustomExportProfile
import com.example.sypayy.domain.DirectorConfig
import com.example.sypayy.domain.DirectorVisualStyle
import com.example.sypayy.domain.EditorCommand
import com.example.sypayy.domain.EditorCommandType
import com.example.sypayy.domain.ExportConfig
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.GeneratedScript
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.MusicMoodPreference
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.domain.ScriptCategory
import com.example.sypayy.domain.ScriptScene
import com.example.sypayy.domain.StoryboardScene
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.SubtitlePositionPreset
import com.example.sypayy.domain.TargetPlatform
import com.example.sypayy.domain.ThumbnailElement
import com.example.sypayy.domain.ThumbnailProject
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.domain.VideoOrientation
import com.example.sypayy.text.OverlayBitmapRenderer
import com.example.sypayy.text.SubtitleSplitter
import com.example.sypayy.thumbnail.ThumbnailEngine
import com.example.sypayy.thumbnail.ThumbnailExportFormat
import com.example.sypayy.timeline.LambdaEditCommand
import com.example.sypayy.timeline.TimelineHistoryManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class SypayyPhase8DirectorTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `smart video analyzer computes black frames scene cuts and orientation`() {
        val blackBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }
        val brightBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val blackMetrics = SmartVideoAnalyzer.computeBitmapMetrics(blackBmp)
        val brightMetrics = SmartVideoAnalyzer.computeBitmapMetrics(brightBmp)

        assertTrue(blackMetrics.isBlackFrame)
        assertFalse(brightMetrics.isBlackFrame)
        assertTrue(SmartVideoAnalyzer.frameDelta(blackMetrics, brightMetrics) > 0.7f)

        val scenes = SmartVideoAnalyzer.segmentScenesFromMetrics(
            clipUri = "file:///sample.mp4",
            clipName = "sample.mp4",
            durationMs = 6000L,
            samples = listOf(
                300L to blackMetrics,
                2200L to brightMetrics,
                4200L to brightMetrics
            ),
            hasAudio = false
        )

        assertEquals(2, scenes.size)
        assertTrue(scenes[0].isBlackFrame)
        assertFalse(scenes[0].selected)
        assertFalse(scenes[1].isBlackFrame)
        assertTrue(scenes[1].selected)

        assertEquals(VideoOrientation.PORTRAIT, SmartVideoAnalyzer.classifyOrientation(1080, 1920))
        assertEquals(VideoOrientation.LANDSCAPE, SmartVideoAnalyzer.classifyOrientation(1920, 1080))
        assertEquals(VideoOrientation.SQUARE, SmartVideoAnalyzer.classifyOrientation(1080, 1080))

        blackBmp.recycle()
        brightBmp.recycle()
    }

    @Test
    fun `offline ai director plan applies montage and history manager undoes cleanly`() = runBlocking {
        val registry = AiProviderRegistry(context)
        val analyzer = SmartVideoAnalyzer(context, providerRegistry = registry)
        val director = AiDirectorEngine(context, providerRegistry = registry)

        val imageAsset = MediaAsset(
            uriString = "file:///travel_shot.jpg",
            displayName = "Travel Shot",
            mimeType = "image/jpeg",
            mediaType = MediaType.IMAGE,
            durationMs = 4000L,
            width = 1920,
            height = 1080,
            hasAudio = false
        )
        val reports = analyzer.analyzeClips(listOf(imageAsset))
        val config = DirectorConfig(
            prompt = "Create a cinematic YouTube travel montage",
            targetPlatform = TargetPlatform.YOUTUBE,
            targetDurationSec = 15,
            visualStyle = DirectorVisualStyle.CINEMATIC,
            musicPreference = MusicMoodPreference.CINEMATIC_EPIC,
            subtitleLanguage = SubtitleLanguageOption.TURKMEN,
            includeSubtitles = true
        )

        val plan = director.generateMontagePlan(
            config = config,
            assets = listOf(imageAsset),
            reports = reports,
            allowCloudAi = false
        )
        assertEquals(AspectRatioPreset.RATIO_16_9, plan.recommendedAspectRatio)
        assertTrue(plan.suggestions.isNotEmpty())

        val originalTimeline = TimelineState(
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            mainClips = emptyList()
        )
        val builtTimeline = director.applyMontagePlanToTimeline(
            baseTimeline = originalTimeline,
            plan = plan,
            assets = listOf(imageAsset),
            reports = reports,
            config = config
        )

        val history = TimelineHistoryManager(originalTimeline)
        val editedTimeline = history.execute(LambdaEditCommand("AI Director Montage") { builtTimeline })

        // Original state remains untouched while editedTimeline gets full AI montage
        assertEquals(0, originalTimeline.mainClips.size)
        assertEquals(AspectRatioPreset.RATIO_16_9, editedTimeline.aspectRatio)
        assertTrue(editedTimeline.mainClips.isNotEmpty())
        assertTrue(editedTimeline.audioClips.any { it.category == AudioTrackCategory.MUSIC })
        assertTrue(editedTimeline.subtitles.isNotEmpty())

        val undoneTimeline = history.undo()
        assertEquals(originalTimeline, undoneTimeline)
    }

    @Test
    fun `subtitle splitter and word highlighted bitmap render properly for turkmen and top preset`() {
        val longCue = SubtitleCue(
            text = "Sypayy Studio bilen professional wideo montaj etmegi owrenelin dostlar",
            startTimeMs = 0L,
            endTimeMs = 6000L,
            posY = SubtitlePositionPreset.TOP.posY,
            wordHighlightEnabled = true,
            highlightColorHex = 0xFF22D3EE,
            languageTag = SubtitleLanguageOption.TURKMEN.bcp47Tag
        )

        val split = SubtitleSplitter.splitCue(longCue, maxCharsPerCue = 26, maxLinesWrap = 18)
        assertTrue(split.size >= 2)
        assertTrue(split.all { it.endTimeMs > it.startTimeMs })
        assertEquals(SubtitlePositionPreset.TOP.posY, split.first().posY, 0.001f)

        val bmp = OverlayBitmapRenderer.renderSubtitleToBitmap(
            context = context,
            cue = split.first(),
            frameWidth = 1080,
            playheadMs = split.first().startTimeMs + 400L
        )
        assertTrue(bmp.width > 80)
        assertTrue(bmp.height > 40)
        bmp.recycle()
    }

    @Test
    fun `thumbnail engine exports exact 1280x720 png and jpeg images`() = runBlocking {
        val engine = ThumbnailEngine(context)
        val project = ThumbnailProject(
            title = "Sypayy Thumb Test",
            backgroundFilter = FilterPreset.CINEMATIC,
            brightness = 0.08f,
            contrast = 0.15f,
            saturation = 0.12f,
            elements = listOf(
                ThumbnailElement.ShapeElement(normX = 0.5f, normY = 0.2f),
                ThumbnailElement.TextElement(text = "EPIC TRAVEL 4K", normX = 0.5f, normY = 0.45f),
                ThumbnailElement.StickerElement(emoji = "🔥", normX = 0.8f, normY = 0.25f)
            )
        )

        val pngResult = engine.exportThumbnailToFile(project, ThumbnailExportFormat.PNG)
        assertTrue(pngResult.isSuccess)
        val pngFile = pngResult.getOrThrow()
        assertTrue(pngFile.exists())
        val pngBytes = pngFile.readBytes()
        assertEquals(0x89.toByte(), pngBytes[0])
        assertEquals(0x50.toByte(), pngBytes[1])
        val pngBmp = BitmapFactory.decodeFile(pngFile.absolutePath)
        assertEquals(1280, pngBmp.width)
        assertEquals(720, pngBmp.height)
        pngBmp.recycle()

        val jpgResult = engine.exportThumbnailToFile(project, ThumbnailExportFormat.JPEG)
        assertTrue(jpgResult.isSuccess)
        val jpgFile = jpgResult.getOrThrow()
        assertTrue(jpgFile.exists())
        val jpgBytes = jpgFile.readBytes()
        assertEquals(0xFF.toByte(), jpgBytes[0])
        assertEquals(0xD8.toByte(), jpgBytes[1])
        val jpgBmp = BitmapFactory.decodeFile(jpgFile.absolutePath)
        assertEquals(1280, jpgBmp.width)
        assertEquals(720, jpgBmp.height)
        jpgBmp.recycle()
    }

    @Test
    fun `ai music assistant ducks background music when speech exists and syncs sfx`() = runBlocking {
        val assistant = AiMusicAssistant(context)
        val analyzer = SmartVideoAnalyzer(context)
        val timeline = TimelineState(
            mainClips = listOf(
                VideoClip(uriString = "file:///c1.mp4", name = "Clip 1", sourceDurationMs = 4000L, trimEndMs = 4000L, timelineStartMs = 0L),
                VideoClip(uriString = "file:///c2.mp4", name = "Clip 2", sourceDurationMs = 4000L, trimEndMs = 4000L, timelineStartMs = 4000L)
            )
        )
        val reports = analyzer.analyzeClips(
            listOf(
                MediaAsset(uriString = "file:///c1.mp4", displayName = "c1", mimeType = "video/mp4", mediaType = MediaType.VIDEO, durationMs = 4000L, hasAudio = true)
            )
        )
        val rec = assistant.recommendAudioPlan(timeline, reports, MusicMoodPreference.UPBEAT_CHILL)
        assertNotNull(rec)
        assertTrue(rec!!.suggestedBgmVolume <= 0.40f)
        assertTrue(rec.sfxTimestampsMs.isNotEmpty())

        val updated = assistant.materializeRecommendation(timeline, rec, includeSfx = true)
        assertTrue(updated.audioClips.any { it.category == AudioTrackCategory.MUSIC && it.fadeInMs >= 500L })
        assertTrue(updated.audioClips.any { it.category == AudioTrackCategory.SFX })
    }

    @Test
    fun `editor command validator rejects unsafe commands and applies validated batch`() {
        val timeline = TimelineState(
            mainClips = listOf(
                VideoClip(uriString = "file:///a.mp4", name = "A", sourceDurationMs = 5000L, trimEndMs = 5000L)
            )
        )
        val commands = listOf(
            EditorCommand(type = EditorCommandType.SET_BRIGHTNESS, summary = "Unsafe overbright", floatValue = 2.5f),
            EditorCommand(type = EditorCommandType.APPLY_FILTER, summary = "Bad filter", stringValue = "NON_EXISTENT"),
            EditorCommand(type = EditorCommandType.SPLIT_CLIP_AT_MS, summary = "Bad split", startMs = 99999L),
            EditorCommand(type = EditorCommandType.SET_BRIGHTNESS, summary = "Safe brighten", floatValue = 0.25f),
            EditorCommand(type = EditorCommandType.SET_ASPECT_RATIO, summary = "Make vertical", stringValue = AspectRatioPreset.RATIO_9_16.label),
            EditorCommand(type = EditorCommandType.ADD_TEXT_OVERLAY, summary = "Add intro title", stringValue = "HELLO SYPAYY")
        )

        val validation = EditorCommandValidator.validate(commands, timeline)
        assertEquals(3, validation.validCommands.size)
        assertEquals(3, validation.rejectedReasons.size)

        val applied = EditorCommandValidator.applyValidatedCommands(timeline, validation.validCommands)
        assertEquals(AspectRatioPreset.RATIO_9_16, applied.aspectRatio)
        assertEquals(0.25f, applied.mainClips.first().adjustments.brightness, 0.001f)
        assertEquals("HELLO SYPAYY", applied.textOverlays.first().text)
    }

    @Test
    fun `provider diagnostics track offline states and image generator never produces fake bitmap`() = runBlocking {
        val registry = AiProviderRegistry(context)
        registry.refreshDiagnostics(
            cloudAiEnabled = true,
            preferOffline = true,
            speechAvailable = false,
            speechOnDevice = false,
            ttsReady = true,
            ttsVoiceCount = 4
        )
        val health = registry.healthList.value
        val geminiText = health.first { it.type == AiProviderType.GEMINI_TEXT }
        val localAnalyzer = health.first { it.type == AiProviderType.LOCAL_MEDIA_ANALYZER }
        val tts = health.first { it.type == AiProviderType.ANDROID_TTS }

        assertEquals(ProviderStatus.OFFLINE, geminiText.status)
        assertEquals(ProviderStatus.CONNECTED, localAnalyzer.status)
        assertEquals(ProviderStatus.CONNECTED, tts.status)

        val imageProvider = FirebaseGeminiImageProvider()
        val emptyPromptRes = imageProvider.generateImage16x9("   ")
        assertTrue(emptyPromptRes.isFailure)
    }

    @Test
    fun `room v3 persists scripts storyboards thumbnails and custom export profiles`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, SypayyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = ProjectRepository(
            projectDao = db.projectDao(),
            exportedVideoDao = db.exportedVideoDao(),
            snapshotDao = db.projectSnapshotDao(),
            directorDao = db.directorStudioDao()
        )

        val script = GeneratedScript(
            category = ScriptCategory.TRAVEL,
            language = SubtitleLanguageOption.TURKMEN,
            videoTitle = "Awaza Sayahat",
            fullScript = "Scene 1",
            scenes = listOf(ScriptScene(sceneNumber = 1, durationSec = 5, visualDescription = "Beach"))
        )
        repo.saveGeneratedScript(script)
        assertEquals("Awaza Sayahat", repo.savedScriptsFlow!!.first().first().videoTitle)

        repo.saveStoryboard(
            id = "sb_1",
            title = "Travel Board",
            scenes = listOf(StoryboardScene(sceneNumber = 1, visualDescription = "Sunset"))
        )
        assertEquals("Travel Board", repo.savedStoryboardsFlow!!.first().first().title)

        val thumb = ThumbnailProject(title = "Travel Cover", contrast = 0.22f)
        repo.saveThumbnailProject(thumb)
        assertEquals("Travel Cover", repo.savedThumbnailsFlow!!.first().first().title)

        val profile = CustomExportProfile(
            name = "YouTube 4K60",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            config = ExportConfig(resolution = ResolutionPreset.RES_4K, frameRate = 60, customBitrateMbps = 32)
        )
        repo.saveCustomExportProfile(profile)
        assertEquals("YouTube 4K60", repo.customExportProfilesFlow!!.first().first().name)

        db.close()
    }
}
