package com.example.sypayy.data

import android.content.Context
import android.net.Uri
import com.example.sypayy.domain.MissingMediaItem
import com.example.sypayy.domain.ProjectBackupPackage
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TrackType
import com.example.sypayy.domain.VideoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ProjectBackupManager(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun exportBackupToUri(project: VideoProject, destUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = json.encodeToString(
                    ProjectBackupPackage.serializer(),
                    ProjectBackupPackage(project = project)
                )
                context.contentResolver.openOutputStream(destUri)?.bufferedWriter()?.use { writer ->
                    writer.write(payload)
                } != null
            }.getOrDefault(false)
        }

    suspend fun importBackupFromUri(sourceUri: Uri): VideoProject? =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use {
                    it.readText()
                } ?: return@withContext null
                val pkg = json.decodeFromString(ProjectBackupPackage.serializer(), raw)
                val now = System.currentTimeMillis()
                pkg.project.copy(
                    id = UUID.randomUUID().toString(),
                    name = "${pkg.project.name} (Restored)",
                    createdAtMs = now,
                    updatedAtMs = now
                )
            }.getOrNull()
        }

    suspend fun detectMissingMedia(timeline: TimelineState): List<MissingMediaItem> =
        withContext(Dispatchers.IO) {
            val missing = mutableListOf<MissingMediaItem>()
            timeline.mainClips.filterNot { it.isTemplateSlot }.forEach { clip ->
                if (!isUriAccessible(clip.uriString)) {
                    missing.add(MissingMediaItem(clip.id, clip.name, TrackType.MAIN_VIDEO, clip.uriString))
                }
            }
            timeline.videoOverlays.forEach { ov ->
                if (!isUriAccessible(ov.uriString)) {
                    missing.add(MissingMediaItem(ov.id, ov.name, TrackType.VIDEO_OVERLAY, ov.uriString))
                }
            }
            timeline.imageOverlays.forEach { ov ->
                if (!isUriAccessible(ov.uriString)) {
                    missing.add(MissingMediaItem(ov.id, ov.name, TrackType.IMAGE_OVERLAY, ov.uriString))
                }
            }
            timeline.audioClips.forEach { audio ->
                if (!isUriAccessible(audio.uriString)) {
                    missing.add(MissingMediaItem(audio.id, audio.name, when (audio.category) {
                        com.example.sypayy.domain.AudioTrackCategory.MUSIC -> TrackType.MUSIC
                        com.example.sypayy.domain.AudioTrackCategory.SFX -> TrackType.SFX
                        com.example.sypayy.domain.AudioTrackCategory.VOICE_OVER -> TrackType.VOICE_OVER
                    }, audio.uriString))
                }
            }
            timeline.stickers.forEach { st ->
                val customUri = st.customUriString
                if (customUri != null && !isUriAccessible(customUri)) {
                    missing.add(MissingMediaItem(st.id, st.label, TrackType.STICKER, customUri))
                }
            }
            missing
        }

    fun relinkMediaInTimeline(
        timeline: TimelineState,
        oldUriString: String,
        newUriString: String,
        newDisplayName: String? = null
    ): TimelineState {
        return timeline.copy(
            mainClips = timeline.mainClips.map { clip ->
                if (clip.uriString == oldUriString) {
                    clip.copy(
                        uriString = newUriString,
                        name = newDisplayName ?: clip.name,
                        isTemplateSlot = false
                    )
                } else clip
            },
            videoOverlays = timeline.videoOverlays.map { ov ->
                if (ov.uriString == oldUriString) ov.copy(uriString = newUriString, name = newDisplayName ?: ov.name) else ov
            },
            imageOverlays = timeline.imageOverlays.map { ov ->
                if (ov.uriString == oldUriString) ov.copy(uriString = newUriString, name = newDisplayName ?: ov.name) else ov
            },
            audioClips = timeline.audioClips.map { audio ->
                if (audio.uriString == oldUriString) audio.copy(uriString = newUriString, name = newDisplayName ?: audio.name) else audio
            },
            stickers = timeline.stickers.map { st ->
                if (st.customUriString == oldUriString) st.copy(customUriString = newUriString) else st
            }
        )
    }

    private fun isUriAccessible(uriString: String): Boolean {
        if (uriString.isBlank()) return false
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val path = uri.path ?: return false
                File(path).exists()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        } catch (_: Exception) {
            false
        }
    }
}
