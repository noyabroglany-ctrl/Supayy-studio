package com.example.sypayy.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sypayy.domain.DirectorVisualStyle
import com.example.sypayy.domain.MusicMoodPreference
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.TargetPlatform
import com.example.sypayy.ui.viewmodel.DirectorViewModel
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDirectorScreen(
    projectId: String?,
    directorViewModel: DirectorViewModel,
    onBack: () -> Unit,
    onOpenCreatedProject: (String) -> Unit
) {
    LaunchedEffect(projectId) {
        directorViewModel.seedFromProjectIfEmpty(projectId)
    }

    val prefs by directorViewModel.preferences.collectAsStateWithLifecycle()
    val assets by directorViewModel.selectedAssets.collectAsStateWithLifecycle()
    val reports by directorViewModel.analysisReports.collectAsStateWithLifecycle()
    val config by directorViewModel.directorConfig.collectAsStateWithLifecycle()
    val plan by directorViewModel.montagePlan.collectAsStateWithLifecycle()
    val isBusy by directorViewModel.isBusy.collectAsStateWithLifecycle()
    val streamChars by directorViewModel.streamChars.collectAsStateWithLifecycle()
    val status by directorViewModel.statusMessage.collectAsStateWithLifecycle()

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(12)
    ) { uris ->
        directorViewModel.stageMediaUris(uris)
    }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Sypayy AI Director") },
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
                if (!prefs.cloudPrivacyNoticeAccepted) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0x2822D3EE)),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StudioCyan, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Privacy & Local-First Processing", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Frame scene detection and audio analysis always run locally on-device. Only your Director prompt and numeric metadata are sent to Firebase AI Logic if you allow Cloud AI.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = directorViewModel::acceptCloudPrivacyNotice,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet)
                            ) { Text("Accept Cloud AI Notice") }
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("1. Import Media Clips (${assets.size})", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                modifier = Modifier.weight(1f).testTag("director_import_media_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Clips")
                            }
                            OutlinedButton(
                                onClick = directorViewModel::analyzeSelectedClips,
                                enabled = assets.isNotEmpty() && !isBusy,
                                modifier = Modifier.weight(1f)
                            ) { Text("Re-Analyze") }
                        }
                        assets.forEach { asset ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${asset.displayName} • ${TimeFormatters.formatMsCompact(asset.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { directorViewModel.removeAsset(asset.uriString) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove clip", tint = StudioError)
                                }
                            }
                        }
                    }
                }
            }

            if (reports.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("2. Local Smart Video Analysis", style = MaterialTheme.typography.titleMedium)
                            reports.forEach { rep ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioSurfaceElevated, RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(rep.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${rep.width}×${rep.height} • ${rep.frameRate} FPS • ${rep.orientation.label} • ${rep.detectedScenes.size} scenes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioCyan
                                    )
                                    Text(
                                        "Audio: ${if (rep.hasAudio) "RMS ${(rep.averageRmsVolume * 100).toInt()}%, ${rep.silentSegmentsMs.size} silent span(s)" else "None"} • Black frames: ${rep.blackFrameTimestampsMs.size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioTextSecondary
                                    )
                                    Text(rep.compositionSummary, style = MaterialTheme.typography.bodySmall)
                                    rep.optionalVisionSummary?.let { vis ->
                                        Text("Cloud Vision: $vis", style = MaterialTheme.typography.bodySmall, color = StudioSuccess)
                                    } ?: TextButton(
                                        onClick = { directorViewModel.requestCloudVisionSummary(rep.uriString) },
                                        enabled = !isBusy
                                    ) {
                                        Icon(Icons.Default.Visibility, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Describe Sampled Frames (Opt-in Cloud)")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("3. Direct Your Video", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = config.prompt,
                            onValueChange = { directorViewModel.updateConfig(config.copy(prompt = it)) },
                            label = { Text("Describe the video goal (e.g. Cinematic travel montage)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("director_prompt_input")
                        )

                        Text("Target Platform", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TargetPlatform.entries) { p ->
                                FilterChip(
                                    selected = config.targetPlatform == p,
                                    onClick = { directorViewModel.updateConfig(config.copy(targetPlatform = p)) },
                                    label = { Text("${p.label} (${p.aspectRatio.label})") }
                                )
                            }
                        }

                        Text("Target Duration: ${config.targetDurationSec}s", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = config.targetDurationSec.toFloat(),
                            onValueChange = { directorViewModel.updateConfig(config.copy(targetDurationSec = it.toInt())) },
                            valueRange = 10f..180f
                        )

                        Text("Visual Style", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DirectorVisualStyle.entries) { st ->
                                FilterChip(
                                    selected = config.visualStyle == st,
                                    onClick = { directorViewModel.updateConfig(config.copy(visualStyle = st)) },
                                    label = { Text(st.label) }
                                )
                            }
                        }

                        Text("Background Music Preference", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MusicMoodPreference.entries) { m ->
                                FilterChip(
                                    selected = config.musicPreference == m,
                                    onClick = { directorViewModel.updateConfig(config.copy(musicPreference = m)) },
                                    label = { Text(m.label) }
                                )
                            }
                        }

                        Text("Subtitle Language", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SubtitleLanguageOption.entries) { lang ->
                                FilterChip(
                                    selected = config.subtitleLanguage == lang,
                                    onClick = { directorViewModel.updateConfig(config.copy(subtitleLanguage = lang)) },
                                    label = { Text(lang.label) }
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Prepare Subtitle Track", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = config.includeSubtitles, onCheckedChange = { directorViewModel.updateConfig(config.copy(includeSubtitles = it)) })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Exclude Black Frames / Low Audio", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = config.removeSilence, onCheckedChange = { directorViewModel.updateConfig(config.copy(removeSilence = it)) })
                        }

                        Button(
                            onClick = directorViewModel::generateMontagePlan,
                            enabled = assets.isNotEmpty() && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("director_generate_plan_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate Editable Montage Plan")
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = StudioCyan)
                        Spacer(Modifier.width(8.dp))
                        Text(if (streamChars > 0) "Streaming plan ($streamChars chars)..." else "Analyzing & planning...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            status?.let { msg ->
                item {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                }
            }

            plan?.let { activePlan ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StudioViolet, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("4. Review Montage Plan (Original Project Preserved)", style = MaterialTheme.typography.titleMedium)
                            Text(activePlan.sourceInfo, style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                            Text(activePlan.summary, style = MaterialTheme.typography.bodySmall)

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = directorViewModel::selectAllSuggestions) {
                                    Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Select All")
                                }
                            }

                            activePlan.suggestions.forEach { sug ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioSurfaceElevated, RoundedCornerShape(8.dp))
                                        .clickable { directorViewModel.toggleSuggestionSelection(sug.id) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Checkbox(
                                        checked = sug.selected && !sug.rejected,
                                        onCheckedChange = { directorViewModel.toggleSuggestionSelection(sug.id) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sug.title, style = MaterialTheme.typography.titleSmall)
                                        Text(sug.rationale, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
                                    }
                                    IconButton(onClick = { directorViewModel.rejectSuggestion(sug.id) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Reject suggestion", tint = StudioError)
                                    }
                                }
                            }

                            if (activePlan.scenes.isNotEmpty()) {
                                Text("Detected Scenes (Select / Reorder)", style = MaterialTheme.typography.titleSmall)
                                activePlan.scenes.sortedBy { it.orderIndex }.forEach { sc ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Checkbox(
                                            checked = sc.selected,
                                            onCheckedChange = { directorViewModel.toggleSceneSelection(sc.id) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${sc.clipName} #${sc.sceneIndex + 1} (${TimeFormatters.formatMsCompact(sc.durationMs)})", style = MaterialTheme.typography.bodySmall)
                                            Text(sc.compositionNote, style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                        }
                                        IconButton(onClick = { directorViewModel.moveScene(sc.id, -1) }) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move scene earlier", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(onClick = { directorViewModel.moveScene(sc.id, 1) }) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move scene later", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { directorViewModel.createEditableProjectFromPlan(onOpenCreatedProject) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("director_create_project_button")
                            ) {
                                Icon(Icons.Default.MovieCreation, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create New Editable Timeline Project")
                            }
                        }
                    }
                }
            }
        }
    }
}
