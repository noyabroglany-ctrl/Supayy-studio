package com.example.sypayy.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sypayy.ai.AiUiState
import com.example.sypayy.ai.ProviderHealth
import com.example.sypayy.audio.AudioWaveformExtractor
import com.example.sypayy.audio.BuiltInAudioTrack
import com.example.sypayy.audio.StudioAudioLibrary
import com.example.sypayy.core.StudioContainer
import com.example.sypayy.data.ProjectSnapshotSummary
import com.example.sypayy.data.ProjectSummary
import com.example.sypayy.data.StudioTemplate
import com.example.sypayy.database.StudioPreferences
import com.example.sypayy.director.EditorCommandValidator
import com.example.sypayy.director.TtsEngineState
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.AudioClip
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.ChromaKeyConfig
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.CropRect
import com.example.sypayy.domain.CustomColorPreset
import com.example.sypayy.domain.CustomExportProfile
import com.example.sypayy.domain.CustomTextPreset
import com.example.sypayy.domain.DirectorChatMessage
import com.example.sypayy.domain.EditorCommandType
import com.example.sypayy.domain.EffectSpec
import com.example.sypayy.domain.ExportConfig
import com.example.sypayy.domain.ExportedVideoRecord
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.KeyframeInterpolation
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.KeyframeTrack
import com.example.sypayy.domain.MaskSpec
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MissingMediaItem
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.MotionTrackPoint
import com.example.sypayy.domain.MusicMoodPreference
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.domain.SocialExportPreset
import com.example.sypayy.domain.SpeedCurvePoint
import com.example.sypayy.domain.SpeedCurvePreset
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.SubtitlePositionPreset
import com.example.sypayy.domain.SubtitleStylePreset
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TransitionSpec
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.domain.VideoProject
import com.example.sypayy.domain.VisualEffectType
import com.example.sypayy.export.ExportEvent
import com.example.sypayy.gl.CubeLutParser
import com.example.sypayy.keyframe.KeyframeEvaluator
import com.example.sypayy.keyframe.MotionTrackerEngine
import com.example.sypayy.preview.PreviewController
import com.example.sypayy.speed.SpeedCurveEngine
import com.example.sypayy.subtitles.SpeechRecognitionStatus
import com.example.sypayy.text.SrtParser
import com.example.sypayy.text.SubtitleSplitter
import com.example.sypayy.timeline.LambdaEditCommand
import com.example.sypayy.timeline.TimelineEngine
import com.example.sypayy.timeline.TimelineHistoryManager
import com.example.sypayy.utils.StorageUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class HomeTab(val label: String) {
    RECENT("Recent"),
    DRAFTS("Drafts"),
    TEMPLATES("Templates"),
    MY_VIDEOS("My Videos")
}

