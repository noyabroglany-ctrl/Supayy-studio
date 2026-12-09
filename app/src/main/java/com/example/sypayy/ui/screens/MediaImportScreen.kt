package com.example.sypayy.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.ui.viewmodel.EditorViewModel
import com.example.sypayy.ui.viewmodel.MediaSortOrder
import com.example.sypayy.utils.StorageUtils
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaImportScreen(
    editorViewModel: EditorViewModel,
    asOverlayMode: Boolean = false,
    onBack: () -> Unit,
    onImported: () -> Unit
) {
    val stagedAssets by editorViewModel.importedAssets.collectAsStateWithLifecycle()
    val isInspecting by editorViewModel.isInspectingMedia.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(MediaSortOrder.NEWEST) }
    var previewAsset by remember { mutableStateOf<MediaAsset?>(null) }

    val visualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            editorViewModel.inspectAndStageUris(uris)
        }
    }

    val safDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            editorViewModel.inspectAndStageUris(uris)
        }
    }

    val filteredAssets = remember(stagedAssets, searchQuery, sortOrder) {
        val searched = if (searchQuery.isBlank()) stagedAssets else {
            stagedAssets.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
        }
        when (sortOrder) {
            MediaSortOrder.NEWEST -> searched.sortedByDescending { it.addedAtMs }
            MediaSortOrder.NAME -> searched.sortedBy { it.displayName.lowercase() }
            MediaSortOrder.DURATION -> searched.sortedByDescending { it.durationMs }
            MediaSortOrder.SIZE -> searched.sortedByDescending { it.fileSizeBytes }
        }
    }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text(if (asOverlayMode) "Import Overlay Media" else "Import Media") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .navigationBarsPadding()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val chosen = filteredAssets.filter { it.id in selectedIds }
                Button(
                    enabled = chosen.isNotEmpty(),
                    onClick = {
                        editorViewModel.importAssetsToTimeline(chosen, asOverlay = asOverlayMode)
                        onImported()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("confirm_media_import_button")
                ) {
                    Text(
                        if (chosen.isEmpty()) "Select Media to Import"
                        else if (asOverlayMode) "Add ${chosen.size} as Overlay"
                        else "Add ${chosen.size} to Timeline"
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    "Supports MP4, MOV, MKV, WEBM, JPG, PNG, WEBP, MP3, WAV, M4A, AAC",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            visualPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("photo_picker_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery Picker")
                    }
                    OutlinedButton(
                        onClick = {
                            safDocumentPicker.launch(
                                arrayOf("video/*", "image/*", "audio/*")
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("saf_picker_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Files / Audio")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search imported files...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MediaSortOrder.entries) { order ->
                        FilterChip(
                            selected = sortOrder == order,
                            onClick = { sortOrder = order },
                            label = { Text("Sort: ${order.label}") }
                        )
                    }
                }
            }

            if (isInspecting) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = StudioCyan)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Inspecting codecs, duration & resolution...")
                    }
                }
            }

            if (filteredAssets.isEmpty() && !isInspecting) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Tap Gallery Picker or Files / Audio above to inspect and select videos, photos, or audio tracks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTextSecondary
                        )
                    }
                }
            }

            items(filteredAssets, key = { it.id }) { asset ->
                val isSelected = asset.id in selectedIds
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0x288B5CF6) else StudioSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) StudioViolet else StudioBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            selectedIds = if (isSelected) selectedIds - asset.id else selectedIds + asset.id
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            if (asset.mediaType == MediaType.IMAGE) {
                                AsyncImage(
                                    model = Uri.parse(asset.uriString),
                                    contentDescription = asset.displayName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    when (asset.mediaType) {
                                        MediaType.VIDEO -> Icons.Default.VideoFile
                                        MediaType.AUDIO -> Icons.Default.AudioFile
                                        MediaType.IMAGE -> Icons.Default.Image
                                    },
                                    contentDescription = null,
                                    tint = StudioCyan
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                asset.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val resStr = if (asset.width > 0 && asset.height > 0) "${asset.width}×${asset.height} • " else ""
                            Text(
                                "$resStr${TimeFormatters.formatMsCompact(asset.durationMs)} • ${StorageUtils.formatFileSize(asset.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioCyan
                            )
                            Text(
                                asset.mimeType,
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioTextSecondary
                            )
                        }
                        IconButton(onClick = { previewAsset = asset }) {
                            Icon(Icons.Default.PlayCircle, contentDescription = "Preview media before import")
                        }
                        if (isSelected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = StudioViolet)
                        }
                    }
                }
            }
        }
    }

    previewAsset?.let { asset ->
        MediaPreImportPreviewDialog(
            asset = asset,
            onDismiss = { previewAsset = null }
        )
    }
}

@Composable
private fun MediaPreImportPreviewDialog(
    asset: MediaAsset,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(asset.uriString) {
        if (asset.mediaType != MediaType.IMAGE) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(asset.uriString)))
                prepare()
                playWhenReady = true
            }
        } else null
    }
    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text(asset.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (asset.mediaType == MediaType.IMAGE) {
                    AsyncImage(
                        model = Uri.parse(asset.uriString),
                        contentDescription = asset.displayName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else if (player != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                this.player = player
                                useController = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Text(
                    "Duration: ${TimeFormatters.formatMs(asset.durationMs)} | Size: ${StorageUtils.formatFileSize(asset.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
