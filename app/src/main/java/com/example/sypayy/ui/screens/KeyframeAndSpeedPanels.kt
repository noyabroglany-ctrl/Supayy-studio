package com.example.sypayy.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.sypayy.domain.KeyframeInterpolation
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.KeyframeTrack
import com.example.sypayy.domain.SpeedCurvePreset
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.keyframe.KeyframeEvaluator
import com.example.sypayy.speed.SpeedCurveEngine
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun KeyframeEditorSheet(
    clip: VideoClip,
    playheadMs: Long,
    hasCopiedTrack: Boolean,
    onAddOrUpdateKeyframe: (KeyframeProperty, Long, Float, KeyframeInterpolation) -> Unit,
    onDeleteKeyframe: (KeyframeProperty, String) -> Unit,
    onMoveKeyframe: (KeyframeProperty, String, Long) -> Unit,
    onChangeInterpolation: (KeyframeProperty, String, KeyframeInterpolation) -> Unit,
    onCopyTrack: (KeyframeTrack) -> Unit,
    onPasteTrack: () -> Unit,
    onSeekToMs: (Long) -> Unit
) {
    val clipDuration = clip.timelineDurationMs.coerceAtLeast(300L)
    val localMs = (playheadMs - clip.timelineStartMs).coerceIn(0L, clipDuration)
    var selectedProp by remember(clip.id) { mutableStateOf(KeyframeProperty.SCALE) }

    val activeTrack = clip.keyframeTracks.firstOrNull { it.property == selectedProp }
    val keyframes = activeTrack?.keyframes?.sortedBy { it.timeMs }.orEmpty()
    val defaultForProp = when (selectedProp) {
        KeyframeProperty.POS_X -> clip.posX
        KeyframeProperty.POS_Y -> clip.posY
        KeyframeProperty.SCALE -> clip.scale
        KeyframeProperty.ROTATION -> clip.rotationDegrees.toFloat()
        KeyframeProperty.OPACITY -> clip.opacity
        KeyframeProperty.VOLUME -> clip.volume
        KeyframeProperty.BRIGHTNESS -> clip.adjustments.brightness
        KeyframeProperty.CONTRAST -> clip.adjustments.contrast
        KeyframeProperty.SATURATION -> clip.adjustments.saturation
        KeyframeProperty.MASK_POS_X -> clip.mask.posX
        KeyframeProperty.MASK_POS_Y -> clip.mask.posY
        KeyframeProperty.MASK_WIDTH -> clip.mask.width
        KeyframeProperty.MASK_HEIGHT -> clip.mask.height
        KeyframeProperty.MASK_ROTATION -> clip.mask.rotationDegrees
    }

    val evaluated = KeyframeEvaluator.evaluate(clip.keyframeTracks, selectedProp, localMs, defaultForProp)
    var sliderVal by remember(clip.id, selectedProp, localMs, evaluated) { mutableFloatStateOf(evaluated) }
    val nearKf = keyframes.firstOrNull { abs(it.timeMs - localMs) <= 80L } ?: keyframes.lastOrNull()
    var interp by remember(nearKf?.id) {
        mutableStateOf(nearKf?.interpolation ?: KeyframeInterpolation.LINEAR)
    }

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
            Text("Keyframe Studio • ${TimeFormatters.formatMs(localMs)}", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${clip.keyframeTracks.sumOf { it.keyframes.size }} pts",
                style = MaterialTheme.typography.labelMedium,
                color = StudioCyan
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(KeyframeProperty.entries) { prop ->
                val count = clip.keyframeTracks.firstOrNull { it.property == prop }?.keyframes?.size ?: 0
                FilterChip(
                    selected = selectedProp == prop,
                    onClick = { selectedProp = prop },
                    label = { Text(if (count > 0) "${prop.label} ($count)" else prop.label) }
                )
            }
        }

        // Visual Keyframe Diamond Timeline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .pointerInput(clip.id, selectedProp, keyframes) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val tappedLocal = (ratio * clipDuration).toLong()
                        onSeekToMs(clip.timelineStartMs + tappedLocal)
                    }
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize().padding(horizontal = 12.dp)) {
                val midY = size.height / 2f
                drawLine(StudioBorder, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 3f)

                // Playhead indicator
                val px = (localMs.toFloat() / clipDuration.toFloat()) * size.width
                drawLine(StudioCyan, Offset(px, 6f), Offset(px, size.height - 6f), strokeWidth = 3f)

                // Diamond keyframes
                keyframes.forEach { kf ->
                    val kx = (kf.timeMs.toFloat() / clipDuration.toFloat()) * size.width
                    val isNear = abs(kf.timeMs - localMs) <= 80L
                    val r = if (isNear) 13f else 9f
                    val diamond = Path().apply {
                        moveTo(kx, midY - r)
                        lineTo(kx + r, midY)
                        lineTo(kx, midY + r)
                        lineTo(kx - r, midY)
                        close()
                    }
                    drawPath(diamond, color = if (isNear) StudioCyan else StudioViolet)
                }
            }
        }

        Text(
            "${selectedProp.label}: ${String.format("%.2f", sliderVal)}",
            style = MaterialTheme.typography.labelMedium,
            color = StudioCyan
        )
        Slider(
            value = sliderVal,
            onValueChange = { sliderVal = it },
            valueRange = selectedProp.minVal..selectedProp.maxVal
        )

        Text("Easing Curve", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(KeyframeInterpolation.entries) { mode ->
                FilterChip(
                    selected = interp == mode,
                    onClick = {
                        interp = mode
                        nearKf?.let { onChangeInterpolation(selectedProp, it.id, mode) }
                    },
                    label = { Text(mode.label) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onAddOrUpdateKeyframe(selectedProp, playheadMs, sliderVal, interp) },
                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                modifier = Modifier.weight(1f).testTag("add_keyframe_button")
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (nearKf != null && abs(nearKf.timeMs - localMs) <= 80L) "Update Keyframe" else "Add Keyframe")
            }
            if (nearKf != null) {
                OutlinedButton(
                    onClick = { onDeleteKeyframe(selectedProp, nearKf.id) }
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete keyframe", tint = StudioError)
                }
            }
        }

        if (nearKf != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onMoveKeyframe(selectedProp, nearKf.id, (nearKf.timeMs - 150L).coerceAtLeast(0L)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Nudge -150ms") }
                OutlinedButton(
                    onClick = { onMoveKeyframe(selectedProp, nearKf.id, (nearKf.timeMs + 150L).coerceAtMost(clipDuration)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Nudge +150ms") }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                enabled = activeTrack != null,
                onClick = { activeTrack?.let(onCopyTrack) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy Track")
            }
            OutlinedButton(
                enabled = hasCopiedTrack,
                onClick = onPasteTrack,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Paste Track")
            }
        }
    }
}

@Composable
fun SpeedCurveEditorSheet(
    clip: VideoClip,
    onSelectNormalSpeed: (Float) -> Unit,
    onSelectCurvePreset: (SpeedCurvePreset) -> Unit,
    onUpsertPoint: (Float, Float) -> Unit,
    onRemovePoint: (String) -> Unit,
    onToggleReverse: () -> Unit
) {
    var curveMode by remember(clip.id) { mutableStateOf(clip.speedCurve.size >= 2) }
    var normPos by remember { mutableFloatStateOf(0.5f) }
    var pointSpeed by remember {
        mutableFloatStateOf(SpeedCurveEngine.evaluateSpeed(clip.speedCurve, clip.speed, 0.5f))
    }

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Advanced Speed Control", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !curveMode, onClick = { curveMode = false }, label = { Text("Uniform Speed") })
            FilterChip(selected = curveMode, onClick = { curveMode = true }, label = { Text("Speed Curve Ramp") })
            FilterChip(selected = clip.isReversed, onClick = onToggleReverse, label = { Text(if (clip.isReversed) "Reverse ON" else "Reverse") })
        }

        if (!curveMode) {
            Text("Constant Playback Speed: ${clip.speed}x", style = MaterialTheme.typography.labelMedium, color = StudioCyan)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)) { spd ->
                    FilterChip(
                        selected = clip.speed == spd && clip.speedCurve.isEmpty(),
                        onClick = { onSelectNormalSpeed(spd) },
                        label = { Text("${spd}x") }
                    )
                }
            }
        } else {
            Text("Speed Curve Presets", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SpeedCurvePreset.entries) { preset ->
                    FilterChip(
                        selected = clip.speedPreset == preset,
                        onClick = { onSelectCurvePreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }

            // Visual Speed Curve Canvas
            val points = clip.speedCurve.sortedBy { it.normalizedTime }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioSurfaceElevated)
                    .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val nt = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val sp = (4.0f - (offset.y / size.height.coerceAtLeast(1)) * 3.75f).coerceIn(0.25f, 4.0f)
                            normPos = nt
                            pointSpeed = sp
                            onUpsertPoint(nt, sp)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.matchParentSize().padding(14.dp)) {
                    // Grid & 1.0x reference line
                    val y1x = size.height * (1f - (1.0f - 0.25f) / 3.75f)
                    drawLine(Color(0x55A1A1AA), Offset(0f, y1x), Offset(size.width, y1x), strokeWidth = 2f)

                    if (points.size >= 2) {
                        val path = Path()
                        val steps = 40
                        for (i in 0..steps) {
                            val t = i.toFloat() / steps
                            val sp = SpeedCurveEngine.evaluateSpeed(points, clip.speed, t)
                            val x = t * size.width
                            val y = size.height * (1f - (sp - 0.25f) / 3.75f)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = StudioCyan, style = Stroke(width = 5f))
                    }

                    points.forEach { pt ->
                        val cx = pt.normalizedTime * size.width
                        val cy = size.height * (1f - (pt.speed - 0.25f) / 3.75f)
                        drawCircle(StudioViolet, radius = 10f, center = Offset(cx, cy))
                        drawCircle(Color.White, radius = 5f, center = Offset(cx, cy))
                    }

                    val cursorX = normPos * size.width
                    drawLine(Color(0x66FFFFFF), Offset(cursorX, 0f), Offset(cursorX, size.height), strokeWidth = 2f)
                }
            }

            Text(
                "Tap graph or adjust: Position ${(normPos * 100).roundToInt()}% • Speed ${String.format("%.2fx", pointSpeed)}",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
            Slider(value = normPos, onValueChange = { normPos = it }, valueRange = 0f..1f)
            Slider(value = pointSpeed, onValueChange = { pointSpeed = it }, valueRange = 0.25f..4.0f)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onUpsertPoint(normPos, pointSpeed) },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                    modifier = Modifier.weight(1f)
                ) { Text("Add / Update Point") }
                val nearPt = points.firstOrNull { abs(it.normalizedTime - normPos) <= 0.08f }
                if (nearPt != null && points.size > 2) {
                    OutlinedButton(onClick = { onRemovePoint(nearPt.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove point", tint = StudioError)
                    }
                }
            }
        }
    }
}
