package com.example.sypayy.director

import android.content.Context
import android.graphics.Bitmap
import com.example.sypayy.ai.AiProviderRegistry
import com.example.sypayy.ai.AiProviderType
import com.example.sypayy.ai.FirebaseGeminiImageProvider
import com.example.sypayy.ai.FirebaseGeminiTextProvider
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.ClipAnalysisReport
import com.example.sypayy.domain.DetectedScene
import com.example.sypayy.domain.DirectorConfig
import com.example.sypayy.domain.EditorCommand
import com.example.sypayy.domain.EditorCommandType
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.GeneratedScript
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MontageActionType
import com.example.sypayy.domain.MontagePlan
import com.example.sypayy.domain.MontageSuggestion
import com.example.sypayy.domain.ProposedCommandBatch
import com.example.sypayy.domain.ScriptCategory
import com.example.sypayy.domain.ScriptScene
import com.example.sypayy.domain.StoryboardScene
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.SubtitleStylePreset
import com.example.sypayy.domain.TargetPlatform
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TransitionSpec
import com.example.sypayy.domain.TransitionType
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.timeline.TimelineEngine
import com.example.sypayy.utils.StorageUtils
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ValidatedCommandsResult(
    val validCommands: List<EditorCommand>,
    val rejectedReasons: List<String>
)

object EditorCommandValidator {

    fun validate(commands: List<EditorCommand>, timeline: TimelineState): ValidatedCommandsResult {
        val valid = mutableListOf<EditorCommand>()
        val rejected = mutableListOf<String>()

        for (cmd in commands) {
            when (cmd.type) {
                EditorCommandType.SET_BRIGHTNESS,
                EditorCommandType.SET_CONTRAST,
                EditorCommandType.SET_SATURATION -> {
                    val v = cmd.floatValue
                    val idx = cmd.clipIndex ?: 0
                    when {
                        timeline.mainClips.isEmpty() -> rejected.add("${cmd.summary}: timeline has no video clips.")
                        idx !in timeline.mainClips.indices -> rejected.add("${cmd.summary}: clip index $idx out of bounds.")
                        v == null || v !in -1.0f..1.0f -> rejected.add("${cmd.summary}: color adjustment value must be -1.0..1.0.")
                        else -> valid.add(cmd)
                    }
                }
                EditorCommandType.APPLY_FILTER -> {
                    val preset = cmd.stringValue?.let { name ->
                        FilterPreset.entries.firstOrNull { it.name.equals(name, true) || it.label.equals(name, true) }
                    }
                    when {
                        timeline.mainClips.isEmpty() -> rejected.add("${cmd.summary}: timeline has no clips for filter.")
                        preset == null -> rejected.add("${cmd.summary}: unknown filter '${cmd.stringValue}'.")
                        else -> valid.add(cmd.copy(stringValue = preset.name))
                    }
                }
                EditorCommandType.ADD_TEXT_OVERLAY -> {
                    val txt = cmd.stringValue?.trim().orEmpty()
                    if (txt.isEmpty()) rejected.add("${cmd.summary}: empty text overlay.")
                    else valid.add(cmd.copy(stringValue = txt.take(120)))
                }
                EditorCommandType.MOVE_TEXT_TO_BEGINNING -> {
                    if (timeline.textOverlays.isEmpty()) rejected.add("${cmd.summary}: no text overlays exist on timeline.")
                    else valid.add(cmd)
                }
                EditorCommandType.SET_ASPECT_RATIO -> {
                    val ratio = cmd.stringValue?.let { lbl ->
                        AspectRatioPreset.entries.firstOrNull { it.label == lbl || it.name.equals(lbl, true) }
                    }
                    if (ratio == null) rejected.add("${cmd.summary}: unsupported aspect ratio '${cmd.stringValue}'.")
                    else valid.add(cmd.copy(stringValue = ratio.label))
                }
                EditorCommandType.ADD_BACKGROUND_MUSIC -> valid.add(cmd)
                EditorCommandType.ADD_SUBTITLES_FROM_SPEECH -> valid.add(cmd)
                EditorCommandType.APPLY_TRANSITION -> {
                    val tr = cmd.stringValue?.let { n ->
                        TransitionType.entries.firstOrNull { it.name.equals(n, true) || it.label.equals(n, true) }
                    }
                    when {
                        timeline.mainClips.isEmpty() -> rejected.add("${cmd.summary}: no clips on timeline.")
                        tr == null -> rejected.add("${cmd.summary}: unknown transition '${cmd.stringValue}'.")
                        else -> valid.add(cmd.copy(stringValue = tr.name))
                    }
                }
                EditorCommandType.SPLIT_CLIP_AT_MS -> {
                    val ms = cmd.startMs
                    if (ms == null || ms < 120L || ms >= timeline.totalDurationMs - 120L) {
                        rejected.add("${cmd.summary}: split timestamp out of timeline range.")
                    } else {
                        valid.add(cmd)
                    }
                }
                EditorCommandType.TRIM_CLIP -> {
                    val idx = cmd.clipIndex ?: 0
                    val s = cmd.startMs
                    val e = cmd.endMs
                    val clip = timeline.mainClips.getOrNull(idx)
                    if (clip == null || s == null || e == null || s < 0L || e <= s + 200L || e > clip.sourceDurationMs) {
                        rejected.add("${cmd.summary}: trim bounds invalid for clip.")
                    } else {
                        valid.add(cmd)
                    }
                }
            }
        }
        return ValidatedCommandsResult(valid, rejected)
    }

