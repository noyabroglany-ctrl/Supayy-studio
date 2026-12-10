package com.example.sypayy.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.material3.Switch
import com.example.sypayy.data.ProjectSnapshotSummary
import com.example.sypayy.domain.ColorAdjustments
import com.example.sypayy.domain.CurvePoint
import com.example.sypayy.domain.CustomColorPreset
import com.example.sypayy.domain.MissingMediaItem
import com.example.sypayy.domain.RgbCurveSpec
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.SubtitlePositionPreset
import com.example.sypayy.domain.SubtitleStylePreset
import com.example.sypayy.domain.TextAnimationType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.subtitles.SpeechRecognitionStatus
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CurveChannel(val label: String, val color: Color) {
    MASTER("RGB", Color.White),
    RED("Red", Color(0xFFEF4444)),
    GREEN("Green", Color(0xFF10B981)),
    BLUE("Blue", Color(0xFF3B82F6))
}

@Composable
fun RgbCurveAndLutSection(
    adjustments: ColorAdjustments,
    customPresets: List<CustomColorPreset>,
    onUpdateAdjustments: (ColorAdjustments) -> Unit,
    onImportCubeLut: (Uri, String) -> Unit,
    onClearLut: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onApplyCustomPreset: (CustomColorPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit
) {
    var channel by remember { mutableStateOf(CurveChannel.MASTER) }
    var presetName by remember { mutableStateOf("") }

    val activeCurve = when (channel) {
        CurveChannel.MASTER -> adjustments.rgbCurves.master
        CurveChannel.RED -> adjustments.rgbCurves.red
        CurveChannel.GREEN -> adjustments.rgbCurves.green
        CurveChannel.BLUE -> adjustments.rgbCurves.blue
    }

    fun updateActiveCurve(nextPts: List<CurvePoint>) {
        val nextSpec = when (channel) {
            CurveChannel.MASTER -> adjustments.rgbCurves.copy(master = nextPts)
            CurveChannel.RED -> adjustments.rgbCurves.copy(red = nextPts)
            CurveChannel.GREEN -> adjustments.rgbCurves.copy(green = nextPts)
            CurveChannel.BLUE -> adjustments.rgbCurves.copy(blue = nextPts)
        }
        onUpdateAdjustments(adjustments.copy(rgbCurves = nextSpec))
    }

    val lutPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onImportCubeLut(it, it.lastPathSegment?.substringAfterLast('/') ?: "Custom.cube") }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("3D .CUBE LUT Import", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { lutPicker.launch(arrayOf("*/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(adjustments.lutName?.let { "LUT: $it" } ?: "Import .cube 3D LUT")
            }
            if (adjustments.lutPath != null) {
                OutlinedButton(onClick = onClearLut) { Text("Clear") }
            }
        }

        Text("RGB Curves Editor", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CurveChannel.entries.forEach { ch ->
                FilterChip(
                    selected = channel == ch,
                    onClick = { channel = ch },
                    label = { Text(ch.label) }
                )
            }
        }

        val lowY = activeCurve.getOrNull(0)?.y ?: 0f
        val midY = activeCurve.getOrNull(1)?.y ?: 0.5f
        val highY = activeCurve.getOrNull(2)?.y ?: 1f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
        ) {
            Canvas(modifier = Modifier.matchParentSize().padding(12.dp)) {
                drawLine(Color(0x33FFFFFF), Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 2f)
                val p0 = Offset(0f, (1f - lowY) * size.height)
                val p1 = Offset(size.width * 0.5f, (1f - midY) * size.height)
                val p2 = Offset(size.width, (1f - highY) * size.height)
                val curvePath = Path().apply {
                    moveTo(p0.x, p0.y)
                    quadraticTo(p1.x, p1.y, p2.x, p2.y)
                }
                drawPath(curvePath, color = channel.color, style = Stroke(width = 4f))
                listOf(p0, p1, p2).forEach { drawCircle(StudioCyan, radius = 8f, center = it) }
            }
        }

        Text("Shadows Lift / Midtone Push / Highlights Gain", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
        Slider(value = lowY, onValueChange = { updateActiveCurve(listOf(CurvePoint(0f, it), CurvePoint(0.5f, midY), CurvePoint(1f, highY))) }, valueRange = 0f..0.45f)
        Slider(value = midY, onValueChange = { updateActiveCurve(listOf(CurvePoint(0f, lowY), CurvePoint(0.5f, it), CurvePoint(1f, highY))) }, valueRange = 0.1f..0.9f)
        Slider(value = highY, onValueChange = { updateActiveCurve(listOf(CurvePoint(0f, lowY), CurvePoint(0.5f, midY), CurvePoint(1f, it))) }, valueRange = 0.55f..1f)

        Text("Save & Apply Custom Color Presets", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                label = { Text("Preset Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                onSaveCustomPreset(presetName)
                presetName = ""
            }) { Text("Save") }
        }
        if (customPresets.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(customPresets, key = { it.id }) { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyCustomPreset(preset) },
                        trailingIcon = {
                            IconButton(onClick = { onDeleteCustomPreset(preset.id) }, modifier = Modifier.size(18.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete preset", modifier = Modifier.size(14.dp))
                            }
                        },
                        label = { Text(preset.name) }
                    )
                }
            }
        }
    }
}

