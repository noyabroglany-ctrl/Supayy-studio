package com.example.sypayy.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.sypayy.domain.ChromaKeyConfig
import com.example.sypayy.domain.KeyframeInterpolation
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.MaskShape
import com.example.sypayy.domain.MaskSpec
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.VideoClip
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import kotlin.math.roundToInt

@Composable
fun ChromaKeyEditorSheet(
    title: String,
    initialConfig: ChromaKeyConfig,
    onApply: (ChromaKeyConfig) -> Unit
) {
    var config by remember(title, initialConfig) { mutableStateOf(initialConfig) }
    val keySwatches = listOf(
        "Green" to 0xFF00D84AL,
        "Lime" to 0xFF22C55EL,
        "Blue" to 0xFF1D4ED8L,
        "Cyan" to 0xFF06B6D4L,
        "White" to 0xFFFFFFFFL,
        "Black" to 0xFF0A0A0AL
    )
    val bgSwatches = listOf(
        "Clear" to 0x00000000L,
        "Studio" to 0xFF101014L,
        "Violet" to 0xFF6D28D9L,
        "Teal" to 0xFF0E7490L,
        "Light" to 0xFFF8FAFC
    )

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chroma Key • $title", style = MaterialTheme.typography.titleLarge)
            Switch(
                checked = config.enabled,
                onCheckedChange = {
                    val next = config.copy(enabled = it)
                    config = next
                    onApply(next)
                }
            )
        }
        Text(
            "GPU OpenGL chroma-key shader removes green/blue backgrounds with spill suppression.",
            style = MaterialTheme.typography.bodySmall,
            color = StudioTextSecondary
        )

        Text("Key Screen Color", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(keySwatches) { (name, hex) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(hex.toInt()))
                            .border(
                                width = if (config.keyColorHex == hex) 3.dp else 1.dp,
                                color = if (config.keyColorHex == hex) StudioCyan else StudioBorder,
                                shape = CircleShape
                            )
                            .clickable {
                                val next = config.copy(keyColorHex = hex, enabled = true)
                                config = next
                                onApply(next)
                            }
                    )
                    Text(name, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                }
            }
        }

        Text("Similarity (${(config.similarity * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = config.similarity,
            onValueChange = { config = config.copy(similarity = it) },
            onValueChangeFinished = { onApply(config) },
            valueRange = 0.05f..0.85f
        )

        Text("Edge Smoothing (${(config.smoothness * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = config.smoothness,
            onValueChange = { config = config.copy(smoothness = it) },
            onValueChangeFinished = { onApply(config) },
            valueRange = 0.01f..0.45f
        )

        Text("Spill Suppression (${(config.spillSuppression * 100).roundToInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = config.spillSuppression,
            onValueChange = { config = config.copy(spillSuppression = it) },
            onValueChangeFinished = { onApply(config) },
            valueRange = 0f..1f
        )

        Text("Background Replacement Fill", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            bgSwatches.forEach { (label, hex) ->
                FilterChip(
                    selected = config.backgroundColorHex == hex,
                    onClick = {
                        val next = config.copy(backgroundColorHex = hex)
                        config = next
                        onApply(next)
                    },
                    label = { Text(label) }
                )
            }
        }

        Button(
            onClick = { onApply(config) },
            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Apply Chroma Key") }
    }
}

@Composable
fun MaskEditorSheet(
    title: String,
    initialMask: MaskSpec,
    playheadMs: Long,
    onApplyMask: (MaskSpec) -> Unit,
    onKeyframeMaskAtPlayhead: (KeyframeProperty, Long, Float, KeyframeInterpolation) -> Unit
) {
    var mask by remember(title, initialMask) { mutableStateOf(initialMask) }

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Masking • $title", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Invert", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.width(6.dp))
                Switch(
                    checked = mask.inverted,
                    onCheckedChange = {
                        mask = mask.copy(inverted = it)
                        onApplyMask(mask)
                    }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MaskShape.entries) { shape ->
                FilterChip(
                    selected = mask.shape == shape,
                    onClick = {
                        mask = mask.copy(shape = shape)
                        onApplyMask(mask)
                    },
                    label = { Text(shape.label) }
                )
            }
        }

        if (mask.shape != MaskShape.NONE) {
            Text("Position X (${(mask.posX * 100).roundToInt()}%) • Y (${(mask.posY * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
            Slider(value = mask.posX, onValueChange = { mask = mask.copy(posX = it) }, onValueChangeFinished = { onApplyMask(mask) }, valueRange = 0f..1f)
            Slider(value = mask.posY, onValueChange = { mask = mask.copy(posY = it) }, onValueChangeFinished = { onApplyMask(mask) }, valueRange = 0f..1f)

            Text("Width (${(mask.width * 100).roundToInt()}%) • Height (${(mask.height * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
            Slider(value = mask.width, onValueChange = { mask = mask.copy(width = it) }, onValueChangeFinished = { onApplyMask(mask) }, valueRange = 0.08f..1f)
            Slider(value = mask.height, onValueChange = { mask = mask.copy(height = it) }, onValueChangeFinished = { onApplyMask(mask) }, valueRange = 0.08f..1f)

            Text("Rotation (${mask.rotationDegrees.roundToInt()}°) • Feather (${(mask.feather * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
            Slider(value = mask.rotationDegrees, onValueChange = { mask = mask.copy(rotationDegrees = it) }, onValueChangeFinished = { onApplyMask(mask) }, valueRange = -180f..180f)
            Slider(value = mask.feather, onValueChange = { mask = mask.copy(feather = it) }, onValueChangeFinished = { onApplyMask(mask) }, valueRange = 0.005f..0.35f)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onKeyframeMaskAtPlayhead(KeyframeProperty.MASK_POS_X, playheadMs, mask.posX, KeyframeInterpolation.EASE_IN_OUT)
                        onKeyframeMaskAtPlayhead(KeyframeProperty.MASK_POS_Y, playheadMs, mask.posY, KeyframeInterpolation.EASE_IN_OUT)
                        onKeyframeMaskAtPlayhead(KeyframeProperty.MASK_WIDTH, playheadMs, mask.width, KeyframeInterpolation.EASE_IN_OUT)
                        onKeyframeMaskAtPlayhead(KeyframeProperty.MASK_HEIGHT, playheadMs, mask.height, KeyframeInterpolation.EASE_IN_OUT)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Keyframe Mask")
                }
                Button(
                    onClick = { onApplyMask(mask) },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                    modifier = Modifier.weight(1f)
                ) { Text("Apply Mask") }
            }
        }
    }
}

