package com.example.sypayy.domain

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class MediaType {
    VIDEO,
    IMAGE,
    AUDIO
}

@Serializable
data class MediaAsset(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val frameRate: Int = 30,
    val hasAudio: Boolean = false,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class AspectRatioPreset(val label: String, val ratioWidth: Int, val ratioHeight: Int) {
    RATIO_9_16("9:16", 9, 16),
    RATIO_16_9("16:9", 16, 9),
    RATIO_1_1("1:1", 1, 1),
    RATIO_4_5("4:5", 4, 5),
    RATIO_3_4("3:4", 3, 4),
    CUSTOM("Custom", 16, 9);

    fun asFloat(customW: Int = ratioWidth, customH: Int = ratioHeight): Float {
        val w = if (this == CUSTOM) customW.coerceAtLeast(1) else ratioWidth
        val h = if (this == CUSTOM) customH.coerceAtLeast(1) else ratioHeight
        return w.toFloat() / h.toFloat()
    }
}

@Serializable
enum class TrackType(val label: String) {
    MAIN_VIDEO("Main Video"),
    VIDEO_OVERLAY("Video Overlay"),
    IMAGE_OVERLAY("Image Overlay"),
    STICKER("Stickers"),
    TEXT("Text"),
    SUBTITLE("Subtitles"),
    MUSIC("Music"),
    SFX("Sound FX"),
    VOICE_OVER("Voice-Over")
}

@Serializable
enum class TransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    ZOOM("Zoom"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    SLIDE_UP("Slide Up"),
    SLIDE_DOWN("Slide Down"),
    BLUR("Blur"),
    WIPE("Wipe"),
    SPIN("Spin")
}

@Serializable
data class TransitionSpec(
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 500L
)

@Serializable
enum class FilterPreset(val label: String, val category: String) {
    ORIGINAL("Original", "Basic"),
    CINEMATIC("Cinematic", "Cinematic"),
    NATURE("Nature", "Nature"),
    WARM("Warm", "Warm"),
    COLD("Cold", "Cold"),
    VINTAGE("Vintage", "Vintage"),
    BW("B&W", "Black and White"),
    PORTRAIT("Portrait", "Portrait"),
    DRAMATIC("Dramatic", "Dramatic"),
    BRIGHT("Bright", "Bright"),
    FILM("Film", "Film")
}

@Serializable
enum class VisualEffectType(val label: String) {
    BLUR("Blur"),
    GAUSSIAN_BLUR("Gaussian Blur"),
    GLOW("Glow"),
    VIGNETTE("Vignette"),
    RGB_SHIFT("RGB Shift"),
    GRAIN("Grain"),
    LIGHT_LEAK("Light Leak"),
    SHARPEN("Sharpen"),
    FADE("Fade"),
    COLOR_CORRECTION("Color Correction")
}

@Serializable
data class EffectSpec(
    val id: String = UUID.randomUUID().toString(),
    val type: VisualEffectType,
    val intensity: Float = 0.5f,
    val enabled: Boolean = true
)

@Serializable
data class ColorAdjustments(
    val brightness: Float = 0f,     // -1f .. 1f
    val contrast: Float = 0f,       // -1f .. 1f
    val saturation: Float = 0f,     // -1f .. 1f
    val exposure: Float = 0f,       // -1f .. 1f
    val temperature: Float = 0f,    // -1f .. 1f
    val tint: Float = 0f,           // -1f .. 1f
    val highlights: Float = 0f,     // -1f .. 1f
    val midtones: Float = 0f,       // -1f .. 1f
    val shadows: Float = 0f,        // -1f .. 1f
    val hueShift: Float = 0f,       // -180f .. 180f
    val luminance: Float = 0f,      // -1f .. 1f
    val sharpness: Float = 0f,      // 0f .. 1f
    val vignette: Float = 0f,       // 0f .. 1f
    val rgbCurves: RgbCurveSpec = RgbCurveSpec(),
    val lutName: String? = null,
    val lutPath: String? = null,
    val lutIntensity: Float = 1.0f
)

@Serializable
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

@Serializable
data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val name: String,
    val isImage: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val freezeFrameAtMs: Long = 0L,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val speed: Float = 1.0f,
    val speedPreset: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val speedCurve: List<SpeedCurvePoint> = emptyList(),
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val isReversed: Boolean = false,
    val scale: Float = 1.0f,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val opacity: Float = 1.0f,
    val crop: CropRect = CropRect(),
    val volume: Float = 1.0f, // 0f .. 2f
    val isMuted: Boolean = false,
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val effects: List<EffectSpec> = emptyList(),
    val transitionOut: TransitionSpec = TransitionSpec(),
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val mask: MaskSpec = MaskSpec(),
    val keyframeTracks: List<KeyframeTrack> = emptyList(),
    val isTemplateSlot: Boolean = false,
    val width: Int = 1080,
    val height: Int = 1920
) {
    val effectiveSourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val averageEffectiveSpeed: Float
        get() = if (speedCurve.size >= 2) {
            speedCurve.map { it.speed.coerceIn(0.25f, 4.0f) }.average().toFloat().coerceIn(0.25f, 4.0f)
        } else {
            speed.coerceIn(0.25f, 4.0f)
        }

    val timelineDurationMs: Long
        get() = if (isImage || isFreezeFrame) {
            effectiveSourceDurationMs
        } else {
            (effectiveSourceDurationMs / averageEffectiveSpeed).toLong().coerceAtLeast(100L)
        }

    val timelineEndMs: Long
        get() = timelineStartMs + timelineDurationMs
}

