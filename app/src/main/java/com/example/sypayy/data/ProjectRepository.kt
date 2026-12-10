package com.example.sypayy.data

import com.example.sypayy.database.CustomColorPresetEntity
import com.example.sypayy.database.CustomExportProfileEntity
import com.example.sypayy.database.CustomTemplateEntity
import com.example.sypayy.database.CustomTextPresetEntity
import com.example.sypayy.database.DirectorStudioDao
import com.example.sypayy.database.ExportedVideoDao
import com.example.sypayy.database.ExportedVideoEntity
import com.example.sypayy.database.GeneratedScriptEntity
import com.example.sypayy.database.ProjectDao
import com.example.sypayy.database.ProjectEntity
import com.example.sypayy.database.ProjectSnapshotDao
import com.example.sypayy.database.ProjectSnapshotEntity
import com.example.sypayy.database.StoryboardCollectionEntity
import com.example.sypayy.database.StudioPresetDao
import com.example.sypayy.database.ThumbnailProjectEntity
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.CustomColorPreset
import com.example.sypayy.domain.CustomExportProfile
import com.example.sypayy.domain.CustomTextPreset
import com.example.sypayy.domain.ExportedVideoRecord
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.GeneratedScript
import com.example.sypayy.domain.StickerAnimationType
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.StickerSourceType
import com.example.sypayy.domain.StoryboardScene
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.ThumbnailProject
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoProject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

