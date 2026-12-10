package com.example.sypayy.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.runtime.LaunchedEffect
import com.example.sypayy.audio.StudioAudioLibrary
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.MusicMoodPreference
import com.example.sypayy.domain.SubtitleCue
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.SubtitlePositionPreset
import com.example.sypayy.domain.SubtitleStylePreset
import com.example.sypayy.domain.TextAlignOption
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.VisualEffectType
import com.example.sypayy.ui.viewmodel.EditorViewModel
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioLibraryScreen(
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenImportAudio: () -> Unit
) {
    val timeline by editorViewModel.timeline.collectAsStateWithLifecycle()
    val selectedClipIds by editorViewModel.selectedClipIds.collectAsStateWithLifecycle()
    val selectedAudioId by editorViewModel.selectedAudioId.collectAsStateWithLifecycle()
    val isRecording by editorViewModel.isRecordingVoiceover.collectAsStateWithLifecycle()
    val ttsState by editorViewModel.ttsState.collectAsStateWithLifecycle()
    val statusBanner by editorViewModel.statusBanner.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        editorViewModel.initVoiceNarration()
    }

    var micPermissionError by remember { mutableStateOf<String?>(null) }
    var ttsText by remember { mutableStateOf("Welcome to Sypayy Studio! Let's create a cinematic story.") }
    var ttsLanguage by remember { mutableStateOf(SubtitleLanguageOption.ENGLISH) }
    var ttsSpeed by remember { mutableFloatStateOf(1.0f) }
    var ttsPitch by remember { mutableFloatStateOf(1.0f) }
    var selectedVoiceId by remember { mutableStateOf<String?>(null) }
    var selectedAiMood by remember { mutableStateOf(MusicMoodPreference.AUTO) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            editorViewModel.startVoiceOverRecording()
        } else {
            micPermissionError = "Microphone permission is required to record voice-overs."
        }
    }

    val selectedVideoClip = timeline.mainClips.firstOrNull { it.id in selectedClipIds }
        ?: timeline.mainClips.firstOrNull()
    val activeAudioClip = timeline.audioClips.firstOrNull { it.id == selectedAudioId }
        ?: timeline.audioClips.firstOrNull()

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Audio Studio & Library") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Voice-Over & Import Actions
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (isRecording) {
                                editorViewModel.stopVoiceOverRecording()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) editorViewModel.startVoiceOverRecording()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) StudioError else StudioViolet
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voiceover_record_button")
                    ) {
                        Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRecording) "Stop Recording" else "Record Voice")
                    }
                    OutlinedButton(
                        onClick = onOpenImportAudio,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Audio")
                    }
                }
                micPermissionError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = StudioError)
                }
                statusBanner?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                }
            }

            // Phase 8: AI Voice & Narration Studio (Real Android TTS + WAV synthesis)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = "AI Voice", tint = StudioCyan, modifier = Modifier.size(18.dp))
                            Text("AI Voice & Narration (Device TTS)", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(ttsState.statusMessage, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
                        OutlinedTextField(
                            value = ttsText,
                            onValueChange = { ttsText = it },
                            label = { Text("Narration Script") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("tts_narration_input")
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SubtitleLanguageOption.entries) { lang ->
                                FilterChip(
                                    selected = ttsLanguage == lang,
                                    onClick = { ttsLanguage = lang },
                                    label = { Text(lang.label) }
                                )
                            }
                        }
                        if (ttsState.isReady) {
                            Text(
                                editorViewModel.checkTtsLanguageAvailability(ttsLanguage),
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioCyan
                            )
                        }
                        if (ttsState.voices.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ttsState.voices.take(12)) { voice ->
                                    FilterChip(
                                        selected = selectedVoiceId == voice.id,
                                        onClick = { selectedVoiceId = if (selectedVoiceId == voice.id) null else voice.id },
                                        label = { Text(voice.displayName) }
                                    )
                                }
                            }
                        }
                        Text("Speed ${String.format("%.2f", ttsSpeed)}x • Pitch ${String.format("%.2f", ttsPitch)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(value = ttsSpeed, onValueChange = { ttsSpeed = it }, valueRange = 0.6f..1.8f)
                        Slider(value = ttsPitch, onValueChange = { ttsPitch = it }, valueRange = 0.6f..1.6f)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { editorViewModel.previewTtsNarration(ttsText, ttsLanguage, ttsSpeed, ttsPitch, selectedVoiceId) },
                                enabled = ttsState.isReady && ttsText.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Preview")
                            }
                            Button(
                                onClick = { editorViewModel.synthesizeNarrationToVoiceOver(ttsText, ttsLanguage, ttsSpeed, ttsPitch, selectedVoiceId) },
                                enabled = ttsState.isReady && ttsText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                modifier = Modifier.weight(1f).testTag("synthesize_tts_button")
                            ) {
                                Text("Add Voice-Over")
                            }
                        }
                    }
                }
            }

            // Phase 8: AI Music & Sound Assistant (Auto-Ducking + Scene SFX)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0x228B5CF6)),
                    modifier = Modifier.fillMaxWidth().border(1.dp, StudioViolet, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Music Assistant", tint = StudioCyan, modifier = Modifier.size(18.dp))
                            Text("AI Music & Auto-Ducking Assistant", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "Picks a royalty-free track, ducks BGM under speech/voice-overs, applies fade in/out, and syncs SFX to scene cuts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MusicMoodPreference.entries.filter { it != MusicMoodPreference.NO_MUSIC }) { mood ->
                                FilterChip(
                                    selected = selectedAiMood == mood,
                                    onClick = { selectedAiMood = mood },
                                    label = { Text(mood.label) }
                                )
                            }
                        }
                        Button(
                            onClick = { editorViewModel.applyAiMusicRecommendation(selectedAiMood) },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            modifier = Modifier.fillMaxWidth().testTag("ai_music_recommend_button")
                        ) {
                            Text("Auto-Place Music + Scene SFX")
                        }
                    }
                }
            }

            // Original Video Audio Controls
            if (selectedVideoClip != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Original Video Audio: ${selectedVideoClip.name}", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Volume: ${(selectedVideoClip.volume * 100).roundToInt()}%", color = StudioCyan)
                                Row {
                                    OutlinedButton(onClick = { editorViewModel.toggleMuteSelectedVideoClip() }) {
                                        Icon(if (selectedVideoClip.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (selectedVideoClip.isMuted) "Unmute" else "Mute")
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    OutlinedButton(onClick = { editorViewModel.extractAudioFromSelectedClip() }) {
                                        Text("Extract")
                                    }
                                }
                            }
                            Slider(
                                value = selectedVideoClip.volume,
                                onValueChange = { editorViewModel.setSelectedVideoClipVolume(it) },
                                valueRange = 0f..2.0f
                            )
                        }
                    }
                }
            }

            // Active Timeline Audio Track Mixer (0-200%, Fade In/Out, Speed, Split)
            if (timeline.audioClips.isNotEmpty()) {
                item {
                    Text("Timeline Audio Tracks (${timeline.audioClips.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(timeline.audioClips, key = { it.id }) { clip ->
                    val isSelected = clip.id == activeAudioClip?.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) Color(0x288B5CF6) else StudioSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isSelected) StudioViolet else StudioBorder, RoundedCornerShape(14.dp))
                            .clickable { editorViewModel.selectAudioClip(clip.id) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${clip.name} • ${clip.category.label}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Start ${TimeFormatters.formatMs(clip.timelineStartMs)} • Dur ${TimeFormatters.formatMs(clip.durationMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioCyan
                                    )
                                }
                                IconButton(onClick = { editorViewModel.splitAudioClipAtPlayhead(clip.id) }) {
                                    Icon(Icons.Default.CallSplit, contentDescription = "Split audio at playhead")
                                }
                                IconButton(onClick = { editorViewModel.removeAudioClip(clip.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove audio", tint = StudioError)
                                }
                            }
                            WaveformBarCanvas(
                                peaks = clip.waveformPeaks,
                                color = StudioCyan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                            )
                            Text("Volume: ${(clip.volume * 100).roundToInt()}% (0–200%)", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = clip.volume,
                                onValueChange = { v -> editorViewModel.updateAudioClip(clip.copy(volume = v)) },
                                valueRange = 0f..2.0f
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Fade In: ${clip.fadeInMs} ms", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = clip.fadeInMs.toFloat(),
                                        onValueChange = { f -> editorViewModel.updateAudioClip(clip.copy(fadeInMs = f.toLong())) },
                                        valueRange = 0f..3000f
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Fade Out: ${clip.fadeOutMs} ms", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = clip.fadeOutMs.toFloat(),
                                        onValueChange = { f -> editorViewModel.updateAudioClip(clip.copy(fadeOutMs = f.toLong())) },
                                        valueRange = 0f..3000f
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Built-in Royalty-Free Studio Music & SFX Library
            item {
                Text("Studio Music & Sound Effects", style = MaterialTheme.typography.titleMedium)
            }
            items(StudioAudioLibrary.builtInTracks, key = { it.id }) { track ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StudioSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (track.category.name == "SFX") Icons.Default.GraphicEq else Icons.Default.MusicNote,
                                    null,
                                    tint = StudioViolet
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(track.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${track.category.label} • ${TimeFormatters.formatMsCompact(track.durationMs)} • ${track.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary
                                )
                            }
                        }
                        Button(
                            onClick = { editorViewModel.addBuiltInAudioTrack(track) },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorScreen(
    editorViewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val timeline by editorViewModel.timeline.collectAsStateWithLifecycle()
    val playheadMs by editorViewModel.previewController.playheadMs.collectAsStateWithLifecycle()
    val selectedTextId by editorViewModel.selectedTextId.collectAsStateWithLifecycle()
    val customTextPresets by editorViewModel.customTextPresets.collectAsStateWithLifecycle()
    val speechStatus by editorViewModel.speechStatus.collectAsStateWithLifecycle()
    val isDictating by editorViewModel.isDictatingSubtitles.collectAsStateWithLifecycle()
    val partialSubtitle by editorViewModel.partialSubtitleText.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var tabSubtitles by remember { mutableStateOf(false) }

    val editingItem = timeline.textOverlays.firstOrNull { it.id == selectedTextId }
        ?: timeline.textOverlays.firstOrNull()

    var textValue by remember(editingItem?.id) { mutableStateOf(editingItem?.text ?: "Sypayy Studio") }
    var fontOption by remember(editingItem?.id) { mutableStateOf(editingItem?.font ?: TextFontOption.SPACE_GROTESK) }
    var fontSize by remember(editingItem?.id) { mutableFloatStateOf(editingItem?.fontSizeSp ?: 28f) }
    var textColor by remember(editingItem?.id) { mutableStateOf(editingItem?.textColorHex ?: 0xFFFFFFFF) }
    var bgColor by remember(editingItem?.id) { mutableStateOf(editingItem?.backgroundColorHex ?: 0x00000000) }
    var outline by remember(editingItem?.id) { mutableStateOf(editingItem?.outlineEnabled ?: true) }
    var shadow by remember(editingItem?.id) { mutableStateOf(editingItem?.shadowEnabled ?: true) }
    var neonGlow by remember(editingItem?.id) { mutableStateOf(editingItem?.neonGlowEnabled ?: false) }
    var neonColor by remember(editingItem?.id) { mutableStateOf(editingItem?.neonGlowColorHex ?: 0xFF22D3EE) }
    var animatedGrad by remember(editingItem?.id) { mutableStateOf(editingItem?.animatedGradientEnabled ?: false) }
    var gradStart by remember(editingItem?.id) { mutableStateOf(editingItem?.gradientStartColorHex ?: 0xFF8B5CF6) }
    var gradEnd by remember(editingItem?.id) { mutableStateOf(editingItem?.gradientEndColorHex ?: 0xFF22D3EE) }
    var alignment by remember(editingItem?.id) { mutableStateOf(editingItem?.alignment ?: TextAlignOption.CENTER) }
    var letterSpacing by remember(editingItem?.id) { mutableFloatStateOf(editingItem?.letterSpacingSp ?: 0.5f) }
    var lineSpacing by remember(editingItem?.id) { mutableFloatStateOf(editingItem?.lineHeightMultiplier ?: 1.2f) }
    var opacity by remember(editingItem?.id) { mutableFloatStateOf(editingItem?.opacity ?: 1.0f) }
    var animation by remember(editingItem?.id) { mutableStateOf(editingItem?.animation ?: TextAnimationType.POP_UP) }
    var durationMs by remember(editingItem?.id) { mutableFloatStateOf((editingItem?.durationMs ?: 3000L).toFloat()) }
    var presetNameInput by remember { mutableStateOf("") }

    var subStyle by remember { mutableStateOf(SubtitleStylePreset.CLASSIC_DARK) }
    var subLanguage by remember { mutableStateOf(SubtitleLanguageOption.ENGLISH) }
    var subPosition by remember { mutableStateOf(SubtitlePositionPreset.BOTTOM) }
    var subWordHighlight by remember { mutableStateOf(true) }
    var subHighlightColor by remember { mutableStateOf(0xFF22D3EE) }
    var subFont by remember { mutableStateOf(TextFontOption.INTER) }
    var subAnimation by remember { mutableStateOf(TextAnimationType.NONE) }
    var subtitleText by remember { mutableStateOf("") }
    var subtitleStartMs by remember(playheadMs) { mutableStateOf(playheadMs.toString()) }
    var subtitleEndMs by remember(playheadMs) { mutableStateOf((playheadMs + 2500L).toString()) }

    val srtOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            }.getOrNull()?.let { content ->
                editorViewModel.importSrtText(content)
            }
        }
    }

    val colorSwatches = listOf(0xFFFFFFFF, 0xFF8B5CF6, 0xFF22D3EE, 0xFFF59E0B, 0xFFEF4444, 0xFF10B981, 0xFF000000)

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Text & Subtitle Studio") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !tabSubtitles,
                        onClick = { tabSubtitles = false },
                        leadingIcon = { Icon(Icons.Default.TextFields, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Title Overlays (${timeline.textOverlays.size})") }
                    )
                    FilterChip(
                        selected = tabSubtitles,
                        onClick = { tabSubtitles = true },
                        leadingIcon = { Icon(Icons.Default.Subtitles, null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Subtitles & SRT (${timeline.subtitles.size})") }
                    )
                }
            }

            if (!tabSubtitles) {
                if (timeline.textOverlays.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(timeline.textOverlays, key = { it.id }) { item ->
                                FilterChip(
                                    selected = item.id == editingItem?.id,
                                    onClick = { editorViewModel.selectTextOverlay(item.id) },
                                    label = { Text(item.text.take(16)) }
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        label = { Text("Overlay Text") },
                        modifier = Modifier.fillMaxWidth().testTag("text_overlay_input")
                    )
                }
                item {
                    Text("Font Family", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TextFontOption.entries) { f ->
                            FilterChip(selected = fontOption == f, onClick = { fontOption = f }, label = { Text(f.label) })
                        }
                    }
                }
                item {
                    Text("Text Animation", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TextAnimationType.entries) { a ->
                            FilterChip(selected = animation == a, onClick = { animation = a }, label = { Text(a.label) })
                        }
                    }
                }
                item {
                    Text("Text Color", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colorSwatches.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toInt()))
                                    .border(
                                        width = if (textColor == hex) 3.dp else 1.dp,
                                        color = if (textColor == hex) StudioCyan else StudioBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { textColor = hex }
                            )
                        }
                    }
                }
                item {
                    Text("Background Highlight", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0x00000000L, 0xCC101014L, 0xCC8B5CF6L, 0xCC22D3EEL).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (hex == 0L) StudioSurface else Color(hex.toInt()))
                                    .border(
                                        width = if (bgColor == hex) 3.dp else 1.dp,
                                        color = if (bgColor == hex) StudioCyan else StudioBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { bgColor = hex }
                            )
                        }
                    }
                }
                item {
                    Text("Size: ${fontSize.roundToInt()} sp • Duration: ${durationMs.roundToInt()} ms • Opacity: ${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..64f)
                    Slider(value = durationMs, onValueChange = { durationMs = it }, valueRange = 500f..15000f)
                    Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.1f..1.0f)
                    Text("Letter Spacing (${String.format("%.1f", letterSpacing)}) • Line Spacing (${String.format("%.1f", lineSpacing)})", style = MaterialTheme.typography.labelSmall)
                    Slider(value = letterSpacing, onValueChange = { letterSpacing = it }, valueRange = -1f..8f)
                    Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 0.8f..2.2f)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Outline", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = outline, onCheckedChange = { outline = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Shadow", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = shadow, onCheckedChange = { shadow = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Neon", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(4.dp))
                            Switch(checked = neonGlow, onCheckedChange = { neonGlow = it })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Animated Gradient Fill", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = animatedGrad, onCheckedChange = { animatedGrad = it })
                    }
                    if (neonGlow || animatedGrad) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0xFF22D3EEL to "Cyan", 0xFF8B5CF6L to "Violet", 0xFFEC4899L to "Pink", 0xFFFACC15L to "Gold").forEach { (hex, lbl) ->
                                FilterChip(
                                    selected = neonColor == hex || gradEnd == hex,
                                    onClick = {
                                        neonColor = hex
                                        gradEnd = hex
                                    },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextAlignOption.entries.forEach { al ->
                            FilterChip(selected = alignment == al, onClick = { alignment = al }, label = { Text(al.label) })
                        }
                    }
                }
                item {
                    val currentDraftItem = TextOverlayItem(
                        text = textValue.ifBlank { "Sypayy Studio" },
                        timelineStartMs = playheadMs,
                        durationMs = durationMs.toLong(),
                        font = fontOption,
                        fontSizeSp = fontSize,
                        textColorHex = textColor,
                        backgroundColorHex = bgColor,
                        outlineEnabled = outline,
                        shadowEnabled = shadow,
                        neonGlowEnabled = neonGlow,
                        neonGlowColorHex = neonColor,
                        animatedGradientEnabled = animatedGrad,
                        gradientStartColorHex = gradStart,
                        gradientEndColorHex = gradEnd,
                        alignment = alignment,
                        letterSpacingSp = letterSpacing,
                        lineHeightMultiplier = lineSpacing,
                        opacity = opacity,
                        animation = animation
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { editorViewModel.addTextOverlay(currentDraftItem) },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            modifier = Modifier.weight(1f).testTag("add_text_overlay_button")
                        ) { Text("Add as New") }

                        if (editingItem != null) {
                            OutlinedButton(
                                onClick = {
                                    editorViewModel.updateTextOverlay(
                                        editingItem.copy(
                                            text = textValue,
                                            durationMs = durationMs.toLong(),
                                            font = fontOption,
                                            fontSizeSp = fontSize,
                                            textColorHex = textColor,
                                            backgroundColorHex = bgColor,
                                            outlineEnabled = outline,
                                            shadowEnabled = shadow,
                                            neonGlowEnabled = neonGlow,
                                            neonGlowColorHex = neonColor,
                                            animatedGradientEnabled = animatedGrad,
                                            gradientStartColorHex = gradStart,
                                            gradientEndColorHex = gradEnd,
                                            alignment = alignment,
                                            letterSpacingSp = letterSpacing,
                                            lineHeightMultiplier = lineSpacing,
                                            opacity = opacity,
                                            animation = animation
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Update") }
                            IconButton(onClick = { editorViewModel.removeTextOverlay(editingItem.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete text", tint = StudioError)
                            }
                        }
                    }
                }
                item {
                    Text("Custom Text Presets", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = presetNameInput,
                            onValueChange = { presetNameInput = it },
                            label = { Text("Save Current Style As") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val presetItem = TextOverlayItem(
                                text = textValue.ifBlank { "Sypayy Studio" },
                                font = fontOption,
                                fontSizeSp = fontSize,
                                textColorHex = textColor,
                                backgroundColorHex = bgColor,
                                outlineEnabled = outline,
                                shadowEnabled = shadow,
                                neonGlowEnabled = neonGlow,
                                neonGlowColorHex = neonColor,
                                animatedGradientEnabled = animatedGrad,
                                gradientStartColorHex = gradStart,
                                gradientEndColorHex = gradEnd,
                                alignment = alignment,
                                letterSpacingSp = letterSpacing,
                                lineHeightMultiplier = lineSpacing,
                                opacity = opacity,
                                animation = animation
                            )
                            editorViewModel.saveCustomTextPreset(presetNameInput, presetItem)
                            presetNameInput = ""
                        }) { Text("Save") }
                    }
                    if (customTextPresets.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(customTextPresets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val p = preset.item
                                        fontOption = p.font
                                        fontSize = p.fontSizeSp
                                        textColor = p.textColorHex
                                        bgColor = p.backgroundColorHex
                                        outline = p.outlineEnabled
                                        shadow = p.shadowEnabled
                                        neonGlow = p.neonGlowEnabled
                                        neonColor = p.neonGlowColorHex
                                        animatedGrad = p.animatedGradientEnabled
                                        gradStart = p.gradientStartColorHex
                                        gradEnd = p.gradientEndColorHex
                                        animation = p.animation
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { editorViewModel.deleteCustomTextPreset(preset.id) }, modifier = Modifier.size(18.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete text preset", modifier = Modifier.size(14.dp))
                                        }
                                    },
                                    label = { Text(preset.name) }
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    AutoSubtitlePanel(
                        speechStatus = speechStatus,
                        isDictating = isDictating,
                        partialText = partialSubtitle,
                        selectedStyle = subStyle,
                        onSelectStyle = { subStyle = it },
                        selectedLanguage = subLanguage,
                        onSelectLanguage = { lang ->
                            subLanguage = lang
                            editorViewModel.refreshSpeechCapability(lang)
                        },
                        selectedPosition = subPosition,
                        onSelectPosition = { subPosition = it },
                        wordHighlightEnabled = subWordHighlight,
                        onToggleWordHighlight = { subWordHighlight = it },
                        highlightColorHex = subHighlightColor,
                        onSelectHighlightColor = { subHighlightColor = it },
                        selectedFont = subFont,
                        onSelectFont = { subFont = it },
                        selectedAnimation = subAnimation,
                        onSelectAnimation = { subAnimation = it },
                        onSplitLongSubtitles = editorViewModel::splitAllLongSubtitles,
                        onDetectOfflineSlots = {
                            editorViewModel.detectOfflineSubtitleSlots(
                                style = it,
                                language = subLanguage,
                                position = subPosition,
                                wordHighlightEnabled = subWordHighlight,
                                highlightColorHex = subHighlightColor,
                                font = subFont,
                                animation = subAnimation
                            )
                        },
                        onStartDictation = {
                            editorViewModel.startLiveSubtitleDictation(
                                style = it,
                                language = subLanguage,
                                position = subPosition,
                                wordHighlightEnabled = subWordHighlight,
                                highlightColorHex = subHighlightColor,
                                font = subFont,
                                animation = subAnimation
                            )
                        },
                        onStopDictation = { editorViewModel.stopLiveSubtitleDictation() }
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { srtOpenLauncher.launch(arrayOf("application/x-subrip", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .SRT")
                        }
                        OutlinedButton(
                            enabled = timeline.subtitles.isNotEmpty(),
                            onClick = {
                                val file = editorViewModel.exportSrtToFile()
                                if (file != null) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Export SRT Subtitles"))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export .SRT")
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = subtitleText,
                                onValueChange = { subtitleText = it },
                                label = { Text("Subtitle Line") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = subtitleStartMs,
                                    onValueChange = { subtitleStartMs = it },
                                    label = { Text("Start (ms)") },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = subtitleEndMs,
                                    onValueChange = { subtitleEndMs = it },
                                    label = { Text("End (ms)") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    val s = subtitleStartMs.toLongOrNull() ?: playheadMs
                                    val e = (subtitleEndMs.toLongOrNull() ?: (s + 2000L)).coerceAtLeast(s + 300L)
                                    if (subtitleText.isNotBlank()) {
                                        editorViewModel.addSubtitleCue(
                                            SubtitleCue(
                                                text = subtitleText.trim(),
                                                startTimeMs = s,
                                                endTimeMs = e,
                                                posY = subPosition.posY,
                                                fontSizeSp = subStyle.fontSizeSp,
                                                textColorHex = subStyle.textColorHex,
                                                backgroundColorHex = subStyle.backgroundColorHex,
                                                wordHighlightEnabled = subWordHighlight,
                                                highlightColorHex = subHighlightColor,
                                                font = subFont,
                                                animation = subAnimation,
                                                languageTag = subLanguage.bcp47Tag
                                            )
                                        )
                                        subtitleText = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Add Subtitle Cue") }
                        }
                    }
                }
                items(timeline.subtitles, key = { it.id }) { cue ->
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cue.text, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${TimeFormatters.formatSrtTimestamp(cue.startTimeMs)} --> ${TimeFormatters.formatSrtTimestamp(cue.endTimeMs)} • ${cue.languageTag}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioCyan
                                    )
                                }
                                IconButton(onClick = { editorViewModel.removeSubtitleCue(cue.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete subtitle", tint = StudioError)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { editorViewModel.nudgeSubtitleTiming(cue.id, -200L, -200L) }) { Text("<- 0.2s") }
                                OutlinedButton(onClick = { editorViewModel.nudgeSubtitleTiming(cue.id, 200L, 200L) }) { Text("+0.2s ->") }
                                OutlinedButton(onClick = { editorViewModel.splitSubtitleCue(cue.id) }) { Text("Split") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EffectsLibraryScreen(
    editorViewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val timeline by editorViewModel.timeline.collectAsStateWithLifecycle()
    val selectedClipIds by editorViewModel.selectedClipIds.collectAsStateWithLifecycle()
    val clip = timeline.mainClips.firstOrNull { it.id in selectedClipIds } ?: timeline.mainClips.firstOrNull()

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Visual Effects Library") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        if (clip == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Add a video or image clip to apply effects.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(VisualEffectType.entries) { effectType ->
                    val active = clip.effects.firstOrNull { it.type == effectType }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (active != null) Color(0x288B5CF6) else StudioSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (active != null) StudioViolet else StudioBorder, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(effectType.label, style = MaterialTheme.typography.titleSmall)
                                Switch(
                                    checked = active != null,
                                    onCheckedChange = { editorViewModel.toggleVisualEffect(effectType) }
                                )
                            }
                            if (active != null) {
                                Text("Intensity: ${(active.intensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                Slider(
                                    value = active.intensity,
                                    onValueChange = { editorViewModel.updateEffectIntensity(effectType, it) },
                                    valueRange = 0.05f..1.0f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersLibraryScreen(
    editorViewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val timeline by editorViewModel.timeline.collectAsStateWithLifecycle()
    val selectedClipIds by editorViewModel.selectedClipIds.collectAsStateWithLifecycle()
    val customPresets by editorViewModel.customColorPresets.collectAsStateWithLifecycle()
    val clip = timeline.mainClips.firstOrNull { it.id in selectedClipIds } ?: timeline.mainClips.firstOrNull()

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Filters & Color Grading") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        if (clip == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Add a clip to apply filters & color adjustments.")
            }
        } else {
            val adj = clip.adjustments
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text("Filter Presets", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FilterPreset.entries) { preset ->
                            FilterChip(
                                selected = clip.filter == preset,
                                onClick = { editorViewModel.setFilterPreset(preset) },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }
                item {
                    RgbCurveAndLutSection(
                        adjustments = adj,
                        customPresets = customPresets,
                        onUpdateAdjustments = editorViewModel::setColorAdjustments,
                        onImportCubeLut = editorViewModel::importCubeLutUri,
                        onClearLut = editorViewModel::clearCubeLut,
                        onSaveCustomPreset = editorViewModel::saveCustomColorPreset,
                        onApplyCustomPreset = editorViewModel::applyCustomColorPreset,
                        onDeleteCustomPreset = editorViewModel::deleteCustomColorPreset
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Manual Video Adjustments", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { editorViewModel.setColorAdjustments(ColorAdjustments()) }) {
                            Text("Reset")
                        }
                    }
                }
                item { AdjustmentSlider("Brightness", adj.brightness, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(brightness = it)) } }
                item { AdjustmentSlider("Contrast", adj.contrast, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(contrast = it)) } }
                item { AdjustmentSlider("Saturation", adj.saturation, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(saturation = it)) } }
                item { AdjustmentSlider("Hue Shift", adj.hueShift, -180f..180f) { editorViewModel.setColorAdjustments(adj.copy(hueShift = it)) } }
                item { AdjustmentSlider("Luminance", adj.luminance, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(luminance = it)) } }
                item { AdjustmentSlider("Exposure", adj.exposure, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(exposure = it)) } }
                item { AdjustmentSlider("Temperature", adj.temperature, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(temperature = it)) } }
                item { AdjustmentSlider("Tint", adj.tint, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(tint = it)) } }
                item { AdjustmentSlider("Highlights", adj.highlights, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(highlights = it)) } }
                item { AdjustmentSlider("Midtones", adj.midtones, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(midtones = it)) } }
                item { AdjustmentSlider("Shadows", adj.shadows, -1f..1f) { editorViewModel.setColorAdjustments(adj.copy(shadows = it)) } }
                item { AdjustmentSlider("Sharpness", adj.sharpness, 0f..1f) { editorViewModel.setColorAdjustments(adj.copy(sharpness = it)) } }
                item { AdjustmentSlider("Vignette", adj.vignette, 0f..1f) { editorViewModel.setColorAdjustments(adj.copy(vignette = it)) } }
            }
        }
    }
}

@Composable
private fun AdjustmentSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurface)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(String.format("%.2f", value), style = MaterialTheme.typography.labelMedium, color = StudioCyan)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
