package com.example.sypayy.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.ResolutionPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "sypayy_settings")

data class StudioPreferences(
    val defaultResolution: ResolutionPreset = ResolutionPreset.RES_1080P,
    val defaultFps: Int = 30,
    val defaultAspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_9_16,
    val autosaveEnabled: Boolean = true,
    val snapToBoundaries: Boolean = true,
    val proxyPreviewForLowRam: Boolean = true,
    val hardwareAccelerationEnabled: Boolean = true,
    val aiAssistantEnabled: Boolean = true,
    val preferOfflineAi: Boolean = false,
    val cloudPrivacyNoticeAccepted: Boolean = false,
    val lastOpenedProjectId: String? = null,
    val editorProfileName: String = "Creator"
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val DEFAULT_ASPECT = stringPreferencesKey("default_aspect")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val SNAP_TO_BOUNDARIES = booleanPreferencesKey("snap_to_boundaries")
        val PROXY_PREVIEW = booleanPreferencesKey("proxy_preview")
        val HARDWARE_ACCEL = booleanPreferencesKey("hardware_accel")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val PREFER_OFFLINE_AI = booleanPreferencesKey("prefer_offline_ai")
        val CLOUD_PRIVACY_ACCEPTED = booleanPreferencesKey("cloud_privacy_accepted")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        StudioPreferences(
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION]?.let {
                runCatching { ResolutionPreset.valueOf(it) }.getOrNull()
            } ?: ResolutionPreset.RES_1080P,
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT]?.let {
                runCatching { AspectRatioPreset.valueOf(it) }.getOrNull()
            } ?: AspectRatioPreset.RATIO_9_16,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            snapToBoundaries = prefs[Keys.SNAP_TO_BOUNDARIES] ?: true,
            proxyPreviewForLowRam = prefs[Keys.PROXY_PREVIEW] ?: true,
            hardwareAccelerationEnabled = prefs[Keys.HARDWARE_ACCEL] ?: true,
            aiAssistantEnabled = prefs[Keys.AI_ENABLED] ?: true,
            preferOfflineAi = prefs[Keys.PREFER_OFFLINE_AI] ?: false,
            cloudPrivacyNoticeAccepted = prefs[Keys.CLOUD_PRIVACY_ACCEPTED] ?: false,
            lastOpenedProjectId = prefs[Keys.LAST_PROJECT_ID],
            editorProfileName = prefs[Keys.PROFILE_NAME] ?: "Creator"
        )
    }

    suspend fun setDefaultResolution(res: ResolutionPreset) {
        context.studioDataStore.edit { it[Keys.DEFAULT_RESOLUTION] = res.name }
    }

    suspend fun setDefaultFps(fps: Int) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FPS] = fps }
    }

    suspend fun setDefaultAspectRatio(aspect: AspectRatioPreset) {
        context.studioDataStore.edit { it[Keys.DEFAULT_ASPECT] = aspect.name }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTOSAVE] = enabled }
    }

    suspend fun setSnapToBoundaries(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.SNAP_TO_BOUNDARIES] = enabled }
    }

    suspend fun setProxyPreview(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.PROXY_PREVIEW] = enabled }
    }

    suspend fun setHardwareAcceleration(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.HARDWARE_ACCEL] = enabled }
    }

    suspend fun setAiAssistantEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setPreferOfflineAi(preferOffline: Boolean) {
        context.studioDataStore.edit { it[Keys.PREFER_OFFLINE_AI] = preferOffline }
    }

    suspend fun setCloudPrivacyNoticeAccepted(accepted: Boolean) {
        context.studioDataStore.edit { it[Keys.CLOUD_PRIVACY_ACCEPTED] = accepted }
    }

    suspend fun setLastOpenedProjectId(projectId: String?) {
        context.studioDataStore.edit {
            if (projectId == null) it.remove(Keys.LAST_PROJECT_ID)
            else it[Keys.LAST_PROJECT_ID] = projectId
        }
    }

    suspend fun setProfileName(name: String) {
        context.studioDataStore.edit { it[Keys.PROFILE_NAME] = name.trim().ifEmpty { "Creator" } }
    }
}