@Serializable
data class OverlayClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val name: String,
    val isVideo: Boolean = false,
    val sourceDurationMs: Long = 5000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 5000L,
    val timelineStartMs: Long = 0L,
    val posX: Float = 0.72f, // normalized 0..1 center
    val posY: Float = 0.24f, // normalized 0..1 center
    val widthFraction: Float = 0.32f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1.0f,
    val cornerRadiusDp: Float = 12f,
    val borderWidthDp: Float = 2f,
    val borderColorHex: Long = 0xFFFFFFFF,
    val shadowEnabled: Boolean = true,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: Long = 0xFF00D84A,
    val chromaKeyThreshold: Float = 0.34f,
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val mask: MaskSpec = MaskSpec(),
    val attachedMotionTrackId: String? = null,
    val keyframeTracks: List<KeyframeTrack> = emptyList(),
    val crop: CropRect = CropRect()
) {
    val effectiveChromaKey: ChromaKeyConfig
        get() = if (chromaKey.enabled) chromaKey else ChromaKeyConfig(
            enabled = chromaKeyEnabled,
            keyColorHex = chromaKeyColorHex,
            similarity = chromaKeyThreshold
        )

    val durationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(200L)

    val timelineEndMs: Long
        get() = timelineStartMs + durationMs
}

