package com.example.sypayy.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Filter
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.sypayy.ai.AiUiState
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.AudioClip
import com.example.sypayy.domain.AudioTrackCategory
import com.example.sypayy.domain.CropRect
import com.example.sypayy.domain.DirectorChatMessage
import com.example.sypayy.domain.KeyframeProperty
import com.example.sypayy.domain.MaskShape
import com.example.sypayy.domain.MotionTrackPath
import com.example.sypayy.domain.OverlayClip
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.StickerSourceType
import com.example.sypayy.domain.TextFontOption
import com.example.sypayy.domain.TextOverlayItem
import com.example.sypayy.domain.TimelineState
import com.example.sypayy.domain.TransitionSpec
import com.example.sypayy.domain.TransitionType
import com.example.sypayy.domain.VideoClip
import com.example.sypayy.filters.ColorGradeEngine
import com.example.sypayy.keyframe.KeyframeEvaluator
import com.example.sypayy.keyframe.MotionTrackerEngine
import com.example.sypayy.stickers.BuiltInStickerLibrary
import com.example.sypayy.stickers.StickerAnimationEvaluator
import com.example.sypayy.text.TextAnimationEvaluator
import com.example.sypayy.timeline.TimelineEngine
import com.example.sypayy.ui.viewmodel.EditorViewModel
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.TrackImageColor
import com.example.ui.theme.TrackMusicColor
import com.example.ui.theme.TrackOverlayColor
import com.example.ui.theme.TrackSfxColor
import com.example.ui.theme.TrackSubtitleColor
import com.example.ui.theme.TrackTextColor
import com.example.ui.theme.TrackVideoColor
import com.example.ui.theme.TrackVoiceColor
import kotlin.math.roundToInt

private enum class EditorSheetMode {
    NONE,
    TRIM,
    SPEED,
    KEYFRAMES,
    TRANSFORM,
    TRANSITION,
    ASPECT,
    PIP_EDITOR,
    CHROMA_KEY,
    MASK,
    MOTION_TRACK,
    STICKERS,
    PROJECT_RECOVERY,
    AI_ASSISTANT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainEditorScreen(
    projectId: String,
    editorViewModel: EditorViewModel,
    onBackHome: () -> Unit,
    onOpenMediaImport: (asOverlay: Boolean) -> Unit,
    onOpenAudioStudio: () -> Unit,
    onOpenTextEditor: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenAiDirector: () -> Unit = {},
    onOpenThumbnailDesigner: () -> Unit = {}
) {
    LaunchedEffect(projectId) {
        editorViewModel.loadProject(projectId)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                editorViewModel.previewController.pause()
                editorViewModel.persistNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val project by editorViewModel.project.collectAsStateWithLifecycle()
    val timeline by editorViewModel.timeline.collectAsStateWithLifecycle()
    val selectedClipIds by editorViewModel.selectedClipIds.collectAsStateWithLifecycle()
    val selectedOverlayId by editorViewModel.selectedOverlayId.collectAsStateWithLifecycle()
    val selectedStickerId by editorViewModel.selectedStickerId.collectAsStateWithLifecycle()
    val copiedKeyframeTrack by editorViewModel.copiedKeyframeTrack.collectAsStateWithLifecycle()
    val isTrackingMotion by editorViewModel.isTrackingMotion.collectAsStateWithLifecycle()
    val missingMediaItems by editorViewModel.missingMediaItems.collectAsStateWithLifecycle()
    val projectSnapshots by editorViewModel.projectSnapshots.collectAsStateWithLifecycle()
    val canUndo by editorViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by editorViewModel.canRedo.collectAsStateWithLifecycle()
    val zoomScale by editorViewModel.zoomScale.collectAsStateWithLifecycle()
    val isPlaying by editorViewModel.previewController.isPlaying.collectAsStateWithLifecycle()
    val playheadMs by editorViewModel.previewController.playheadMs.collectAsStateWithLifecycle()
    val activePlayer by editorViewModel.previewController.activePlayer.collectAsStateWithLifecycle()
    val playerError by editorViewModel.previewController.playerError.collectAsStateWithLifecycle()
    val prefs by editorViewModel.preferences.collectAsStateWithLifecycle()
    val statusBanner by editorViewModel.statusBanner.collectAsStateWithLifecycle()
    val clipboardClip by editorViewModel.clipboardClip.collectAsStateWithLifecycle()
    val chatMessages by editorViewModel.chatMessages.collectAsStateWithLifecycle()
    val isChatBusy by editorViewModel.isChatBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            editorViewModel.clearStatusBanner()
        }
    }

    var sheetMode by remember { mutableStateOf(EditorSheetMode.NONE) }
    var multiSelectMode by remember { mutableStateOf(false) }

    val selectedClip = timeline.mainClips.firstOrNull { it.id in selectedClipIds }
    val selectedOverlay = (timeline.imageOverlays + timeline.videoOverlays)
        .firstOrNull { it.id == selectedOverlayId }
    val activeClipAtPlayhead = timeline.mainClips.firstOrNull {
        playheadMs in it.timelineStartMs..it.timelineEndMs
    } ?: selectedClip ?: timeline.mainClips.firstOrNull()