@Composable
fun AutoSubtitlePanel(
    speechStatus: SpeechRecognitionStatus,
    isDictating: Boolean,
    partialText: String,
    selectedStyle: SubtitleStylePreset,
    onSelectStyle: (SubtitleStylePreset) -> Unit,
    selectedLanguage: SubtitleLanguageOption = SubtitleLanguageOption.ENGLISH,
    onSelectLanguage: (SubtitleLanguageOption) -> Unit = {},
    selectedPosition: SubtitlePositionPreset = SubtitlePositionPreset.BOTTOM,
    onSelectPosition: (SubtitlePositionPreset) -> Unit = {},
    wordHighlightEnabled: Boolean = false,
    onToggleWordHighlight: (Boolean) -> Unit = {},
    highlightColorHex: Long = 0xFF22D3EE,
    onSelectHighlightColor: (Long) -> Unit = {},
    selectedFont: TextFontOption = TextFontOption.INTER,
    onSelectFont: (TextFontOption) -> Unit = {},
    selectedAnimation: TextAnimationType = TextAnimationType.NONE,
    onSelectAnimation: (TextAnimationType) -> Unit = {},
    onSplitLongSubtitles: () -> Unit = {},
    onDetectOfflineSlots: (SubtitleStylePreset) -> Unit,
    onStartDictation: (SubtitleStylePreset) -> Unit,
    onStopDictation: () -> Unit
) {
    val context = LocalContext.current
    var micError by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micError = null
            onStartDictation(selectedStyle)
        } else {
            micError = "Microphone permission is required for live SpeechRecognizer dictation."
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Smart Subtitle Studio & Speech Recognition", style = MaterialTheme.typography.titleMedium)
            Text(
                text = speechStatus.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (speechStatus.isOnDeviceAvailable) StudioCyan else StudioTextSecondary
            )

            Text("Language (EN / TK / RU / TR)", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SubtitleLanguageOption.entries) { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.label) }
                    )
                }
            }

            Text("Position & Style", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitlePositionPreset.entries.forEach { pos ->
                    FilterChip(
                        selected = selectedPosition == pos,
                        onClick = { onSelectPosition(pos) },
                        label = { Text(pos.label) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SubtitleStylePreset.entries) { style ->
                    FilterChip(
                        selected = selectedStyle == style,
                        onClick = { onSelectStyle(style) },
                        label = { Text(style.label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dynamic Word Highlight", style = MaterialTheme.typography.bodySmall)
                Switch(checked = wordHighlightEnabled, onCheckedChange = onToggleWordHighlight)
            }
            if (wordHighlightEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0xFF22D3EEL to "Cyan", 0xFFFACC15L to "Gold", 0xFF8B5CF6L to "Violet", 0xFF10B981L to "Emerald").forEach { (hex, lbl) ->
                        FilterChip(
                            selected = highlightColorHex == hex,
                            onClick = { onSelectHighlightColor(hex) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(TextFontOption.INTER, TextFontOption.SPACE_GROTESK, TextFontOption.BEBAS_NEUE, TextFontOption.PLAYFAIR_DISPLAY)) { f ->
                    FilterChip(
                        selected = selectedFont == f,
                        onClick = { onSelectFont(f) },
                        label = { Text(f.label) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(TextAnimationType.NONE, TextAnimationType.POP_UP, TextAnimationType.FADE_IN, TextAnimationType.WORD_BY_WORD)) { anim ->
                    FilterChip(
                        selected = selectedAnimation == anim,
                        onClick = { onSelectAnimation(anim) },
                        label = { Text(anim.label) }
                    )
                }
            }

            if (partialText.isNotBlank()) {
                Text("Listening: \"$partialText\"", color = StudioCyan, style = MaterialTheme.typography.bodySmall)
            }
            micError?.let {
                Text(it, color = StudioError, style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onDetectOfflineSlots(selectedStyle) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.GraphicEq, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Detect Speech Slots")
                }
                Button(
                    enabled = speechStatus.isServiceAvailable,
                    onClick = {
                        if (isDictating) {
                            onStopDictation()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onStartDictation(selectedStyle)
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDictating) StudioError else StudioViolet
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(if (isDictating) Icons.Default.Stop else Icons.Default.Mic, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isDictating) "Stop Dictate" else "Dictate Cue")
                }
            }

            OutlinedButton(
                onClick = onSplitLongSubtitles,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Auto-Split Long Subtitle Lines")
            }
        }
    }
}

@Composable
fun ProjectManagementSheet(
    projectName: String,
    snapshots: List<ProjectSnapshotSummary>,
    missingMedia: List<MissingMediaItem>,
    onSaveSnapshot: () -> Unit,
    onRestoreSnapshot: (ProjectSnapshotSummary) -> Unit,
    onExportBackupJson: (Uri) -> Unit,
    onSaveAsTemplate: (String) -> Unit,
    onRelinkMedia: (String, Uri) -> Unit
) {
    var templateTitle by remember { mutableStateOf("$projectName Template") }
    var pendingRelinkUri by remember { mutableStateOf<String?>(null) }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let(onExportBackupJson)
    }

    val relinkMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val oldUri = pendingRelinkUri
        if (uri != null && oldUri != null) {
            onRelinkMedia(oldUri, uri)
        }
        pendingRelinkUri = null
    }

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Project Recovery & Backup", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onSaveSnapshot,
                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Snapshot")
            }
            OutlinedButton(
                onClick = {
                    val safe = projectName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "sypayy_project" }
                    jsonExportLauncher.launch("${safe}_backup.json")
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Backup, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export JSON")
            }
        }

        Text("Save Project as Custom Template", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = templateTitle,
                onValueChange = { templateTitle = it },
                label = { Text("Template Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { onSaveAsTemplate(templateTitle) }) {
                Icon(Icons.Default.BookmarkAdd, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        }

        if (missingMedia.isNotEmpty()) {
            Text("Missing / Unreadable Media (${missingMedia.size})", style = MaterialTheme.typography.titleSmall, color = StudioError)
            missingMedia.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x22EF4444))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Warning, null, tint = StudioError, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(item.ownerLabel, style = MaterialTheme.typography.labelLarge)
                            Text(item.trackType.label, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                        }
                    }
                    OutlinedButton(onClick = {
                        pendingRelinkUri = item.uriString
                        relinkMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }) {
                        Icon(Icons.Default.Link, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Relink")
                    }
                }
            }
        }

        Text("Recovery Snapshots (${snapshots.size})", style = MaterialTheme.typography.titleSmall)
        if (snapshots.isEmpty()) {
            Text("Snapshots are created automatically as you edit.", style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
        } else {
            val fmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.getDefault()) }
            snapshots.forEach { snap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioSurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(snap.reason, style = MaterialTheme.typography.titleSmall)
                        Text(fmt.format(Date(snap.savedAtMs)), style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                    }
                    OutlinedButton(onClick = { onRestoreSnapshot(snap) }) {
                        Text("Restore")
                    }
                }
            }
        }
    }
}