@Composable
fun MotionTrackingSheet(
    clip: VideoClip,
    playheadMs: Long,
    isTracking: Boolean,
    motionTracks: List<MotionTrackPath>,
    texts: List<TextOverlayItem>,
    stickers: List<StickerOverlayItem>,
    overlays: List<OverlayClip>,
    onAutoTrack: (String, Float, Float, String) -> Unit,
    onAddManualPoint: (String?, String, Long, Float, Float) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onAttachText: (String, String?) -> Unit,
    onAttachSticker: (String, String?) -> Unit,
    onAttachOverlay: (String, String?) -> Unit
) {
    var targetX by remember(clip.id) { mutableFloatStateOf(0.5f) }
    var targetY by remember(clip.id) { mutableFloatStateOf(0.5f) }
    var label by remember { mutableStateOf("Subject 1") }
    val activeTrack = motionTracks.firstOrNull { it.clipId == clip.id } ?: motionTracks.firstOrNull()

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Motion Tracking Studio", style = MaterialTheme.typography.titleLarge)
        Text(
            "Drag the cyan reticle onto the object you want to follow, then run Patch SAD Auto-Track or add manual frame points.",
            style = MaterialTheme.typography.bodySmall,
            color = StudioTextSecondary
        )

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Tracked Target Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Interactive Target Frame Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        targetX = (targetX + dragAmount.x / size.width.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                        targetY = (targetY + dragAmount.y / size.height.coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val cx = targetX * size.width
                val cy = targetY * size.height
                val bw = size.width * 0.16f
                val bh = size.height * 0.24f
                drawRect(
                    color = StudioCyan,
                    topLeft = Offset(cx - bw / 2f, cy - bh / 2f),
                    size = Size(bw, bh),
                    style = Stroke(width = 3f)
                )
                drawLine(StudioCyan, Offset(cx - 14f, cy), Offset(cx + 14f, cy), strokeWidth = 2f)
                drawLine(StudioCyan, Offset(cx, cy - 14f), Offset(cx, cy + 14f), strokeWidth = 2f)
            }
            Text(
                text = "Target: ${(targetX * 100).roundToInt()}%, ${(targetY * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = StudioCyan,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                enabled = !isTracking,
                onClick = { onAutoTrack(clip.id, targetX, targetY, label) },
                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                modifier = Modifier.weight(1f)
            ) {
                if (isTracking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.CenterFocusStrong, null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(if (isTracking) "Tracking..." else "Auto-Track Frames")
            }
            OutlinedButton(
                onClick = { onAddManualPoint(activeTrack?.id, clip.id, playheadMs, targetX, targetY) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Add Frame Point")
            }
        }

        if (motionTracks.isNotEmpty()) {
            Text("Saved Tracks & Attachments", style = MaterialTheme.typography.titleSmall)
            motionTracks.forEach { tr ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioSurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr.targetLabel, style = MaterialTheme.typography.titleSmall)
                        Text("${tr.points.size} tracked keyframes", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                    }
                    IconButton(onClick = { onRemoveTrack(tr.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete motion track", tint = StudioError)
                    }
                }
            }

            val bindTrackId = activeTrack?.id
            if (bindTrackId != null) {
                if (texts.isNotEmpty()) {
                    Text("Attach Track to Text", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(texts) { t ->
                            val attached = t.attachedMotionTrackId == bindTrackId
                            FilterChip(
                                selected = attached,
                                onClick = { onAttachText(t.id, if (attached) null else bindTrackId) },
                                label = { Text(t.text.take(14)) }
                            )
                        }
                    }
                }
                if (stickers.isNotEmpty()) {
                    Text("Attach Track to Sticker", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(stickers) { st ->
                            val attached = st.attachedMotionTrackId == bindTrackId
                            FilterChip(
                                selected = attached,
                                onClick = { onAttachSticker(st.id, if (attached) null else bindTrackId) },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
                if (overlays.isNotEmpty()) {
                    Text("Attach Track to Overlay", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(overlays) { ov ->
                            val attached = ov.attachedMotionTrackId == bindTrackId
                            FilterChip(
                                selected = attached,
                                onClick = { onAttachOverlay(ov.id, if (attached) null else bindTrackId) },
                                label = { Text(ov.name.take(14)) }
                            )
                        }
                    }
                }
            }
        }
    }
}