    Scaffold(
        containerColor = StudioBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = {
                        editorViewModel.persistNow()
                        onBackHome()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project?.name ?: "Loading...",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${timeline.aspectRatio.label} • ${timeline.projectFps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCyan
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { editorViewModel.undo() },
                        enabled = canUndo,
                        modifier = Modifier.testTag("undo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = { editorViewModel.redo() },
                        enabled = canRedo,
                        modifier = Modifier.testTag("redo_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = {
                            editorViewModel.scanMissingMedia()
                            sheetMode = EditorSheetMode.PROJECT_RECOVERY
                        },
                        modifier = Modifier.testTag("recovery_button")
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = "Project Recovery & Backup",
                            tint = if (missingMediaItems.isNotEmpty()) StudioError else StudioCyan
                        )
                    }
                    IconButton(
                        onClick = onOpenThumbnailDesigner,
                        modifier = Modifier.testTag("open_thumbnail_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "1280x720 Thumbnail Studio", tint = StudioCyan)
                    }
                    IconButton(
                        onClick = { sheetMode = EditorSheetMode.AI_ASSISTANT },
                        modifier = Modifier.testTag("ai_assist_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI Assistant", tint = StudioCyan)
                    }
                    Button(
                        onClick = {
                            editorViewModel.persistNow()
                            onOpenExport()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("export_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export")
                    }
                }
            }
        },
        bottomBar = {
            EditorBottomToolDock(
                hasSelectedClip = selectedClip != null,
                hasSelectedOverlay = selectedOverlay != null,
                onAddMedia = { onOpenMediaImport(false) },
                onTrim = { if (selectedClip != null) sheetMode = EditorSheetMode.TRIM },
                onSplit = { editorViewModel.splitAtPlayhead() },
                onSpeed = { if (selectedClip != null) sheetMode = EditorSheetMode.SPEED },
                onKeyframes = { if (selectedClip != null) sheetMode = EditorSheetMode.KEYFRAMES },
                onTransform = { if (selectedClip != null) sheetMode = EditorSheetMode.TRANSFORM },
                onAudio = onOpenAudioStudio,
                onText = onOpenTextEditor,
                onStickers = { sheetMode = EditorSheetMode.STICKERS },
                onFilters = onOpenFilters,
                onEffects = onOpenEffects,
                onChroma = {
                    if (selectedOverlay != null || selectedClip != null) sheetMode = EditorSheetMode.CHROMA_KEY
                },
                onMask = {
                    if (selectedOverlay != null || selectedClip != null) sheetMode = EditorSheetMode.MASK
                },
                onMotionTrack = { if (selectedClip != null) sheetMode = EditorSheetMode.MOTION_TRACK },
                onTransitions = { if (selectedClip != null) sheetMode = EditorSheetMode.TRANSITION },
                onOverlay = { onOpenMediaImport(true) },
                onAspect = { sheetMode = EditorSheetMode.ASPECT },
                onRecovery = {
                    editorViewModel.scanMissingMedia()
                    sheetMode = EditorSheetMode.PROJECT_RECOVERY
                },
                onAi = { sheetMode = EditorSheetMode.AI_ASSISTANT }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Video Preview Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.46f)
                    .background(Color(0xFF0A0A0D))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (timeline.mainClips.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenMediaImport(false) }
                            .padding(24.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = StudioViolet, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Import Video or Photos", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap to build your multi-track timeline",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextSecondary
                        )
                    }
                } else {
                    val ratio = timeline.aspectRatio.asFloat(timeline.customAspectWidth, timeline.customAspectHeight)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(ratio.coerceIn(0.4f, 2.2f), matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                            .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                    ) {
                        if (activePlayer != null) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        player = activePlayer
                                    }
                                },
                                update = { view ->
                                    if (view.player != activePlayer) {
                                        view.player = activePlayer
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (activeClipAtPlayhead != null) {
                            val clipLocalMs = (playheadMs - activeClipAtPlayhead.timelineStartMs).coerceAtLeast(0L)
                            val kfTracks = activeClipAtPlayhead.keyframeTracks
                            val kfScale = KeyframeEvaluator.evaluate(kfTracks, KeyframeProperty.SCALE, clipLocalMs, activeClipAtPlayhead.scale)
                            val kfRot = KeyframeEvaluator.evaluate(kfTracks, KeyframeProperty.ROTATION, clipLocalMs, activeClipAtPlayhead.rotationDegrees.toFloat())
                            val kfAlpha = KeyframeEvaluator.evaluate(kfTracks, KeyframeProperty.OPACITY, clipLocalMs, activeClipAtPlayhead.opacity)
                            val kfPosX = KeyframeEvaluator.evaluate(kfTracks, KeyframeProperty.POS_X, clipLocalMs, activeClipAtPlayhead.posX)
                            val kfPosY = KeyframeEvaluator.evaluate(kfTracks, KeyframeProperty.POS_Y, clipLocalMs, activeClipAtPlayhead.posY)
                            val cm = ColorGradeEngine.buildComposeColorMatrix(
                                filter = activeClipAtPlayhead.filter,
                                adj = activeClipAtPlayhead.adjustments,
                                effects = activeClipAtPlayhead.effects,
                                clipLocalMs = clipLocalMs,
                                keyframeTracks = kfTracks
                            )
                            AsyncImage(
                                model = Uri.parse(activeClipAtPlayhead.uriString),
                                contentDescription = activeClipAtPlayhead.name,
                                colorFilter = ColorFilter.colorMatrix(cm),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = kfAlpha.coerceIn(0f, 1f)
                                        rotationZ = kfRot
                                        scaleX = (if (activeClipAtPlayhead.flipHorizontal) -1f else 1f) * kfScale
                                        scaleY = (if (activeClipAtPlayhead.flipVertical) -1f else 1f) * kfScale
                                        translationX = (kfPosX - 0.5f) * size.width
                                        translationY = (kfPosY - 0.5f) * size.height
                                    }
                            )
                        }

                        // Live Image & Video PIP Overlays at current playhead
                        val activeOverlays = (timeline.imageOverlays + timeline.videoOverlays).filter {
                            playheadMs in it.timelineStartMs..it.timelineEndMs
                        }
                        activeOverlays.forEach { overlay ->
                            val track = overlay.attachedMotionTrackId?.let { tid ->
                                timeline.motionTracks.firstOrNull { it.id == tid }
                            }
                            PipOverlayPreviewItem(
                                overlay = overlay,
                                playheadMs = playheadMs,
                                motionTrack = track,
                                isSelected = overlay.id == selectedOverlayId,
                                onSelect = {
                                    editorViewModel.selectOverlayClip(overlay.id)
                                    sheetMode = EditorSheetMode.PIP_EDITOR
                                }
                            )
                        }

                        // Live Animated Stickers at current playhead
                        timeline.stickers.filter {
                            playheadMs in it.timelineStartMs..it.timelineEndMs
                        }.forEach { sticker ->
                            val track = sticker.attachedMotionTrackId?.let { tid ->
                                timeline.motionTracks.firstOrNull { it.id == tid }
                            }
                            LiveStickerPreviewItem(
                                item = sticker,
                                playheadMs = playheadMs,
                                motionTrack = track,
                                onClick = {
                                    editorViewModel.selectSticker(sticker.id)
                                    sheetMode = EditorSheetMode.STICKERS
                                }
                            )
                        }

                        // Live Animated Text Overlays at current playhead
                        timeline.textOverlays.filter {
                            playheadMs in it.timelineStartMs..it.timelineEndMs
                        }.forEach { textItem ->
                            val track = textItem.attachedMotionTrackId?.let { tid ->
                                timeline.motionTracks.firstOrNull { it.id == tid }
                            }
                            LiveTextPreviewItem(
                                item = textItem,
                                playheadMs = playheadMs,
                                motionTrack = track,
                                onClick = onOpenTextEditor
                            )
                        }

                        // Live Subtitles at current playhead (with word-highlight & Top/Middle/Bottom position)
                        timeline.subtitles.filter {
                            playheadMs in it.startTimeMs..it.endTimeMs
                        }.forEach { cue ->
                            val boxAlign = when {
                                cue.posY < 0.30f -> Alignment.TopCenter
                                cue.posY < 0.65f -> Alignment.Center
                                else -> Alignment.BottomCenter
                            }
                            val subFontFamily = when (cue.font) {
                                TextFontOption.SPACE_GROTESK -> SpaceGroteskFontFamily
                                TextFontOption.BEBAS_NEUE -> BebasNeueFontFamily
                                TextFontOption.PLAYFAIR_DISPLAY -> PlayfairDisplayFontFamily
                                TextFontOption.JETBRAINS_MONO -> JetBrainsMonoFontFamily
                                else -> InterFontFamily
                            }
                            val annotated = remember(cue, playheadMs) {
                                if (!cue.wordHighlightEnabled) {
                                    buildAnnotatedString { append(cue.text) }
                                } else {
                                    val words = Regex("\\S+").findAll(cue.text).toList()
                                    val dur = (cue.endTimeMs - cue.startTimeMs).coerceAtLeast(1L).toFloat()
                                    val prog = ((playheadMs - cue.startTimeMs).toFloat() / dur).coerceIn(0f, 0.999f)
                                    val activeIdx = if (words.isEmpty()) -1 else (prog * words.size).toInt().coerceIn(0, words.lastIndex)
                                    buildAnnotatedString {
                                        var cursor = 0
                                        words.forEachIndexed { idx, match ->
                                            if (match.range.first > cursor) {
                                                append(cue.text.substring(cursor, match.range.first))
                                            }
                                            if (idx == activeIdx) {
                                                withStyle(SpanStyle(color = Color(cue.highlightColorHex.toInt()), fontWeight = FontWeight.Bold)) {
                                                    append(match.value)
                                                }
                                            } else {
                                                append(match.value)
                                            }
                                            cursor = match.range.last + 1
                                        }
                                        if (cursor < cue.text.length) append(cue.text.substring(cursor))
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(boxAlign)
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(cue.backgroundColorHex.toInt()))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = annotated,
                                    color = Color(cue.textColorHex.toInt()),
                                    fontSize = (cue.fontSizeSp * 0.72f).sp,
                                    fontFamily = subFontFamily
                                )
                            }
                        }

                        playerError?.let { err ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xCCEF4444))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(err, style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }
            }

            // 2. Transport Controls & Playhead Readout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${TimeFormatters.formatMs(playheadMs)} / ${TimeFormatters.formatMs(timeline.totalDurationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioCyan
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        editorViewModel.previewController.seekTo((playheadMs - 500L).coerceAtLeast(0L))
                    }) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Step back")
                    }
                    IconButton(
                        onClick = { editorViewModel.previewController.togglePlayPause() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(StudioViolet)
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        editorViewModel.previewController.seekTo(
                            (playheadMs + 500L).coerceAtMost(timeline.totalDurationMs)
                        )
                    }) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Step forward")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { editorViewModel.setZoomScale(zoomScale - 0.25f) }) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out timeline")
                    }
                    IconButton(onClick = { editorViewModel.setZoomScale(zoomScale + 0.25f) }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in timeline")
                    }
                }
            }

            // 3. Multi-Track Timeline Workspace (Tracks A–G + Stickers + Subtitles)
            MultiTrackTimelinePanel(
                timeline = timeline,
                playheadMs = playheadMs,
                zoomScale = zoomScale,
                snapEnabled = prefs.snapToBoundaries,
                selectedClipIds = selectedClipIds,
                selectedStickerId = selectedStickerId,
                multiSelectMode = multiSelectMode,
                onToggleMultiSelect = { multiSelectMode = !multiSelectMode },
                onScrubToMs = { rawMs ->
                    val snapped = TimelineEngine.snapTimeMs(
                        rawMs = rawMs,
                        state = timeline,
                        enabled = prefs.snapToBoundaries
                    )
                    editorViewModel.previewController.seekTo(snapped)
                },
                onSelectClip = { clipId -> editorViewModel.selectClip(clipId, multiSelectMode) },
                onOpenTransition = { clipId ->
                    editorViewModel.selectClip(clipId, false)
                    sheetMode = EditorSheetMode.TRANSITION
                },
                onSelectAudio = { audioId ->
                    editorViewModel.selectAudioClip(audioId)
                    onOpenAudioStudio()
                },
                onSelectText = { textId ->
                    editorViewModel.selectTextOverlay(textId)
                    onOpenTextEditor()
                },
                onSelectOverlay = { overlayId ->
                    editorViewModel.selectOverlayClip(overlayId)
                    sheetMode = EditorSheetMode.PIP_EDITOR
                },
                onSelectSticker = { stickerId ->
                    editorViewModel.selectSticker(stickerId)
                    sheetMode = EditorSheetMode.STICKERS
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.54f)
            )
        }
    }

    // Contextual Editing Bottom Sheets
    if (sheetMode != EditorSheetMode.NONE) {
        ModalBottomSheet(
            onDismissRequest = { sheetMode = EditorSheetMode.NONE },
            containerColor = StudioSurface
        ) {
            when (sheetMode) {
                EditorSheetMode.TRIM -> selectedClip?.let { clip ->
                    TrimClipSheet(
                        clip = clip,
                        onApplyTrim = { s, e ->
                            editorViewModel.trimSelectedClip(s, e)
                            sheetMode = EditorSheetMode.NONE
                        }
                    )
                }
                EditorSheetMode.SPEED -> selectedClip?.let { clip ->
                    SpeedCurveEditorSheet(
                        clip = clip,
                        onSelectNormalSpeed = { spd ->
                            editorViewModel.setClipSpeed(spd)
                            editorViewModel.setClipSpeedPreset(com.example.sypayy.domain.SpeedCurvePreset.NORMAL)
                        },
                        onSelectCurvePreset = editorViewModel::setClipSpeedPreset,
                        onUpsertPoint = editorViewModel::upsertSpeedCurvePoint,
                        onRemovePoint = editorViewModel::removeSpeedCurvePoint,
                        onToggleReverse = editorViewModel::toggleReverseClip
                    )
                }
                EditorSheetMode.KEYFRAMES -> selectedClip?.let { clip ->
                    KeyframeEditorSheet(
                        clip = clip,
                        playheadMs = playheadMs,
                        hasCopiedTrack = copiedKeyframeTrack != null,
                        onAddOrUpdateKeyframe = editorViewModel::addOrUpdateClipKeyframe,
                        onDeleteKeyframe = editorViewModel::deleteClipKeyframe,
                        onMoveKeyframe = editorViewModel::moveClipKeyframe,
                        onChangeInterpolation = editorViewModel::updateClipKeyframeInterpolation,
                        onCopyTrack = editorViewModel::copyClipKeyframeTrack,
                        onPasteTrack = editorViewModel::pasteKeyframeTrackToSelectedClip,
                        onSeekToMs = editorViewModel.previewController::seekTo
                    )
                }
                EditorSheetMode.TRANSFORM -> selectedClip?.let { clip ->
                    TransformActionsSheet(
                        clip = clip,
                        hasClipboard = clipboardClip != null,
                        onRotate90 = editorViewModel::rotateSelectedClip90,
                        onFlipH = editorViewModel::toggleFlipHorizontal,
                        onFlipV = editorViewModel::toggleFlipVertical,
                        onReverse = editorViewModel::toggleReverseClip,
                        onFreeze = editorViewModel::insertFreezeFrame,
                        onMerge = editorViewModel::mergeSelectedWithNext,
                        onDuplicate = editorViewModel::duplicateSelectedClip,
                        onCopy = editorViewModel::copySelectedClip,
                        onPaste = editorViewModel::pasteCopiedClip,
                        onMoveLeft = { editorViewModel.moveSelectedClip(-1) },
                        onMoveRight = { editorViewModel.moveSelectedClip(1) },
                        onCropChange = editorViewModel::setClipCrop,
                        onScaleChange = editorViewModel::setClipScale,
                        onDelete = {
                            editorViewModel.deleteSelectedClips()
                            sheetMode = EditorSheetMode.NONE
                        }
                    )
                }
                EditorSheetMode.TRANSITION -> selectedClip?.let { clip ->
                    TransitionPickerSheet(
                        current = clip.transitionOut,
                        onApply = { spec ->
                            editorViewModel.setClipTransition(clip.id, spec)
                            sheetMode = EditorSheetMode.NONE
                        }
                    )
                }
                EditorSheetMode.ASPECT -> {
                    AspectRatioSheet(
                        current = timeline.aspectRatio,
                        onSelect = { ratio, cw, ch ->
                            editorViewModel.setAspectRatio(ratio, cw, ch)
                            sheetMode = EditorSheetMode.NONE
                        }
                    )
                }
                EditorSheetMode.PIP_EDITOR -> {
                    if (selectedOverlay != null) {
                        PipOverlayEditorSheet(
                            overlay = selectedOverlay,
                            onUpdate = editorViewModel::updateOverlay,
                            onOpenChroma = { sheetMode = EditorSheetMode.CHROMA_KEY },
                            onOpenMask = { sheetMode = EditorSheetMode.MASK },
                            onDelete = {
                                editorViewModel.removeOverlay(selectedOverlay.id)
                                sheetMode = EditorSheetMode.NONE
                            }
                        )
                    } else {
                        Text("Select an overlay clip on Track B/C to edit PIP settings.", modifier = Modifier.padding(20.dp))
                    }
                }
                EditorSheetMode.CHROMA_KEY -> {
                    val targetOverlay = selectedOverlay
                    if (targetOverlay != null) {
                        ChromaKeyEditorSheet(
                            title = targetOverlay.name,
                            initialConfig = targetOverlay.chromaKey,
                            onApply = { cfg -> editorViewModel.updateOverlayChromaKey(targetOverlay.id, cfg) }
                        )
                    } else if (selectedClip != null) {
                        ChromaKeyEditorSheet(
                            title = selectedClip.name,
                            initialConfig = selectedClip.chromaKey,
                            onApply = editorViewModel::updateClipChromaKey
                        )
                    }
                }
                EditorSheetMode.MASK -> {
                    val targetOverlay = selectedOverlay
                    if (targetOverlay != null) {
                        MaskEditorSheet(
                            title = targetOverlay.name,
                            initialMask = targetOverlay.mask,
                            playheadMs = playheadMs,
                            onApplyMask = { mask -> editorViewModel.updateOverlayMask(targetOverlay.id, mask) },
                            onKeyframeMaskAtPlayhead = { prop, timeMs, value, interp ->
                                val localMs = (timeMs - targetOverlay.timelineStartMs).coerceIn(0L, targetOverlay.durationMs)
                                val updatedTracks = KeyframeEvaluator.upsertKeyframe(
                                    targetOverlay.keyframeTracks, prop, localMs, value, interp
                                )
                                editorViewModel.updateOverlay(targetOverlay.copy(keyframeTracks = updatedTracks))
                            }
                        )
                    } else if (selectedClip != null) {
                        MaskEditorSheet(
                            title = selectedClip.name,
                            initialMask = selectedClip.mask,
                            playheadMs = playheadMs,
                            onApplyMask = editorViewModel::updateClipMask,
                            onKeyframeMaskAtPlayhead = editorViewModel::addOrUpdateClipKeyframe
                        )
                    }
                }
                EditorSheetMode.MOTION_TRACK -> selectedClip?.let { clip ->
                    MotionTrackingSheet(
                        clip = clip,
                        playheadMs = playheadMs,
                        isTracking = isTrackingMotion,
                        motionTracks = timeline.motionTracks,
                        texts = timeline.textOverlays,
                        stickers = timeline.stickers,
                        overlays = timeline.imageOverlays + timeline.videoOverlays,
                        onAutoTrack = editorViewModel::runAutoMotionTrack,
                        onAddManualPoint = editorViewModel::addManualMotionTrackPoint,
                        onRemoveTrack = editorViewModel::removeMotionTrack,
                        onAttachText = editorViewModel::attachTrackToText,
                        onAttachSticker = editorViewModel::attachTrackToSticker,
                        onAttachOverlay = editorViewModel::attachTrackToOverlay
                    )
                }
                EditorSheetMode.STICKERS -> {
                    StickerStudioSheet(
                        playheadMs = playheadMs,
                        stickers = timeline.stickers,
                        selectedStickerId = selectedStickerId,
                        onSelectSticker = editorViewModel::selectSticker,
                        onAddSticker = editorViewModel::addSticker,
                        onUpdateSticker = editorViewModel::updateSticker,
                        onDeleteSticker = editorViewModel::removeSticker
                    )
                }
                EditorSheetMode.PROJECT_RECOVERY -> {
                    ProjectManagementSheet(
                        projectName = project?.name ?: "Sypayy Edit",
                        snapshots = projectSnapshots,
                        missingMedia = missingMediaItems,
                        onSaveSnapshot = { editorViewModel.saveManualSnapshot("Manual Recovery Point") },
                        onRestoreSnapshot = { snap ->
                            editorViewModel.restoreSnapshot(snap)
                            sheetMode = EditorSheetMode.NONE
                        },
                        onExportBackupJson = editorViewModel::exportBackupToUri,
                        onSaveAsTemplate = editorViewModel::saveAsCustomTemplate,
                        onRelinkMedia = editorViewModel::relinkMedia
                    )
                }
                EditorSheetMode.AI_ASSISTANT -> {
                    AiProjectChatSheet(
                        messages = chatMessages,
                        isBusy = isChatBusy,
                        aiEnabled = prefs.aiAssistantEnabled && !prefs.preferOfflineAi,
                        privacyAccepted = prefs.cloudPrivacyNoticeAccepted,
                        onAcceptPrivacy = editorViewModel::acceptCloudPrivacyNotice,
                        onSendMessage = editorViewModel::sendDirectorChatMessage,
                        onToggleCommand = editorViewModel::toggleProposedCommand,
                        onApplyCommands = editorViewModel::applyProposedCommands,
                        onOpenFullDirector = {
                            sheetMode = EditorSheetMode.NONE
                            onOpenAiDirector()
                        },
                        onOpenThumbnailStudio = {
                            sheetMode = EditorSheetMode.NONE
                            onOpenThumbnailDesigner()
                        }
                    )
                }
                EditorSheetMode.NONE -> Unit
            }
        }
    }
}