@Serializable
enum class TextAnimationType(val label: String) {
    NONE("None"),
    FADE_IN("Fade In"),
    FADE_OUT("Fade Out"),
    TYPEWRITER("Typewriter"),
    WORD_BY_WORD("Word by Word"),
    LETTER_BY_LETTER("Letter by Letter"),
    SLIDE_IN("Slide Up"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    POP_UP("Pop Up"),
    BOUNCE("Bounce"),
    ELASTIC("Elastic"),
    ZOOM("Zoom")
}

@Serializable
enum class TextFontOption(val label: String) {
    SPACE_GROTESK("Space Grotesk"),
    INTER("Inter"),
    JETBRAINS_MONO("JetBrains Mono"),
    PLAYFAIR_DISPLAY("Playfair Display"),
    BEBAS_NEUE("Bebas Neue"),
    SANS_SERIF("System Sans"),
    SERIF("System Serif")
}

@Serializable
enum class TextAlignOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "Sypayy Studio",
    val timelineStartMs: Long = 0L,
    val durationMs: Long = 3000L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDegrees: Float = 0f,
    val font: TextFontOption = TextFontOption.SPACE_GROTESK,
    val fontSizeSp: Float = 28f,
    val textColorHex: Long = 0xFFFFFFFF,
    val backgroundColorHex: Long = 0x00000000,
    val outlineEnabled: Boolean = true,
    val outlineColorHex: Long = 0xFF000000,
    val shadowEnabled: Boolean = true,
    val neonGlowEnabled: Boolean = false,
    val neonGlowColorHex: Long = 0xFF22D3EE,
    val animatedGradientEnabled: Boolean = false,
    val gradientStartColorHex: Long = 0xFF8B5CF6,
    val gradientEndColorHex: Long = 0xFF22D3EE,
    val alignment: TextAlignOption = TextAlignOption.CENTER,
    val letterSpacingSp: Float = 0.5f,
    val lineHeightMultiplier: Float = 1.2f,
    val opacity: Float = 1.0f,
    val animation: TextAnimationType = TextAnimationType.POP_UP,
    val animationDurationMs: Long = 700L,
    val attachedMotionTrackId: String? = null,
    val keyframeTracks: List<KeyframeTrack> = emptyList()
) {
    val timelineEndMs: Long
        get() = timelineStartMs + durationMs
}

@Serializable
enum class SubtitlePositionPreset(val label: String, val posY: Float) {
    TOP("Top", 0.14f),
    MIDDLE("Middle", 0.50f),
    BOTTOM("Bottom", 0.84f)
}

@Serializable
enum class SubtitleLanguageOption(val label: String, val bcp47Tag: String) {
    ENGLISH("English", "en-US"),
    TURKMEN("Türkmençe", "tk-TM"),
    RUSSIAN("Русский", "ru-RU"),
    TURKISH("Türkçe", "tr-TR")
}

@Serializable
data class SubtitleCue(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val posY: Float = 0.84f,
    val fontSizeSp: Float = 18f,
    val textColorHex: Long = 0xFFFFFFFF,
    val backgroundColorHex: Long = 0xAA101014,
    val wordHighlightEnabled: Boolean = false,
    val highlightColorHex: Long = 0xFF22D3EE,
    val font: TextFontOption = TextFontOption.INTER,
    val animation: TextAnimationType = TextAnimationType.NONE,
    val languageTag: String = "en-US"
)

@Serializable
enum class AudioTrackCategory(val label: String) {
    MUSIC("Music"),
    SFX("Sound FX"),
    VOICE_OVER("Voice-Over")
}