    fun applyValidatedCommands(
        state: TimelineState,
        commands: List<EditorCommand>,
        selectedClipId: String? = null
    ): TimelineState {
        var next = state
        for (cmd in commands.filter { it.selected }) {
            val targetId = selectedClipId?.takeIf { id -> next.mainClips.any { it.id == id } }
                ?: next.mainClips.getOrNull(cmd.clipIndex ?: 0)?.id
                ?: next.mainClips.firstOrNull()?.id

            next = when (cmd.type) {
                EditorCommandType.SET_BRIGHTNESS -> if (targetId == null) next else {
                    TimelineEngine.updateMainClip(next, targetId) { c ->
                        c.copy(adjustments = c.adjustments.copy(brightness = (cmd.floatValue ?: 0.25f).coerceIn(-1f, 1f)))
                    }
                }
                EditorCommandType.SET_CONTRAST -> if (targetId == null) next else {
                    TimelineEngine.updateMainClip(next, targetId) { c ->
                        c.copy(adjustments = c.adjustments.copy(contrast = (cmd.floatValue ?: 0.2f).coerceIn(-1f, 1f)))
                    }
                }
                EditorCommandType.SET_SATURATION -> if (targetId == null) next else {
                    TimelineEngine.updateMainClip(next, targetId) { c ->
                        c.copy(adjustments = c.adjustments.copy(saturation = (cmd.floatValue ?: 0.2f).coerceIn(-1f, 1f)))
                    }
                }
                EditorCommandType.APPLY_FILTER -> {
                    val preset = FilterPreset.entries.firstOrNull { it.name == cmd.stringValue }
                    if (targetId == null || preset == null) next else {
                        TimelineEngine.updateMainClip(next, targetId) { it.copy(filter = preset) }
                    }
                }
                EditorCommandType.ADD_TEXT_OVERLAY -> {
                    val item = TextOverlayItem(
                        text = cmd.stringValue ?: "Sypayy Studio",
                        timelineStartMs = cmd.startMs ?: 0L,
                        durationMs = ((cmd.endMs ?: 3200L) - (cmd.startMs ?: 0L)).coerceIn(800L, 12000L),
                        posX = 0.5f,
                        posY = 0.35f,
                        font = TextFontOption.BEBAS_NEUE,
                        animation = TextAnimationType.POP_UP
                    )
                    next.copy(textOverlays = next.textOverlays + item)
                }
                EditorCommandType.MOVE_TEXT_TO_BEGINNING -> {
                    if (next.textOverlays.isEmpty()) next else {
                        val first = next.textOverlays.first().copy(timelineStartMs = 0L)
                        next.copy(textOverlays = listOf(first) + next.textOverlays.drop(1))
                    }
                }
                EditorCommandType.SET_ASPECT_RATIO -> {
                    val ratio = AspectRatioPreset.entries.firstOrNull { it.label == cmd.stringValue }
                    if (ratio != null) next.copy(aspectRatio = ratio) else next
                }
                EditorCommandType.SPLIT_CLIP_AT_MS -> {
                    val ms = cmd.startMs ?: 0L
                    TimelineEngine.splitMainClipAtPlayhead(next, ms)
                }
                EditorCommandType.TRIM_CLIP -> {
                    val target = next.mainClips.getOrNull(cmd.clipIndex ?: 0)
                    if (target != null && cmd.startMs != null && cmd.endMs != null) {
                        TimelineEngine.trimMainClip(next, target.id, cmd.startMs, cmd.endMs)
                    } else next
                }
                EditorCommandType.APPLY_TRANSITION -> {
                    val tr = TransitionType.entries.firstOrNull { it.name == cmd.stringValue } ?: TransitionType.DISSOLVE
                    if (targetId == null) next else {
                        TimelineEngine.updateMainClip(next, targetId) {
                            it.copy(transitionOut = TransitionSpec(tr, 500L))
                        }
                    }
                }
                // Background music & Speech subtitles require async file I/O; handled by caller hook after state apply.
                EditorCommandType.ADD_BACKGROUND_MUSIC,
                EditorCommandType.ADD_SUBTITLES_FROM_SPEECH -> next
            }
        }
        return next
    }