@Composable
private fun MultiTrackTimelinePanel(
    timeline: TimelineState,
    playheadMs: Long,
    zoomScale: Float,
    snapEnabled: Boolean,
    selectedClipIds: Set<String>,
    selectedStickerId: String?,
    multiSelectMode: Boolean,
    onToggleMultiSelect: () -> Unit,
    onScrubToMs: (Long) -> Unit,
    onSelectClip: (String) -> Unit,
    onOpenTransition: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onSelectText: (String) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onSelectSticker: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pxPerSec = 56.dp * zoomScale
    val density = LocalDensity.current
    val pxPerSecFloat = with(density) { pxPerSec.toPx() }
    val scrollState = rememberScrollState()
    val totalMs = timeline.totalDurationMs.coerceAtLeast(10_000L)
    val timelineWidthDp = ((totalMs / 1000f) * pxPerSec.value).dp + 240.dp
    val playheadX = ((playheadMs / 1000f) * pxPerSecFloat).roundToInt()

    Column(
        modifier = modifier
            .background(StudioBackground)
            .border(1.dp, StudioBorder)
    ) {
        // Timeline Subheader
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurfaceElevated)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MULTI-TRACK TIMELINE • SNAP ${if (snapEnabled) "ON" else "OFF"}",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
            FilterChip(
                selected = multiSelectMode,
                onClick = onToggleMultiSelect,
                label = { Text(if (multiSelectMode) "Multi-Select (${selectedClipIds.size})" else "Multi-Select") }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .width(timelineWidthDp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Time Ruler (draggable scrub)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .pointerInput(pxPerSecFloat, totalMs) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val targetMs = ((change.position.x / pxPerSecFloat) * 1000f)
                                        .toLong()
                                        .coerceIn(0L, totalMs)
                                    onScrubToMs(targetMs)
                                }
                            }
                            .clickable {
                                onScrubToMs(playheadMs)
                            }
                    ) {
                        val totalSecs = (totalMs / 1000L).toInt() + 2
                        Row(modifier = Modifier.fillMaxSize()) {
                            for (sec in 0..totalSecs) {
                                Box(modifier = Modifier.width(pxPerSec)) {
                                    Text(
                                        text = TimeFormatters.formatMsCompact(sec * 1000L),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Track A: Main Video Track
                    TrackLabelRow("A • MAIN VIDEO", TrackVideoColor)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurface)
                    ) {
                        timeline.mainClips.forEachIndexed { idx, clip ->
                            val startDp = ((clip.timelineStartMs / 1000f) * pxPerSec.value).dp
                            val widthDp = ((clip.timelineDurationMs / 1000f) * pxPerSec.value).dp.coerceAtLeast(48.dp)
                            val isSelected = clip.id in selectedClipIds

                            Box(
                                modifier = Modifier
                                    .offset(x = startDp)
                                    .width(widthDp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0x558B5CF6) else Color(0x338B5CF6))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) StudioCyan else TrackVideoColor,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onSelectClip(clip.id) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = clip.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = TimeFormatters.formatMs(clip.timelineDurationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioCyan
                                        )
                                        if (clip.speedCurve.size >= 2) {
                                            Text("CURVE", style = MaterialTheme.typography.labelSmall, color = TrackTextColor)
                                        } else if (clip.speed != 1.0f) {
                                            Text("${clip.speed}x", style = MaterialTheme.typography.labelSmall, color = TrackTextColor)
                                        }
                                        val kfCount = clip.keyframeTracks.sumOf { it.keyframes.size }
                                        if (kfCount > 0) {
                                            Text("◆$kfCount", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                        }
                                        if (clip.chromaKey.enabled) {
                                            Text("KEY", style = MaterialTheme.typography.labelSmall, color = TrackImageColor)
                                        }
                                        if (clip.mask.shape != MaskShape.NONE) {
                                            Text("MASK", style = MaterialTheme.typography.labelSmall, color = TrackOverlayColor)
                                        }
                                        if (clip.adjustments.lutPath != null) {
                                            Text("LUT", style = MaterialTheme.typography.labelSmall, color = TrackTextColor)
                                        }
                                    }
                                }
                                if (idx < timeline.mainClips.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (clip.transitionOut.type != TransitionType.NONE) StudioCyan else StudioSurfaceElevated
                                            )
                                            .clickable { onOpenTransition(clip.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.SwapHoriz,
                                            contentDescription = "Edit transition",
                                            tint = if (clip.transitionOut.type != TransitionType.NONE) Color.Black else Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Track B & C: Video / Image Overlays
                    if (timeline.videoOverlays.isNotEmpty() || timeline.imageOverlays.isNotEmpty()) {
                        TrackLabelRow("B/C • PIP OVERLAYS", TrackOverlayColor)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSurface)
                        ) {
                            (timeline.videoOverlays + timeline.imageOverlays).forEach { ov ->
                                val startDp = ((ov.timelineStartMs / 1000f) * pxPerSec.value).dp
                                val widthDp = ((ov.durationMs / 1000f) * pxPerSec.value).dp.coerceAtLeast(44.dp)
                                val color = if (ov.isVideo) TrackOverlayColor else TrackImageColor
                                Box(
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(color.copy(alpha = 0.25f))
                                        .border(1.dp, color, RoundedCornerShape(6.dp))
                                        .clickable { onSelectOverlay(ov.id) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(ov.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        if (ov.chromaKey.enabled || ov.chromaKeyEnabled) {
                                            Text("KEY", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                        }
                                        if (ov.mask.shape != MaskShape.NONE) {
                                            Text("MASK", style = MaterialTheme.typography.labelSmall, color = TrackTextColor)
                                        }
                                        if (ov.keyframeTracks.isNotEmpty()) {
                                            Text("◆", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Track S: Stickers & Motion Graphics
                    if (timeline.stickers.isNotEmpty()) {
                        TrackLabelRow("S • STICKERS & GRAPHICS", TrackImageColor)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSurface)
                        ) {
                            timeline.stickers.forEach { st ->
                                val startDp = ((st.timelineStartMs / 1000f) * pxPerSec.value).dp
                                val widthDp = ((st.durationMs / 1000f) * pxPerSec.value).dp.coerceAtLeast(44.dp)
                                val isSel = st.id == selectedStickerId
                                Box(
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TrackImageColor.copy(alpha = if (isSel) 0.4f else 0.22f))
                                        .border(if (isSel) 2.dp else 1.dp, if (isSel) StudioCyan else TrackImageColor, RoundedCornerShape(6.dp))
                                        .clickable { onSelectSticker(st.id) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(st.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }

                    // Track D: Text & Subtitles
                    if (timeline.textOverlays.isNotEmpty() || timeline.subtitles.isNotEmpty()) {
                        TrackLabelRow("D • TEXT & SUBTITLES", TrackTextColor)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSurface)
                        ) {
                            timeline.textOverlays.forEach { t ->
                                val startDp = ((t.timelineStartMs / 1000f) * pxPerSec.value).dp
                                val widthDp = ((t.durationMs / 1000f) * pxPerSec.value).dp.coerceAtLeast(44.dp)
                                Box(
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TrackTextColor.copy(alpha = 0.28f))
                                        .border(1.dp, TrackTextColor, RoundedCornerShape(6.dp))
                                        .clickable { onSelectText(t.id) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(t.text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            timeline.subtitles.forEach { s ->
                                val startDp = ((s.startTimeMs / 1000f) * pxPerSec.value).dp
                                val widthDp = (((s.endTimeMs - s.startTimeMs) / 1000f) * pxPerSec.value).dp.coerceAtLeast(36.dp)
                                Box(
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TrackSubtitleColor.copy(alpha = 0.28f))
                                        .border(1.dp, TrackSubtitleColor, RoundedCornerShape(6.dp))
                                        .clickable { onSelectText(s.id) }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(s.text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }

                    // Tracks E, F, G: Audio Tracks (Music, SFX, Voice-Over) with Waveform
                    if (timeline.audioClips.isNotEmpty()) {
                        TrackLabelRow("E/F/G • MUSIC / SFX / VOICE", TrackMusicColor)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSurface)
                        ) {
                            timeline.audioClips.forEach { audio ->
                                val startDp = ((audio.timelineStartMs / 1000f) * pxPerSec.value).dp
                                val widthDp = ((audio.durationMs / 1000f) * pxPerSec.value).dp.coerceAtLeast(48.dp)
                                val color = when (audio.category) {
                                    AudioTrackCategory.MUSIC -> TrackMusicColor
                                    AudioTrackCategory.SFX -> TrackSfxColor
                                    AudioTrackCategory.VOICE_OVER -> TrackVoiceColor
                                }
                                Box(
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(color.copy(alpha = 0.22f))
                                        .border(1.dp, color, RoundedCornerShape(6.dp))
                                        .clickable { onSelectAudio(audio.id) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    WaveformBarCanvas(
                                        peaks = audio.waveformPeaks,
                                        color = color,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Text(
                                        text = buildString {
                                            append("${audio.name} (${(audio.volume * 100).roundToInt()}%)")
                                            if (audio.keyframeTracks.isNotEmpty()) append(" ◆")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Vertical Cyan Playhead Line
                Box(
                    modifier = Modifier
                        .offset { IntOffset(playheadX, 0) }
                        .width(2.dp)
                        .height(340.dp)
                        .background(StudioCyan)
                )
            }
        }
    }
}

@Composable
private fun TrackLabelRow(title: String, dotColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        Text(title, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
    }
}

@Composable
fun WaveformBarCanvas(peaks: List<Float>, color: Color, modifier: Modifier = Modifier) {
    val bars = peaks.ifEmpty { List(24) { 0.45f } }
    Canvas(modifier = modifier) {
        val count = bars.size.coerceAtLeast(1)
        val step = size.width / count
        val midY = size.height / 2f
        bars.forEachIndexed { idx, amp ->
            val x = idx * step + step * 0.3f
            val h = (amp.coerceIn(0.1f, 1f) * size.height * 0.7f) / 2f
            drawLine(
                color = color.copy(alpha = 0.7f),
                start = Offset(x, midY - h),
                end = Offset(x, midY + h),
                strokeWidth = (step * 0.55f).coerceAtLeast(2f)
            )
        }
    }
}

@Composable
private fun PipOverlayPreviewItem(
    overlay: OverlayClip,
    playheadMs: Long,
    motionTrack: MotionTrackPath?,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    val tracked = MotionTrackerEngine.evaluatePosition(motionTrack, playheadMs)
    val itemLocalMs = (playheadMs - overlay.timelineStartMs).coerceAtLeast(0L)
    val px = KeyframeEvaluator.evaluate(overlay.keyframeTracks, KeyframeProperty.POS_X, itemLocalMs, tracked?.first ?: overlay.posX)
    val py = KeyframeEvaluator.evaluate(overlay.keyframeTracks, KeyframeProperty.POS_Y, itemLocalMs, tracked?.second ?: overlay.posY)
    val alpha = KeyframeEvaluator.evaluate(overlay.keyframeTracks, KeyframeProperty.OPACITY, itemLocalMs, overlay.opacity)
    val rot = KeyframeEvaluator.evaluate(overlay.keyframeTracks, KeyframeProperty.ROTATION, itemLocalMs, overlay.rotationDegrees)
    val scale = KeyframeEvaluator.evaluate(overlay.keyframeTracks, KeyframeProperty.SCALE, itemLocalMs, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(overlay.widthFraction.coerceIn(0.18f, 0.7f))
                .aspectRatio(1f)
                .graphicsLayer {
                    this.alpha = alpha.coerceIn(0f, 1f)
                    this.scaleX = scale
                    this.scaleY = scale
                    this.rotationZ = rot
                    translationX = (px - 0.5f) * 180f
                    translationY = (py - 0.5f) * 180f
                }
                .clip(RoundedCornerShape(overlay.cornerRadiusDp.dp))
                .border(
                    width = if (isSelected) 2.dp else overlay.borderWidthDp.dp,
                    color = if (isSelected) StudioCyan else Color(overlay.borderColorHex.toInt()),
                    shape = RoundedCornerShape(overlay.cornerRadiusDp.dp)
                )
                .clickable(onClick = onSelect)
        ) {
            AsyncImage(
                model = Uri.parse(overlay.uriString),
                contentDescription = overlay.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            if (overlay.chromaKey.enabled || overlay.mask.shape != MaskShape.NONE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xAA101014))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = buildString {
                            if (overlay.chromaKey.enabled) append("KEY ")
                            if (overlay.mask.shape != MaskShape.NONE) append(overlay.mask.shape.label)
                        }.trim(),
                        color = StudioCyan,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveStickerPreviewItem(
    item: StickerOverlayItem,
    playheadMs: Long,
    motionTrack: MotionTrackPath?,
    onClick: () -> Unit
) {
    val anim = StickerAnimationEvaluator.evaluate(item, playheadMs)
    if (anim.alpha <= 0.01f) return
    val tracked = MotionTrackerEngine.evaluatePosition(motionTrack, playheadMs)
    val itemLocalMs = (playheadMs - item.timelineStartMs).coerceAtLeast(0L)
    val px = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.POS_X, itemLocalMs, tracked?.first ?: item.posX)
    val py = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.POS_Y, itemLocalMs, tracked?.second ?: item.posY)
    val kfScale = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.SCALE, itemLocalMs, item.scale)
    val kfRot = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.ROTATION, itemLocalMs, item.rotationDegrees)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    alpha = anim.alpha.coerceIn(0f, 1f)
                    scaleX = kfScale * anim.scale
                    scaleY = kfScale * anim.scale
                    rotationZ = kfRot + anim.rotationOffsetDeg
                    translationX = (px - 0.5f) * 200f
                    translationY = ((py + anim.offsetYFraction) - 0.5f) * 200f
                }
                .clickable(onClick = onClick)
        ) {
            when (item.sourceType) {
                StickerSourceType.BUILT_IN_BADGE -> {
                    val badge = BuiltInStickerLibrary.findBadge(item.assetKey) ?: BuiltInStickerLibrary.badgePresets.first()
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(badge.startColorHex.toInt()), Color(badge.endColorHex.toInt()))
                                )
                            )
                            .border(1.dp, Color(0xAAFFFFFF), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(badge.badgeText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                StickerSourceType.EMOJI -> {
                    Text(item.emoji.ifBlank { "✨" }, fontSize = 34.sp)
                }
                StickerSourceType.CUSTOM_IMAGE -> {
                    AsyncImage(
                        model = item.customUriString?.let { Uri.parse(it) },
                        contentDescription = item.label,
                        modifier = Modifier.size(64.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTextPreviewItem(
    item: TextOverlayItem,
    playheadMs: Long,
    motionTrack: MotionTrackPath?,
    onClick: () -> Unit
) {
    val anim = TextAnimationEvaluator.evaluate(item, playheadMs)
    if (anim.alpha <= 0.01f) return
    val tracked = MotionTrackerEngine.evaluatePosition(motionTrack, playheadMs)
    val itemLocalMs = (playheadMs - item.timelineStartMs).coerceAtLeast(0L)
    val px = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.POS_X, itemLocalMs, tracked?.first ?: item.posX)
    val py = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.POS_Y, itemLocalMs, tracked?.second ?: item.posY)
    val kfScale = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.SCALE, itemLocalMs, item.scale)
    val kfRot = KeyframeEvaluator.evaluate(item.keyframeTracks, KeyframeProperty.ROTATION, itemLocalMs, item.rotationDegrees)

    val fontFamily = when (item.font) {
        com.example.sypayy.domain.TextFontOption.SPACE_GROTESK -> SpaceGroteskFontFamily
        com.example.sypayy.domain.TextFontOption.INTER -> InterFontFamily
        com.example.sypayy.domain.TextFontOption.JETBRAINS_MONO -> JetBrainsMonoFontFamily
        com.example.sypayy.domain.TextFontOption.PLAYFAIR_DISPLAY -> PlayfairDisplayFontFamily
        com.example.sypayy.domain.TextFontOption.BEBAS_NEUE -> BebasNeueFontFamily
        else -> InterFontFamily
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    alpha = anim.alpha
                    scaleX = kfScale * anim.scale
                    scaleY = kfScale * anim.scale
                    rotationZ = kfRot
                    translationX = ((px - 0.5f) + anim.offsetXFraction) * 200f
                    translationY = ((py - 0.5f) + anim.offsetYFraction) * 200f
                }
                .clip(RoundedCornerShape(8.dp))
                .background(Color(item.backgroundColorHex.toInt()))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            val baseStyle = TextStyle(
                fontFamily = fontFamily,
                fontSize = (item.fontSizeSp * 0.78f).sp,
                letterSpacing = item.letterSpacingSp.sp,
                shadow = if (item.neonGlowEnabled) {
                    Shadow(color = Color(item.neonGlowColorHex.toInt()), blurRadius = 20f)
                } else null
            )
            if (item.animatedGradientEnabled) {
                Text(
                    text = anim.visibleText,
                    style = baseStyle.copy(
                        brush = Brush.linearGradient(
                            listOf(
                                Color(item.gradientStartColorHex.toInt()),
                                Color(item.gradientEndColorHex.toInt())
                            )
                        )
                    )
                )
            } else {
                Text(
                    text = anim.visibleText,
                    style = baseStyle,
                    color = Color(item.textColorHex.toInt())
                )
            }
        }
    }
}

@Composable
private fun EditorBottomToolDock(
    hasSelectedClip: Boolean,
    hasSelectedOverlay: Boolean,
    onAddMedia: () -> Unit,
    onTrim: () -> Unit,
    onSplit: () -> Unit,
    onSpeed: () -> Unit,
    onKeyframes: () -> Unit,
    onTransform: () -> Unit,
    onAudio: () -> Unit,
    onText: () -> Unit,
    onStickers: () -> Unit,
    onFilters: () -> Unit,
    onEffects: () -> Unit,
    onChroma: () -> Unit,
    onMask: () -> Unit,
    onMotionTrack: () -> Unit,
    onTransitions: () -> Unit,
    onOverlay: () -> Unit,
    onAspect: () -> Unit,
    onRecovery: () -> Unit,
    onAi: () -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .border(1.dp, StudioBorder)
            .navigationBarsPadding()
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { ToolDockButton("Import", Icons.Default.Add, onClick = onAddMedia, testTag = "tool_import") }
        item { ToolDockButton("Trim", Icons.Default.ContentCut, enabled = hasSelectedClip, onClick = onTrim, testTag = "tool_trim") }
        item { ToolDockButton("Split", Icons.Default.CallSplit, enabled = hasSelectedClip, onClick = onSplit, testTag = "tool_split") }
        item { ToolDockButton("Speed", Icons.Default.Speed, enabled = hasSelectedClip, onClick = onSpeed, testTag = "tool_speed") }
        item { ToolDockButton("Keyframe", Icons.Default.Timeline, enabled = hasSelectedClip, onClick = onKeyframes, testTag = "tool_keyframes") }
        item { ToolDockButton("Transform", Icons.Default.Crop, enabled = hasSelectedClip, onClick = onTransform, testTag = "tool_transform") }
        item { ToolDockButton("Audio", Icons.Default.MusicNote, onClick = onAudio, testTag = "tool_audio") }
        item { ToolDockButton("Text/SRT", Icons.Default.TextFields, onClick = onText, testTag = "tool_text") }
        item { ToolDockButton("Stickers", Icons.Default.EmojiEmotions, onClick = onStickers, testTag = "tool_stickers") }
        item { ToolDockButton("Filters", Icons.Default.Filter, enabled = hasSelectedClip, onClick = onFilters, testTag = "tool_filters") }
        item { ToolDockButton("Effects", Icons.Default.AutoFixHigh, enabled = hasSelectedClip, onClick = onEffects, testTag = "tool_effects") }
        item { ToolDockButton("Chroma", Icons.Default.Gradient, enabled = hasSelectedClip || hasSelectedOverlay, onClick = onChroma, testTag = "tool_chroma") }
        item { ToolDockButton("Mask", Icons.Default.CropFree, enabled = hasSelectedClip || hasSelectedOverlay, onClick = onMask, testTag = "tool_mask") }
        item { ToolDockButton("Track", Icons.Default.CenterFocusStrong, enabled = hasSelectedClip, onClick = onMotionTrack, testTag = "tool_track") }
        item { ToolDockButton("Transition", Icons.Default.SwapHoriz, enabled = hasSelectedClip, onClick = onTransitions, testTag = "tool_transition") }
        item { ToolDockButton("Overlay", Icons.Default.Layers, onClick = onOverlay, testTag = "tool_overlay") }
        item { ToolDockButton("Ratio", Icons.Default.AspectRatio, onClick = onAspect, testTag = "tool_ratio") }
        item { ToolDockButton("Recovery", Icons.Default.History, onClick = onRecovery, testTag = "tool_recovery") }
        item { ToolDockButton("AI Assist", Icons.Default.AutoAwesome, onClick = onAi, testTag = "tool_ai") }
    }
}

@Composable
private fun ToolDockButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
    }
}

@Composable
private fun TrimClipSheet(
    clip: VideoClip,
    onApplyTrim: (Long, Long) -> Unit
) {
    val maxDur = clip.sourceDurationMs.coerceAtLeast(500L).toFloat()
    var range by remember(clip.id) {
        mutableStateOf(clip.trimStartMs.toFloat()..clip.trimEndMs.toFloat().coerceAtMost(maxDur))
    }

    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Trim Clip: ${clip.name}", style = MaterialTheme.typography.titleLarge)
        Text(
            "In: ${TimeFormatters.formatMs(range.start.toLong())}   Out: ${TimeFormatters.formatMs(range.endInclusive.toLong())}",
            style = MaterialTheme.typography.labelMedium,
            color = StudioCyan
        )
        RangeSlider(
            value = range,
            onValueChange = { next ->
                if (next.endInclusive - next.start >= 250f) range = next
            },
            valueRange = 0f..maxDur
        )
        Button(
            onClick = { onApplyTrim(range.start.toLong(), range.endInclusive.toLong()) },
            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Apply Trim")
        }
    }
}

@Composable
private fun SpeedControlSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Playback Speed (${currentSpeed}x)", style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(speeds) { spd ->
                FilterChip(
                    selected = currentSpeed == spd,
                    onClick = { onSelectSpeed(spd) },
                    label = { Text("${spd}x") }
                )
            }
        }
    }
}

@Composable
private fun TransformActionsSheet(
    clip: VideoClip,
    hasClipboard: Boolean,
    onRotate90: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onReverse: () -> Unit,
    onFreeze: () -> Unit,
    onMerge: () -> Unit,
    onDuplicate: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onCropChange: (CropRect) -> Unit,
    onScaleChange: (Float) -> Unit,
    onDelete: () -> Unit
) {
    var scale by remember(clip.id) { mutableFloatStateOf(clip.scale) }
    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Transform & Clip Actions", style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { OutlinedButton(onClick = onRotate90) { Icon(Icons.Default.Rotate90DegreesCw, null); Spacer(Modifier.width(4.dp)); Text("Rotate ${clip.rotationDegrees}°") } }
            item { OutlinedButton(onClick = onFlipH) { Icon(Icons.Default.Flip, null); Spacer(Modifier.width(4.dp)); Text("Flip H") } }
            item { OutlinedButton(onClick = onFlipV) { Text("Flip V") } }
            item { OutlinedButton(onClick = onFreeze) { Icon(Icons.Default.AcUnit, null); Spacer(Modifier.width(4.dp)); Text("Freeze") } }
            item { OutlinedButton(onClick = onReverse) { Text(if (clip.isReversed) "Reversed ON" else "Reverse") } }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { OutlinedButton(onClick = onMoveLeft) { Text("Move Left") } }
            item { OutlinedButton(onClick = onMoveRight) { Text("Move Right") } }
            item { OutlinedButton(onClick = onDuplicate) { Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(4.dp)); Text("Duplicate") } }
            item { OutlinedButton(onClick = onCopy) { Text("Copy") } }
            item { OutlinedButton(onClick = onPaste, enabled = hasClipboard) { Icon(Icons.Default.ContentPaste, null); Spacer(Modifier.width(4.dp)); Text("Paste") } }
            item { OutlinedButton(onClick = onMerge) { Icon(Icons.Default.MergeType, null); Spacer(Modifier.width(4.dp)); Text("Merge") } }
        }
        Text("Resize / Zoom (${String.format("%.2fx", scale)})", style = MaterialTheme.typography.titleSmall)
        Slider(
            value = scale,
            onValueChange = { scale = it },
            onValueChangeFinished = { onScaleChange(scale) },
            valueRange = 0.5f..2.2f
        )
        Text("Quick Crop Presets", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = clip.crop == CropRect(), onClick = { onCropChange(CropRect()) }, label = { Text("Full") })
            FilterChip(selected = clip.crop.left > 0f, onClick = { onCropChange(CropRect(0.12f, 0.12f, 0.88f, 0.88f)) }, label = { Text("Punch In") })
            FilterChip(selected = clip.crop.top > 0.1f && clip.crop.left == 0f, onClick = { onCropChange(CropRect(0f, 0.15f, 1f, 0.85f)) }, label = { Text("Cinema 21:9") })
        }
        Button(
            onClick = onDelete,
            colors = ButtonDefaults.buttonColors(containerColor = StudioError),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Delete, null)
            Spacer(Modifier.width(6.dp))
            Text("Delete Selected Clip")
        }
    }
}

@Composable
private fun TransitionPickerSheet(
    current: TransitionSpec,
    onApply: (TransitionSpec) -> Unit
) {
    var selectedType by remember(current) { mutableStateOf(current.type) }
    var durationMs by remember(current) { mutableFloatStateOf(current.durationMs.toFloat()) }

    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Clip Transition", style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TransitionType.entries) { t ->
                FilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = t },
                    label = { Text(t.label) }
                )
            }
        }
        if (selectedType != TransitionType.NONE) {
            Text("Duration: ${durationMs.toInt()} ms", style = MaterialTheme.typography.labelMedium, color = StudioCyan)
            Slider(
                value = durationMs,
                onValueChange = { durationMs = it },
                valueRange = 200f..2000f
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onApply(TransitionSpec(TransitionType.NONE, 500L)) },
                modifier = Modifier.weight(1f)
            ) { Text("Remove") }
            Button(
                onClick = { onApply(TransitionSpec(selectedType, durationMs.toLong())) },
                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                modifier = Modifier.weight(1f)
            ) { Text("Apply") }
        }
    }
}

