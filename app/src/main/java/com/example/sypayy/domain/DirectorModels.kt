package com.example.sypayy.domain

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class TargetPlatform(
    val label: String,
    val aspectRatio: AspectRatioPreset,
    val recommendedFps: Int,
    val maxRecommendedSec: Int
) {
    YOUTUBE("YouTube", AspectRatioPreset.RATIO_16_9, 30, 600),
    YOUTUBE_SHORTS("YouTube Shorts", AspectRatioPreset.RATIO_9_16, 60, 60),
    INSTAGRAM_REELS("Instagram Reels", AspectRatioPreset.RATIO_9_16, 30, 90),
    TIKTOK("TikTok", AspectRatioPreset.RATIO_9_16, 30, 180),
    INSTAGRAM_FEED("Instagram Feed", AspectRatioPreset.RATIO_4_5, 30, 60),
    SQUARE_SOCIAL("Square 1:1", AspectRatioPreset.RATIO_1_1, 30, 60)
}

@Serializable
enum class DirectorVisualStyle(
    val label: String,
    val filterPreset: FilterPreset,
    val defaultTransition: TransitionType
) {
    CINEMATIC("Cinematic", FilterPreset.CINEMATIC, TransitionType.DISSOLVE),
    TRAVEL_WARM("Travel Warm", FilterPreset.WARM, TransitionType.FADE),
    DYNAMIC_PUNCH("Dynamic Shorts", FilterPreset.BRIGHT, TransitionType.ZOOM),
    DOCUMENTARY("Clean Natural", FilterPreset.NATURE, TransitionType.FADE),
    DRAMATIC("Dramatic Film", FilterPreset.DRAMATIC, TransitionType.SLIDE_LEFT),
    CARTOON_FUN("Playful Cartoon", FilterPreset.BRIGHT, TransitionType.SPIN),
    VINTAGE_VLOG("Vintage Vlog", FilterPreset.VINTAGE, TransitionType.DISSOLVE)
}

@Serializable
enum class MusicMoodPreference(val label: String, val trackId: String?) {
    AUTO("Auto Match", "bgm_midnight_synth"),
    UPBEAT_CHILL("Upbeat Lo-Fi", "bgm_lofi_pulse"),
    CINEMATIC_EPIC("Cinematic Horizon", "bgm_epic_horizon"),
    AMBIENT_SYNTH("Warm Synth", "bgm_midnight_synth"),
    NO_MUSIC("No Background Music", null)
}

@Serializable
data class DirectorConfig(
    val prompt: String = "",
    val targetPlatform: TargetPlatform = TargetPlatform.YOUTUBE_SHORTS,
    val targetDurationSec: Int = 30,
    val visualStyle: DirectorVisualStyle = DirectorVisualStyle.CINEMATIC,
    val musicPreference: MusicMoodPreference = MusicMoodPreference.AUTO,
    val subtitleLanguage: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH,
    val includeSubtitles: Boolean = true,
    val removeSilence: Boolean = true
)

@Serializable
enum class VideoOrientation(val label: String) {
    PORTRAIT("Portrait (9:16)"),
    LANDSCAPE("Landscape (16:9)"),
    SQUARE("Square (1:1)")
}

@Serializable
data class TimeRangeMs(
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

@Serializable
data class DetectedScene(
    val id: String = UUID.randomUUID().toString(),
    val clipUriString: String,
    val clipName: String,
    val sceneIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val averageLuma: Float = 0.5f,
    val contrastScore: Float = 0.5f,
    val isBlackFrame: Boolean = false,
    val isLowAudio: Boolean = false,
    val compositionNote: String = "Balanced exposure",
    val selected: Boolean = true,
    val orderIndex: Int = sceneIndex
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(100L)
}

@Serializable
data class ClipAnalysisReport(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val orientation: VideoOrientation,
    val hasAudio: Boolean,
    val averageRmsVolume: Float, // 0f .. 1f
    val peakVolume: Float,       // 0f .. 1f
    val silentSegmentsMs: List<TimeRangeMs> = emptyList(),
    val blackFrameTimestampsMs: List<Long> = emptyList(),
    val detectedScenes: List<DetectedScene> = emptyList(),
    val compositionSummary: String = "Measured brightness/contrast via sampled frames",
    val optionalVisionSummary: String? = null // Populated ONLY when user runs cloud vision AI
)

@Serializable
enum class MontageActionType(val label: String) {
    SET_ASPECT_RATIO("Aspect Ratio"),
    REORDER_AND_TRIM_SCENES("Scene Cuts & Order"),
    REMOVE_SILENCE_OR_BLACK("Silence / Black Cut"),
    APPLY_VISUAL_STYLE("Color & Filter"),
    ADD_TRANSITIONS("Transitions"),
    ADD_BACKGROUND_MUSIC("Background Music"),
    ADD_TITLE_INTRO("Intro Title"),
    ADD_SUBTITLES("Subtitle Timing")
}

@Serializable
data class MontageSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val actionType: MontageActionType,
    val title: String,
    val rationale: String,
    val targetClipIndex: Int? = null,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val parameter: String = "",
    val selected: Boolean = true,
    val rejected: Boolean = false
)

