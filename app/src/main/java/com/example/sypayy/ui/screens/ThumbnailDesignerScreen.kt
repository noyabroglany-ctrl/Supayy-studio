package com.example.sypayy.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sypayy.domain.FilterPreset
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.ThumbnailElement
import com.example.sypayy.domain.ThumbnailBrushPoint
import com.example.sypayy.domain.ThumbnailShapeType
import com.example.sypayy.domain.ThumbnailTextAlignment
import com.example.sypayy.thumbnail.ThumbnailExportFormat
import com.example.sypayy.ui.viewmodel.ThumbnailViewModel
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThumbnailDesignerScreen(
    projectId: String?,
    thumbnailViewModel: ThumbnailViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(projectId) {
        thumbnailViewModel.loadProjectClips(projectId)
    }

    val context = LocalContext.current
    val project by thumbnailViewModel.thumbnailProject.collectAsStateWithLifecycle()
    val savedThumbnails by thumbnailViewModel.savedThumbnails.collectAsStateWithLifecycle()
    val selectedId by thumbnailViewModel.selectedElementId.collectAsStateWithLifecycle()
    val projectClips by thumbnailViewModel.projectVideoClips.collectAsStateWithLifecycle()
    val previewBmp by thumbnailViewModel.previewBitmap.collectAsStateWithLifecycle()
    val isBusy by thumbnailViewModel.isBusy.collectAsStateWithLifecycle()
    val status by thumbnailViewModel.statusMessage.collectAsStateWithLifecycle()
    val lastFile by thumbnailViewModel.lastExportedFile.collectAsStateWithLifecycle()
    val canUndo by thumbnailViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by thumbnailViewModel.canRedo.collectAsStateWithLifecycle()

    var aiBgPrompt by remember { mutableStateOf("Vibrant dramatic mountain sunrise sky, ultra crisp") }
    var selectedClipIndex by remember { mutableStateOf(0) }
    var frameTimestampMs by remember { mutableFloatStateOf(project.backgroundFrameTimeMs.toFloat()) }
    var brushMode by remember { mutableStateOf(false) }
    var eraserMode by remember { mutableStateOf(false) }
    var maskMode by remember { mutableStateOf(false) }
    var brushWidth by remember { mutableFloatStateOf(0.012f) }
    var brushColor by remember { mutableStateOf(0xFFFF3B30L) }
    val editorPalette = listOf(
        0xFFFFFFFFL, 0xFF111111L, 0xCC111827L, 0xFFFF3B30L, 0xFFFF9500L,
        0xFFFFD60AL, 0xFF30D158L, 0xFF0A84FFL, 0xFF5E5CE6L,
        0xFFBF5AF2L, 0xFFFF2D55L
    )
    val pendingBrushPoints = remember { mutableStateListOf<Offset>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { thumbnailViewModel.setPhotoPickerBackground(it) }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            if (lastFile?.extension == "jpg") "image/jpeg" else "image/png"
        )
    ) { destUri ->
        destUri?.let { thumbnailViewModel.copyLastExportToUri(it) }
    }

    val selectedElement = project.elements.firstOrNull { it.id == selectedId }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Thumbnail Studio (1280×720)") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Brush, Eraser & Background Mask", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = brushMode && !eraserMode,
                                onClick = { brushMode = true; eraserMode = false; maskMode = false },
                                label = { Text("Brush") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = brushMode && eraserMode,
                                onClick = { brushMode = true; eraserMode = true; maskMode = false },
                                label = { Text("Eraser") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = maskMode,
                                onClick = { maskMode = true; brushMode = false; eraserMode = false },
                                label = { Text("Mask") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { brushMode = false; eraserMode = false; maskMode = false },
                                modifier = Modifier.weight(1f)
                            ) { Text("Select") }
                        }
                        if (brushMode || maskMode) {
                            Text(
                                (if (maskMode) "Mask brush size " else "Brush size ") +
                                    (brushWidth * 1280).toInt() + " px",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = brushWidth,
                                onValueChange = { brushWidth = it },
                                valueRange = 0.003f..0.12f
                            )
                            if (brushMode && !eraserMode) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0xFFFF3B30L, 0xFFFFFFFFL, 0xFF111111L, 0xFFFFD60AL, 0xFF30D158L, 0xFF0A84FFL).forEach { color ->
                                        FilterChip(
                                            selected = brushColor == color,
                                            onClick = { brushColor = color },
                                            label = { Text("●", color = Color(color)) }
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                when {
                                    maskMode -> "Mask: photo bölegini aýyr, aşagyndaky fon açylar."
                                    brushMode -> "Canvas-da barmagyň bilen çek."
                                    else -> "Canvas-da gatlagy süýşür."
                                },
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = thumbnailViewModel::clearBrushStrokes,
                                enabled = project.brushStrokes.isNotEmpty()
                            ) { Text("Clear paint") }
                        }
                        if (maskMode || project.backgroundMaskStrokes.isNotEmpty()) {
                            OutlinedButton(
                                onClick = thumbnailViewModel::clearBackgroundMask,
                                enabled = project.backgroundMaskStrokes.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Clear background mask") }
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                        .border(1.dp, StudioViolet, RoundedCornerShape(14.dp))
                        .pointerInput(selectedElement?.id, brushMode, eraserMode, maskMode, brushWidth, brushColor) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    if (brushMode || maskMode) {
                                        pendingBrushPoints.clear()
                                        pendingBrushPoints.add(offset)
                                    }
                                },
                                onDragEnd = {
                                    if ((brushMode || maskMode) && pendingBrushPoints.isNotEmpty()) {
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val normalized = pendingBrushPoints.map { point ->
                                            ThumbnailBrushPoint(
                                                x = (point.x / w).coerceIn(0f, 1f),
                                                y = (point.y / h).coerceIn(0f, 1f)
                                            )
                                        }
                                        if (maskMode) {
                                            thumbnailViewModel.addBackgroundMaskStroke(normalized, brushWidth)
                                        } else {
                                            thumbnailViewModel.addBrushStroke(
                                                points = normalized,
                                                colorHex = brushColor,
                                                widthFraction = brushWidth,
                                                isEraser = eraserMode
                                            )
                                        }
                                        pendingBrushPoints.clear()
                                    }
                                },
                                onDragCancel = { pendingBrushPoints.clear() }
                            ) { change, dragAmount ->
                                change.consume()
                                if (brushMode || maskMode) {
                                    pendingBrushPoints.add(change.position)
                                } else {
                                    val el = selectedElement ?: return@detectDragGestures
                                    val dx = dragAmount.x / size.width.coerceAtLeast(1)
                                    val dy = dragAmount.y / size.height.coerceAtLeast(1)
                                    val nx = (el.normX + dx).coerceIn(0.05f, 0.95f)
                                    val ny = (el.normY + dy).coerceIn(0.05f, 0.95f)
                                    val updated = when (el) {
                                        is ThumbnailElement.TextElement -> el.copy(normX = nx, normY = ny)
                                        is ThumbnailElement.ShapeElement -> el.copy(normX = nx, normY = ny)
                                        is ThumbnailElement.StickerElement -> el.copy(normX = nx, normY = ny)
                                    }
                                    thumbnailViewModel.updateElement(updated)
                                }
                            }
                        }
                        .pointerInput(project.elements, brushMode, maskMode) {
                            detectTapGestures { offset ->
                                if (!brushMode && !maskMode) {
                                    val canvasWidth = size.width.coerceAtLeast(1)
                                    val canvasHeight = size.height.coerceAtLeast(1)
                                    val hitId = com.example.sypayy.thumbnail.ThumbnailElementHitTest.findTopmostElementAt(
                                        elements = project.elements,
                                        xFraction = offset.x / canvasWidth,
                                        yFraction = offset.y / canvasHeight,
                                        canvasWidth = canvasWidth,
                                        canvasHeight = canvasHeight
                                    )
                                    thumbnailViewModel.selectElement(hitId)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    previewBmp?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "1280x720 Thumbnail Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } ?: Text("Rendering 1280×720 preview...", color = StudioCyan)
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = thumbnailViewModel::undo,
                        enabled = canUndo,
                        modifier = Modifier.weight(1f).testTag("thumbnail_undo_button")
                    ) {
                        Text("↶ Undo")
                    }
                    OutlinedButton(
                        onClick = thumbnailViewModel::redo,
                        enabled = canRedo,
                        modifier = Modifier.weight(1f).testTag("thumbnail_redo_button")
                    ) {
                        Text("Redo ↷")
                    }
                }
            }

            if (isBusy) {
                item { CircularProgressIndicator(color = StudioCyan) }
            }
            status?.let { msg ->
                item { Text(msg, style = MaterialTheme.typography.bodySmall, color = StudioCyan) }
            }

            // Background Source: Photo Picker, Project Video Frame, or AI
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Background Source", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f).testTag("thumbnail_pick_photo_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Photo Picker")
                            }
                            OutlinedButton(
                                onClick = thumbnailViewModel::saveThumbnailProject,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save Design")
                            }
                        }

                        Text("Crop & Rotate Background", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { thumbnailViewModel.rotateBackground(-90f) },
                                modifier = Modifier.weight(1f)
                            ) { Text("↶ 90°") }
                            OutlinedButton(
                                onClick = { thumbnailViewModel.rotateBackground(90f) },
                                modifier = Modifier.weight(1f)
                            ) { Text("90° ↷") }
                            OutlinedButton(
                                onClick = thumbnailViewModel::resetBackgroundTransform,
                                modifier = Modifier.weight(1f)
                            ) { Text("Reset") }
                        }
                        Text("Zoom ${(project.backgroundZoom * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = project.backgroundZoom.coerceIn(1f, 3f),
                            onValueChange = {
                                thumbnailViewModel.setBackgroundCrop(it, project.backgroundOffsetX, project.backgroundOffsetY)
                            },
                            valueRange = 1f..3f
                        )
                        Text("Crop position — Horizontal", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = project.backgroundOffsetX.coerceIn(-0.5f, 0.5f),
                            onValueChange = {
                                thumbnailViewModel.setBackgroundCrop(project.backgroundZoom, it, project.backgroundOffsetY)
                            },
                            valueRange = -0.5f..0.5f
                        )
                        Text("Crop position — Vertical", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = project.backgroundOffsetY.coerceIn(-0.5f, 0.5f),
                            onValueChange = {
                                thumbnailViewModel.setBackgroundCrop(project.backgroundZoom, project.backgroundOffsetX, it)
                            },
                            valueRange = -0.5f..0.5f
                        )

                        if (projectClips.isNotEmpty()) {
                            val activeClip = projectClips.getOrNull(selectedClipIndex) ?: projectClips.first()
                            Text("Extract Video Frame (${frameTimestampMs.toLong()} ms)", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = frameTimestampMs.coerceIn(0f, activeClip.sourceDurationMs.toFloat().coerceAtLeast(100f)),
                                onValueChange = {
                                    frameTimestampMs = it
                                    thumbnailViewModel.setVideoFrameBackground(activeClip, it.toLong())
                                },
                                valueRange = 0f..activeClip.sourceDurationMs.toFloat().coerceAtLeast(100f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = aiBgPrompt,
                                onValueChange = { aiBgPrompt = it },
                                label = { Text("AI Background Prompt (Optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { thumbnailViewModel.generateAiBackground(aiBgPrompt) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Generate AI background", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Color Grading
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Filter & Color Grade", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(FilterPreset.entries) { f ->
                                FilterChip(
                                    selected = project.backgroundFilter == f,
                                    onClick = { thumbnailViewModel.setGrading(f, project.brightness, project.contrast, project.saturation) },
                                    label = { Text(f.label) }
                                )
                            }
                        }
                        Text("Brightness / Contrast / Saturation", style = MaterialTheme.typography.labelSmall)
                        Slider(value = project.brightness, onValueChange = { thumbnailViewModel.setGrading(project.backgroundFilter, it, project.contrast, project.saturation) }, valueRange = -0.6f..0.6f)
                        Slider(value = project.contrast, onValueChange = { thumbnailViewModel.setGrading(project.backgroundFilter, project.brightness, it, project.saturation) }, valueRange = -0.5f..0.8f)
                        Slider(value = project.saturation, onValueChange = { thumbnailViewModel.setGrading(project.backgroundFilter, project.brightness, project.contrast, it) }, valueRange = -0.8f..0.8f)
                    }
                }
            }

            // Add Elements & Layer Selector
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { thumbnailViewModel.addTextElement() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.TextFields, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Text")
                    }
                    OutlinedButton(onClick = { thumbnailViewModel.addShapeElement() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Category, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Shape")
                    }
                    OutlinedButton(onClick = { thumbnailViewModel.addStickerElement("🔥") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.EmojiEmotions, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sticker")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Layers • top item renders above lower items", style = MaterialTheme.typography.labelSmall)
                    project.elements.asReversed().forEachIndexed { displayIndex, el ->
                        val actualIndex = project.elements.lastIndex - displayIndex
                        val label = when (el) {
                            is ThumbnailElement.TextElement -> "Text: ${el.text.take(16)}"
                            is ThumbnailElement.ShapeElement -> el.shapeType.label
                            is ThumbnailElement.StickerElement -> "Sticker ${el.emoji}"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().background(
                                if (el.id == selectedId) StudioBorder else StudioSurface,
                                RoundedCornerShape(8.dp)
                            ).padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(selected = el.id == selectedId, onClick = { thumbnailViewModel.selectElement(el.id) }, label = { Text(label, maxLines = 1) }, modifier = Modifier.weight(1f))
                            IconButton(onClick = { thumbnailViewModel.setElementVisibility(el.id, !el.visible) }) {
                                Icon(if (el.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = if (el.visible) "Hide layer" else "Show layer")
                            }
                            OutlinedButton(onClick = { thumbnailViewModel.moveElement(el.id, -1) }, enabled = actualIndex > 0, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("↓") }
                            OutlinedButton(onClick = { thumbnailViewModel.moveElement(el.id, 1) }, enabled = actualIndex < project.elements.lastIndex, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("↑") }
                        }
                    }
                }
            }

            // Selected Element Properties (Drag on canvas OR edit here)
            selectedElement?.let { el ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Edit Selected Layer (Drag on canvas to move)", style = MaterialTheme.typography.titleSmall)
                                IconButton(onClick = { thumbnailViewModel.deleteElement(el.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete element", tint = StudioError)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { thumbnailViewModel.duplicateElement(el.id) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) { Text("Duplicate") }
                                OutlinedButton(
                                    onClick = { thumbnailViewModel.alignElementToCenter(el.id, true) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) { Text("Center X") }
                                OutlinedButton(
                                    onClick = { thumbnailViewModel.alignElementToCenter(el.id, false) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) { Text("Center Y") }
                            }
                            Text("Opacity ${(el.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = el.opacity.coerceIn(0f, 1f),
                                onValueChange = { value ->
                                    val updated = when (el) {
                                        is ThumbnailElement.TextElement -> el.copy(opacity = value)
                                        is ThumbnailElement.ShapeElement -> el.copy(opacity = value)
                                        is ThumbnailElement.StickerElement -> el.copy(opacity = value)
                                    }
                                    thumbnailViewModel.updateElement(updated)
                                },
                                valueRange = 0f..1f
                            )
                            when (el) {
                                is ThumbnailElement.TextElement -> {
                                    OutlinedTextField(
                                        value = el.text,
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(text = it)) },
                                        label = { Text("Headline Text") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(TextFontOption.entries) { f ->
                                            FilterChip(selected = el.font == f, onClick = { thumbnailViewModel.updateElement(el.copy(font = f)) }, label = { Text(f.label) })
                                        }
                                    }
                                    Text("Text alignment", style = MaterialTheme.typography.labelSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ThumbnailTextAlignment.entries.forEach { alignment ->
                                            FilterChip(
                                                selected = el.textAlignment == alignment,
                                                onClick = { thumbnailViewModel.updateElement(el.copy(textAlignment = alignment)) },
                                                label = { Text(alignment.label) }
                                            )
                                        }
                                    }
                                    Text("Letter spacing ${"%.2f".format(el.letterSpacing)} em", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.letterSpacing.coerceIn(-0.1f, 0.3f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(letterSpacing = it)) },
                                        valueRange = -0.1f..0.3f
                                    )
                                    Text("Line spacing ${"%.2f".format(el.lineSpacingMultiplier)}×", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.lineSpacingMultiplier.coerceIn(0.5f, 2.5f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(lineSpacingMultiplier = it)) },
                                        valueRange = 0.5f..2.5f
                                    )
                                    Text("Extra line spacing ${el.lineSpacingExtraPx.toInt()} px", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.lineSpacingExtraPx.coerceIn(-20f, 80f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(lineSpacingExtraPx = it)) },
                                        valueRange = -20f..80f
                                    )
                                    Text("Size ${el.fontSizePx.toInt()} px • Rot ${el.rotationDegrees.toInt()}°", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = el.fontSizePx, onValueChange = { thumbnailViewModel.updateElement(el.copy(fontSizePx = it)) }, valueRange = 36f..180f)
                                    Slider(value = el.rotationDegrees, onValueChange = { thumbnailViewModel.updateElement(el.copy(rotationDegrees = it)) }, valueRange = -45f..45f)
                                    Text("Text color", style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(editorPalette) { color ->
                                            FilterChip(
                                                selected = el.colorHex == color,
                                                onClick = { thumbnailViewModel.updateElement(el.copy(colorHex = color)) },
                                                label = { Text("●", color = Color(color)) }
                                            )
                                        }
                                    }
                                    Text("Outline color", style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(editorPalette) { color ->
                                            FilterChip(
                                                selected = el.outlineColorHex == color,
                                                onClick = { thumbnailViewModel.updateElement(el.copy(outlineColorHex = color)) },
                                                label = { Text("●", color = Color(color)) }
                                            )
                                        }
                                    }
                                    Text("Outline width ${el.outlineWidthPx.toInt()} px", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.outlineWidthPx.coerceIn(0f, 24f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(outlineWidthPx = it)) },
                                        valueRange = 0f..24f
                                    )
                                    FilterChip(
                                        selected = el.shadowEnabled,
                                        onClick = { thumbnailViewModel.updateElement(el.copy(shadowEnabled = !el.shadowEnabled)) },
                                        label = { Text(if (el.shadowEnabled) "Shadow: On" else "Shadow: Off") }
                                    )
                                    FilterChip(
                                        selected = el.backgroundEnabled,
                                        onClick = { thumbnailViewModel.updateElement(el.copy(backgroundEnabled = !el.backgroundEnabled)) },
                                        label = { Text(if (el.backgroundEnabled) "Text panel: On" else "Text panel: Off") }
                                    )
                                    Text("Text panel color", style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(editorPalette) { color ->
                                            FilterChip(
                                                selected = el.backgroundColorHex == color,
                                                onClick = { thumbnailViewModel.updateElement(el.copy(backgroundColorHex = color)) },
                                                label = { Text("●", color = Color(color)) }
                                            )
                                        }
                                    }
                                    Text("Panel padding ${el.backgroundPaddingPx.toInt()} px", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.backgroundPaddingPx.coerceIn(0f, 64f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(backgroundPaddingPx = it)) },
                                        valueRange = 0f..64f
                                    )
                                    Text("Panel corner radius ${el.backgroundCornerRadiusPx.toInt()} px", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.backgroundCornerRadiusPx.coerceIn(0f, 96f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(backgroundCornerRadiusPx = it)) },
                                        valueRange = 0f..96f
                                    )
                                }
                                is ThumbnailElement.ShapeElement -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ThumbnailShapeType.entries.forEach { st ->
                                            FilterChip(selected = el.shapeType == st, onClick = { thumbnailViewModel.updateElement(el.copy(shapeType = st)) }, label = { Text(st.label) })
                                        }
                                    }
                                    Text("Width / Height / Rotation", style = MaterialTheme.typography.labelSmall)
                                    Slider(value = el.widthFraction, onValueChange = { thumbnailViewModel.updateElement(el.copy(widthFraction = it)) }, valueRange = 0.1f..0.9f)
                                    Slider(value = el.heightFraction, onValueChange = { thumbnailViewModel.updateElement(el.copy(heightFraction = it)) }, valueRange = 0.06f..0.7f)
                                    Slider(value = el.rotationDegrees, onValueChange = { thumbnailViewModel.updateElement(el.copy(rotationDegrees = it)) }, valueRange = -45f..45f)
                                    Text("Shape fill", style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(editorPalette) { color ->
                                            FilterChip(
                                                selected = el.fillColorHex == color,
                                                onClick = { thumbnailViewModel.updateElement(el.copy(fillColorHex = color)) },
                                                label = { Text("●", color = Color(color)) }
                                            )
                                        }
                                    }
                                    Text("Shape border", style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(editorPalette) { color ->
                                            FilterChip(
                                                selected = el.borderColorHex == color,
                                                onClick = { thumbnailViewModel.updateElement(el.copy(borderColorHex = color)) },
                                                label = { Text("●", color = Color(color)) }
                                            )
                                        }
                                    }
                                    Text("Border width ${el.borderWidthPx.toInt()} px", style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = el.borderWidthPx.coerceIn(0f, 20f),
                                        onValueChange = { thumbnailViewModel.updateElement(el.copy(borderWidthPx = it)) },
                                        valueRange = 0f..20f
                                    )
                                }
                                is ThumbnailElement.StickerElement -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("🔥", "⚡", "🎬", "⭐", "🚀", "😱").forEach { emoji ->
                                            FilterChip(selected = el.emoji == emoji, onClick = { thumbnailViewModel.updateElement(el.copy(emoji = emoji)) }, label = { Text(emoji) })
                                        }
                                    }
                                    Slider(value = el.sizePx, onValueChange = { thumbnailViewModel.updateElement(el.copy(sizePx = it)) }, valueRange = 56f..280f)
                                    Slider(value = el.rotationDegrees, onValueChange = { thumbnailViewModel.updateElement(el.copy(rotationDegrees = it)) }, valueRange = -45f..45f)
                                }
                            }
                        }
                    }
                }
            }

            // Export 1280x720 PNG or JPEG
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { thumbnailViewModel.exportThumbnail(ThumbnailExportFormat.PNG) },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        modifier = Modifier.weight(1f).testTag("export_thumbnail_png_button")
                    ) { Text("Export 1280×720 PNG") }
                    Button(
                        onClick = { thumbnailViewModel.exportThumbnail(ThumbnailExportFormat.JPEG) },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioCyan),
                        modifier = Modifier.weight(1f).testTag("export_thumbnail_jpg_button")
                    ) { Text("Export 1280×720 JPG", color = Color.Black) }
                }
                lastFile?.let { file ->
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { saveAsLauncher.launch(file.name) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.SaveAs, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save As")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = if (file.extension == "jpg") "image/jpeg" else "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share 1280×720 Thumbnail"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            }

            if (savedThumbnails.isNotEmpty()) {
                item { Text("Saved Thumbnail Designs (${savedThumbnails.size})", style = MaterialTheme.typography.titleMedium) }
                items(savedThumbnails, key = { it.id }) { saved ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(StudioSurface, RoundedCornerShape(10.dp)).padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(saved.title, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { thumbnailViewModel.loadSavedThumbnail(saved) }) { Text("Load") }
                        IconButton(onClick = { thumbnailViewModel.deleteSavedThumbnail(saved.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete saved thumbnail", tint = StudioError)
                        }
                    }
                }
            }
        }
    }
}
