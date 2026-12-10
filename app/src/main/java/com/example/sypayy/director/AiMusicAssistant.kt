package com.example.sypayy.director

import android.content.Context
import com.example.sypayy.audio.AudioWaveformExtractor
import com.example.sypayy.audio.BuiltInAudioTrack
import com.example.sypayy.audio.StudioAudioLibrary
import com.example.sypayy.domain.AudioClip
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.ClipAnalysisReport
import com.example.sypayy.domain.MusicMoodPreference
import com.example.sypayy.domain.TimelineState

data class AudioPlacementRecommendation(
    val bgmTrack: BuiltInAudioTrack,
    val suggestedBgmVolume: Float,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val sfxTimestampsMs: List<Pair<Long, BuiltInAudioTrack>>,
    val rationale: String
)

class AiMusicAssistant(private val context: Context) {

    fun recommendAudioPlan(
        timeline: TimelineState,
        reports: List<ClipAnalysisReport>,
        mood: MusicMoodPreference
    ): AudioPlacementRecommendation? {
        if (mood == MusicMoodPreference.NO_MUSIC) return null
        val trackId = mood.trackId ?: "bgm_midnight_synth"
        val bgm = StudioAudioLibrary.builtInTracks.firstOrNull { it.id == trackId }
            ?: StudioAudioLibrary.builtInTracks.first()

        val hasSpeechOrLoudAudio = reports.any { it.hasAudio && it.averageRmsVolume >= 0.12f } ||
            timeline.audioClips.any { it.category == AudioTrackCategory.VOICE_OVER }

        val suggestedVol = if (hasSpeechOrLoudAudio) 0.34f else 0.72f
        val fadeIn = 700L
        val fadeOut = 1200L

        val boundaries = timeline.mainClips
            .drop(1)
            .map { it.timelineStartMs }
            .ifEmpty {
                reports.flatMap { r -> r.detectedScenes.drop(1).map { it.startMs } }
            }
            .distinct()
            .take(4)

        val whoosh = StudioAudioLibrary.builtInTracks.firstOrNull { it.id == "sfx_whoosh" }
        val pop = StudioAudioLibrary.builtInTracks.firstOrNull { it.id == "sfx_pop" }

        val sfxList = mutableListOf<Pair<Long, BuiltInAudioTrack>>()
        boundaries.forEach { ts ->
            if (whoosh != null) sfxList.add((ts - 250L).coerceAtLeast(0L) to whoosh)
        }
        timeline.textOverlays.firstOrNull()?.let { firstTitle ->
            if (pop != null) sfxList.add(firstTitle.timelineStartMs to pop)
        }

        val rationale = buildString {
            append("Selected royalty-free studio track \"${bgm.title}\" (${bgm.description}). ")
            append(
                if (hasSpeechOrLoudAudio) {
                    "Original voice/clip audio detected — BGM ducked to ${(suggestedVol * 100).toInt()}% with ${fadeIn}ms/${fadeOut}ms fades."
                } else {
                    "No dominant dialogue detected — BGM balanced at ${(suggestedVol * 100).toInt()}% with smooth fades."
                }
            )
            if (sfxList.isNotEmpty()) {
                append(" Placed ${sfxList.size} SFX accent(s) synced to scene cuts & titles.")
            }
        }

        return AudioPlacementRecommendation(
            bgmTrack = bgm,
            suggestedBgmVolume = suggestedVol,
            fadeInMs = fadeIn,
            fadeOutMs = fadeOut,
            sfxTimestampsMs = sfxList,
            rationale = rationale
        )
    }

    suspend fun materializeRecommendation(
        timeline: TimelineState,
        rec: AudioPlacementRecommendation,
        includeSfx: Boolean = true
    ): TimelineState {
        val asset = StudioAudioLibrary.ensureTrackFile(context, rec.bgmTrack)
        val peaks = AudioWaveformExtractor.extractPeaks(context, asset.uriString)
        val targetDur = timeline.totalDurationMs.coerceAtLeast(2000L).coerceAtMost(asset.durationMs)
        val bgmClip = AudioClip(
            uriString = asset.uriString,
            name = "${rec.bgmTrack.title} (AI Mix)",
            category = AudioTrackCategory.MUSIC,
            sourceDurationMs = asset.durationMs,
            trimStartMs = 0L,
            trimEndMs = targetDur,
            timelineStartMs = 0L,
            volume = rec.suggestedBgmVolume,
            fadeInMs = rec.fadeInMs,
            fadeOutMs = rec.fadeOutMs,
            waveformPeaks = peaks
        )

        val addedSfx = if (!includeSfx) emptyList() else rec.sfxTimestampsMs.map { (ts, sfxTrack) ->
            val sfxAsset = StudioAudioLibrary.ensureTrackFile(context, sfxTrack)
            val sfxPeaks = AudioWaveformExtractor.extractPeaks(context, sfxAsset.uriString)
            AudioClip(
                uriString = sfxAsset.uriString,
                name = sfxTrack.title,
                category = AudioTrackCategory.SFX,
                sourceDurationMs = sfxAsset.durationMs,
                trimStartMs = 0L,
                trimEndMs = sfxAsset.durationMs,
                timelineStartMs = ts.coerceAtLeast(0L),
                volume = 0.65f,
                waveformPeaks = sfxPeaks
            )
        }

        val cleanedExisting = timeline.audioClips.filterNot { it.name.endsWith("(AI Mix)") }
        return timeline.copy(audioClips = cleanedExisting + bgmClip + addedSfx)
    }
}
