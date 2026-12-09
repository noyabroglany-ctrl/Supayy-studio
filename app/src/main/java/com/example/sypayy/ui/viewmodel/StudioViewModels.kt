package com.example.sypayy.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.sypayy.ai.AiUiState
import com.example.sypayy.audio.AudioWaveformExtractor
import com.example.sypayy.audio.BuiltInAudioTrack
import com.example.sypayy.audio.StudioAudioLibrary
import com.example.sypayy.core.StudioContainer
import com.example.sypayy.data.ProjectSummary
import com.example.sypayy.data.StudioTemplate
import com.example.sypayy.database.StudioPreferences
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.AudioClip
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.CropRect
import com.example.sypayy.domain.EffectSpec
import com.example.sypayy.domain.ExportConfig
import com.example.sypayy.domain.ExportedVideoRecord
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TransitionSpec
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.domain.VideoProject
import com.example.sypayy.domain.VisualEffectType
import com.example.sypayy.export.ExportEvent
import com.example.sypayy.preview.PreviewController
import com.example.sypayy.text.SrtParser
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

    private val _clipboardClip = MutableStateFlow<VideoClip?>(null)
    val clipboardClip: StateFlow<VideoClip?> = _clipboardClip.asStateFlow()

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

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _exportConfig = MutableStateFlow(ExportConfig())
    val exportConfig: StateFlow<ExportConfig> = _exportConfig.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    private var exportJob: Job? = null
    private var autosaveJob: Job? = null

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

    override fun onCleared() {
        super.onCleared()
        container.voiceOverRecorder.stopAndDiscard()
        previewController.release()
    }
}

class SettingsViewModel(private val container: StudioContainer) : ViewModel() {
    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    private val _cacheSizeBytes = MutableStateFlow(StorageUtils.calculateCacheSizeBytes(container.appContext))
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    val availableStorageBytes: Long
        get() = StorageUtils.getAvailableInternalBytes(container.appContext)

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
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