data class ProjectSummary(
    val id: String,
    val name: String,
    val thumbnailPath: String?,
    val durationMs: Long,
    val aspectRatioLabel: String,
    val isDraft: Boolean,
    val templateId: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

data class ProjectSnapshotSummary(
    val id: String,
    val projectId: String,
    val projectName: String,
    val reason: String,
    val savedAtMs: Long,
    val timeline: TimelineState
)

data class StudioTemplate(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String,
    val aspectRatio: AspectRatioPreset,
    val fps: Int,
    val defaultFilter: FilterPreset,
    val starterTitle: String,
    val starterSubtitle: String = "",
    val starterFont: TextFontOption,
    val starterAnimation: TextAnimationType,
    val starterAudioId: String? = null,
    val starterStickers: List<StickerOverlayItem> = emptyList(),
    val isCinematicCover: Boolean,
    val customTimeline: TimelineState? = null,
    val isCustom: Boolean = false
)

object TemplateCatalog {
    val templates: List<StudioTemplate> = listOf(
        StudioTemplate(
            id = "tpl_youtube_intro",
            title = "YouTube Intro",
            category = "YouTube",
            subtitle = "16:9 Widescreen • 60 FPS • Kinetic Title & Pop Badge",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            fps = 60,
            defaultFilter = FilterPreset.CINEMATIC,
            starterTitle = "CHANNEL INTRO",
            starterSubtitle = "Subscribe & Hit the Bell",
            starterFont = TextFontOption.BEBAS_NEUE,
            starterAnimation = TextAnimationType.WORD_BY_WORD,
            starterAudioId = "bgm_epic_horizon",
            starterStickers = listOf(
                StickerOverlayItem(
                    label = "Subscribe",
                    sourceType = StickerSourceType.BUILT_IN_BADGE,
                    assetKey = "badge_sub",
                    posX = 0.8f,
                    posY = 0.82f,
                    timelineStartMs = 400L,
                    durationMs = 2800L,
                    animation = StickerAnimationType.POP
                )
            ),
            isCinematicCover = true
        ),
        StudioTemplate(
            id = "tpl_youtube_shorts",
            title = "YouTube Shorts",
            category = "Short Form",
            subtitle = "9:16 Vertical • 60 FPS • Neon Elastic Opener",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            fps = 60,
            defaultFilter = FilterPreset.BRIGHT,
            starterTitle = "QUICK SHORT",
            starterSubtitle = "Watch Till The End",
            starterFont = TextFontOption.SPACE_GROTESK,
            starterAnimation = TextAnimationType.ELASTIC,
            starterAudioId = "bgm_lofi_pulse",
            starterStickers = listOf(
                StickerOverlayItem(
                    label = "Flame",
                    sourceType = StickerSourceType.EMOJI,
                    emoji = "🔥",
                    posX = 0.82f,
                    posY = 0.22f,
                    timelineStartMs = 0L,
                    durationMs = 3000L,
                    animation = StickerAnimationType.PULSE
                )
            ),
            isCinematicCover = true
        ),
        StudioTemplate(
            id = "tpl_tiktok",
            title = "TikTok Beat Cut",
            category = "Short Form",
            subtitle = "9:16 Vertical • 30 FPS • Rhythmic Pulse & Typewriter",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            fps = 30,
            defaultFilter = FilterPreset.DRAMATIC,
            starterTitle = "POV: EDIT LIKE PRO",
            starterFont = TextFontOption.BEBAS_NEUE,
            starterAnimation = TextAnimationType.TYPEWRITER,
            starterAudioId = "bgm_lofi_pulse",
            starterStickers = listOf(
                StickerOverlayItem(
                    label = "4K",
                    sourceType = StickerSourceType.BUILT_IN_BADGE,
                    assetKey = "badge_4k",
                    posX = 0.18f,
                    posY = 0.14f,
                    timelineStartMs = 0L,
                    durationMs = 3500L,
                    animation = StickerAnimationType.FADE_IN
                )
            ),
            isCinematicCover = true
        ),
        StudioTemplate(
            id = "tpl_instagram_reels",
            title = "Instagram Reels",
            category = "Short Form",
            subtitle = "9:16 Vertical • 30 FPS • Aesthetic Neon Glow",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            fps = 30,
            defaultFilter = FilterPreset.PORTRAIT,
            starterTitle = "Aesthetic Reel",
            starterFont = TextFontOption.PLAYFAIR_DISPLAY,
            starterAnimation = TextAnimationType.LETTER_BY_LETTER,
            starterAudioId = "bgm_midnight_synth",
            isCinematicCover = false
        ),
        StudioTemplate(
            id = "tpl_travel_video",
            title = "Travel Video",
            category = "Lifestyle",
            subtitle = "16:9 Cinema • 60 FPS • Warm Golden Grade",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            fps = 60,
            defaultFilter = FilterPreset.WARM,
            starterTitle = "GOLDEN HORIZON",
            starterSubtitle = "Chapter 01 • Journey",
            starterFont = TextFontOption.PLAYFAIR_DISPLAY,
            starterAnimation = TextAnimationType.FADE_IN,
            starterAudioId = "bgm_midnight_synth",
            starterStickers = listOf(
                StickerOverlayItem(
                    label = "Compass",
                    sourceType = StickerSourceType.EMOJI,
                    emoji = "✈️",
                    posX = 0.5f,
                    posY = 0.2f,
                    timelineStartMs = 200L,
                    durationMs = 2800L,
                    animation = StickerAnimationType.FLOAT
                )
            ),
            isCinematicCover = false
        ),
        StudioTemplate(
            id = "tpl_cinematic_trailer",
            title = "Cinematic Trailer",
            category = "Cinema",
            subtitle = "16:9 Cinema • 24 FPS • Epic Film Look",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            fps = 24,
            defaultFilter = FilterPreset.FILM,
            starterTitle = "THE BEGINNING",
            starterSubtitle = "A SYPAYY STUDIO FILM",
            starterFont = TextFontOption.BEBAS_NEUE,
            starterAnimation = TextAnimationType.ZOOM,
            starterAudioId = "bgm_epic_horizon",
            isCinematicCover = true
        ),
        StudioTemplate(
            id = "tpl_photo_slideshow",
            title = "Photo Slideshow",
            category = "Slideshow",
            subtitle = "4:5 Feed • 30 FPS • Smooth Dissolves & Nature Grade",
            aspectRatio = AspectRatioPreset.RATIO_4_5,
            fps = 30,
            defaultFilter = FilterPreset.NATURE,
            starterTitle = "Memories Collection",
            starterFont = TextFontOption.INTER,
            starterAnimation = TextAnimationType.SLIDE_IN,
            starterAudioId = "bgm_midnight_synth",
            isCinematicCover = false
        ),
        StudioTemplate(
            id = "tpl_birthday_video",
            title = "Birthday Video",
            category = "Celebration",
            subtitle = "1:1 Square • 30 FPS • Warm Celebration & Party Stickers",
            aspectRatio = AspectRatioPreset.RATIO_1_1,
            fps = 30,
            defaultFilter = FilterPreset.BRIGHT,
            starterTitle = "HAPPY BIRTHDAY!",
            starterSubtitle = "Best Wishes Always",
            starterFont = TextFontOption.SPACE_GROTESK,
            starterAnimation = TextAnimationType.BOUNCE,
            starterAudioId = "bgm_lofi_pulse",
            starterStickers = listOf(
                StickerOverlayItem(
                    label = "Party",
                    sourceType = StickerSourceType.EMOJI,
                    emoji = "🎂",
                    posX = 0.5f,
                    posY = 0.22f,
                    timelineStartMs = 0L,
                    durationMs = 3500L,
                    animation = StickerAnimationType.BOUNCE
                )
            ),
            isCinematicCover = false
        ),
        StudioTemplate(
            id = "tpl_story_video",
            title = "Story Video",
            category = "Story",
            subtitle = "9:16 Story • 30 FPS • Minimal Live Badge",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            fps = 30,
            defaultFilter = FilterPreset.VINTAGE,
            starterTitle = "Daily Story",
            starterFont = TextFontOption.JETBRAINS_MONO,
            starterAnimation = TextAnimationType.SLIDE_RIGHT,
            starterAudioId = "bgm_midnight_synth",
            starterStickers = listOf(
                StickerOverlayItem(
                    label = "REC",
                    sourceType = StickerSourceType.BUILT_IN_BADGE,
                    assetKey = "badge_rec",
                    posX = 0.2f,
                    posY = 0.14f,
                    timelineStartMs = 0L,
                    durationMs = 4000L,
                    animation = StickerAnimationType.PULSE
                )
            ),
            isCinematicCover = true
        )
    )
}

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val exportedVideoDao: ExportedVideoDao,
    private val presetDao: StudioPresetDao? = null,
    private val snapshotDao: ProjectSnapshotDao? = null,
    private val directorDao: DirectorStudioDao? = null
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val allProjectsFlow: Flow<List<ProjectSummary>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toSummary() } }

    val allExportsFlow: Flow<List<ExportedVideoRecord>> =
        exportedVideoDao.observeAllExports().map { list -> list.map { it.toRecord() } }

    val savedScriptsFlow: Flow<List<GeneratedScript>>? =
        directorDao?.observeScripts()?.map { entities ->
            entities.mapNotNull { e ->
                runCatching { json.decodeFromString(GeneratedScript.serializer(), e.scriptJson) }.getOrNull()
            }
        }

    val savedStoryboardsFlow: Flow<List<SavedStoryboard>>? =
        directorDao?.observeStoryboards()?.map { entities ->
            entities.map { e ->
                val scenes = runCatching {
                    json.decodeFromString(ListSerializer(StoryboardScene.serializer()), e.scenesJson)
                }.getOrElse { emptyList() }
                SavedStoryboard(e.id, e.title, scenes, e.updatedAtMs)
            }
        }

    val savedThumbnailsFlow: Flow<List<ThumbnailProject>>? =
        directorDao?.observeThumbnails()?.map { entities ->
            entities.mapNotNull { e ->
                runCatching { json.decodeFromString(ThumbnailProject.serializer(), e.thumbnailJson) }.getOrNull()
            }
        }

    val customExportProfilesFlow: Flow<List<CustomExportProfile>>? =
        directorDao?.observeExportProfiles()?.map { entities ->
            entities.mapNotNull { e ->
                runCatching { json.decodeFromString(CustomExportProfile.serializer(), e.profileJson) }.getOrNull()
            }
        }

    val customTextPresetsFlow: Flow<List<CustomTextPreset>>? =
        presetDao?.observeTextPresets()?.map { list ->
            list.mapNotNull { entity ->
                runCatching {
                    val item = json.decodeFromString(TextOverlayItem.serializer(), entity.itemJson)
                    CustomTextPreset(entity.id, entity.name, item, entity.createdAtMs)
                }.getOrNull()
            }
        }

    val customColorPresetsFlow: Flow<List<CustomColorPreset>>? =
        presetDao?.observeColorPresets()?.map { list ->
            list.mapNotNull { entity ->
                runCatching {
                    json.decodeFromString(CustomColorPreset.serializer(), entity.presetJson)
                }.getOrNull()
            }
        }

    val customTemplatesFlow: Flow<List<StudioTemplate>>? =
        presetDao?.observeCustomTemplates()?.map { list ->
            list.map { entity ->
                val timeline = runCatching {
                    json.decodeFromString(TimelineState.serializer(), entity.timelineJson)
                }.getOrElse { TimelineState() }
                StudioTemplate(
                    id = entity.id,
                    title = entity.title,
                    category = "Custom",
                    subtitle = entity.subtitle,
                    aspectRatio = AspectRatioPreset.entries.firstOrNull { it.label == entity.aspectRatioLabel }
                        ?: AspectRatioPreset.RATIO_9_16,
                    fps = entity.fps,
                    defaultFilter = FilterPreset.ORIGINAL,
                    starterTitle = timeline.textOverlays.firstOrNull()?.text ?: entity.title,
                    starterFont = timeline.textOverlays.firstOrNull()?.font ?: TextFontOption.SPACE_GROTESK,
                    starterAnimation = timeline.textOverlays.firstOrNull()?.animation ?: TextAnimationType.POP_UP,
                    isCinematicCover = true,
                    customTimeline = timeline,
                    isCustom = true
                )
            }
        }

    fun observeProjectSnapshots(projectId: String): Flow<List<ProjectSnapshotSummary>>? {
        return snapshotDao?.observeSnapshots(projectId)?.map { entities ->
            entities.map { entity ->
                ProjectSnapshotSummary(
                    id = entity.id,
                    projectId = entity.projectId,
                    projectName = entity.projectName,
                    reason = entity.reason,
                    savedAtMs = entity.savedAtMs,
                    timeline = runCatching {
                        json.decodeFromString(TimelineState.serializer(), entity.timelineJson)
                    }.getOrElse { TimelineState() }
                )
            }
        }
    }

    suspend fun createProject(
        name: String,
        aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
        fps: Int = 30,
        template: StudioTemplate? = null
    ): VideoProject {
        val now = System.currentTimeMillis()
        val initialTimeline = buildTimelineFromTemplate(aspectRatio, fps, template)
        val project = VideoProject(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Untitled Project" },
            timeline = initialTimeline,
            isDraft = true,
            templateId = template?.id,
            createdAtMs = now,
            updatedAtMs = now
        )
        saveProject(project)
        return project
    }

    fun buildTimelineFromTemplate(
        aspectRatio: AspectRatioPreset,
        fps: Int,
        template: StudioTemplate?
    ): TimelineState {
        if (template == null) {
            return TimelineState(aspectRatio = aspectRatio, projectFps = fps)
        }
        if (template.customTimeline != null) {
            return template.customTimeline.copy(
                mainClips = template.customTimeline.mainClips.map { it.copy(id = UUID.randomUUID().toString()) },
                textOverlays = template.customTimeline.textOverlays.map { it.copy(id = UUID.randomUUID().toString()) },
                stickers = template.customTimeline.stickers.map { it.copy(id = UUID.randomUUID().toString()) }
            )
        }
        val texts = mutableListOf(
            TextOverlayItem(
                text = template.starterTitle,
                timelineStartMs = 0L,
                durationMs = 3200L,
                posX = 0.5f,
                posY = 0.45f,
                font = template.starterFont,
                animation = template.starterAnimation,
                neonGlowEnabled = template.id == "tpl_instagram_reels" || template.id == "tpl_youtube_shorts"
            )
        )
        if (template.starterSubtitle.isNotBlank()) {
            texts.add(
                TextOverlayItem(
                    text = template.starterSubtitle,
                    timelineStartMs = 450L,
                    durationMs = 2600L,
                    posX = 0.5f,
                    posY = 0.62f,
                    fontSizeSp = 18f,
                    textColorHex = 0xFF22D3EE,
                    font = TextFontOption.INTER,
                    animation = TextAnimationType.FADE_IN
                )
            )
        }
        return TimelineState(
            aspectRatio = template.aspectRatio,
            projectFps = template.fps,
            textOverlays = texts,
            stickers = template.starterStickers.map { it.copy(id = UUID.randomUUID().toString()) }
        )
    }

    suspend fun saveProject(project: VideoProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val entity = ProjectEntity(
            id = updated.id,
            name = updated.name,
            timelineJson = json.encodeToString(TimelineState.serializer(), updated.timeline),
            thumbnailPath = updated.thumbnailPath,
            durationMs = updated.timeline.totalDurationMs,
            aspectRatioLabel = updated.timeline.aspectRatio.label,
            isDraft = updated.isDraft,
            templateId = updated.templateId,
            createdAtMs = updated.createdAtMs,
            updatedAtMs = updated.updatedAtMs
        )
        projectDao.upsertProject(entity)
    }

    suspend fun saveRecoverySnapshot(project: VideoProject, reason: String = "Autosave") {
        val dao = snapshotDao ?: return
        val entity = ProjectSnapshotEntity(
            id = UUID.randomUUID().toString(),
            projectId = project.id,
            projectName = project.name,
            timelineJson = json.encodeToString(TimelineState.serializer(), project.timeline),
            reason = reason,
            savedAtMs = System.currentTimeMillis()
        )
        dao.insertSnapshot(entity)
        dao.pruneOldSnapshots(project.id)
    }

    suspend fun loadProject(projectId: String): VideoProject? {
        val entity = projectDao.getProjectById(projectId) ?: return null
        val timeline = runCatching {
            json.decodeFromString(TimelineState.serializer(), entity.timelineJson)
        }.getOrElse { TimelineState() }
        return VideoProject(
            id = entity.id,
            name = entity.name,
            timeline = timeline,
            thumbnailPath = entity.thumbnailPath,
            isDraft = entity.isDraft,
            templateId = entity.templateId,
            createdAtMs = entity.createdAtMs,
            updatedAtMs = entity.updatedAtMs
        )
    }

    suspend fun renameProject(projectId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        projectDao.renameProject(projectId, clean, System.currentTimeMillis())
    }

    suspend fun duplicateProject(projectId: String): VideoProject? {
        val original = loadProject(projectId) ?: return null
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            name = "${original.name} (Copy)",
            createdAtMs = now,
            updatedAtMs = now
        )
        saveProject(copy)
        return copy
    }

    suspend fun deleteProject(projectId: String) {
        projectDao.deleteProjectById(projectId)
    }

    suspend fun saveCustomTextPreset(name: String, item: TextOverlayItem) {
        val dao = presetDao ?: return
        val clean = name.trim().ifEmpty { "Text Preset" }
        dao.upsertTextPreset(
            CustomTextPresetEntity(
                id = UUID.randomUUID().toString(),
                name = clean,
                itemJson = json.encodeToString(TextOverlayItem.serializer(), item),
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomTextPreset(id: String) {
        presetDao?.deleteTextPreset(id)
    }

    suspend fun saveCustomColorPreset(preset: CustomColorPreset) {
        val dao = presetDao ?: return
        dao.upsertColorPreset(
            CustomColorPresetEntity(
                id = preset.id,
                name = preset.name,
                presetJson = json.encodeToString(CustomColorPreset.serializer(), preset),
                createdAtMs = preset.createdAtMs
            )
        )
    }

    suspend fun deleteCustomColorPreset(id: String) {
        presetDao?.deleteColorPreset(id)
    }

    suspend fun saveCustomTemplate(title: String, project: VideoProject) {
        val dao = presetDao ?: return
        val clean = title.trim().ifEmpty { "${project.name} Template" }
        dao.upsertCustomTemplate(
            CustomTemplateEntity(
                id = UUID.randomUUID().toString(),
                title = clean,
                subtitle = "${project.timeline.aspectRatio.label} • ${project.timeline.projectFps} FPS • Custom Template",
                aspectRatioLabel = project.timeline.aspectRatio.label,
                fps = project.timeline.projectFps,
                timelineJson = json.encodeToString(TimelineState.serializer(), project.timeline),
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomTemplate(id: String) {
        presetDao?.deleteCustomTemplate(id)
    }

    suspend fun recordExport(record: ExportedVideoRecord) {
        exportedVideoDao.insertExport(
            ExportedVideoEntity(
                id = record.id,
                projectId = record.projectId,
                title = record.title,
                filePath = record.filePath,
                durationMs = record.durationMs,
                fileSizeBytes = record.fileSizeBytes,
                resolutionLabel = record.resolutionLabel,
                frameRate = record.frameRate,
                createdAtMs = record.createdAtMs
            )
        )
    }

    suspend fun deleteExport(exportId: String) {
        exportedVideoDao.deleteExportById(exportId)
    }

    suspend fun saveGeneratedScript(script: GeneratedScript) {
        val dao = directorDao ?: return
        dao.upsertScript(
            GeneratedScriptEntity(
                id = script.id,
                title = script.videoTitle.ifBlank { script.category.label },
                category = script.category.label,
                scriptJson = json.encodeToString(GeneratedScript.serializer(), script),
                createdAtMs = script.createdAtMs
            )
        )
    }

    suspend fun deleteGeneratedScript(id: String) {
        directorDao?.deleteScript(id)
    }

    suspend fun saveStoryboard(id: String, title: String, scenes: List<StoryboardScene>) {
        val dao = directorDao ?: return
        dao.upsertStoryboard(
            StoryboardCollectionEntity(
                id = id,
                title = title.trim().ifEmpty { "Storyboard" },
                scenesJson = json.encodeToString(ListSerializer(StoryboardScene.serializer()), scenes),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteStoryboard(id: String) {
        directorDao?.deleteStoryboard(id)
    }

    suspend fun saveThumbnailProject(project: ThumbnailProject) {
        val dao = directorDao ?: return
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        dao.upsertThumbnail(
            ThumbnailProjectEntity(
                id = updated.id,
                projectId = updated.projectId,
                title = updated.title,
                thumbnailJson = json.encodeToString(ThumbnailProject.serializer(), updated),
                exportedImagePath = updated.exportedImagePath,
                updatedAtMs = updated.updatedAtMs
            )
        )
    }

    suspend fun deleteThumbnailProject(id: String) {
        directorDao?.deleteThumbnail(id)
    }

    suspend fun saveCustomExportProfile(profile: CustomExportProfile) {
        val dao = directorDao ?: return
        dao.upsertExportProfile(
            CustomExportProfileEntity(
                id = profile.id,
                name = profile.name,
                profileJson = json.encodeToString(CustomExportProfile.serializer(), profile),
                createdAtMs = profile.createdAtMs
            )
        )
    }

    suspend fun deleteCustomExportProfile(id: String) {
        directorDao?.deleteExportProfile(id)
    }

    private fun ProjectEntity.toSummary() = ProjectSummary(
        id = id,
        name = name,
        thumbnailPath = thumbnailPath,
        durationMs = durationMs,
        aspectRatioLabel = aspectRatioLabel,
        isDraft = isDraft,
        templateId = templateId,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    private fun ExportedVideoEntity.toRecord() = ExportedVideoRecord(
        id = id,
        projectId = projectId,
        title = title,
        filePath = filePath,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        resolutionLabel = resolutionLabel,
        frameRate = frameRate,
        createdAtMs = createdAtMs
    )
}

data class SavedStoryboard(
    val id: String,
    val title: String,
    val scenes: List<StoryboardScene>,
    val updatedAtMs: Long
)
