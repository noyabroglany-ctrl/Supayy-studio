package com.example.sypayy.domain

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class KeyframeProperty(val label: String, val minVal: Float, val maxVal: Float, val defaultVal: Float) {
    POS_X("Position X", 0f, 1f, 0.5f),
    POS_Y("Position Y", 0f, 1f, 0.5f),
    SCALE("Scale", 0.25f, 3.0f, 1.0f),
    ROTATION("Rotation", -360f, 360f, 0f),
    OPACITY("Opacity", 0f, 1f, 1.0f),
    VOLUME("Volume", 0f, 2f, 1.0f),
    BRIGHTNESS("Brightness", -1f, 1f, 0f),
    CONTRAST("Contrast", -1f, 1f, 0f),
    SATURATION("Saturation", -1f, 1f, 0f),
    MASK_POS_X("Mask X", 0f, 1f, 0.5f),
    MASK_POS_Y("Mask Y", 0f, 1f, 0.5f),
    MASK_WIDTH("Mask Width", 0.05f, 1f, 0.6f),
    MASK_HEIGHT("Mask Height", 0.05f, 1f, 0.6f),
    MASK_ROTATION("Mask Rotation", -180f, 180f, 0f)
}

@Serializable
enum class KeyframeInterpolation(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In-Out")
}

@Serializable
data class KeyframePoint(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long, // relative to clip start
    val value: Float,
    val interpolation: KeyframeInterpolation = KeyframeInterpolation.LINEAR
)

@Serializable
data class KeyframeTrack(
    val property: KeyframeProperty,
    val keyframes: List<KeyframePoint> = emptyList()
)

@Serializable
data class SpeedCurvePoint(
    val id: String = UUID.randomUUID().toString(),
    val normalizedTime: Float, // 0f .. 1f of source trim range
    val speed: Float // 0.25f .. 4.0f
)

@Serializable
enum class SpeedCurvePreset(val label: String) {
    NORMAL("Normal"),
    MONTAGE("Montage"),
    HERO("Hero Moment"),
    BULLET("Bullet Time"),
    JUMP_CUT("Jump Ramp"),
    FLASH_IN("Flash In"),
    FLASH_OUT("Flash Out"),
    CUSTOM("Custom Curve")
}

@Serializable
data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorHex: Long = 0xFF00D84A, // Green screen default
    val similarity: Float = 0.34f,       // 0.05f .. 0.85f
    val smoothness: Float = 0.14f,       // 0.0f .. 0.45f
    val spillSuppression: Float = 0.45f, // 0.0f .. 1.0f
    val backgroundColorHex: Long = 0x00000000,
    val backgroundUriString: String? = null
)

@Serializable
enum class MaskShape(val label: String) {
    NONE("None"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    LINEAR("Linear Split"),
    STAR("Star"),
    HEART("Heart")
}

@Serializable
data class MaskSpec(
    val shape: MaskShape = MaskShape.NONE,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val width: Float = 0.65f,
    val height: Float = 0.65f,
    val rotationDegrees: Float = 0f,
    val feather: Float = 0.08f,
    val inverted: Boolean = false
)

@Serializable
data class MotionTrackPoint(
    val timeMs: Long, // timeline time ms
    val normX: Float, // 0f .. 1f
    val normY: Float, // 0f .. 1f
    val boxWidth: Float = 0.18f,
    val boxHeight: Float = 0.18f
)

@Serializable
data class MotionTrackPath(
    val id: String = UUID.randomUUID().toString(),
    val clipId: String,
    val targetLabel: String = "Tracked Object",
    val points: List<MotionTrackPoint> = emptyList()
)

@Serializable
enum class StickerSourceType(val label: String) {
    BUILT_IN_BADGE("Studio Badge"),
    EMOJI("Emoji"),
    CUSTOM_IMAGE("Custom PNG/WEBP")
}

@Serializable
enum class StickerAnimationType(val label: String) {
    NONE("Static"),
    POP("Pop"),
    PULSE("Pulse"),
    SPIN("Spin"),
    FLOAT("Float"),
    BOUNCE("Bounce"),
    FADE_IN("Fade In")
}

@Serializable
data class StickerOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val sourceType: StickerSourceType,
    val assetKey: String = "",
    val emoji: String = "",
    val customUriString: String? = null,
    val timelineStartMs: Long = 0L,
    val durationMs: Long = 3500L,
    val posX: Float = 0.5f,
    val posY: Float = 0.35f,
    val scale: Float = 1.0f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1.0f,
    val animation: StickerAnimationType = StickerAnimationType.POP,
    val attachedMotionTrackId: String? = null,
    val keyframeTracks: List<KeyframeTrack> = emptyList()
) {
    val timelineEndMs: Long get() = timelineStartMs + durationMs
}

@Serializable
data class CurvePoint(
    val x: Float, // 0f .. 1f
    val y: Float  // 0f .. 1f
)

@Serializable
data class RgbCurveSpec(
    val master: List<CurvePoint> = defaultCurve(),
    val red: List<CurvePoint> = defaultCurve(),
    val green: List<CurvePoint> = defaultCurve(),
    val blue: List<CurvePoint> = defaultCurve()
) {
    companion object {
        fun defaultCurve(): List<CurvePoint> = listOf(
            CurvePoint(0f, 0f),
            CurvePoint(0.5f, 0.5f),
            CurvePoint(1f, 1f)
        )
    }
}

@Serializable
enum class SubtitleStylePreset(
    val label: String,
    val textColorHex: Long,
    val backgroundColorHex: Long,
    val fontSizeSp: Float
) {
    CLASSIC_DARK("Classic Dark", 0xFFFFFFFF, 0xCC101014, 18f),
    CINEMA_YELLOW("Cinema Yellow", 0xFFFACC15, 0x99000000, 19f),
    NEON_CYAN("Neon Cyan", 0xFF22D3EE, 0xCC19191F, 20f),
    MINIMAL_CLEAN("Minimal Clean", 0xFFFFFFFF, 0x00000000, 20f)
}

@Serializable
data class CustomTextPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val item: TextOverlayItem,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class CustomColorPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val filter: FilterPreset,
    val adjustments: ColorAdjustments,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class MissingMediaItem(
    val ownerId: String,
    val ownerLabel: String,
    val trackType: TrackType,
    val uriString: String
)

@Serializable
data class ProjectBackupPackage(
    val formatVersion: Int = 2,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val project: VideoProject
)
