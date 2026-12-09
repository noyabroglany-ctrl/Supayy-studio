package com.example.sypayy.core

import android.content.Context
import com.example.sypayy.ai.StudioAiAssistant
import com.example.sypayy.audio.VoiceOverRecorder
import com.example.sypayy.data.ProjectBackupManager
import com.example.sypayy.data.ProjectRepository
import com.example.sypayy.database.SettingsRepository
import com.example.sypayy.database.SypayyDatabase
import com.example.sypayy.export.VideoExportEngine
import com.example.sypayy.media.MediaInspector
import com.example.sypayy.media.ThumbnailRepository
import com.example.sypayy.subtitles.AutoSubtitleEngine

class StudioContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: SypayyDatabase = SypayyDatabase.getInstance(appContext)
    val projectRepository: ProjectRepository = ProjectRepository(
        projectDao = database.projectDao(),
        exportedVideoDao = database.exportedVideoDao(),
        presetDao = database.studioPresetDao(),
        snapshotDao = database.projectSnapshotDao()
    )
    val backupManager: ProjectBackupManager = ProjectBackupManager(appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val mediaInspector: MediaInspector = MediaInspector(appContext)
    val thumbnailRepository: ThumbnailRepository = ThumbnailRepository(appContext)
    val exportEngine: VideoExportEngine = VideoExportEngine(appContext)
    val voiceOverRecorder: VoiceOverRecorder = VoiceOverRecorder(appContext)
    val autoSubtitleEngine: AutoSubtitleEngine = AutoSubtitleEngine(appContext)
    val aiAssistant: StudioAiAssistant = StudioAiAssistant()
}
