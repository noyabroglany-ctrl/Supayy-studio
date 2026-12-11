package com.example.sypayy.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sypayy.ai.ProviderHealth
import com.example.sypayy.core.StudioContainer
import com.example.sypayy.data.SavedStoryboard
import com.example.sypayy.database.StudioPreferences
import com.example.sypayy.domain.ClipAnalysisReport
import com.example.sypayy.domain.DirectorConfig
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.GeneratedScript
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.domain.MontagePlan
import com.example.sypayy.domain.ScriptCategory
import com.example.sypayy.domain.StoryboardScene
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.TargetPlatform
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.ThumbnailElement
import com.example.sypayy.domain.ThumbnailBrushPoint
import com.example.sypayy.domain.ThumbnailBrushStroke
import com.example.sypayy.domain.ThumbnailMaskStroke
import com.example.sypayy.domain.ThumbnailProject
import com.example.sypayy.domain.ThumbnailShapeType
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.thumbnail.ThumbnailExportFormat
import com.example.sypayy.thumbnail.ThumbnailHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class DirectorViewModel(private val container: StudioContainer) : ViewModel() {

    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    val providerHealth: StateFlow<List<ProviderHealth>> = container.aiProviderRegistry.healthList

    val savedScripts: StateFlow<List<GeneratedScript>> =
        (container.projectRepository.savedScriptsFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedStoryboards: StateFlow<List<SavedStoryboard>> =
        (container.projectRepository.savedStoryboardsFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedAssets = MutableStateFlow<List<MediaAsset>>(emptyList())
    val selectedAssets: StateFlow<List<MediaAsset>> = _selectedAssets.asStateFlow()

    private val _analysisReports = MutableStateFlow<List<ClipAnalysisReport>>(emptyList())
    val analysisReports: StateFlow<List<ClipAnalysisReport>> = _analysisReports.asStateFlow()

    private val _directorConfig = MutableStateFlow(DirectorConfig())
    val directorConfig: StateFlow<DirectorConfig> = _directorConfig.asStateFlow()

    private val _montagePlan = MutableStateFlow<MontagePlan?>(null)
    val montagePlan: StateFlow<MontagePlan?> = _montagePlan.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _streamChars = MutableStateFlow(0)
    val streamChars: StateFlow<Int> = _streamChars.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _generatedScript = MutableStateFlow<GeneratedScript?>(null)
    val generatedScript: StateFlow<GeneratedScript?> = _generatedScript.asStateFlow()

    private var currentStoryboardId: String = UUID.randomUUID().toString()

    private val _storyboardTitle = MutableStateFlow("My Studio Storyboard")
    val storyboardTitle: StateFlow<String> = _storyboardTitle.asStateFlow()

    private val _storyboardScenes = MutableStateFlow<List<StoryboardScene>>(
        listOf(
            StoryboardScene(
                sceneNumber = 1,
                durationSec = 4,
                visualDescription = "Dynamic opening shot establishing the setting",
                characterDescription = "Creator / Subject",
                cameraMovement = "Slow push-in",
                dialogueOrNarration = "Here is what you need to know today.",
                soundEffectsSuggestion = "Cinema Whoosh",
                bgmSuggestion = "Warm Ambient Synth",
                videoGenerationPrompt = "Cinematic wide shot, golden hour light, smooth dolly forward"
            )
        )
    )
    val storyboardScenes: StateFlow<List<StoryboardScene>> = _storyboardScenes.asStateFlow()

    private val _storyboardError = MutableStateFlow<String?>(null)
    val storyboardError: StateFlow<String?> = _storyboardError.asStateFlow()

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

    fun acceptCloudPrivacyNotice() {
        viewModelScope.launch {
            container.settingsRepository.setCloudPrivacyNoticeAccepted(true)
            refreshProviderHealth()
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
        _storyboardError.value = null
    }

    fun updateConfig(config: DirectorConfig) {
        _directorConfig.value = config
    }

    fun stageMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val newlyInspected = uris.mapNotNull { container.mediaInspector.inspectUri(it) }
            val merged = (_selectedAssets.value + newlyInspected).distinctBy { it.uriString }
            _selectedAssets.value = merged
            _analysisReports.value = container.smartVideoAnalyzer.analyzeClips(merged)
            _isBusy.value = false
            _statusMessage.value = "Analyzed ${merged.size} clip(s) locally (resolution, FPS, scenes & audio)."
        }
    }

    fun seedFromProjectIfEmpty(projectId: String?) {
        if (projectId == null || _selectedAssets.value.isNotEmpty()) return
        viewModelScope.launch {
            val proj = container.projectRepository.loadProject(projectId) ?: return@launch
            val assets = proj.timeline.mainClips.distinctBy { it.uriString }.map { c ->
                MediaAsset(
                    uriString = c.uriString,
                    displayName = c.name,
                    mimeType = if (c.isImage) "image/jpeg" else "video/mp4",
                    mediaType = if (c.isImage) MediaType.IMAGE else MediaType.VIDEO,
                    durationMs = c.sourceDurationMs,
                    width = c.width,
                    height = c.height,
                    hasAudio = !c.isImage && !c.isFreezeFrame
                )
            }
            if (assets.isNotEmpty()) {
                _selectedAssets.value = assets
                _analysisReports.value = container.smartVideoAnalyzer.analyzeClips(assets)
            }
        }
    }

    fun removeAsset(uriString: String) {
        _selectedAssets.value = _selectedAssets.value.filterNot { it.uriString == uriString }
        _analysisReports.value = _analysisReports.value.filterNot { it.uriString == uriString }
    }

    fun analyzeSelectedClips() {
        val current = _selectedAssets.value
        if (current.isEmpty()) {
            _statusMessage.value = "Import one or more videos or images first."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _analysisReports.value = container.smartVideoAnalyzer.analyzeClips(current)
            _isBusy.value = false
            refreshProviderHealth()
        }
    }

    fun requestCloudVisionSummary(clipUri: String) {
        val report = _analysisReports.value.firstOrNull { it.uriString == clipUri } ?: return
        val prefs = preferences.value
        if (!prefs.aiAssistantEnabled || prefs.preferOfflineAi) {
            _statusMessage.value = "Enable Cloud AI in Settings to inspect sampled frames with Gemini Vision."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = container.smartVideoAnalyzer.requestOptionalVisionSummary(report, TimelineState())
            res.onSuccess { summary ->
                _analysisReports.value = _analysisReports.value.map {
                    if (it.uriString == clipUri) it.copy(optionalVisionSummary = summary) else it
                }
                _statusMessage.value = "Updated sampled-frame visual summary."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Vision summary failed."
            }
            _isBusy.value = false
            refreshProviderHealth()
        }
    }

    fun generateMontagePlan() {
        val assets = _selectedAssets.value
        if (assets.isEmpty()) {
            _statusMessage.value = "Import one or more clips before generating a montage plan."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _streamChars.value = 0
            val reports = _analysisReports.value.ifEmpty {
                container.smartVideoAnalyzer.analyzeClips(assets).also { _analysisReports.value = it }
            }
            val prefs = preferences.value
            val allowCloud = prefs.aiAssistantEnabled && !prefs.preferOfflineAi && prefs.cloudPrivacyNoticeAccepted
            val plan = container.aiDirectorEngine.generateMontagePlan(
                config = _directorConfig.value,
                assets = assets,
                reports = reports,
                allowCloudAi = allowCloud,
                onStreamChars = { _streamChars.value = it }
            )
            _montagePlan.value = plan
            _isBusy.value = false
            refreshProviderHealth()
        }
    }

    fun toggleSuggestionSelection(suggestionId: String) {
        val plan = _montagePlan.value ?: return
        _montagePlan.value = plan.copy(
            suggestions = plan.suggestions.map {
                if (it.id == suggestionId) it.copy(selected = !it.selected, rejected = false) else it
            }
        )
    }

    fun rejectSuggestion(suggestionId: String) {
        val plan = _montagePlan.value ?: return
        _montagePlan.value = plan.copy(
            suggestions = plan.suggestions.map {
                if (it.id == suggestionId) it.copy(selected = false, rejected = true) else it
            }
        )
    }

    fun selectAllSuggestions() {
        val plan = _montagePlan.value ?: return
        _montagePlan.value = plan.copy(
            suggestions = plan.suggestions.map { it.copy(selected = true, rejected = false) }
        )
    }

    fun toggleSceneSelection(sceneId: String) {
        val plan = _montagePlan.value ?: return
        _montagePlan.value = plan.copy(
            scenes = plan.scenes.map { if (it.id == sceneId) it.copy(selected = !it.selected) else it }
        )
    }

    fun moveScene(sceneId: String, delta: Int) {
        val plan = _montagePlan.value ?: return
        val ordered = plan.scenes.sortedBy { it.orderIndex }.toMutableList()
        val idx = ordered.indexOfFirst { it.id == sceneId }
        if (idx == -1) return
        val target = (idx + delta).coerceIn(0, ordered.lastIndex)
        if (idx == target) return
        val item = ordered.removeAt(idx)
        ordered.add(target, item)
        _montagePlan.value = plan.copy(
            scenes = ordered.mapIndexed { i, sc -> sc.copy(orderIndex = i) }
        )
    }

    fun createEditableProjectFromPlan(onCreated: (String) -> Unit) {
        val plan = _montagePlan.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val assembled = container.aiDirectorEngine.applyMontagePlanToTimeline(
                baseTimeline = TimelineState(
                    aspectRatio = plan.recommendedAspectRatio,
                    projectFps = plan.targetPlatform.recommendedFps
                ),
                plan = plan,
                assets = _selectedAssets.value,
                reports = _analysisReports.value,
                config = _directorConfig.value
            )
            val baseName = plan.suggestedTitle.ifBlank { "${plan.visualStyle.label} Director Cut" }
            val created = container.projectRepository.createProject(
                name = "$baseName (AI)",
                aspectRatio = assembled.aspectRatio,
                fps = assembled.projectFps
            )
            val updated = created.copy(
                timeline = assembled,
                updatedAtMs = System.currentTimeMillis()
            )
            container.projectRepository.saveProject(updated)
            container.projectRepository.saveRecoverySnapshot(updated, "AI Director Initial Cut")
            _isBusy.value = false
            onCreated(updated.id)
        }
    }

    // --- Script Studio ---
    fun generateScript(
        topic: String,
        category: ScriptCategory,
        durationSec: Int,
        language: SubtitleLanguageOption,
        audience: String,
        tone: String,
        sceneCount: Int
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _streamChars.value = 0
            val prefs = preferences.value
            val allowCloud = prefs.aiAssistantEnabled && !prefs.preferOfflineAi && prefs.cloudPrivacyNoticeAccepted
            val res = container.aiDirectorEngine.generateScript(
                topic = topic,
                category = category,
                durationSec = durationSec,
                language = language,
                audience = audience,
                tone = tone,
                sceneCount = sceneCount,
                allowCloudAi = allowCloud,
                onStreamChars = { _streamChars.value = it }
            )
            res.onSuccess { script ->
                _generatedScript.value = script
                container.projectRepository.saveGeneratedScript(script)
                _statusMessage.value = "Generated script \"${script.videoTitle}\" (${script.scenes.size} scenes)."
            }.onFailure { err ->
                val offline = container.aiDirectorEngine.buildOfflineScriptTemplate(
                    topic = topic.ifBlank { category.label },
                    category = category,
                    durationSec = durationSec,
                    language = language,
                    audience = audience,
                    tone = tone,
                    sceneCount = sceneCount
                )
                _generatedScript.value = offline
                container.projectRepository.saveGeneratedScript(offline)
                _statusMessage.value = "Cloud error (${err.localizedMessage}); saved offline script template instead."
            }
            _isBusy.value = false
            refreshProviderHealth()
        }
    }

    fun selectSavedScript(script: GeneratedScript) {
        _generatedScript.value = script
    }

    fun deleteSavedScript(id: String) {
        viewModelScope.launch { container.projectRepository.deleteGeneratedScript(id) }
    }

    fun exportScriptAsTimelineProject(platform: TargetPlatform, onCreated: (String) -> Unit) {
        val script = _generatedScript.value ?: return
        viewModelScope.launch {
            val tl = container.aiDirectorEngine.exportScriptIntoTimeline(script, platform)
            val created = container.projectRepository.createProject(
                name = script.videoTitle.ifBlank { "Script Project" },
                aspectRatio = tl.aspectRatio,
                fps = tl.projectFps
            )
            val updated = created.copy(timeline = tl, updatedAtMs = System.currentTimeMillis())
            container.projectRepository.saveProject(updated)
            onCreated(updated.id)
        }
    }

    fun convertCurrentScriptToStoryboard() {
        val script = _generatedScript.value ?: return
        currentStoryboardId = UUID.randomUUID().toString()
        _storyboardTitle.value = "${script.videoTitle} Storyboard"
        _storyboardScenes.value = container.aiDirectorEngine.scriptToStoryboard(script)
        saveCurrentStoryboard()
        _statusMessage.value = "Converted ${script.scenes.size} script scenes into storyboard."
    }

    // --- Storyboard Studio ---
    fun setStoryboardTitle(title: String) {
        _storyboardTitle.value = title
    }

    fun addStoryboardScene() {
        val nextNum = (_storyboardScenes.value.maxOfOrNull { it.sceneNumber } ?: 0) + 1
        _storyboardScenes.value = _storyboardScenes.value + StoryboardScene(
            sceneNumber = nextNum,
            durationSec = 4,
            visualDescription = "Scene $nextNum action",
            cameraMovement = "Medium tracking shot",
            dialogueOrNarration = "",
            videoGenerationPrompt = "Cinematic medium shot, studio lighting, 16:9"
        )
    }

    fun updateStoryboardScene(updated: StoryboardScene) {
        _storyboardScenes.value = _storyboardScenes.value.map {
            if (it.id == updated.id) updated else it
        }
    }

    fun deleteStoryboardScene(id: String) {
        val filtered = _storyboardScenes.value.filterNot { it.id == id }
        _storyboardScenes.value = filtered.mapIndexed { i, sc -> sc.copy(sceneNumber = i + 1) }
    }

    fun moveStoryboardScene(id: String, delta: Int) {
        val list = _storyboardScenes.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        val item = list.removeAt(idx)
        list.add(target, item)
        _storyboardScenes.value = list.mapIndexed { i, sc -> sc.copy(sceneNumber = i + 1) }
    }

    fun attachReferenceImageToScene(sceneId: String, uri: Uri) {
        _storyboardScenes.value = _storyboardScenes.value.map {
            if (it.id == sceneId) it.copy(referenceImageUri = uri.toString()) else it
        }
    }

    fun generateStoryboardSceneImage(sceneId: String) {
        val scene = _storyboardScenes.value.firstOrNull { it.id == sceneId } ?: return
        val prefs = preferences.value
        if (!prefs.aiAssistantEnabled || prefs.preferOfflineAi || !prefs.cloudPrivacyNoticeAccepted) {
            _storyboardError.value = "Enable Cloud AI & accept the cloud privacy notice in Settings/Director to generate AI scene images."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _storyboardError.value = null
            val prompt = scene.videoGenerationPrompt.ifBlank { scene.visualDescription }
            val res = container.aiDirectorEngine.generateStoryboardImage(scene.sceneNumber, prompt)
            res.onSuccess { uriStr ->
                _storyboardScenes.value = _storyboardScenes.value.map {
                    if (it.id == sceneId) it.copy(referenceImageUri = uriStr) else it
                }
                saveCurrentStoryboard()
                _statusMessage.value = "Generated AI storyboard image for Scene ${scene.sceneNumber}."
            }.onFailure { err ->
                _storyboardError.value = err.localizedMessage
                    ?: "AI image generation unavailable (quota/offline). Attach a photo reference instead."
            }
            _isBusy.value = false
            refreshProviderHealth()
        }
    }

    fun saveCurrentStoryboard() {
        viewModelScope.launch {
            container.projectRepository.saveStoryboard(
                id = currentStoryboardId,
                title = _storyboardTitle.value,
                scenes = _storyboardScenes.value
            )
            _statusMessage.value = "Saved storyboard \"${_storyboardTitle.value}\"."
        }
    }

    fun loadSavedStoryboard(saved: SavedStoryboard) {
        currentStoryboardId = saved.id
        _storyboardTitle.value = saved.title
        _storyboardScenes.value = saved.scenes
    }

    fun exportStoryboardText(asJson: Boolean): String {
        return if (asJson) {
            container.aiDirectorEngine.exportStoryboardJson(_storyboardScenes.value)
        } else {
            container.aiDirectorEngine.exportStoryboardMarkdown(_storyboardTitle.value, _storyboardScenes.value)
        }
    }
}