@Serializable
data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val name: String,
    val category: AudioTrackCategory,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val volume: Float = 1.0f, // 0f .. 2f (0% .. 200%)
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val speed: Float = 1.0f,
    val isMuted: Boolean = false,
    val waveformPeaks: List<Float> = emptyList(),
    val keyframeTracks: List<KeyframeTrack> = emptyList()
) {
    val durationMs: Long
        get() = ((trimEndMs - trimStartMs) / speed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(100L)

    val timelineEndMs: Long
        get() = timelineStartMs + durationMs
}

@Serializable
data class TimelineState(
    val mainClips: List<VideoClip> = emptyList(),
    val videoOverlays: List<OverlayClip> = emptyList(),
    val imageOverlays: List<OverlayClip> = emptyList(),
    val stickers: List<StickerOverlayItem> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val subtitles: List<SubtitleCue> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val motionTracks: List<MotionTrackPath> = emptyList(),
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val customAspectWidth: Int = 9,
    val customAspectHeight: Int = 16,
    val projectFps: Int = 30
) {
    val totalDurationMs: Long
        get() {
            val mainEnd = mainClips.maxOfOrNull { it.timelineEndMs } ?: 0L
            val voEnd = videoOverlays.maxOfOrNull { it.timelineEndMs } ?: 0L
            val ioEnd = imageOverlays.maxOfOrNull { it.timelineEndMs } ?: 0L
            val stickerEnd = stickers.maxOfOrNull { it.timelineEndMs } ?: 0L
            val textEnd = textOverlays.maxOfOrNull { it.timelineEndMs } ?: 0L
            val subEnd = subtitles.maxOfOrNull { it.endTimeMs } ?: 0L
            val audioEnd = audioClips.maxOfOrNull { it.timelineEndMs } ?: 0L
            return maxOf(mainEnd, voEnd, ioEnd, stickerEnd, textEnd, subEnd, audioEnd)
        }
}

@Serializable
data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val timeline: TimelineState = TimelineState(),
    val thumbnailPath: String? = null,
    val isDraft: Boolean = true,
    val templateId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class ResolutionPreset(val label: String, val shortSidePx: Int, val longSidePx: Int) {
    RES_480P("480p", 480, 854),
    RES_720P("720p", 720, 1280),
    RES_1080P("1080p", 1080, 1920),
    RES_1440P("1440p", 1440, 2560),
    RES_4K("4K", 2160, 3840)
}

@Serializable
enum class VideoCodecOption(val label: String, val mimeType: String) {
    H264("H.264 (AVC)", "video/avc"),
    H265("H.265 (HEVC)", "video/hevc")
}

@Serializable
enum class BitratePreset(val label: String, val bitsPerSecond: Int?) {
    AUTO("Automatic", null),
    LOW("Low (4 Mbps)", 4_000_000),
    MEDIUM("Medium (10 Mbps)", 10_000_000),
    HIGH("High (20 Mbps)", 20_000_000),
    CUSTOM("Custom", 12_000_000)
}

@Serializable
enum class SocialExportPreset(
    val label: String,
    val subtitle: String,
    val aspectRatio: AspectRatioPreset,
    val resolution: ResolutionPreset,
    val frameRate: Int,
    val bitratePreset: BitratePreset
) {
    YOUTUBE_1080P("YouTube 1080p", "16:9 • 1080p • 30 FPS", AspectRatioPreset.RATIO_16_9, ResolutionPreset.RES_1080P, 30, BitratePreset.HIGH),
    YOUTUBE_SHORTS("YouTube Shorts", "9:16 • 1080×1920 • 60 FPS", AspectRatioPreset.RATIO_9_16, ResolutionPreset.RES_1080P, 60, BitratePreset.MEDIUM),
    INSTAGRAM_REELS("Instagram Reels", "9:16 • 1080p • 30 FPS", AspectRatioPreset.RATIO_9_16, ResolutionPreset.RES_1080P, 30, BitratePreset.MEDIUM),
    TIKTOK("TikTok", "9:16 • 1080p • 30 FPS", AspectRatioPreset.RATIO_9_16, ResolutionPreset.RES_1080P, 30, BitratePreset.MEDIUM),
    INSTAGRAM_FEED_1_1("IG Feed 1:1", "1:1 • 1080×1080 • 30 FPS", AspectRatioPreset.RATIO_1_1, ResolutionPreset.RES_1080P, 30, BitratePreset.MEDIUM),
    INSTAGRAM_FEED_4_5("IG Feed 4:5", "4:5 • 1080×1350 • 30 FPS", AspectRatioPreset.RATIO_4_5, ResolutionPreset.RES_1080P, 30, BitratePreset.MEDIUM)
}

@Serializable
data class CustomExportProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val aspectRatio: AspectRatioPreset,
    val config: ExportConfig,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class ExportConfig(
    val resolution: ResolutionPreset = ResolutionPreset.RES_1080P,
    val frameRate: Int = 30,
    val codec: VideoCodecOption = VideoCodecOption.H264,
    val bitratePreset: BitratePreset = BitratePreset.AUTO,
    val customBitrateMbps: Int = 12
)

@Serializable
data class ExportedVideoRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val resolutionLabel: String,
    val frameRate: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)
