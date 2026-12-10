package com.example.sypayy.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.OutlinedTextField
import com.example.sypayy.domain.BitratePreset
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.domain.SocialExportPreset
import com.example.sypayy.domain.VideoCodecOption
import com.example.sypayy.filters.CapabilityChecker
import com.example.sypayy.ui.viewmodel.EditorViewModel
import com.example.sypayy.ui.viewmodel.ExportUiState
import com.example.sypayy.utils.StorageUtils
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSuccess
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioWarning
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    editorViewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val project by editorViewModel.project.collectAsStateWithLifecycle()
    val timeline by editorViewModel.timeline.collectAsStateWithLifecycle()
    val config by editorViewModel.exportConfig.collectAsStateWithLifecycle()
    val customProfiles by editorViewModel.customExportProfiles.collectAsStateWithLifecycle()
    val exportState by editorViewModel.exportState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var previewExportedPath by remember { mutableStateOf<String?>(null) }
    var savedBanner by remember { mutableStateOf<String?>(null) }
    var customProfileName by remember { mutableStateOf("") }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { destUri ->
        val completed = exportState as? ExportUiState.Completed
        if (destUri != null && completed != null) {
            val ok = editorViewModel.saveExportedFileToUri(completed.filePath, destUri)
            savedBanner = if (ok) "Saved MP4 to chosen location!" else "Failed to write to chosen location."
        }
    }

    val hevcSupported = remember { CapabilityChecker.isCodecSupported(VideoCodecOption.H265.mimeType) }
    val lowStorage = remember { StorageUtils.isLowStorageForExport(context) }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Export MP4") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (exportState is ExportUiState.Exporting) {
                            editorViewModel.cancelExport()
                        }
                        onBack()
                    }) {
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
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(project?.name ?: "Project", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${timeline.mainClips.size} video/image clip(s) • ${timeline.audioClips.size} audio track(s) • ${TimeFormatters.formatMsCompact(timeline.totalDurationMs)} • ${timeline.aspectRatio.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioCyan
                        )
                    }
                }
            }

            if (lowStorage) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0x33F59E0B))) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, null, tint = StudioWarning)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Low storage (<150 MB free). Free space before rendering long videos.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                Text("Social Media Presets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SocialExportPreset.entries) { preset ->
                        val selected = timeline.aspectRatio == preset.aspectRatio &&
                            config.resolution == preset.resolution &&
                            config.frameRate == preset.frameRate
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) Color(0x288B5CF6) else StudioSurface
                            ),
                            modifier = Modifier
                                .width(156.dp)
                                .border(1.dp, if (selected) StudioViolet else StudioBorder, RoundedCornerShape(12.dp))
                                .testTag("social_preset_${preset.name}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(preset.label, style = MaterialTheme.typography.titleSmall)
                                Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                OutlinedButton(
                                    onClick = { editorViewModel.applySocialExportPreset(preset) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (selected) "Selected" else "Apply")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Custom Export Profiles", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customProfileName,
                        onValueChange = { customProfileName = it },
                        label = { Text("Profile Name (e.g. YouTube 4K)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            editorViewModel.saveCustomExportProfile(customProfileName)
                            customProfileName = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.testTag("save_export_profile_button")
                    ) { Text("Save") }
                }
                if (customProfiles.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(customProfiles, key = { it.id }) { profile ->
                            FilterChip(
                                selected = false,
                                onClick = { editorViewModel.applyCustomExportProfile(profile) },
                                label = { Text("${profile.name} (${profile.aspectRatio.label} ${profile.config.resolution.label})") },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { editorViewModel.deleteCustomExportProfile(profile.id) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete profile", modifier = Modifier.size(14.dp))
                                    }
                                }
                            )
                        }
                    }
                }
            }

            item {
                Text("Resolution", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ResolutionPreset.entries) { res ->
                        val supported = CapabilityChecker.isResolutionSupported(res, config.codec.mimeType)
                        FilterChip(
                            selected = config.resolution == res,
                            onClick = { editorViewModel.updateExportConfig(config.copy(resolution = res)) },
                            label = { Text(if (supported) res.label else "${res.label} (SW)") }
                        )
                    }
                }
            }

            item {
                Text("Frame Rate (FPS)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 25, 30, 50, 60).forEach { fps ->
                        FilterChip(
                            selected = config.frameRate == fps,
                            onClick = { editorViewModel.updateExportConfig(config.copy(frameRate = fps)) },
                            label = { Text("$fps") }
                        )
                    }
                }
            }

            item {
                Text("Video Codec", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = config.codec == VideoCodecOption.H264,
                        onClick = { editorViewModel.updateExportConfig(config.copy(codec = VideoCodecOption.H264)) },
                        label = { Text(VideoCodecOption.H264.label) }
                    )
                    FilterChip(
                        selected = config.codec == VideoCodecOption.H265,
                        enabled = hevcSupported,
                        onClick = { editorViewModel.updateExportConfig(config.copy(codec = VideoCodecOption.H265)) },
                        label = { Text(if (hevcSupported) VideoCodecOption.H265.label else "H.265 (Unsupported)") }
                    )
                }
            }

            item {
                Text("Bitrate", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BitratePreset.entries) { br ->
                        FilterChip(
                            selected = config.bitratePreset == br,
                            onClick = { editorViewModel.updateExportConfig(config.copy(bitratePreset = br)) },
                            label = { Text(br.label) }
                        )
                    }
                }
                if (config.bitratePreset == BitratePreset.CUSTOM) {
                    Spacer(Modifier.height(6.dp))
                    Text("Custom Bitrate: ${config.customBitrateMbps} Mbps", color = StudioCyan)
                    Slider(
                        value = config.customBitrateMbps.toFloat(),
                        onValueChange = {
                            editorViewModel.updateExportConfig(config.copy(customBitrateMbps = it.toInt()))
                        },
                        valueRange = 2f..45f
                    )
                }
            }

            item {
                when (val state = exportState) {
                    ExportUiState.Idle -> {
                        Button(
                            onClick = editorViewModel::startExport,
                            enabled = timeline.mainClips.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("start_export_button")
                        ) {
                            Icon(Icons.Default.MovieCreation, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Render & Export MP4")
                        }
                    }

                    is ExportUiState.Exporting -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioSurface),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StudioViolet, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(state.stage, style = MaterialTheme.typography.titleSmall)
                                    Text("${state.percent}%", style = MaterialTheme.typography.labelLarge, color = StudioCyan)
                                }
                                LinearProgressIndicator(
                                    progress = { state.percent / 100f },
                                    color = StudioViolet,
                                    trackColor = StudioBackground,
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                )
                                OutlinedButton(
                                    onClick = editorViewModel::cancelExport,
                                    modifier = Modifier.fillMaxWidth().testTag("cancel_export_button")
                                ) {
                                    Icon(Icons.Default.Cancel, null, tint = StudioError)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cancel Export", color = StudioError)
                                }
                            }
                        }
                    }

                    is ExportUiState.Completed -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x2210B981)),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StudioSuccess, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, null, tint = StudioSuccess)
                                    Spacer(Modifier.width(8.dp))
                                    Text("MP4 Export Complete!", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "Size: ${StorageUtils.formatFileSize(state.fileSizeBytes)} • Duration: ${TimeFormatters.formatMs(state.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioCyan
                                )
                                if (state.warnings.isNotEmpty()) {
                                    state.warnings.forEach { w ->
                                        Text("Note: $w", style = MaterialTheme.typography.labelSmall, color = StudioWarning)
                                    }
                                }
                                savedBanner?.let {
                                    Text(it, style = MaterialTheme.typography.labelMedium, color = StudioSuccess)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { previewExportedPath = state.filePath },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Preview")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val safeName = (project?.name ?: "sypayy_video")
                                                .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                                            saveLocationLauncher.launch("$safeName.mp4")
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.SaveAs, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Save As")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val file = File(state.filePath)
                                            if (file.exists()) {
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file
                                                )
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "video/mp4"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(share, "Share Sypayy Video"))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                }
                                TextButton(
                                    onClick = editorViewModel::resetExportState,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Export Another Version")
                                }
                            }
                        }
                    }

                    is ExportUiState.Failed -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x22EF4444)),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StudioError, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ErrorOutline, null, tint = StudioError)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Export Failed", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(state.message, style = MaterialTheme.typography.bodySmall)
                                Button(
                                    onClick = editorViewModel::startExport,
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet)
                                ) { Text("Retry Export") }
                            }
                        }
                    }
                }
            }
        }
    }

    previewExportedPath?.let { path ->
        ExportedVideoPreviewDialog(
            filePath = path,
            onDismiss = { previewExportedPath = null }
        )
    }
}

@Composable
private fun ExportedVideoPreviewDialog(
    filePath: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(filePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(filePath))))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Exported MP4 Output") },
        text = {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = true
                        this.player = player
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