@Serializable
data class MontagePlan(
    val id: String = UUID.randomUUID().toString(),
    val summary: String,
    val targetPlatform: TargetPlatform,
    val recommendedAspectRatio: AspectRatioPreset,
    val visualStyle: DirectorVisualStyle,
    val suggestedTitle: String,
    val musicTrackId: String? = null,
    val suggestions: List<MontageSuggestion> = emptyList(),
    val scenes: List<DetectedScene> = emptyList(),
    val sourceInfo: String = "Local Frame Analysis + Studio Planner"
)

@Serializable
enum class ScriptCategory(val label: String) {
    YOUTUBE_VIDEO("YouTube Video"),
    YOUTUBE_SHORTS("YouTube Shorts"),
    EDUCATIONAL("Educational"),
    KIDS_ANIMATION("Children's Animation"),
    TRAVEL("Travel"),
    PRODUCT_PRESENTATION("Product Presentation"),
    SOCIAL_MEDIA("Social Media"),
    STORYTELLING("Storytelling")
}

@Serializable
data class ScriptScene(
    val sceneNumber: Int,
    val durationSec: Int = 5,
    val visualDescription: String = "",
    val voiceDialogue: String = "",
    val cameraDirection: String = "Medium shot, smooth pan",
    val subtitleText: String = ""
)

@Serializable
data class GeneratedScript(
    val id: String = UUID.randomUUID().toString(),
    val category: ScriptCategory = ScriptCategory.YOUTUBE_SHORTS,
    val language: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH,
    val audience: String = "General Creators",
    val tone: String = "Engaging",
    val videoTitle: String = "",
    val fullScript: String = "",
    val scenes: List<ScriptScene> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class StoryboardScene(
    val id: String = UUID.randomUUID().toString(),
    val sceneNumber: Int,
    val durationSec: Int = 4,
    val visualDescription: String = "",
    val characterDescription: String = "",
    val cameraMovement: String = "Static / Slow Push-In",
    val dialogueOrNarration: String = "",
    val soundEffectsSuggestion: String = "Soft Whoosh",
    val bgmSuggestion: String = "Warm Ambient Synth",
    val referenceImageUri: String? = null,
    val videoGenerationPrompt: String = ""
)

@Serializable
enum class ThumbnailShapeType(val label: String) {
    RECTANGLE("Rectangle"),
    PILL_BADGE("Badge Pill"),
    CIRCLE("Circle"),
    ARROW_ACCENT("Arrow Highlight")
}

@Serializable
enum class ThumbnailTextAlignment(val label: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

@Serializable
sealed interface ThumbnailElement {
    val id: String
    val normX: Float
    val normY: Float
    val rotationDegrees: Float
    val opacity: Float
    val visible: Boolean

    @Serializable
    data class TextElement(
        override val id: String = UUID.randomUUID().toString(),
        val text: String = "EPIC TITLE",
        override val normX: Float = 0.5f,
        override val normY: Float = 0.35f,
        val fontSizePx: Float = 96f,
        val colorHex: Long = 0xFFFFFFFF,
        val outlineColorHex: Long = 0xFF000000,
        val outlineWidthPx: Float = 10f,
        val shadowEnabled: Boolean = true,
        val backgroundEnabled: Boolean = false,
        val backgroundColorHex: Long = 0xCC111827,
        val backgroundCornerRadiusPx: Float = 24f,
        val backgroundPaddingPx: Float = 16f,
        val font: TextFontOption = TextFontOption.BEBAS_NEUE,
        val textAlignment: ThumbnailTextAlignment = ThumbnailTextAlignment.CENTER,
        val letterSpacing: Float = 0f,
        val lineSpacingMultiplier: Float = 1f,
        val lineSpacingExtraPx: Float = 0f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1f,
        override val visible: Boolean = true
    ) : ThumbnailElement

    @Serializable
    data class ShapeElement(
        override val id: String = UUID.randomUUID().toString(),
        val shapeType: ThumbnailShapeType = ThumbnailShapeType.PILL_BADGE,
        override val normX: Float = 0.5f,
        override val normY: Float = 0.72f,
        val widthFraction: Float = 0.34f,
        val heightFraction: Float = 0.14f,
        val fillColorHex: Long = 0xFF8B5CF6,
        val borderColorHex: Long = 0xFFFFFFFF,
        val borderWidthPx: Float = 4f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 0.92f,
        override val visible: Boolean = true
    ) : ThumbnailElement

    @Serializable
    data class StickerElement(
        override val id: String = UUID.randomUUID().toString(),
        val emoji: String = "🔥",
        override val normX: Float = 0.82f,
        override val normY: Float = 0.22f,
        val sizePx: Float = 128f,
        override val rotationDegrees: Float = 0f,
        override val opacity: Float = 1f,
        override val visible: Boolean = true
    ) : ThumbnailElement
}

@Serializable
data class ThumbnailBrushPoint(
    val x: Float,
    val y: Float
) {
    fun clamped(): ThumbnailBrushPoint = copy(
        x = x.coerceIn(0f, 1f),
        y = y.coerceIn(0f, 1f)
    )
}

@Serializable
data class ThumbnailBrushStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<ThumbnailBrushPoint>,
    val colorHex: Long = 0xFFFF3B30,
    val widthFraction: Float = 0.012f,
    val isEraser: Boolean = false
)

@Serializable
data class ThumbnailMaskStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<ThumbnailBrushPoint>,
    val widthFraction: Float = 0.035f
) {
    fun normalized(): ThumbnailMaskStroke = copy(
        points = points.map { it.clamped() },
        widthFraction = widthFraction.coerceIn(0.002f, 0.12f)
    )
}

