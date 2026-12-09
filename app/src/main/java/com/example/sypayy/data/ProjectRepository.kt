package com.example.sypayy.data

import com.example.sypayy.database.ExportedVideoDao
import com.example.sypayy.database.ExportedVideoEntity
import com.example.sypayy.database.ProjectDao
import com.example.sypayy.database.ProjectEntity
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.ExportedVideoRecord
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.VideoProject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

data class StudioTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val aspectRatio: AspectRatioPreset,
    val fps: Int,
    val defaultFilter: FilterPreset,
    val starterTitle: String,
    val starterFont: TextFontOption,
    val starterAnimation: TextAnimationType,
    val isCinematicCover: Boolean
)

object TemplateCatalog {
    val templates: List<StudioTemplate> = listOf(
        StudioTemplate(
            id = "tpl_neon_reel",
            title = "Neon Cinema Reel",
            subtitle = "9:16 Vertical • 30 FPS • Cinematic Grade",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            fps = 30,
            defaultFilter = FilterPreset.CINEMATIC,
            starterTitle = "NIGHT CITY",
            starterFont = TextFontOption.BEBAS_NEUE,
            starterAnimation = TextAnimationType.ZOOM,
            isCinematicCover = true
        ),
        StudioTemplate(
            id = "tpl_travel_vlog",
            title = "Golden Hour Vlog",
            subtitle = "16:9 Widescreen • 60 FPS • Warm Grade",
            aspectRatio = AspectRatioPreset.RATIO_16_9,
            fps = 60,
            defaultFilter = FilterPreset.WARM,
            starterTitle = "Road Trip",
            starterFont = TextFontOption.PLAYFAIR_DISPLAY,
            starterAnimation = TextAnimationType.FADE_IN,
            isCinematicCover = false
        ),
        StudioTemplate(
            id = "tpl_square_promo",
            title = "Social Square Promo",
            subtitle = "1:1 Square • 30 FPS • Dramatic",
            aspectRatio = AspectRatioPreset.RATIO_1_1,
            fps = 30,
            defaultFilter = FilterPreset.DRAMATIC,
            starterTitle = "NEW DROP",
            starterFont = TextFontOption.SPACE_GROTESK,
            starterAnimation = TextAnimationType.POP_UP,
            isCinematicCover = true
        ),
        StudioTemplate(
            id = "tpl_portrait_story",
            title = "Editorial Portrait",
            subtitle = "4:5 Feed • 24 FPS • Vintage Film",
            aspectRatio = AspectRatioPreset.RATIO_4_5,
            fps = 24,
            defaultFilter = FilterPreset.FILM,
            starterTitle = "Studio Cut",
            starterFont = TextFontOption.PLAYFAIR_DISPLAY,
            starterAnimation = TextAnimationType.SLIDE_IN,
            isCinematicCover = false
        )
    )
}

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val exportedVideoDao: ExportedVideoDao
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val allProjectsFlow: Flow<List<ProjectSummary>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toSummary() } }

    val allExportsFlow: Flow<List<ExportedVideoRecord>> =
        exportedVideoDao.observeAllExports().map { list -> list.map { it.toRecord() } }

    suspend fun createProject(
        name: String,
        aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
        fps: Int = 30,
        template: StudioTemplate? = null
    ): VideoProject {
        val now = System.currentTimeMillis()
        val starterText = if (template != null) {
            listOf(
                TextOverlayItem(
                    text = template.starterTitle,
                    timelineStartMs = 0L,
                    durationMs = 3000L,
                    font = template.starterFont,
                    animation = template.starterAnimation
                )
            )
        } else {
            emptyList()
        }
        val project = VideoProject(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Untitled Project" },
            timeline = TimelineState(
                aspectRatio = template?.aspectRatio ?: aspectRatio,
                projectFps = template?.fps ?: fps,
                textOverlays = starterText
            ),
            isDraft = true,
            templateId = template?.id,
            createdAtMs = now,
            updatedAtMs = now
        )
        saveProject(project)
        return project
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
