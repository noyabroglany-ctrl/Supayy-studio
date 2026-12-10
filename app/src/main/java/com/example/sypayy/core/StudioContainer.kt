package com.example.sypayy.core

import android.content.Context
import com.example.sypayy.ai.AiProviderRegistry
import com.example.sypayy.ai.FirebaseGeminiImageProvider
import com.example.sypayy.ai.FirebaseGeminiTextProvider
import com.example.sypayy.ai.FirebaseGeminiVisionAnalysisProvider
import com.example.sypayy.ai.StudioAiAssistant
import com.example.sypayy.audio.VoiceOverRecorder
import com.example.sypayy.data.ProjectBackupManager
import com.example.sypayy.data.ProjectRepository
import com.example.sypayy.database.SettingsRepository
import com.example.sypayy.database.SypayyDatabase
import com.example.sypayy.director.AiDirectorEngine
import com.example.sypayy.director.AiMusicAssistant
import com.example.sypayy.director.SmartVideoAnalyzer
import com.example.sypayy.director.VoiceNarrationEngine
import com.example.sypayy.export.VideoExportEngine
import com.example.sypayy.media.MediaInspector
import com.example.sypayy.media.ThumbnailRepository
import com.example.sypayy.subtitles.AutoSubtitleEngine
import com.example.sypayy.thumbnail.ThumbnailEngine

class StudioContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: SypayyDatabase = SypayyDatabase.getInstance(appContext)
    val projectRepository: ProjectRepository = ProjectRepository(
        projectDao = database.projectDao(),
        exportedVideoDao = database.exportedVideoDao(),
        presetDao = database.studioPresetDao(),
        snapshotDao = database.projectSnapshotDao(),
        directorDao = database.directorStudioDao()
    )
    val backupManager: ProjectBackupManager = ProjectBackupManager(appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val mediaInspector: MediaInspector = MediaInspector(appContext)
    val thumbnailRepository: ThumbnailRepository = ThumbnailRepository(appContext)
    val exportEngine: VideoExportEngine = VideoExportEngine(appContext)
    val voiceOverRecorder: VoiceOverRecorder = VoiceOverRecorder(appContext)
    val autoSubtitleEngine: AutoSubtitleEngine = AutoSubtitleEngine(appContext)
    val aiAssistant: StudioAiAssistant = StudioAiAssistant()

    // Phase 8 AI Director & Studio Engines
    val aiProviderRegistry: AiProviderRegistry = AiProviderRegistry(appContext)
    private val geminiTextProvider: FirebaseGeminiTextProvider = FirebaseGeminiTextProvider()
    private val geminiImageProvider: FirebaseGeminiImageProvider = FirebaseGeminiImageProvider()
    private val geminiVisionProvider: FirebaseGeminiVisionAnalysisProvider = FirebaseGeminiVisionAnalysisProvider()

    val smartVideoAnalyzer: SmartVideoAnalyzer = SmartVideoAnalyzer(
        context = appContext,
        visionProvider = geminiVisionProvider,
        providerRegistry = aiProviderRegistry
    )
    val aiMusicAssistant: AiMusicAssistant = AiMusicAssistant(appContext)
    val voiceNarrationEngine: VoiceNarrationEngine = VoiceNarrationEngine(appContext, mediaInspector)
    val aiDirectorEngine: AiDirectorEngine = AiDirectorEngine(
        context = appContext,
        textProvider = geminiTextProvider,
        imageProvider = geminiImageProvider,
        musicAssistant = aiMusicAssistant,
        providerRegistry = aiProviderRegistry
    )
    val thumbnailEngine: ThumbnailEngine = ThumbnailEngine(appContext)
}