@Serializable
data class ThumbnailProject(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String? = null,
    val title: String = "YouTube Thumbnail",
    val backgroundUriString: String? = null,
    val backgroundFrameTimeMs: Long = 0L,
    val backgroundRotationDegrees: Float = 0f,
    val backgroundZoom: Float = 1f,
    val backgroundOffsetX: Float = 0f,
    val backgroundOffsetY: Float = 0f,
    val backgroundIsVideo: Boolean = false,
    val backgroundFilter: FilterPreset = FilterPreset.CINEMATIC,
    val brightness: Float = 0f,
    val contrast: Float = 0.08f,
    val saturation: Float = 0.12f,
    val elements: List<ThumbnailElement> = listOf(
        ThumbnailElement.ShapeElement(),
        ThumbnailElement.TextElement()
    ),
    val brushStrokes: List<ThumbnailBrushStroke> = emptyList(),
    val backgroundMaskStrokes: List<ThumbnailMaskStroke> = emptyList(),
    val exportedImagePath: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class EditorCommandType {
    SET_BRIGHTNESS,
    SET_CONTRAST,
    SET_SATURATION,
    APPLY_FILTER,
    ADD_TEXT_OVERLAY,
    MOVE_TEXT_TO_BEGINNING,
    SET_ASPECT_RATIO,
    ADD_BACKGROUND_MUSIC,
    ADD_SUBTITLES_FROM_SPEECH,
    APPLY_TRANSITION,
    SPLIT_CLIP_AT_MS,
    TRIM_CLIP
}

@Serializable
data class EditorCommand(
    val id: String = UUID.randomUUID().toString(),
    val type: EditorCommandType,
    val summary: String,
    val clipIndex: Int? = null,
    val floatValue: Float? = null,
    val stringValue: String? = null,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val selected: Boolean = true
)

@Serializable
data class ProposedCommandBatch(
    val assistantReply: String,
    val commands: List<EditorCommand> = emptyList(),
    val warnings: List<String> = emptyList(),
    val fromCloudAi: Boolean = false
)

@Serializable
data class DirectorChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val proposedBatch: ProposedCommandBatch? = null,
    val isApplied: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)