class ThumbnailViewModel(private val container: StudioContainer) : ViewModel() {

    val preferences: StateFlow<StudioPreferences> = container.settingsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    val savedThumbnails: StateFlow<List<ThumbnailProject>> =
        (container.projectRepository.savedThumbnailsFlow ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _thumbnailProject = MutableStateFlow(ThumbnailProject())
    val thumbnailProject: StateFlow<ThumbnailProject> = _thumbnailProject.asStateFlow()

    private val editHistory = ThumbnailHistory(_thumbnailProject.value)
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _selectedElementId = MutableStateFlow<String?>(null)
    val selectedElementId: StateFlow<String?> = _selectedElementId.asStateFlow()

    private val _projectVideoClips = MutableStateFlow<List<VideoClip>>(emptyList())
    val projectVideoClips: StateFlow<List<VideoClip>> = _projectVideoClips.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _lastExportedFile = MutableStateFlow<File?>(null)
    val lastExportedFile: StateFlow<File?> = _lastExportedFile.asStateFlow()

    init {
        _selectedElementId.value = _thumbnailProject.value.elements.filterIsInstance<ThumbnailElement.TextElement>().firstOrNull()?.id
        refreshPreview()
    }

    fun loadProjectClips(projectId: String?) {
        if (projectId == null) return
        viewModelScope.launch {
            val proj = container.projectRepository.loadProject(projectId) ?: return@launch
            _projectVideoClips.value = proj.timeline.mainClips
            if (_thumbnailProject.value.backgroundUriString == null) {
                val first = proj.timeline.mainClips.firstOrNull()
                if (first != null) {
                    updateProject(
                        _thumbnailProject.value.copy(
                            projectId = proj.id,
                            title = "${proj.name} Thumb",
                            backgroundUriString = first.uriString,
                            backgroundIsVideo = !first.isImage,
                            backgroundFrameTimeMs = (first.trimStartMs + first.timelineDurationMs / 2L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun selectElement(id: String?) {
        _selectedElementId.value = id
    }

    fun updateProject(next: ThumbnailProject) {
        if (next == _thumbnailProject.value) return
        editHistory.push(next)
        _thumbnailProject.value = next
        updateHistoryAvailability()
        refreshPreview()
    }

    fun undo() {
        if (!editHistory.canUndo) return
        _thumbnailProject.value = editHistory.undo()
        updateHistoryAvailability()
        refreshPreview()
    }

    fun redo() {
        if (!editHistory.canRedo) return
        _thumbnailProject.value = editHistory.redo()
        updateHistoryAvailability()
        refreshPreview()
    }

    private fun resetEditHistory(project: ThumbnailProject) {
        editHistory.reset(project)
        updateHistoryAvailability()
    }

    private fun updateHistoryAvailability() {
        _canUndo.value = editHistory.canUndo
        _canRedo.value = editHistory.canRedo
    }

    fun setVideoFrameBackground(clip: VideoClip, timeMs: Long) {
        updateProject(
            _thumbnailProject.value.copy(
                backgroundUriString = clip.uriString,
                backgroundIsVideo = !clip.isImage && !clip.isFreezeFrame,
                backgroundFrameTimeMs = timeMs.coerceIn(0L, clip.sourceDurationMs)
            )
        )
    }

    fun setPhotoPickerBackground(uri: Uri) {
        updateProject(
            _thumbnailProject.value.copy(
                backgroundUriString = uri.toString(),
                backgroundIsVideo = false,
                backgroundFrameTimeMs = 0L
            )
        )
    }

    fun rotateBackground(degrees: Float) {
        val current = _thumbnailProject.value
        updateProject(current.copy(backgroundRotationDegrees = (current.backgroundRotationDegrees + degrees) % 360f))
    }

    fun setBackgroundCrop(zoom: Float, offsetX: Float, offsetY: Float) {
        updateProject(
            _thumbnailProject.value.copy(
                backgroundZoom = zoom.coerceIn(1f, 3f),
                backgroundOffsetX = offsetX.coerceIn(-0.5f, 0.5f),
                backgroundOffsetY = offsetY.coerceIn(-0.5f, 0.5f)
            )
        )
    }

    fun resetBackgroundTransform() {
        val current = _thumbnailProject.value
        updateProject(
            current.copy(
                backgroundRotationDegrees = 0f,
                backgroundZoom = 1f,
                backgroundOffsetX = 0f,
                backgroundOffsetY = 0f
            )
        )
    }

    fun generateAiBackground(prompt: String) {
        val prefs = preferences.value
        if (!prefs.aiAssistantEnabled || prefs.preferOfflineAi || !prefs.cloudPrivacyNoticeAccepted) {
            _statusMessage.value = "Enable Cloud AI & accept privacy notice in Settings/Director to generate AI backgrounds."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = container.aiDirectorEngine.generateThumbnailBackgroundAi(prompt)
            res.onSuccess { uriStr ->
                updateProject(
                    _thumbnailProject.value.copy(
                        backgroundUriString = uriStr,
                        backgroundIsVideo = false,
                        backgroundFrameTimeMs = 0L
                    )
                )
                _statusMessage.value = "Generated AI thumbnail background."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "AI image generation unavailable; pick a frame or photo."
            }
            _isBusy.value = false
        }
    }

    fun addTextElement(text: String = "NEW TITLE") {
        val el = ThumbnailElement.TextElement(
            text = text,
            normX = 0.5f,
            normY = 0.35f,
            font = TextFontOption.BEBAS_NEUE
        )
        updateProject(_thumbnailProject.value.copy(elements = _thumbnailProject.value.elements + el))
        _selectedElementId.value = el.id
    }

    fun addShapeElement(shapeType: ThumbnailShapeType = ThumbnailShapeType.PILL_BADGE) {
        val el = ThumbnailElement.ShapeElement(shapeType = shapeType)
        updateProject(_thumbnailProject.value.copy(elements = _thumbnailProject.value.elements + el))
        _selectedElementId.value = el.id
    }

    fun addStickerElement(emoji: String = "🔥") {
        val el = ThumbnailElement.StickerElement(emoji = emoji)
        updateProject(_thumbnailProject.value.copy(elements = _thumbnailProject.value.elements + el))
        _selectedElementId.value = el.id
    }

    fun updateElement(updated: ThumbnailElement) {
        updateProject(
            _thumbnailProject.value.copy(
                elements = _thumbnailProject.value.elements.map { if (it.id == updated.id) updated else it }
            )
        )
    }

    fun duplicateElement(id: String) {
        val current = _thumbnailProject.value
        val source = current.elements.firstOrNull { it.id == id } ?: return
        val duplicate = when (source) {
            is ThumbnailElement.TextElement -> source.copy(
                id = java.util.UUID.randomUUID().toString(),
                normX = (source.normX + 0.04f).coerceIn(0.05f, 0.95f),
                normY = (source.normY + 0.04f).coerceIn(0.05f, 0.95f)
            )
            is ThumbnailElement.ShapeElement -> source.copy(
                id = java.util.UUID.randomUUID().toString(),
                normX = (source.normX + 0.04f).coerceIn(0.05f, 0.95f),
                normY = (source.normY + 0.04f).coerceIn(0.05f, 0.95f)
            )
            is ThumbnailElement.StickerElement -> source.copy(
                id = java.util.UUID.randomUUID().toString(),
                normX = (source.normX + 0.04f).coerceIn(0.05f, 0.95f),
                normY = (source.normY + 0.04f).coerceIn(0.05f, 0.95f)
            )
        }
        updateProject(current.copy(elements = current.elements + duplicate))
        _selectedElementId.value = duplicate.id
    }

    fun alignElementToCenter(id: String, horizontal: Boolean) {
        val element = _thumbnailProject.value.elements.firstOrNull { it.id == id } ?: return
        val aligned = when (element) {
            is ThumbnailElement.TextElement -> if (horizontal) element.copy(normX = 0.5f) else element.copy(normY = 0.5f)
            is ThumbnailElement.ShapeElement -> if (horizontal) element.copy(normX = 0.5f) else element.copy(normY = 0.5f)
            is ThumbnailElement.StickerElement -> if (horizontal) element.copy(normX = 0.5f) else element.copy(normY = 0.5f)
        }
        updateElement(aligned)
    }

    fun addBrushStroke(points: List<ThumbnailBrushPoint>, colorHex: Long, widthFraction: Float, isEraser: Boolean) {
        if (points.isEmpty()) return
        val stroke = ThumbnailBrushStroke(
            points = points.map { it.clamped() },
            colorHex = colorHex,
            widthFraction = widthFraction.coerceIn(0.002f, 0.12f),
            isEraser = isEraser
        )
        updateProject(_thumbnailProject.value.copy(brushStrokes = _thumbnailProject.value.brushStrokes + stroke))
    }

    fun clearBrushStrokes() {
        if (_thumbnailProject.value.brushStrokes.isEmpty()) return
        updateProject(_thumbnailProject.value.copy(brushStrokes = emptyList()))
    }

    fun addBackgroundMaskStroke(points: List<ThumbnailBrushPoint>, widthFraction: Float) {
        if (points.isEmpty()) return
        val stroke = ThumbnailMaskStroke(
            points = points,
            widthFraction = widthFraction
        ).normalized()
        updateProject(
            _thumbnailProject.value.copy(
                backgroundMaskStrokes = _thumbnailProject.value.backgroundMaskStrokes + stroke
            )
        )
    }

    fun clearBackgroundMask() {
        if (_thumbnailProject.value.backgroundMaskStrokes.isEmpty()) return
        updateProject(_thumbnailProject.value.copy(backgroundMaskStrokes = emptyList()))
    }

    fun setElementVisibility(id: String, visible: Boolean) {
        val next = _thumbnailProject.value.elements.map { element ->
            if (element.id != id) element else when (element) {
                is ThumbnailElement.TextElement -> element.copy(visible = visible)
                is ThumbnailElement.ShapeElement -> element.copy(visible = visible)
                is ThumbnailElement.StickerElement -> element.copy(visible = visible)
            }
        }
        updateProject(_thumbnailProject.value.copy(elements = next))
    }

    fun moveElement(id: String, offset: Int) {
        val current = _thumbnailProject.value.elements
        val from = current.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = (from + offset).coerceIn(0, current.lastIndex)
        if (from == to) return
        val reordered = current.toMutableList().apply { add(to, removeAt(from)) }
        updateProject(_thumbnailProject.value.copy(elements = reordered))
    }

    fun deleteElement(id: String) {
        updateProject(
            _thumbnailProject.value.copy(
                elements = _thumbnailProject.value.elements.filterNot { it.id == id }
            )
        )
        if (_selectedElementId.value == id) _selectedElementId.value = null
    }

    fun setGrading(filter: FilterPreset, brightness: Float, contrast: Float, saturation: Float) {
        updateProject(
            _thumbnailProject.value.copy(
                backgroundFilter = filter,
                brightness = brightness.coerceIn(-1f, 1f),
                contrast = contrast.coerceIn(-1f, 1f),
                saturation = saturation.coerceIn(-1f, 1f)
            )
        )
    }

    fun saveThumbnailProject() {
        viewModelScope.launch {
            container.projectRepository.saveThumbnailProject(_thumbnailProject.value)
            _statusMessage.value = "Saved thumbnail template \"${_thumbnailProject.value.title}\"."
        }
    }

    fun loadSavedThumbnail(project: ThumbnailProject) {
        _thumbnailProject.value = project
        _selectedElementId.value = project.elements.firstOrNull()?.id
        resetEditHistory(project)
        refreshPreview()
    }

    fun deleteSavedThumbnail(id: String) {
        viewModelScope.launch { container.projectRepository.deleteThumbnailProject(id) }
    }

    fun exportThumbnail(format: ThumbnailExportFormat) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = container.thumbnailEngine.exportThumbnailToFile(_thumbnailProject.value, format)
            res.onSuccess { file ->
                _lastExportedFile.value = file
                val updated = _thumbnailProject.value.copy(exportedImagePath = file.absolutePath)
                _thumbnailProject.value = updated
                container.projectRepository.saveThumbnailProject(updated)
                _statusMessage.value = "Exported 1280×720 ${format.ext.uppercase()} (${file.length() / 1024} KB)."
            }.onFailure { err ->
                _statusMessage.value = "Export failed: ${err.localizedMessage}"
            }
            _isBusy.value = false
        }
    }

    fun copyLastExportToUri(destUri: Uri): Boolean {
        val file = _lastExportedFile.value ?: return false
        val ok = container.thumbnailEngine.copyFileToUri(file, destUri)
        _statusMessage.value = if (ok) "Saved 1280×720 thumbnail to chosen location." else "Failed to copy thumbnail."
        return ok
    }

    private fun refreshPreview() {
        viewModelScope.launch {
            val bmp = container.thumbnailEngine.renderThumbnailBitmap(_thumbnailProject.value)
            _previewBitmap.value = bmp
        }
    }
}