    /**
     * Deterministic offline intent parser used ONLY when cloud AI is disabled/offline.
     */
    fun parseOfflineCommands(prompt: String, timeline: TimelineState): ProposedCommandBatch {
        val lower = prompt.lowercase()
        val cmds = mutableListOf<EditorCommand>()
        val targetClip = timeline.mainClips.firstOrNull()

        if ("bright" in lower || "lighter" in lower || "exposure" in lower) {
            val currentB = targetClip?.adjustments?.brightness ?: 0f
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.SET_BRIGHTNESS,
                    summary = "Increase brightness to +0.28",
                    clipIndex = 0,
                    floatValue = (currentB + 0.28f).coerceIn(-0.8f, 0.8f)
                )
            )
        }
        if ("darker" in lower || "dim" in lower) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.SET_BRIGHTNESS,
                    summary = "Lower brightness to -0.22",
                    clipIndex = 0,
                    floatValue = -0.22f
                )
            )
        }
        if ("cinematic" in lower) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.APPLY_FILTER,
                    summary = "Apply Cinematic color filter",
                    clipIndex = 0,
                    stringValue = FilterPreset.CINEMATIC.name
                )
            )
        }
        if ("vertical" in lower || "9:16" in lower || "shorts" in lower || "reels" in lower || "tiktok" in lower) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.SET_ASPECT_RATIO,
                    summary = "Switch aspect ratio to 9:16 vertical",
                    stringValue = AspectRatioPreset.RATIO_9_16.label
                )
            )
        } else if ("youtube" in lower || "16:9" in lower || "horizontal" in lower || "landscape" in lower) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.SET_ASPECT_RATIO,
                    summary = "Switch aspect ratio to 16:9 widescreen",
                    stringValue = AspectRatioPreset.RATIO_16_9.label
                )
            )
        }
        if ("intro" in lower || "title" in lower && "move" !in lower) {
            val titleText = if ("cinematic" in lower) "CINEMA INTRO" else "SYPAYY STUDIO"
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.ADD_TEXT_OVERLAY,
                    summary = "Add \"$titleText\" intro title overlay at 0s",
                    stringValue = titleText,
                    startMs = 0L,
                    endMs = 3000L
                )
            )
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.APPLY_TRANSITION,
                    summary = "Add smooth Dissolve transition",
                    clipIndex = 0,
                    stringValue = TransitionType.DISSOLVE.name
                )
            )
        }
        if ("move" in lower && "title" in lower && ("beginning" in lower || "start" in lower)) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.MOVE_TEXT_TO_BEGINNING,
                    summary = "Move first title overlay to 00:00 start"
                )
            )
        }
        if ("music" in lower || "bgm" in lower || "soundtrack" in lower) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.ADD_BACKGROUND_MUSIC,
                    summary = "Add royalty-free Studio Background Music with auto ducking",
                    stringValue = "bgm_midnight_synth"
                )
            )
        }
        if ("subtitle" in lower || "caption" in lower) {
            cmds.add(
                EditorCommand(
                    type = EditorCommandType.ADD_SUBTITLES_FROM_SPEECH,
                    summary = "Detect voiced audio slots & add editable subtitle cues"
                )
            )
        }

        val validated = validate(cmds, timeline)
        val reply = if (validated.validCommands.isNotEmpty()) {
            "Offline Director parsed ${validated.validCommands.size} command(s). Review and tap Apply Selected to update your timeline."
        } else {
            "Offline Director couldn't match a safe timeline command from that request (or required clips/titles are missing). Try: 'Make this clip brighter', 'Make the video vertical', 'Add background music', 'Add subtitles', or enable Cloud Gemini."
        }
        return ProposedCommandBatch(
            assistantReply = reply,
            commands = validated.validCommands,
            warnings = validated.rejectedReasons,
            fromCloudAi = false
        )
    }
}