@Composable
private fun AspectRatioSheet(
    current: AspectRatioPreset,
    onSelect: (AspectRatioPreset, Int, Int) -> Unit
) {
    var customW by remember { mutableStateOf("16") }
    var customH by remember { mutableStateOf("9") }
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Project Aspect Ratio", style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AspectRatioPreset.entries) { ratio ->
                FilterChip(
                    selected = current == ratio,
                    onClick = {
                        if (ratio != AspectRatioPreset.CUSTOM) {
                            onSelect(ratio, ratio.ratioWidth, ratio.ratioHeight)
                        } else {
                            onSelect(ratio, customW.toIntOrNull() ?: 16, customH.toIntOrNull() ?: 9)
                        }
                    },
                    label = { Text(ratio.label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = customW, onValueChange = { customW = it }, label = { Text("W") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = customH, onValueChange = { customH = it }, label = { Text("H") }, modifier = Modifier.weight(1f))
            Button(onClick = {
                onSelect(AspectRatioPreset.CUSTOM, customW.toIntOrNull() ?: 16, customH.toIntOrNull() ?: 9)
            }) { Text("Set Custom") }
        }
    }
}

@Composable
private fun PipOverlayEditorSheet(
    overlay: OverlayClip,
    onUpdate: (OverlayClip) -> Unit,
    onOpenChroma: () -> Unit,
    onOpenMask: () -> Unit,
    onDelete: () -> Unit
) {
    var widthFrac by remember(overlay.id) { mutableFloatStateOf(overlay.widthFraction) }
    var opacity by remember(overlay.id) { mutableFloatStateOf(overlay.opacity) }
    var rotation by remember(overlay.id) { mutableFloatStateOf(overlay.rotationDegrees) }
    var corner by remember(overlay.id) { mutableFloatStateOf(overlay.cornerRadiusDp) }
    var border by remember(overlay.id) { mutableFloatStateOf(overlay.borderWidthDp) }
    var chroma by remember(overlay.id) { mutableStateOf(overlay.chromaKeyEnabled) }

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("PIP & Overlay: ${overlay.name}", style = MaterialTheme.typography.titleLarge)
        Text("Size (${(widthFrac * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(value = widthFrac, onValueChange = { widthFrac = it }, valueRange = 0.15f..0.85f)
        Text("Opacity (${(opacity * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.1f..1.0f)
        Text("Rotation (${rotation.toInt()}°)", style = MaterialTheme.typography.labelMedium)
        Slider(value = rotation, onValueChange = { rotation = it }, valueRange = -180f..180f)
        Text("Rounded Corners (${corner.toInt()} dp) & Border (${border.toInt()} dp)", style = MaterialTheme.typography.labelMedium)
        Slider(value = corner, onValueChange = { corner = it }, valueRange = 0f..36f)
        Slider(value = border, onValueChange = { border = it }, valueRange = 0f..8f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chroma Key / Green Screen")
            Switch(checked = chroma, onCheckedChange = { chroma = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenChroma, modifier = Modifier.weight(1f)) {
                Text("Chroma Settings")
            }
            OutlinedButton(onClick = onOpenMask, modifier = Modifier.weight(1f)) {
                Text("Overlay Mask")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.weight(1f)
            ) { Text("Remove", color = StudioError) }
            Button(
                onClick = {
                    onUpdate(
                        overlay.copy(
                            widthFraction = widthFrac,
                            opacity = opacity,
                            rotationDegrees = rotation,
                            cornerRadiusDp = corner,
                            borderWidthDp = border,
                            chromaKeyEnabled = chroma,
                            chromaKey = overlay.chromaKey.copy(enabled = chroma)
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                modifier = Modifier.weight(1f)
            ) { Text("Save Overlay") }
        }
    }
}

@Composable
private fun AiProjectChatSheet(
    messages: List<DirectorChatMessage>,
    isBusy: Boolean,
    aiEnabled: Boolean,
    privacyAccepted: Boolean,
    onAcceptPrivacy: () -> Unit,
    onSendMessage: (String) -> Unit,
    onToggleCommand: (messageId: String, commandId: String) -> Unit,
    onApplyCommands: (messageId: String) -> Unit,
    onOpenFullDirector: () -> Unit,
    onOpenThumbnailStudio: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val quickPrompts = listOf(
        "Make this clip brighter",
        "Make the video vertical",
        "Add subtitles",
        "Add background music",
        "Create a cinematic intro"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sypayy AI Project Assistant", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onOpenFullDirector) { Text("Director") }
                TextButton(onClick = onOpenThumbnailStudio) { Text("Thumb") }
            }
        }

        if (!privacyAccepted && aiEnabled) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0x2822D3EE)),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioCyan, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Cloud AI Privacy Notice: When enabled, only your prompt & timeline metadata (durations, titles, filter names) are sent to Firebase AI Logic (Gemini). Raw video files stay on your device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onAcceptPrivacy,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("Allow Cloud AI Prompts")
                    }
                }
            }
        } else {
            Text(
                if (aiEnabled) "Cloud Gemini + Local Command Parser ready. Review proposed edits before applying (Undoable)."
                else "Offline Mode active: Local command parser converts requests safely with zero network.",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextSecondary
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickPrompts) { qp ->
                FilterChip(
                    selected = false,
                    onClick = { onSendMessage(qp) },
                    label = { Text(qp) }
                )
            }
        }

        messages.forEach { msg ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (msg.isUser) Color(0x338B5CF6) else StudioSurfaceElevated
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (msg.isUser) "You" else "Sypayy Assistant",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.isUser) StudioViolet else StudioCyan
                    )
                    Text(msg.text, style = MaterialTheme.typography.bodySmall)

                    val batch = msg.proposedBatch
                    if (batch != null && batch.commands.isNotEmpty()) {
                        batch.commands.forEach { cmd ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleCommand(msg.id, cmd.id) }
                            ) {
                                Checkbox(
                                    checked = cmd.selected,
                                    onCheckedChange = { onToggleCommand(msg.id, cmd.id) }
                                )
                                Text(cmd.summary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                        if (batch.warnings.isNotEmpty()) {
                            batch.warnings.forEach { w ->
                                Text("Skipped: $w", style = MaterialTheme.typography.labelSmall, color = StudioError)
                            }
                        }
                        Button(
                            onClick = { onApplyCommands(msg.id) },
                            enabled = !msg.isApplied && batch.commands.any { it.selected },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            modifier = Modifier.fillMaxWidth().testTag("apply_ai_chat_commands")
                        ) {
                            Text(if (msg.isApplied) "Applied (Use Undo to Revert)" else "Apply Selected Edits")
                        }
                    }
                }
            }
        }

        if (isBusy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StudioCyan)
                Spacer(Modifier.width(8.dp))
                Text("Planning validated timeline edits...", style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Type an editing command...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("ai_chat_input")
            )
            IconButton(
                onClick = {
                    val txt = input
                    input = ""
                    onSendMessage(txt)
                },
                enabled = input.isNotBlank() && !isBusy,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(StudioViolet)
                    .testTag("ai_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send AI command", tint = Color.White)
            }
        }
    }
}