class HomeViewModel(private val container: StudioContainer) : ViewModel() {
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTab = MutableStateFlow(HomeTab.RECENT)
    val selectedTab: StateFlow<HomeTab> = _selectedTab.asStateFlow()

    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    val projects: StateFlow<List<ProjectSummary>> = combine(
        container.projectRepository.allProjectsFlow,
        _searchQuery,
        _selectedTab
    ) { all, query, tab ->
        val filteredByQuery = if (query.isBlank()) all else {
            all.filter { it.name.contains(query, ignoreCase = true) }
        }
        when (tab) {
            HomeTab.DRAFTS -> filteredByQuery.filter { it.isDraft }
            else -> filteredByQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportedVideos: StateFlow<List<ExportedVideoRecord>> = combine(
        container.projectRepository.allExportsFlow,
        _searchQuery
    ) { all, query ->
        if (query.isBlank()) all else all.filter { it.title.contains(query, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customTemplates: StateFlow<List<StudioTemplate>> =
        (container.projectRepository.customTemplatesFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setTab(tab: HomeTab) {
        _selectedTab.value = tab
    }

    fun createNewProject(
        name: String,
        aspectRatio: AspectRatioPreset,
        fps: Int,
        template: StudioTemplate? = null,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val created = container.projectRepository.createProject(name, aspectRatio, fps, template)
            container.settingsRepository.setLastOpenedProjectId(created.id)
            onCreated(created.id)
        }
    }

    fun deleteCustomTemplate(id: String) {
        viewModelScope.launch { container.projectRepository.deleteCustomTemplate(id) }
    }

    fun importBackupFromUri(uri: Uri, onRestored: (String) -> Unit) {
        viewModelScope.launch {
            val restored = container.backupManager.importBackupFromUri(uri)
            if (restored != null) {
                container.projectRepository.saveProject(restored)
                onRestored(restored.id)
            }
        }
    }

    fun renameProject(id: String, newName: String) {
        viewModelScope.launch { container.projectRepository.renameProject(id, newName) }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch { container.projectRepository.duplicateProject(id) }
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { container.projectRepository.deleteProject(id) }
    }

    fun deleteExport(id: String, filePath: String) {
        viewModelScope.launch {
            runCatching { File(filePath).delete() }
            container.projectRepository.deleteExport(id)
        }
    }
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val percent: Int, val stage: String) : ExportUiState
    data class Completed(
        val filePath: String,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val warnings: List<String>
    ) : ExportUiState
    data class Failed(val message: String) : ExportUiState
}

enum class MediaSortOrder(val label: String) {
    NEWEST("Newest"),
    NAME("Name"),
    DURATION("Duration"),
    SIZE("Size")
}

class EditorViewModel(private val container: StudioContainer) : ViewModel() {

    val previewController = PreviewController(container.appContext, viewModelScope)
    private val historyManager = TimelineHistoryManager()

    private val _project = MutableStateFlow<VideoProject?>(null)
    val project: StateFlow<VideoProject?> = _project.asStateFlow()

    private val _timeline = MutableStateFlow(TimelineState())
    val timeline: StateFlow<TimelineState> = _timeline.asStateFlow()

    private val _selectedClipIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedClipIds: StateFlow<Set<String>> = _selectedClipIds.asStateFlow()

    private val _selectedAudioId = MutableStateFlow<String?>(null)
    val selectedAudioId: StateFlow<String?> = _selectedAudioId.asStateFlow()

    private val _selectedTextId = MutableStateFlow<String?>(null)
    val selectedTextId: StateFlow<String?> = _selectedTextId.asStateFlow()

    private val _selectedOverlayId = MutableStateFlow<String?>(null)
    val selectedOverlayId: StateFlow<String?> = _selectedOverlayId.asStateFlow()

    private val _selectedStickerId = MutableStateFlow<String?>(null)
    val selectedStickerId: StateFlow<String?> = _selectedStickerId.asStateFlow()

    private val _clipboardClip = MutableStateFlow<VideoClip?>(null)
    val clipboardClip: StateFlow<VideoClip?> = _clipboardClip.asStateFlow()

    private val _copiedKeyframeTrack = MutableStateFlow<KeyframeTrack?>(null)
    val copiedKeyframeTrack: StateFlow<KeyframeTrack?> = _copiedKeyframeTrack.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _zoomScale = MutableStateFlow(1.0f)
    val zoomScale: StateFlow<Float> = _zoomScale.asStateFlow()

    private val _importedAssets = MutableStateFlow<List<MediaAsset>>(emptyList())
    val importedAssets: StateFlow<List<MediaAsset>> = _importedAssets.asStateFlow()

    private val _isInspectingMedia = MutableStateFlow(false)
    val isInspectingMedia: StateFlow<Boolean> = _isInspectingMedia.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isRecordingVoiceover = MutableStateFlow(false)
    val isRecordingVoiceover: StateFlow<Boolean> = _isRecordingVoiceover.asStateFlow()

    private val _isTrackingMotion = MutableStateFlow(false)
    val isTrackingMotion: StateFlow<Boolean> = _isTrackingMotion.asStateFlow()

    private val _isDictatingSubtitles = MutableStateFlow(false)
    val isDictatingSubtitles: StateFlow<Boolean> = _isDictatingSubtitles.asStateFlow()

    private val _partialSubtitleText = MutableStateFlow("")
    val partialSubtitleText: StateFlow<String> = _partialSubtitleText.asStateFlow()

    private val _speechStatus = MutableStateFlow(container.autoSubtitleEngine.checkSpeechCapability())
    val speechStatus: StateFlow<SpeechRecognitionStatus> = _speechStatus.asStateFlow()

    private val _missingMediaItems = MutableStateFlow<List<MissingMediaItem>>(emptyList())
    val missingMediaItems: StateFlow<List<MissingMediaItem>> = _missingMediaItems.asStateFlow()

    private val _projectSnapshots = MutableStateFlow<List<ProjectSnapshotSummary>>(emptyList())
    val projectSnapshots: StateFlow<List<ProjectSnapshotSummary>> = _projectSnapshots.asStateFlow()

    val customTextPresets: StateFlow<List<CustomTextPreset>> =
        (container.projectRepository.customTextPresetsFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customColorPresets: StateFlow<List<CustomColorPreset>> =
        (container.projectRepository.customColorPresetsFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _exportConfig = MutableStateFlow(ExportConfig())
    val exportConfig: StateFlow<ExportConfig> = _exportConfig.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    val customExportProfiles: StateFlow<List<CustomExportProfile>> =
        (container.projectRepository.customExportProfilesFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatMessages = MutableStateFlow<List<DirectorChatMessage>>(
        listOf(
            DirectorChatMessage(
                isUser = false,
                text = "Ask me to adjust brightness, apply filters, switch to 9:16 vertical, add music, add intro titles, or prepare subtitles. Commands are validated and previewed before applying."
            )
        )
    )
    val chatMessages: StateFlow<List<DirectorChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatBusy = MutableStateFlow(false)
    val isChatBusy: StateFlow<Boolean> = _isChatBusy.asStateFlow()

    val ttsState: StateFlow<TtsEngineState> = container.voiceNarrationEngine.state
    val providerHealth: StateFlow<List<ProviderHealth>> = container.aiProviderRegistry.healthList

    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    private var exportJob: Job? = null
    private var autosaveJob: Job? = null
    private var snapshotCollectJob: Job? = null
    private var editsSinceSnapshot = 0

    fun loadProject(projectId: String) {
        if (_project.value?.id == projectId) return
        viewModelScope.launch {
            val loaded = container.projectRepository.loadProject(projectId)
                ?: container.projectRepository.createProject("Sypayy Edit")
            _project.value = loaded
            historyManager.reset(loaded.timeline)
            _timeline.value = loaded.timeline
            _selectedClipIds.value = loaded.timeline.mainClips.firstOrNull()?.let { setOf(it.id) } ?: emptySet()
            refreshUndoFlags()
            container.settingsRepository.setLastOpenedProjectId(loaded.id)
            previewController.syncTimeline(loaded.timeline, preferences.value.proxyPreviewForLowRam)
            scanMissingMedia()
            snapshotCollectJob?.cancel()
            snapshotCollectJob = launch {
                container.projectRepository.observeProjectSnapshots(loaded.id)?.collect { snaps ->
                    _projectSnapshots.value = snaps
                }
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setZoomScale(scale: Float) {
        _zoomScale.value = scale.coerceIn(0.4f, 3.0f)
    }

    private fun commitEdit(description: String, reducer: (TimelineState) -> TimelineState) {
        val next = historyManager.execute(LambdaEditCommand(description, reducer))
        applyNewTimeline(next)
    }

    fun undo() {
        val prev = historyManager.undo()
        applyNewTimeline(prev)
    }

    fun redo() {
        val next = historyManager.redo()
        applyNewTimeline(next)
    }

    private fun applyNewTimeline(next: TimelineState) {
        _timeline.value = next
        refreshUndoFlags()
        previewController.syncTimeline(next, preferences.value.proxyPreviewForLowRam)
        scheduleAutosave()
    }

    private fun refreshUndoFlags() {
        _canUndo.value = historyManager.canUndo
        _canRedo.value = historyManager.canRedo
    }

    private fun scheduleAutosave() {
        if (!preferences.value.autosaveEnabled) return
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(800L)
            persistNow()
        }
    }

    fun persistNow() {
        val currentProject = _project.value ?: return
        viewModelScope.launch {
            val firstClip = _timeline.value.mainClips.firstOrNull()
            val thumb = if (firstClip != null && currentProject.thumbnailPath == null) {
                container.thumbnailRepository.saveProjectThumbnail(
                    currentProject.id,
                    firstClip.uriString,
                    firstClip.isImage
                )
            } else {
                currentProject.thumbnailPath
            }
            val updated = currentProject.copy(
                timeline = _timeline.value,
                thumbnailPath = thumb,
                updatedAtMs = System.currentTimeMillis()
            )
            _project.value = updated
            container.projectRepository.saveProject(updated)
            editsSinceSnapshot++
            if (editsSinceSnapshot >= 6) {
                editsSinceSnapshot = 0
                container.projectRepository.saveRecoverySnapshot(updated, "Auto Recovery")
            }
        }
    }

    // --- Media Import ---
    fun inspectAndStageUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isInspectingMedia.value = true
            val newlyInspected = uris.mapNotNull { uri ->
                container.mediaInspector.inspectUri(uri)
            }
            _importedAssets.value = (_importedAssets.value + newlyInspected)
                .distinctBy { it.uriString }
            _isInspectingMedia.value = false
            if (newlyInspected.isEmpty()) {
                _statusBanner.value = "Selected files could not be read or are unsupported."
            }
        }
    }

    fun importAssetsToTimeline(assets: List<MediaAsset>, asOverlay: Boolean = false) {
        if (assets.isEmpty()) return
        val playhead = previewController.playheadMs.value
        commitEdit("Import ${assets.size} media item(s)") { state ->
            var next = state
            assets.forEach { asset ->
                next = TimelineEngine.addAssetToTimeline(next, asset, atMs = playhead, asOverlay = asOverlay)
            }
            next
        }
        val firstNewMain = _timeline.value.mainClips.lastOrNull()
        if (firstNewMain != null && _selectedClipIds.value.isEmpty()) {
            _selectedClipIds.value = setOf(firstNewMain.id)
        }
        // Extract waveforms asynchronously for imported audio clips
        viewModelScope.launch {
            val updatedAudio = _timeline.value.audioClips.map { clip ->
                if (clip.waveformPeaks.isEmpty()) {
                    val peaks = AudioWaveformExtractor.extractPeaks(container.appContext, clip.uriString)
                    clip.copy(waveformPeaks = peaks)
                } else clip
            }
            if (updatedAudio != _timeline.value.audioClips) {
                _timeline.value = _timeline.value.copy(audioClips = updatedAudio)
            }
        }
    }

    // --- Selection & Clipboard ---
    fun selectClip(clipId: String, multiSelect: Boolean = false) {
        _selectedClipIds.value = if (multiSelect) {
            val current = _selectedClipIds.value
            if (clipId in current) current - clipId else current + clipId
        } else {
            setOf(clipId)
        }
        _selectedAudioId.value = null
        _selectedTextId.value = null
        _selectedOverlayId.value = null
    }

    fun selectAudioClip(id: String?) {
        _selectedAudioId.value = id
    }

    fun selectTextOverlay(id: String?) {
        _selectedTextId.value = id
    }

    fun selectOverlayClip(id: String?) {
        _selectedOverlayId.value = id
    }

    fun copySelectedClip() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        _clipboardClip.value = _timeline.value.mainClips.firstOrNull { it.id == id }
        _statusBanner.value = "Clip copied to studio clipboard"
    }

    fun pasteCopiedClip() {
        val clip = _clipboardClip.value ?: return
        commitEdit("Paste clip") { state ->
            val pasted = clip.copy(id = UUID.randomUUID().toString())
            state.copy(mainClips = TimelineEngine.reflowMainTrack(state.mainClips + pasted))
        }
    }

    // --- Basic & Advanced Clip Edits ---
    fun deleteSelectedClips() {
        val ids = _selectedClipIds.value
        if (ids.isEmpty()) return
        commitEdit("Delete clip(s)") { state -> TimelineEngine.removeMainClip(state, ids) }
        _selectedClipIds.value = _timeline.value.mainClips.firstOrNull()?.let { setOf(it.id) } ?: emptySet()
    }

    fun splitAtPlayhead() {
        val playhead = previewController.playheadMs.value
        commitEdit("Split clip at playhead") { state ->
            TimelineEngine.splitMainClipAtPlayhead(state, playhead)
        }
    }

    fun duplicateSelectedClip() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Duplicate clip") { state -> TimelineEngine.duplicateMainClip(state, id) }
    }

    fun moveSelectedClip(deltaIndex: Int) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        val idx = _timeline.value.mainClips.indexOfFirst { it.id == id }
        if (idx == -1) return
        val target = (idx + deltaIndex).coerceIn(0, _timeline.value.mainClips.lastIndex)
        if (target == idx) return
        commitEdit("Reorder clip") { state -> TimelineEngine.reorderMainClip(state, id, target) }
    }

    fun trimSelectedClip(newTrimStartMs: Long, newTrimEndMs: Long) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Trim clip") { state ->
            TimelineEngine.trimMainClip(state, id, newTrimStartMs, newTrimEndMs)
        }
    }

    fun insertFreezeFrame() {
        val playhead = previewController.playheadMs.value
        commitEdit("Insert freeze frame") { state ->
            TimelineEngine.insertFreezeFrameAtPlayhead(state, playhead)
        }
    }

    fun mergeSelectedWithNext() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        val clips = _timeline.value.mainClips
        val idx = clips.indexOfFirst { it.id == id }
        if (idx == -1 || idx >= clips.lastIndex) {
            _statusBanner.value = "Select a clip followed by another clip from the same source to merge."
            return
        }
        val first = clips[idx]
        val second = clips[idx + 1]
        if (first.uriString != second.uriString) {
            _statusBanner.value = "Clips are seamlessly joined sequentially on the main track."
            return
        }
        commitEdit("Merge adjacent clips") { state ->
            val merged = first.copy(trimEndMs = maxOf(first.trimEndMs, second.trimEndMs))
            val list = state.mainClips.toMutableList().apply {
                removeAt(idx + 1)
                set(idx, merged)
            }
            state.copy(mainClips = TimelineEngine.reflowMainTrack(list))
        }
    }

    fun setClipSpeed(speed: Float) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Speed ${speed}x") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(speed = speed.coerceIn(0.25f, 4.0f)) }
        }
    }

    fun rotateSelectedClip90() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Rotate 90°") { state ->
            TimelineEngine.updateMainClip(state, id) {
                it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360)
            }
        }
    }

    fun toggleFlipHorizontal() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Flip horizontal") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(flipHorizontal = !it.flipHorizontal) }
        }
    }

    fun toggleFlipVertical() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Flip vertical") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(flipVertical = !it.flipVertical) }
        }
    }

    fun toggleReverseClip() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Toggle reverse") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(isReversed = !it.isReversed) }
        }
    }

    fun setClipCrop(crop: CropRect) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Crop clip") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(crop = crop) }
        }
    }

    fun setClipScale(scale: Float) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Resize clip") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(scale = scale.coerceIn(0.5f, 2.5f)) }
        }
    }

    fun setAspectRatio(preset: AspectRatioPreset, customW: Int = 9, customH: Int = 16) {
        commitEdit("Aspect ratio ${preset.label}") { state ->
            state.copy(
                aspectRatio = preset,
                customAspectWidth = customW.coerceIn(1, 32),
                customAspectHeight = customH.coerceIn(1, 32)
            )
        }
    }

    // --- Filters, Adjustments & Effects ---
    fun setFilterPreset(preset: FilterPreset) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Filter ${preset.label}") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(filter = preset) }
        }
    }

    fun setColorAdjustments(adjustments: ColorAdjustments) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Adjust color") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(adjustments = adjustments) }
        }
    }

    fun toggleVisualEffect(type: VisualEffectType, intensity: Float = 0.55f) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Effect ${type.label}") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                val existing = clip.effects.firstOrNull { it.type == type }
                val nextEffects = if (existing != null) {
                    clip.effects.filterNot { it.type == type }
                } else {
                    clip.effects + EffectSpec(type = type, intensity = intensity)
                }
                clip.copy(effects = nextEffects)
            }
        }
    }

    fun updateEffectIntensity(type: VisualEffectType, intensity: Float) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Effect intensity") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                val updated = clip.effects.map {
                    if (it.type == type) it.copy(intensity = intensity.coerceIn(0f, 1f)) else it
                }
                clip.copy(effects = updated)
            }
        }
    }

    // --- Transitions ---
    fun setClipTransition(clipId: String, spec: TransitionSpec) {
        commitEdit("Transition ${spec.type.label}") { state ->
            TimelineEngine.updateMainClip(state, clipId) { it.copy(transitionOut = spec) }
        }
    }

    // --- Overlays & PIP ---
    fun updateOverlay(overlay: OverlayClip) {
        commitEdit("Update overlay") { state ->
            if (overlay.isVideo) {
                state.copy(videoOverlays = state.videoOverlays.map { if (it.id == overlay.id) overlay else it })
            } else {
                state.copy(imageOverlays = state.imageOverlays.map { if (it.id == overlay.id) overlay else it })
            }
        }
    }

    fun removeOverlay(overlayId: String) {
        commitEdit("Remove overlay") { state ->
            state.copy(
                videoOverlays = state.videoOverlays.filterNot { it.id == overlayId },
                imageOverlays = state.imageOverlays.filterNot { it.id == overlayId }
            )
        }
    }

    // --- Text & Subtitles ---
    fun addTextOverlay(item: TextOverlayItem) {
        commitEdit("Add text") { state ->
            state.copy(textOverlays = state.textOverlays + item)
        }
        _selectedTextId.value = item.id
    }

    fun updateTextOverlay(item: TextOverlayItem) {
        commitEdit("Edit text") { state ->
            state.copy(textOverlays = state.textOverlays.map { if (it.id == item.id) item else it })
        }
    }

    fun removeTextOverlay(id: String) {
        commitEdit("Remove text") { state ->
            state.copy(textOverlays = state.textOverlays.filterNot { it.id == id })
        }
        if (_selectedTextId.value == id) _selectedTextId.value = null
    }

    fun addSubtitleCue(cue: SubtitleCue) {
        commitEdit("Add subtitle") { state ->
            state.copy(subtitles = (state.subtitles + cue).sortedBy { it.startTimeMs })
        }
    }

    fun updateSubtitleCue(cue: SubtitleCue) {
        commitEdit("Edit subtitle") { state ->
            state.copy(subtitles = state.subtitles.map { if (it.id == cue.id) cue else it }.sortedBy { it.startTimeMs })
        }
    }

    fun removeSubtitleCue(id: String) {
        commitEdit("Delete subtitle") { state ->
            state.copy(subtitles = state.subtitles.filterNot { it.id == id })
        }
    }

    fun importSrtText(srtContent: String) {
        val cues = SrtParser.parse(srtContent)
        if (cues.isEmpty()) {
            _statusBanner.value = "No valid SRT subtitle cues found."
            return
        }
        commitEdit("Import ${cues.size} SRT cues") { state ->
            state.copy(subtitles = (state.subtitles + cues).sortedBy { it.startTimeMs })
        }
        _statusBanner.value = "Imported ${cues.size} subtitles."
    }

    fun exportSrtToFile(): File? {
        val cues = _timeline.value.subtitles
        if (cues.isEmpty()) return null
        val file = File(
            StorageUtils.getSubtitlesDir(container.appContext),
            "subtitles_${System.currentTimeMillis()}.srt"
        )
        file.writeText(SrtParser.export(cues))
        return file
    }

    // --- Audio Studio ---
    fun addBuiltInAudioTrack(track: BuiltInAudioTrack) {
        val startMs = previewController.playheadMs.value
        viewModelScope.launch {
            val asset = StudioAudioLibrary.ensureTrackFile(container.appContext, track)
            val peaks = AudioWaveformExtractor.extractPeaks(container.appContext, asset.uriString)
            val clip = AudioClip(
                uriString = asset.uriString,
                name = track.title,
                category = track.category,
                sourceDurationMs = asset.durationMs,
                trimStartMs = 0L,
                trimEndMs = asset.durationMs,
                timelineStartMs = startMs,
                waveformPeaks = peaks
            )
            commitEdit("Add ${track.title}") { state ->
                state.copy(audioClips = state.audioClips + clip)
            }
            _selectedAudioId.value = clip.id
        }
    }

    fun extractAudioFromSelectedClip() {
        val clip = _timeline.value.mainClips.firstOrNull { it.id in _selectedClipIds.value } ?: return
        if (clip.isImage || clip.isFreezeFrame) {
            _statusBanner.value = "Images have no audio track to extract."
            return
        }
        viewModelScope.launch {
            val peaks = AudioWaveformExtractor.extractPeaks(container.appContext, clip.uriString)
            val extracted = AudioClip(
                uriString = clip.uriString,
                name = "${clip.name} (Audio)",
                category = AudioTrackCategory.MUSIC,
                sourceDurationMs = clip.sourceDurationMs,
                trimStartMs = clip.trimStartMs,
                trimEndMs = clip.trimEndMs,
                timelineStartMs = clip.timelineStartMs,
                waveformPeaks = peaks
            )
            commitEdit("Extract audio & mute video") { state ->
                val mutedMain = TimelineEngine.updateMainClip(state, clip.id) { it.copy(isMuted = true) }
                mutedMain.copy(audioClips = mutedMain.audioClips + extracted)
            }
        }
    }

    fun toggleMuteSelectedVideoClip() {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Mute/unmute video audio") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(isMuted = !it.isMuted) }
        }
    }

    fun setSelectedVideoClipVolume(vol: Float) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Video volume") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(volume = vol.coerceIn(0f, 2f)) }
        }
    }

    fun updateAudioClip(clip: AudioClip) {
        commitEdit("Edit audio clip") { state ->
            state.copy(audioClips = state.audioClips.map { if (it.id == clip.id) clip else it })
        }
    }

    fun splitAudioClipAtPlayhead(audioId: String) {
        val playhead = previewController.playheadMs.value
        commitEdit("Split audio") { state ->
            TimelineEngine.splitAudioClipAtPlayhead(state, audioId, playhead)
        }
    }

    fun removeAudioClip(audioId: String) {
        commitEdit("Remove audio") { state ->
            state.copy(audioClips = state.audioClips.filterNot { it.id == audioId })
        }
        if (_selectedAudioId.value == audioId) _selectedAudioId.value = null
    }

    fun startVoiceOverRecording() {
        runCatching {
            container.voiceOverRecorder.startRecording()
            _isRecordingVoiceover.value = true
        }.onFailure {
            _statusBanner.value = "Microphone unavailable: ${it.localizedMessage}"
        }
    }

    fun stopVoiceOverRecording() {
        if (!_isRecordingVoiceover.value) return
        _isRecordingVoiceover.value = false
        val startMs = previewController.playheadMs.value
        val recorded = container.voiceOverRecorder.stopRecording()
        if (recorded == null) {
            _statusBanner.value = "Voice-over recording was empty."
            return
        }
        viewModelScope.launch {
            val peaks = AudioWaveformExtractor.extractPeaks(container.appContext, recorded.uriString)
            val clip = AudioClip(
                uriString = recorded.uriString,
                name = "Voice-Over",
                category = AudioTrackCategory.VOICE_OVER,
                sourceDurationMs = recorded.durationMs,
                trimStartMs = 0L,
                trimEndMs = recorded.durationMs,
                timelineStartMs = startMs,
                waveformPeaks = peaks
            )
            commitEdit("Record voice-over") { state ->
                state.copy(audioClips = state.audioClips + clip)
            }
            _selectedAudioId.value = clip.id
        }
    }

    // --- Export ---
    fun updateExportConfig(config: ExportConfig) {
        _exportConfig.value = config
    }

    fun startExport() {
        val proj = _project.value ?: return
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            container.exportEngine.exportTimeline(proj.name, _timeline.value, _exportConfig.value)
                .collect { event ->
                    when (event) {
                        is ExportEvent.Progress -> {
                            _exportState.value = ExportUiState.Exporting(event.percent, event.stage)
                        }
                        is ExportEvent.Completed -> {
                            _exportState.value = ExportUiState.Completed(
                                filePath = event.outputFile.absolutePath,
                                fileSizeBytes = event.fileSizeBytes,
                                durationMs = event.durationMs,
                                warnings = event.warnings
                            )
                            container.projectRepository.recordExport(
                                ExportedVideoRecord(
                                    projectId = proj.id,
                                    title = proj.name,
                                    filePath = event.outputFile.absolutePath,
                                    durationMs = event.durationMs,
                                    fileSizeBytes = event.fileSizeBytes,
                                    resolutionLabel = _exportConfig.value.resolution.label,
                                    frameRate = _exportConfig.value.frameRate
                                )
                            )
                            container.projectRepository.saveProject(proj.copy(isDraft = false))
                        }
                        is ExportEvent.Failed -> {
                            _exportState.value = ExportUiState.Failed(event.message)
                        }
                        ExportEvent.Cancelled -> {
                            _exportState.value = ExportUiState.Idle
                        }
                    }
                }
        }
    }

    fun cancelExport() {
        container.exportEngine.cancelExport()
        exportJob?.cancel()
        _exportState.value = ExportUiState.Idle
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun saveExportedFileToUri(sourcePath: String, destUri: Uri): Boolean {
        return container.exportEngine.copyToUserSelectedUri(File(sourcePath), destUri)
    }

    // --- Optional AI Assistant ---
    fun askAiAssistant(prompt: String) {
        val proj = _project.value ?: return
        if (!preferences.value.aiAssistantEnabled) {
            _aiState.value = AiUiState.Error("AI Assistant is disabled in Settings. Enable it to use Gemini suggestions.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            val res = container.aiAssistant.generateEditingPlan(
                projectName = proj.name,
                timeline = _timeline.value,
                userPrompt = prompt,
                onStreamProgress = { chars ->
                    _aiState.value = AiUiState.Streaming(chars)
                }
            )
            res.onSuccess { plan ->
                _aiState.value = AiUiState.Success(plan)
            }.onFailure { err ->
                _aiState.value = AiUiState.Error(err.localizedMessage ?: "AI request failed.")
            }
        }
    }

    // --- Phase 7: Keyframes, Speed Curves, Chroma Key, Masking, Tracking, Stickers, LUTs, Auto Subtitles, Recovery ---

    fun selectSticker(id: String?) {
        _selectedStickerId.value = id
    }

    fun addOrUpdateClipKeyframe(
        property: KeyframeProperty,
        timeMs: Long,
        value: Float,
        interpolation: KeyframeInterpolation = KeyframeInterpolation.LINEAR
    ) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Keyframe ${property.label}") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                val localMs = (timeMs - clip.timelineStartMs).coerceIn(0L, clip.timelineDurationMs)
                clip.copy(
                    keyframeTracks = KeyframeEvaluator.upsertKeyframe(
                        clip.keyframeTracks,
                        property,
                        localMs,
                        value,
                        interpolation
                    )
                )
            }
        }
    }

    fun deleteClipKeyframe(property: KeyframeProperty, keyframeId: String) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Delete keyframe") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                clip.copy(keyframeTracks = KeyframeEvaluator.deleteKeyframe(clip.keyframeTracks, property, keyframeId))
            }
        }
    }

    fun moveClipKeyframe(property: KeyframeProperty, keyframeId: String, newLocalMs: Long) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Move keyframe") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                clip.copy(
                    keyframeTracks = KeyframeEvaluator.moveKeyframe(
                        clip.keyframeTracks,
                        property,
                        keyframeId,
                        newLocalMs.coerceIn(0L, clip.timelineDurationMs)
                    )
                )
            }
        }
    }

    fun updateClipKeyframeInterpolation(
        property: KeyframeProperty,
        keyframeId: String,
        interpolation: KeyframeInterpolation
    ) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Keyframe ease ${interpolation.label}") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                clip.copy(
                    keyframeTracks = KeyframeEvaluator.updateKeyframeInterpolation(
                        clip.keyframeTracks,
                        property,
                        keyframeId,
                        interpolation
                    )
                )
            }
        }
    }

    fun copyClipKeyframeTrack(track: KeyframeTrack) {
        _copiedKeyframeTrack.value = track
        _statusBanner.value = "Copied ${track.keyframes.size} ${track.property.label} keyframe(s)"
    }

    fun pasteKeyframeTrackToSelectedClip() {
        val track = _copiedKeyframeTrack.value ?: return
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Paste keyframes") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                clip.copy(keyframeTracks = KeyframeEvaluator.pasteKeyframeTrack(clip.keyframeTracks, track))
            }
        }
    }

    fun setClipSpeedPreset(preset: SpeedCurvePreset) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        val points = SpeedCurveEngine.presetPoints(preset)
        commitEdit("Speed Curve ${preset.label}") { state ->
            TimelineEngine.updateMainClip(state, id) {
                it.copy(speedPreset = preset, speedCurve = points)
            }
        }
    }

    fun upsertSpeedCurvePoint(normalizedTime: Float, speed: Float) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Edit speed curve") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                val nextPoints = SpeedCurveEngine.moveOrAddPoint(clip.speedCurve, normalizedTime, speed)
                clip.copy(speedPreset = SpeedCurvePreset.CUSTOM, speedCurve = nextPoints)
            }
        }
    }

    fun removeSpeedCurvePoint(pointId: String) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Remove speed point") { state ->
            TimelineEngine.updateMainClip(state, id) { clip ->
                clip.copy(speedCurve = SpeedCurveEngine.removePoint(clip.speedCurve, pointId))
            }
        }
    }

    fun updateClipChromaKey(config: ChromaKeyConfig) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Chroma Key") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(chromaKey = config) }
        }
    }

    fun updateOverlayChromaKey(overlayId: String, config: ChromaKeyConfig) {
        commitEdit("Overlay Chroma Key") { state ->
            state.copy(
                videoOverlays = state.videoOverlays.map {
                    if (it.id == overlayId) it.copy(
                        chromaKey = config,
                        chromaKeyEnabled = config.enabled,
                        chromaKeyColorHex = config.keyColorHex,
                        chromaKeyThreshold = config.similarity
                    ) else it
                },
                imageOverlays = state.imageOverlays.map {
                    if (it.id == overlayId) it.copy(
                        chromaKey = config,
                        chromaKeyEnabled = config.enabled,
                        chromaKeyColorHex = config.keyColorHex,
                        chromaKeyThreshold = config.similarity
                    ) else it
                }
            )
        }
    }

    fun updateClipMask(mask: MaskSpec) {
        val id = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Mask ${mask.shape.label}") { state ->
            TimelineEngine.updateMainClip(state, id) { it.copy(mask = mask) }
        }
    }

    fun updateOverlayMask(overlayId: String, mask: MaskSpec) {
        commitEdit("Overlay Mask ${mask.shape.label}") { state ->
            state.copy(
                videoOverlays = state.videoOverlays.map { if (it.id == overlayId) it.copy(mask = mask) else it },
                imageOverlays = state.imageOverlays.map { if (it.id == overlayId) it.copy(mask = mask) else it }
            )
        }
    }

    fun runAutoMotionTrack(
        clipId: String,
        seedNormX: Float,
        seedNormY: Float,
        targetLabel: String = "Tracked Object"
    ) {
        val clip = _timeline.value.mainClips.firstOrNull { it.id == clipId } ?: return
        viewModelScope.launch {
            _isTrackingMotion.value = true
            val tracked = MotionTrackerEngine.trackObjectAcrossFrames(
                context = container.appContext,
                uriString = clip.uriString,
                isImage = clip.isImage || clip.isFreezeFrame,
                clipId = clip.id,
                clipTimelineStartMs = clip.timelineStartMs,
                sourceTrimStartMs = clip.trimStartMs,
                sourceTrimEndMs = clip.trimEndMs,
                seedNormX = seedNormX,
                seedNormY = seedNormY
            ).copy(targetLabel = targetLabel.ifBlank { "Tracked Object" })
            commitEdit("Track $targetLabel") { state ->
                TimelineEngine.upsertMotionTrack(state, tracked)
            }
            _isTrackingMotion.value = false
            _statusBanner.value = "Tracked ${tracked.points.size} frame point(s) for $targetLabel."
        }
    }

    fun addManualMotionTrackPoint(trackId: String?, clipId: String, timeMs: Long, normX: Float, normY: Float) {
        val existing = trackId?.let { id -> _timeline.value.motionTracks.firstOrNull { it.id == id } }
        val newPt = MotionTrackPoint(
            timeMs = timeMs,
            normX = normX.coerceIn(0.05f, 0.95f),
            normY = normY.coerceIn(0.05f, 0.95f)
        )
        val nextTrack = if (existing == null) {
            MotionTrackPath(clipId = clipId, points = listOf(newPt))
        } else {
            val pts = (existing.points.filterNot { kotlin.math.abs(it.timeMs - timeMs) <= 80L } + newPt)
                .sortedBy { it.timeMs }
            existing.copy(points = pts)
        }
        commitEdit("Add tracking point") { state ->
            TimelineEngine.upsertMotionTrack(state, nextTrack)
        }
    }

    fun removeMotionTrack(trackId: String) {
        commitEdit("Remove motion track") { state ->
            TimelineEngine.removeMotionTrack(state, trackId)
        }
    }

    fun attachTrackToText(textId: String, trackId: String?) {
        commitEdit("Attach track to text") { state ->
            state.copy(textOverlays = state.textOverlays.map {
                if (it.id == textId) it.copy(attachedMotionTrackId = trackId) else it
            })
        }
    }

    fun attachTrackToSticker(stickerId: String, trackId: String?) {
        commitEdit("Attach track to sticker") { state ->
            state.copy(stickers = state.stickers.map {
                if (it.id == stickerId) it.copy(attachedMotionTrackId = trackId) else it
            })
        }
    }

    fun attachTrackToOverlay(overlayId: String, trackId: String?) {
        commitEdit("Attach track to overlay") { state ->
            state.copy(
                videoOverlays = state.videoOverlays.map { if (it.id == overlayId) it.copy(attachedMotionTrackId = trackId) else it },
                imageOverlays = state.imageOverlays.map { if (it.id == overlayId) it.copy(attachedMotionTrackId = trackId) else it }
            )
        }
    }

    fun addSticker(item: StickerOverlayItem) {
        commitEdit("Add sticker ${item.label}") { state ->
            TimelineEngine.addSticker(state, item)
        }
        _selectedStickerId.value = item.id
    }

    fun updateSticker(item: StickerOverlayItem) {
        commitEdit("Edit sticker") { state ->
            TimelineEngine.updateSticker(state, item)
        }
    }

    fun removeSticker(id: String) {
        commitEdit("Remove sticker") { state ->
            TimelineEngine.removeSticker(state, id)
        }
        if (_selectedStickerId.value == id) _selectedStickerId.value = null
    }

    fun saveCustomTextPreset(name: String, item: TextOverlayItem) {
        viewModelScope.launch {
            container.projectRepository.saveCustomTextPreset(name, item)
            _statusBanner.value = "Saved text preset \"$name\"."
        }
    }

    fun deleteCustomTextPreset(id: String) {
        viewModelScope.launch { container.projectRepository.deleteCustomTextPreset(id) }
    }

    fun importCubeLutUri(uri: Uri, displayName: String) {
        val clipId = _selectedClipIds.value.firstOrNull() ?: return
        viewModelScope.launch {
            val path = CubeLutParser.importCubeToAppStorage(container.appContext, uri, displayName)
            if (path == null) {
                _statusBanner.value = "Invalid .cube 3D LUT file."
                return@launch
            }
            commitEdit("Apply LUT $displayName") { state ->
                TimelineEngine.updateMainClip(state, clipId) {
                    it.copy(adjustments = it.adjustments.copy(lutName = displayName, lutPath = path))
                }
            }
            _statusBanner.value = "Applied 3D LUT: $displayName"
        }
    }

    fun clearCubeLut() {
        val clipId = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Remove LUT") { state ->
            TimelineEngine.updateMainClip(state, clipId) {
                it.copy(adjustments = it.adjustments.copy(lutName = null, lutPath = null))
            }
        }
    }

    fun saveCustomColorPreset(name: String) {
        val clip = _timeline.value.mainClips.firstOrNull { it.id in _selectedClipIds.value } ?: return
        viewModelScope.launch {
            container.projectRepository.saveCustomColorPreset(
                CustomColorPreset(
                    name = name.trim().ifEmpty { "My Color Grade" },
                    filter = clip.filter,
                    adjustments = clip.adjustments
                )
            )
            _statusBanner.value = "Saved color preset."
        }
    }

    fun applyCustomColorPreset(preset: CustomColorPreset) {
        val clipId = _selectedClipIds.value.firstOrNull() ?: return
        commitEdit("Apply ${preset.name}") { state ->
            TimelineEngine.updateMainClip(state, clipId) {
                it.copy(filter = preset.filter, adjustments = preset.adjustments)
            }
        }
    }

    fun deleteCustomColorPreset(id: String) {
        viewModelScope.launch { container.projectRepository.deleteCustomColorPreset(id) }
    }

    fun refreshSpeechCapability(language: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH) {
        _speechStatus.value = container.autoSubtitleEngine.checkSpeechCapability(language)
    }

    fun detectOfflineSubtitleSlots(
        style: SubtitleStylePreset,
        language: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH,
        position: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
        wordHighlightEnabled: Boolean = false,
        highlightColorHex: Long = 0xFF22D3EE,
        font: TextFontOption = TextFontOption.INTER,
        animation: TextAnimationType = TextAnimationType.NONE
    ) {
        viewModelScope.launch {
            val cues = container.autoSubtitleEngine.detectTimedSpeechSlotsOffline(
                timeline = _timeline.value,
                style = style,
                language = language,
                position = position,
                wordHighlightEnabled = wordHighlightEnabled,
                highlightColorHex = highlightColorHex,
                font = font,
                animation = animation
            )
            if (cues.isEmpty()) {
                _statusBanner.value = "No audio track found to detect subtitle slots."
                return@launch
            }
            commitEdit("Detect ${cues.size} subtitle slots") { state ->
                state.copy(subtitles = (state.subtitles + cues).sortedBy { it.startTimeMs })
            }
            _statusBanner.value = "Placed ${cues.size} ${language.label} subtitle slots. Edit lines or dictate with mic."
        }
    }

    fun startLiveSubtitleDictation(
        style: SubtitleStylePreset,
        language: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH,
        position: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
        wordHighlightEnabled: Boolean = false,
        highlightColorHex: Long = 0xFF22D3EE,
        font: TextFontOption = TextFontOption.INTER,
        animation: TextAnimationType = TextAnimationType.NONE
    ) {
        val playhead = previewController.playheadMs.value
        _partialSubtitleText.value = ""
        container.autoSubtitleEngine.startLiveDictation(
            startPlayheadMs = playhead,
            style = style,
            languageTag = language.bcp47Tag,
            position = position,
            wordHighlightEnabled = wordHighlightEnabled,
            highlightColorHex = highlightColorHex,
            font = font,
            animation = animation,
            onPartialText = { _partialSubtitleText.value = it },
            onFinalCue = { cue ->
                _partialSubtitleText.value = ""
                addSubtitleCue(cue)
            },
            onError = { err ->
                _partialSubtitleText.value = ""
                _statusBanner.value = err
            },
            onStateChanged = { listening -> _isDictatingSubtitles.value = listening }
        )
    }

    fun stopLiveSubtitleDictation() {
        container.autoSubtitleEngine.stopDictation()
        _isDictatingSubtitles.value = false
        _partialSubtitleText.value = ""
    }

    fun splitSubtitleCue(cueId: String) {
        val cue = _timeline.value.subtitles.firstOrNull { it.id == cueId } ?: return
        val split = SubtitleSplitter.splitCue(cue)
        commitEdit("Split subtitle lines") { state ->
            val rest = state.subtitles.filterNot { it.id == cueId }
            state.copy(subtitles = (rest + split).sortedBy { it.startTimeMs })
        }
    }

    fun splitAllLongSubtitles() {
        if (_timeline.value.subtitles.isEmpty()) return
        commitEdit("Auto-split long subtitles") { state ->
            state.copy(subtitles = SubtitleSplitter.splitAll(state.subtitles))
        }
        _statusBanner.value = "Formatted and split long subtitle lines cleanly."
    }

    fun nudgeSubtitleTiming(cueId: String, deltaStartMs: Long, deltaEndMs: Long) {
        commitEdit("Adjust subtitle timing") { state ->
            state.copy(
                subtitles = state.subtitles.map { cue ->
                    if (cue.id != cueId) cue
                    else {
                        val s = (cue.startTimeMs + deltaStartMs).coerceAtLeast(0L)
                        val e = (cue.endTimeMs + deltaEndMs).coerceAtLeast(s + 300L)
                        cue.copy(startTimeMs = s, endTimeMs = e)
                    }
                }.sortedBy { it.startTimeMs }
            )
        }
    }

    fun exportBackupToUri(destUri: Uri) {
        val proj = _project.value?.copy(timeline = _timeline.value) ?: return
        viewModelScope.launch {
            val ok = container.backupManager.exportBackupToUri(proj, destUri)
            _statusBanner.value = if (ok) "Project backup JSON exported." else "Failed to export backup JSON."
        }
    }

    fun saveManualSnapshot(reason: String = "Manual Snapshot") {
        val proj = _project.value?.copy(timeline = _timeline.value) ?: return
        viewModelScope.launch {
            container.projectRepository.saveRecoverySnapshot(proj, reason)
            _statusBanner.value = "Saved recovery snapshot."
        }
    }

    fun restoreSnapshot(snapshot: ProjectSnapshotSummary) {
        commitEdit("Restore snapshot (${snapshot.reason})") { snapshot.timeline }
        _statusBanner.value = "Restored timeline from snapshot."
    }

    fun saveAsCustomTemplate(title: String) {
        val proj = _project.value?.copy(timeline = _timeline.value) ?: return
        viewModelScope.launch {
            container.projectRepository.saveCustomTemplate(title, proj)
            _statusBanner.value = "Saved project as reusable template."
        }
    }

    fun scanMissingMedia() {
        viewModelScope.launch {
            _missingMediaItems.value = container.backupManager.detectMissingMedia(_timeline.value)
        }
    }

    fun relinkMedia(oldUriString: String, newUri: Uri) {
        viewModelScope.launch {
            val inspected = container.mediaInspector.inspectUri(newUri)
            commitEdit("Relink missing media") { state ->
                container.backupManager.relinkMediaInTimeline(
                    timeline = state,
                    oldUriString = oldUriString,
                    newUriString = inspected?.uriString ?: newUri.toString(),
                    newDisplayName = inspected?.displayName
                )
            }
            scanMissingMedia()
            _statusBanner.value = "Media file relinked successfully."
        }
    }

    // --- Phase 8: Social Export Presets, AI Project Chat, Device TTS Narration & AI Music Ducking ---

    fun applySocialExportPreset(preset: SocialExportPreset) {
        commitEdit("Export preset ${preset.label}") { state ->
            state.copy(aspectRatio = preset.aspectRatio, projectFps = preset.frameRate)
        }
        _exportConfig.value = _exportConfig.value.copy(
            resolution = preset.resolution,
            frameRate = preset.frameRate,
            bitratePreset = preset.bitratePreset
        )
        _statusBanner.value = "Applied ${preset.label} preset (${preset.subtitle})."
    }

    fun saveCustomExportProfile(name: String) {
        val clean = name.trim().ifEmpty { "My Studio Profile" }
        val profile = CustomExportProfile(
            name = clean,
            aspectRatio = _timeline.value.aspectRatio,
            config = _exportConfig.value
        )
        viewModelScope.launch {
            container.projectRepository.saveCustomExportProfile(profile)
            _statusBanner.value = "Saved export profile \"$clean\"."
        }
    }

    fun applyCustomExportProfile(profile: CustomExportProfile) {
        commitEdit("Apply profile ${profile.name}") { state ->
            state.copy(aspectRatio = profile.aspectRatio, projectFps = profile.config.frameRate)
        }
        _exportConfig.value = profile.config
        _statusBanner.value = "Applied profile \"${profile.name}\"."
    }

    fun deleteCustomExportProfile(id: String) {
        viewModelScope.launch { container.projectRepository.deleteCustomExportProfile(id) }
    }

    fun acceptCloudPrivacyNotice() {
        viewModelScope.launch { container.settingsRepository.setCloudPrivacyNoticeAccepted(true) }
    }

    fun sendDirectorChatMessage(userMessage: String) {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty() || _isChatBusy.value) return
        val userMsg = DirectorChatMessage(isUser = true, text = trimmed)
        _chatMessages.value = _chatMessages.value + userMsg
        viewModelScope.launch {
            _isChatBusy.value = true
            val prefs = preferences.value
            val allowCloud = prefs.aiAssistantEnabled && !prefs.preferOfflineAi && prefs.cloudPrivacyNoticeAccepted
            val batch = container.aiDirectorEngine.chatWithDirector(
                userMessage = trimmed,
                timeline = _timeline.value,
                allowCloudAi = allowCloud
            )
            val botMsg = DirectorChatMessage(
                isUser = false,
                text = batch.assistantReply,
                proposedBatch = batch
            )
            _chatMessages.value = _chatMessages.value + botMsg
            _isChatBusy.value = false
        }
    }

    fun toggleProposedCommand(messageId: String, commandId: String) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id != messageId || msg.proposedBatch == null) msg
            else msg.copy(
                proposedBatch = msg.proposedBatch.copy(
                    commands = msg.proposedBatch.commands.map { cmd ->
                        if (cmd.id == commandId) cmd.copy(selected = !cmd.selected) else cmd
                    }
                )
            )
        }
    }

    fun applyProposedCommands(messageId: String) {
        val msg = _chatMessages.value.firstOrNull { it.id == messageId } ?: return
        val batch = msg.proposedBatch ?: return
        val selected = batch.commands.filter { it.selected }
        if (selected.isEmpty()) return

        val selectedClipId = _selectedClipIds.value.firstOrNull()
        val syncCommands = selected.filter {
            it.type != EditorCommandType.ADD_BACKGROUND_MUSIC &&
                it.type != EditorCommandType.ADD_SUBTITLES_FROM_SPEECH
        }
        if (syncCommands.isNotEmpty()) {
            commitEdit("AI Assistant (${syncCommands.size} edit(s))") { state ->
                EditorCommandValidator.applyValidatedCommands(state, syncCommands, selectedClipId)
            }
        }
        val bgmCmd = selected.firstOrNull { it.type == EditorCommandType.ADD_BACKGROUND_MUSIC }
        if (bgmCmd != null) {
            val mood = MusicMoodPreference.entries.firstOrNull { it.trackId == bgmCmd.stringValue }
                ?: MusicMoodPreference.AUTO
            applyAiMusicRecommendation(mood)
        }
        if (selected.any { it.type == EditorCommandType.ADD_SUBTITLES_FROM_SPEECH }) {
            detectOfflineSubtitleSlots(SubtitleStylePreset.CLASSIC_DARK)
        }

        _chatMessages.value = _chatMessages.value.map {
            if (it.id == messageId) it.copy(isApplied = true) else it
        }
        _statusBanner.value = "Applied ${selected.size} AI command(s). Tap Undo anytime to revert."
    }

    fun applyAiMusicRecommendation(mood: MusicMoodPreference = MusicMoodPreference.AUTO) {
        viewModelScope.launch {
            val rec = container.aiMusicAssistant.recommendAudioPlan(_timeline.value, emptyList(), mood)
            if (rec == null) {
                _statusBanner.value = "No music added."
                return@launch
            }
            val updated = container.aiMusicAssistant.materializeRecommendation(_timeline.value, rec, includeSfx = true)
            commitEdit("AI Music (${rec.bgmTrack.title})") { updated }
            _statusBanner.value = rec.rationale
        }
    }

    fun initVoiceNarration() {
        container.voiceNarrationEngine.ensureInitialized()
    }

    fun checkTtsLanguageAvailability(language: SubtitleLanguageOption): String {
        return container.voiceNarrationEngine.checkLanguageAvailability(language)
    }

    fun previewTtsNarration(
        text: String,
        language: SubtitleLanguageOption,
        speed: Float,
        pitch: Float,
        voiceId: String?
    ) {
        container.voiceNarrationEngine.speakPreview(text, language, speed, pitch, voiceId)
    }

    fun stopTtsPreview() {
        container.voiceNarrationEngine.stopPreviewPlayback()
    }

    fun synthesizeNarrationToVoiceOver(
        text: String,
        language: SubtitleLanguageOption,
        speed: Float,
        pitch: Float,
        voiceId: String?
    ) {
        val startMs = previewController.playheadMs.value
        viewModelScope.launch {
            val res = container.voiceNarrationEngine.synthesizeToAudioAsset(text, language, speed, pitch, voiceId)
            res.onSuccess { asset ->
                val peaks = AudioWaveformExtractor.extractPeaks(container.appContext, asset.uriString)
                val clip = AudioClip(
                    uriString = asset.uriString,
                    name = "TTS (${language.label})",
                    category = AudioTrackCategory.VOICE_OVER,
                    sourceDurationMs = asset.durationMs.coerceAtLeast(1000L),
                    trimStartMs = 0L,
                    trimEndMs = asset.durationMs.coerceAtLeast(1000L),
                    timelineStartMs = startMs,
                    waveformPeaks = peaks
                )
                commitEdit("AI Narration (${language.label})") { state ->
                    state.copy(audioClips = state.audioClips + clip)
                }
                _selectedAudioId.value = clip.id
                _statusBanner.value = "Synthesized narration & added to Voice-Over track."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "TTS synthesis failed."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.voiceOverRecorder.stopAndDiscard()
        container.autoSubtitleEngine.stopDictation()
        container.voiceNarrationEngine.release()
        previewController.release()
    }
}

class SettingsViewModel(private val container: StudioContainer) : ViewModel() {
    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    val providerHealth: StateFlow<List<ProviderHealth>> = container.aiProviderRegistry.healthList

    private val _cacheSizeBytes = MutableStateFlow(StorageUtils.calculateCacheSizeBytes(container.appContext))
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    val availableStorageBytes: Long
        get() = StorageUtils.getAvailableInternalBytes(container.appContext)

    init {
        refreshProviderHealth()
    }

    fun refreshProviderHealth() {
        val prefs = preferences.value
        val speech = container.autoSubtitleEngine.checkSpeechCapability()
        val ttsState = container.voiceNarrationEngine.state.value
        container.aiProviderRegistry.refreshDiagnostics(
            cloudAiEnabled = prefs.aiAssistantEnabled,
            preferOffline = prefs.preferOfflineAi,
            speechAvailable = speech.isServiceAvailable,
            speechOnDevice = speech.isOnDeviceAvailable,
            ttsReady = ttsState.isReady,
            ttsVoiceCount = ttsState.voices.size
        )
    }

    fun setDefaultResolution(res: ResolutionPreset) = viewModelScope.launch {
        container.settingsRepository.setDefaultResolution(res)
    }

    fun setDefaultFps(fps: Int) = viewModelScope.launch {
        container.settingsRepository.setDefaultFps(fps)
    }

    fun setDefaultAspectRatio(aspect: AspectRatioPreset) = viewModelScope.launch {
        container.settingsRepository.setDefaultAspectRatio(aspect)
    }

    fun setAutosave(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setAutosaveEnabled(enabled)
    }

    fun setSnapToBoundaries(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setSnapToBoundaries(enabled)
    }

    fun setProxyPreview(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setProxyPreview(enabled)
    }

    fun setHardwareAccel(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setHardwareAcceleration(enabled)
    }

    fun setAiAssistantEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setAiAssistantEnabled(enabled)
        refreshProviderHealth()
    }

    fun setPreferOfflineAi(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setPreferOfflineAi(enabled)
        refreshProviderHealth()
    }

    fun setCloudPrivacyNoticeAccepted(accepted: Boolean) = viewModelScope.launch {
        container.settingsRepository.setCloudPrivacyNoticeAccepted(accepted)
    }

    fun setProfileName(name: String) = viewModelScope.launch {
        container.settingsRepository.setProfileName(name)
    }

    fun clearCache() {
        container.thumbnailRepository.clearMemoryCache()
        StorageUtils.clearCache(container.appContext)
        _cacheSizeBytes.value = StorageUtils.calculateCacheSizeBytes(container.appContext)
    }
}

class StudioViewModelFactory(private val container: StudioContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(container) as T
            modelClass.isAssignableFrom(EditorViewModel::class.java) -> EditorViewModel(container) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
            modelClass.isAssignableFrom(DirectorViewModel::class.java) -> DirectorViewModel(container) as T
            modelClass.isAssignableFrom(ThumbnailViewModel::class.java) -> ThumbnailViewModel(container) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