class AiDirectorEngine(
    private val context: Context,
    private val textProvider: FirebaseGeminiTextProvider = FirebaseGeminiTextProvider(),
    private val imageProvider: FirebaseGeminiImageProvider = FirebaseGeminiImageProvider(),
    private val musicAssistant: AiMusicAssistant = AiMusicAssistant(context),
    private val providerRegistry: AiProviderRegistry? = null
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class GeminiDirectorResponse(
        val summary: String = "",
        val suggestedTitle: String = "Sypayy Cut",
        val filterName: String = "CINEMATIC",
        val transitionName: String = "DISSOLVE",
        val addTitleIntro: Boolean = true,
        val introSubtitleText: String = "",
        val clipGuidance: String = ""
    )

    @Serializable
    private data class GeminiScriptResponse(
        val videoTitle: String = "",
        val fullScript: String = "",
        val scenes: List<ScriptScene> = emptyList()
    )

    @Serializable
    private data class GeminiCommandListDto(
        val assistantReply: String = "",
        val commands: List<GeminiCommandItemDto> = emptyList()
    )

    @Serializable
    private data class GeminiCommandItemDto(
        val type: String = "",
        val summary: String = "",
        val clipIndex: Int? = null,
        val floatValue: Float? = null,
        val stringValue: String? = null,
        val startMs: Long? = null,
        val endMs: Long? = null
    )

    suspend fun generateMontagePlan(
        config: DirectorConfig,
        assets: List<MediaAsset>,
        reports: List<ClipAnalysisReport>,
        allowCloudAi: Boolean,
        onStreamChars: (Int) -> Unit = {}
    ): MontagePlan {
        val baseSuggestions = mutableListOf<MontageSuggestion>()
        baseSuggestions.add(
            MontageSuggestion(
                actionType = MontageActionType.SET_ASPECT_RATIO,
                title = "Set Aspect Ratio to ${config.targetPlatform.aspectRatio.label}",
                rationale = "Matches ${config.targetPlatform.label} standard (${config.targetPlatform.recommendedFps} FPS).",
                parameter = config.targetPlatform.aspectRatio.label
            )
        )

        val totalAnalyzedDur = reports.sumOf { it.durationMs }
        val targetDurMs = config.targetDurationSec * 1000L
        if (reports.isNotEmpty()) {
            baseSuggestions.add(
                MontageSuggestion(
                    actionType = MontageActionType.REORDER_AND_TRIM_SCENES,
                    title = "Assemble Selected Scenes (~${config.targetDurationSec}s pacing)",
                    rationale = "Total source media ${(totalAnalyzedDur / 1000)}s across ${reports.sumOf { it.detectedScenes.size }} detected scenes.",
                    parameter = targetDurMs.toString()
                )
            )
        }

        if (config.removeSilence && reports.any { it.blackFrameTimestampsMs.isNotEmpty() || it.silentSegmentsMs.isNotEmpty() }) {
            baseSuggestions.add(
                MontageSuggestion(
                    actionType = MontageActionType.REMOVE_SILENCE_OR_BLACK,
                    title = "Exclude Black Frames & Low-Audio Gaps",
                    rationale = "Local analyzer flagged black frames/silence; keeps pacing crisp."
                )
            )
        }

        baseSuggestions.add(
            MontageSuggestion(
                actionType = MontageActionType.APPLY_VISUAL_STYLE,
                title = "Apply ${config.visualStyle.label} Color Grade",
                rationale = "Sets ${config.visualStyle.filterPreset.label} preset cleanly across clips.",
                parameter = config.visualStyle.filterPreset.name
            )
        )

        if (assets.size >= 2 || reports.sumOf { it.detectedScenes.size } >= 2) {
            baseSuggestions.add(
                MontageSuggestion(
                    actionType = MontageActionType.ADD_TRANSITIONS,
                    title = "Add ${config.visualStyle.defaultTransition.label} Transitions",
                    rationale = "Smoothly bridges scene cuts with 500ms transitions.",
                    parameter = config.visualStyle.defaultTransition.name
                )
            )
        }

        val musicRec = musicAssistant.recommendAudioPlan(
            timeline = TimelineState(aspectRatio = config.targetPlatform.aspectRatio),
            reports = reports,
            mood = config.musicPreference
        )
        if (musicRec != null) {
            baseSuggestions.add(
                MontageSuggestion(
                    actionType = MontageActionType.ADD_BACKGROUND_MUSIC,
                    title = "Add Royalty-Free Track: ${musicRec.bgmTrack.title}",
                    rationale = musicRec.rationale,
                    parameter = musicRec.bgmTrack.id
                )
            )
        }

        var suggestedTitle = if (config.prompt.isNotBlank()) {
            config.prompt.trim().split(Regex("\\s+")).take(5).joinToString(" ").uppercase()
        } else {
            "${config.visualStyle.label.uppercase()} CUT"
        }
        var summary = "Local analyzer built a ${config.targetDurationSec}s ${config.targetPlatform.label} plan across ${reports.size} clip(s)."
        var sourceInfo = "Local Frame & Audio Analysis (Offline Ready)"

        if (allowCloudAi && (providerRegistry?.isNetworkOnline() != false)) {
            val schema = Schema.obj(
                properties = mapOf(
                    "summary" to Schema.string(),
                    "suggestedTitle" to Schema.string(),
                    "filterName" to Schema.enumeration(FilterPreset.entries.map { it.name }),
                    "transitionName" to Schema.enumeration(TransitionType.entries.map { it.name }),
                    "addTitleIntro" to Schema.boolean(),
                    "introSubtitleText" to Schema.string(),
                    "clipGuidance" to Schema.string()
                )
            )
            val clipText = reports.joinToString("\n") {
                "- ${it.displayName}: ${it.durationMs / 1000}s, ${it.width}x${it.height}, ${it.detectedScenes.size} scenes, audio=${it.hasAudio}"
            }
            val aiPrompt = """
                You are Sypayy AI Video Director.
                User goal: "${config.prompt.ifBlank { "Create a polished montage" }}"
                Target platform: ${config.targetPlatform.label} (${config.targetPlatform.aspectRatio.label})
                Target duration: ${config.targetDurationSec}s
                Visual style: ${config.visualStyle.label}
                Subtitle language: ${config.subtitleLanguage.label}
                Analyzed local clips:
                $clipText

                Provide a short catchy title overlay (max 4 words), plan summary, filterPreset, transitionType, and whether to place an intro title & subtitle hook.
            """.trimIndent()

            val t0 = System.currentTimeMillis()
            val res = textProvider.generateStructuredJson(aiPrompt, schema, 2048, onStreamChars)
            providerRegistry?.recordCall(
                type = AiProviderType.GEMINI_TEXT,
                latencyMs = System.currentTimeMillis() - t0,
                success = res.isSuccess,
                errorMessage = res.exceptionOrNull()?.localizedMessage
            )
            res.getOrNull()?.let { raw ->
                runCatching { json.decodeFromString(GeminiDirectorResponse.serializer(), raw) }.getOrNull()?.let { parsed ->
                    if (parsed.suggestedTitle.isNotBlank()) suggestedTitle = parsed.suggestedTitle.take(40)
                    if (parsed.summary.isNotBlank()) summary = "${parsed.summary}\n${parsed.clipGuidance}".trim()
                    sourceInfo = "Firebase AI Logic (Gemini) + Local Frame Analysis"
                }
            }
        }

        baseSuggestions.add(
            MontageSuggestion(
                actionType = MontageActionType.ADD_TITLE_INTRO,
                title = "Place Intro Title: \"$suggestedTitle\"",
                rationale = "Opening hook overlay in the first 3 seconds.",
                parameter = suggestedTitle
            )
        )

        if (config.includeSubtitles) {
            baseSuggestions.add(
                MontageSuggestion(
                    actionType = MontageActionType.ADD_SUBTITLES,
                    title = "Prepare ${config.subtitleLanguage.label} Subtitle Track",
                    rationale = "Detects voiced segments or places editable subtitle placeholders.",
                    parameter = config.subtitleLanguage.name
                )
            )
        }

        return MontagePlan(
            summary = summary,
            targetPlatform = config.targetPlatform,
            recommendedAspectRatio = config.targetPlatform.aspectRatio,
            visualStyle = config.visualStyle,
            suggestedTitle = suggestedTitle,
            musicTrackId = musicRec?.bgmTrack?.id,
            suggestions = baseSuggestions,
            scenes = reports.flatMap { it.detectedScenes },
            sourceInfo = sourceInfo
        )
    }

    suspend fun applyMontagePlanToTimeline(
        baseTimeline: TimelineState,
        plan: MontagePlan,
        assets: List<MediaAsset>,
        reports: List<ClipAnalysisReport>,
        config: DirectorConfig
    ): TimelineState {
        var next = baseTimeline
        val approved = plan.suggestions.filter { it.selected && !it.rejected }
        val activeTypes = approved.map { it.actionType }.toSet()

        if (MontageActionType.SET_ASPECT_RATIO in activeTypes) {
            next = next.copy(
                aspectRatio = plan.recommendedAspectRatio,
                projectFps = plan.targetPlatform.recommendedFps
            )
        }

        val selectedScenes = plan.scenes.filter { it.selected }.sortedBy { it.orderIndex }
        if (MontageActionType.REORDER_AND_TRIM_SCENES in activeTypes && selectedScenes.isNotEmpty()) {
            val assetByUri = assets.associateBy { it.uriString }
            val maxTotalMs = (config.targetDurationSec.coerceIn(5, 600) * 1000L)
            var runningMs = 0L
            val builtClips = mutableListOf<VideoClip>()
            for (scene in selectedScenes) {
                val asset = assetByUri[scene.clipUriString] ?: continue
                if (runningMs >= maxTotalMs) break
                val dur = scene.durationMs.coerceAtMost(maxTotalMs - runningMs).coerceAtLeast(300L)
                builtClips.add(
                    VideoClip(
                        uriString = asset.uriString,
                        name = "${asset.displayName} #${scene.sceneIndex + 1}",
                        isImage = asset.mediaType == com.example.sypayy.domain.MediaType.IMAGE,
                        sourceDurationMs = asset.durationMs.coerceAtLeast(dur),
                        trimStartMs = scene.startMs.coerceIn(0L, (asset.durationMs - 200L).coerceAtLeast(0L)),
                        trimEndMs = (scene.startMs + dur).coerceAtMost(asset.durationMs.coerceAtLeast(dur)),
                        width = asset.width.takeIf { it > 0 } ?: 1080,
                        height = asset.height.takeIf { it > 0 } ?: 1920
                    )
                )
                runningMs += dur
            }
            if (builtClips.isNotEmpty()) {
                next = next.copy(mainClips = TimelineEngine.reflowMainTrack(builtClips))
            }
        } else if (next.mainClips.isEmpty() && assets.isNotEmpty()) {
            assets.forEach { a -> next = TimelineEngine.addAssetToTimeline(next, a) }
        }

        if (MontageActionType.APPLY_VISUAL_STYLE in activeTypes) {
            next = next.copy(
                mainClips = next.mainClips.map { it.copy(filter = plan.visualStyle.filterPreset) }
            )
        }

        if (MontageActionType.ADD_TRANSITIONS in activeTypes && next.mainClips.size >= 2) {
            next = next.copy(
                mainClips = next.mainClips.mapIndexed { idx, clip ->
                    if (idx < next.mainClips.lastIndex) {
                        clip.copy(transitionOut = TransitionSpec(plan.visualStyle.defaultTransition, 500L))
                    } else clip
                }
            )
        }

        if (MontageActionType.ADD_TITLE_INTRO in activeTypes && plan.suggestedTitle.isNotBlank()) {
            val titleItem = TextOverlayItem(
                text = plan.suggestedTitle,
                timelineStartMs = 0L,
                durationMs = 3000L.coerceAtMost(next.totalDurationMs.coerceAtLeast(3000L)),
                posX = 0.5f,
                posY = 0.36f,
                font = TextFontOption.BEBAS_NEUE,
                animation = TextAnimationType.POP_UP
            )
            next = next.copy(textOverlays = next.textOverlays + titleItem)
        }

        if (MontageActionType.ADD_BACKGROUND_MUSIC in activeTypes) {
            val rec = musicAssistant.recommendAudioPlan(next, reports, config.musicPreference)
            if (rec != null) {
                next = musicAssistant.materializeRecommendation(next, rec, includeSfx = true)
            }
        }

        if (MontageActionType.ADD_SUBTITLES in activeTypes && next.subtitles.isEmpty()) {
            val clipCount = next.mainClips.size.coerceAtLeast(1)
            val slotCues = next.mainClips.take(6).mapIndexed { i, c ->
                SubtitleCue(
                    text = "[${config.subtitleLanguage.label}] Scene ${i + 1}: ${c.name}",
                    startTimeMs = c.timelineStartMs,
                    endTimeMs = (c.timelineStartMs + minOf(2500L, c.timelineDurationMs)).coerceAtLeast(c.timelineStartMs + 500L),
                    fontSizeSp = SubtitleStylePreset.CLASSIC_DARK.fontSizeSp,
                    textColorHex = SubtitleStylePreset.CLASSIC_DARK.textColorHex,
                    backgroundColorHex = SubtitleStylePreset.CLASSIC_DARK.backgroundColorHex,
                    languageTag = config.subtitleLanguage.bcp47Tag
                )
            }
            if (slotCues.isNotEmpty() && clipCount > 0) {
                next = next.copy(subtitles = slotCues)
            }
        }

        return next
    }

    suspend fun generateScript(
        topic: String,
        category: ScriptCategory,
        durationSec: Int,
        language: SubtitleLanguageOption,
        audience: String,
        tone: String,
        sceneCount: Int,
        allowCloudAi: Boolean,
        onStreamChars: (Int) -> Unit = {}
    ): Result<GeneratedScript> {
        val cleanTopic = topic.trim().ifEmpty { "${category.label} Story" }
        val clampedScenes = sceneCount.coerceIn(2, 12)

        if (!allowCloudAi || providerRegistry?.isNetworkOnline() == false) {
            return Result.success(
                buildOfflineScriptTemplate(cleanTopic, category, durationSec, language, audience, tone, clampedScenes)
            )
        }

        val schema = Schema.obj(
            properties = mapOf(
                "videoTitle" to Schema.string(),
                "fullScript" to Schema.string(),
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sceneNumber" to Schema.integer(),
                            "durationSec" to Schema.integer(),
                            "visualDescription" to Schema.string(),
                            "voiceDialogue" to Schema.string(),
                            "cameraDirection" to Schema.string(),
                            "subtitleText" to Schema.string()
                        )
                    )
                )
            )
        )
        val prompt = """
            Write a structured ${category.label} video script in ${language.label} (${language.bcp47Tag}).
            Topic: "$cleanTopic"
            Total Target Duration: ${durationSec}s
            Scene Count: $clampedScenes
            Target Audience: $audience
            Tone: $tone
            Return videoTitle, fullScript, and exactly $clampedScenes scenes with durationSec, visualDescription, voiceDialogue, cameraDirection, and concise subtitleText.
        """.trimIndent()

        val t0 = System.currentTimeMillis()
        val rawRes = textProvider.generateStructuredJson(prompt, schema, 8192, onStreamChars)
        providerRegistry?.recordCall(
            type = AiProviderType.GEMINI_TEXT,
            latencyMs = System.currentTimeMillis() - t0,
            success = rawRes.isSuccess,
            errorMessage = rawRes.exceptionOrNull()?.localizedMessage
        )
        val raw = rawRes.getOrElse { err ->
            return Result.failure(err)
        }
        val parsed = runCatching { json.decodeFromString(GeminiScriptResponse.serializer(), raw) }
            .getOrElse { return Result.failure(it) }

        return Result.success(
            GeneratedScript(
                category = category,
                language = language,
                audience = audience,
                tone = tone,
                videoTitle = parsed.videoTitle.ifBlank { cleanTopic },
                fullScript = parsed.fullScript,
                scenes = parsed.scenes.ifEmpty {
                    buildOfflineScriptTemplate(cleanTopic, category, durationSec, language, audience, tone, clampedScenes).scenes
                }
            )
        )
    }

    fun buildOfflineScriptTemplate(
        topic: String,
        category: ScriptCategory,
        durationSec: Int,
        language: SubtitleLanguageOption,
        audience: String,
        tone: String,
        sceneCount: Int
    ): GeneratedScript {
        val perSceneSec = (durationSec / sceneCount.coerceAtLeast(1)).coerceIn(2, 30)
        val scenes = (1..sceneCount).map { idx ->
            val role = when (idx) {
                1 -> "Hook / Opening"
                sceneCount -> "Outro & Call to Action"
                else -> "Key Beat ${idx - 1}"
            }
            ScriptScene(
                sceneNumber = idx,
                durationSec = perSceneSec,
                visualDescription = "$role shot showcasing $topic (${category.label})",
                voiceDialogue = if (idx == 1) "Welcome! Today we explore $topic." else "$role focused on $topic for $audience.",
                cameraDirection = if (idx == 1) "Dynamic push-in medium close-up" else "Smooth tracking shot",
                subtitleText = "$role: $topic"
            )
        }
        return GeneratedScript(
            category = category,
            language = language,
            audience = audience,
            tone = "$tone (Offline Template)",
            videoTitle = topic,
            fullScript = scenes.joinToString("\n\n") { "Scene ${it.sceneNumber}: ${it.voiceDialogue}" },
            scenes = scenes
        )
    }

    fun scriptToStoryboard(script: GeneratedScript): List<StoryboardScene> {
        return script.scenes.map { sc ->
            StoryboardScene(
                sceneNumber = sc.sceneNumber,
                durationSec = sc.durationSec.coerceIn(1, 60),
                visualDescription = sc.visualDescription,
                characterDescription = "Creator / Subject (${script.audience})",
                cameraMovement = sc.cameraDirection,
                dialogueOrNarration = sc.voiceDialogue,
                soundEffectsSuggestion = if (sc.sceneNumber == 1) "Cinema Whoosh + Pop" else "Soft Transition",
                bgmSuggestion = "Studio Ambient Bed",
                videoGenerationPrompt = "${sc.visualDescription}, ${sc.cameraDirection}, ${script.tone} lighting, cinematic 16:9"
            )
        }
    }

    fun exportScriptIntoTimeline(
        script: GeneratedScript,
        targetPlatform: TargetPlatform = TargetPlatform.YOUTUBE_SHORTS
    ): TimelineState {
        var cursorMs = 0L
        val texts = mutableListOf<TextOverlayItem>()
        val subs = mutableListOf<SubtitleCue>()

        script.scenes.forEach { scene ->
            val durMs = (scene.durationSec.coerceAtLeast(2) * 1000L)
            if (scene.sceneNumber == 1) {
                texts.add(
                    TextOverlayItem(
                        text = script.videoTitle.ifBlank { "SCRIPT PROJECT" },
                        timelineStartMs = 0L,
                        durationMs = minOf(3200L, durMs),
                        posX = 0.5f,
                        posY = 0.34f,
                        font = TextFontOption.BEBAS_NEUE,
                        animation = TextAnimationType.POP_UP
                    )
                )
            }
            subs.add(
                SubtitleCue(
                    text = scene.subtitleText.ifBlank { scene.voiceDialogue.take(65) },
                    startTimeMs = cursorMs,
                    endTimeMs = cursorMs + durMs,
                    languageTag = script.language.bcp47Tag
                )
            )
            cursorMs += durMs
        }

        return TimelineState(
            textOverlays = texts,
            subtitles = subs,
            aspectRatio = targetPlatform.aspectRatio,
            projectFps = targetPlatform.recommendedFps
        )
    }

    suspend fun generateStoryboardImage(
        sceneNumber: Int,
        prompt: String
    ): Result<String> {
        val t0 = System.currentTimeMillis()
        val res = imageProvider.generateImage16x9(prompt)
        providerRegistry?.recordCall(
            type = AiProviderType.GEMINI_IMAGE,
            latencyMs = System.currentTimeMillis() - t0,
            success = res.isSuccess,
            errorMessage = res.exceptionOrNull()?.localizedMessage
        )
        return res.mapCatching { bmp ->
            val dir = File(context.filesDir, "storyboard_images").apply { mkdirs() }
            val outFile = File(dir, "scene_${sceneNumber}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
            if (!bmp.isRecycled) bmp.recycle()
            android.net.Uri.fromFile(outFile).toString()
        }
    }

    fun exportStoryboardMarkdown(title: String, scenes: List<StoryboardScene>): String {
        val sb = StringBuilder("# Storyboard: $title\n\n")
        scenes.sortedBy { it.sceneNumber }.forEach { s ->
            sb.append("## Scene ${s.sceneNumber} (${s.durationSec}s)\n")
            sb.append("- **Visual:** ${s.visualDescription}\n")
            sb.append("- **Character:** ${s.characterDescription}\n")
            sb.append("- **Camera:** ${s.cameraMovement}\n")
            sb.append("- **Dialogue / Narration:** ${s.dialogueOrNarration}\n")
            sb.append("- **SFX / BGM:** ${s.soundEffectsSuggestion} | ${s.bgmSuggestion}\n")
            sb.append("- **Video Gen Prompt:** ${s.videoGenerationPrompt}\n\n")
        }
        return sb.toString()
    }

    fun exportStoryboardJson(scenes: List<StoryboardScene>): String {
        return json.encodeToString(ListSerializer(StoryboardScene.serializer()), scenes)
    }

    suspend fun chatWithDirector(
        userMessage: String,
        timeline: TimelineState,
        allowCloudAi: Boolean
    ): ProposedCommandBatch {
        if (!allowCloudAi || providerRegistry?.isNetworkOnline() == false) {
            return EditorCommandValidator.parseOfflineCommands(userMessage, timeline)
        }

        val schema = Schema.obj(
            properties = mapOf(
                "assistantReply" to Schema.string(),
                "commands" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "type" to Schema.enumeration(EditorCommandType.entries.map { it.name }),
                            "summary" to Schema.string(),
                            "clipIndex" to Schema.integer(),
                            "floatValue" to Schema.float(),
                            "stringValue" to Schema.string(),
                            "startMs" to Schema.integer(),
                            "endMs" to Schema.integer()
                        )
                    )
                )
            )
        )
        val clipSummary = timeline.mainClips.mapIndexed { idx, c ->
            "clip[$idx]=${c.name} (dur=${c.timelineDurationMs}ms, filter=${c.filter.name}, bright=${c.adjustments.brightness})"
        }.joinToString("; ")

        val prompt = """
            You are Sypayy Project Assistant inside a mobile video editor.
            Current timeline: aspect=${timeline.aspectRatio.label}, fps=${timeline.projectFps}, totalMs=${timeline.totalDurationMs}, textOverlays=${timeline.textOverlays.size}, subtitles=${timeline.subtitles.size}, clips=[$clipSummary].
            User request: "$userMessage"

            Convert the user request ONLY into valid structured commands using allowed EditorCommandType values:
            - SET_BRIGHTNESS / SET_CONTRAST / SET_SATURATION: floatValue in -1.0..1.0, clipIndex
            - APPLY_FILTER: stringValue one of ${FilterPreset.entries.joinToString { it.name }}
            - ADD_TEXT_OVERLAY: stringValue = title text, startMs, endMs
            - MOVE_TEXT_TO_BEGINNING: moves existing text overlay to start
            - SET_ASPECT_RATIO: stringValue one of 9:16, 16:9, 1:1, 4:5, 3:4
            - ADD_BACKGROUND_MUSIC: stringValue = bgm_midnight_synth | bgm_lofi_pulse | bgm_epic_horizon
            - ADD_SUBTITLES_FROM_SPEECH
            - APPLY_TRANSITION: stringValue one of ${TransitionType.entries.joinToString { it.name }}
            - SPLIT_CLIP_AT_MS: startMs
            - TRIM_CLIP: clipIndex, startMs, endMs
        """.trimIndent()

        val t0 = System.currentTimeMillis()
        val res = textProvider.generateStructuredJson(prompt, schema, 3072)
        providerRegistry?.recordCall(
            type = AiProviderType.GEMINI_TEXT,
            latencyMs = System.currentTimeMillis() - t0,
            success = res.isSuccess,
            errorMessage = res.exceptionOrNull()?.localizedMessage
        )

        val raw = res.getOrNull() ?: return ProposedCommandBatch(
            assistantReply = "Cloud AI unavailable (${res.exceptionOrNull()?.localizedMessage ?: "error"}). Here is offline parsing instead:",
            commands = EditorCommandValidator.parseOfflineCommands(userMessage, timeline).commands,
            fromCloudAi = false
        )

        val dto = runCatching { json.decodeFromString(GeminiCommandListDto.serializer(), raw) }.getOrNull()
            ?: return EditorCommandValidator.parseOfflineCommands(userMessage, timeline)

        val mapped = dto.commands.mapNotNull { c ->
            val type = runCatching { EditorCommandType.valueOf(c.type) }.getOrNull() ?: return@mapNotNull null
            EditorCommand(
                type = type,
                summary = c.summary.ifBlank { type.name },
                clipIndex = c.clipIndex,
                floatValue = c.floatValue,
                stringValue = c.stringValue,
                startMs = c.startMs,
                endMs = c.endMs
            )
        }
        val validated = EditorCommandValidator.validate(mapped, timeline)
        return ProposedCommandBatch(
            assistantReply = dto.assistantReply.ifBlank { "Prepared ${validated.validCommands.size} command(s)." },
            commands = validated.validCommands,
            warnings = validated.rejectedReasons,
            fromCloudAi = true
        )
    }

    suspend fun generateThumbnailBackgroundAi(prompt: String): Result<String> {
        val t0 = System.currentTimeMillis()
        val res = imageProvider.generateImage16x9(prompt)
        providerRegistry?.recordCall(
            type = AiProviderType.GEMINI_IMAGE,
            latencyMs = System.currentTimeMillis() - t0,
            success = res.isSuccess,
            errorMessage = res.exceptionOrNull()?.localizedMessage
        )
        return res.mapCatching { bmp ->
            val dir = File(StorageUtils.getThumbnailsDir(context), "ai_bg").apply { mkdirs() }
            val outFile = File(dir, "thumb_bg_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
            if (!bmp.isRecycled) bmp.recycle()
            android.net.Uri.fromFile(outFile).toString()
        }
    }
}
