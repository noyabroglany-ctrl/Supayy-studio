package com.example.sypayy.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sypayy.domain.StickerAnimationType
import com.example.sypayy.domain.StickerOverlayItem
import com.example.sypayy.domain.StickerSourceType
import com.example.sypayy.stickers.BuiltInStickerLibrary
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioViolet
import kotlin.math.roundToInt

@Composable
fun StickerStudioSheet(
    playheadMs: Long,
    stickers: List<StickerOverlayItem>,
    selectedStickerId: String?,
    onSelectSticker: (String) -> Unit,
    onAddSticker: (StickerOverlayItem) -> Unit,
    onUpdateSticker: (StickerOverlayItem) -> Unit,
    onDeleteSticker: (String) -> Unit
) {
    val activeSticker = stickers.firstOrNull { it.id == selectedStickerId } ?: stickers.lastOrNull()
    val customStickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            onAddSticker(
                StickerOverlayItem(
                    label = "Custom Graphic",
                    sourceType = StickerSourceType.CUSTOM_IMAGE,
                    customUriString = it.toString(),
                    timelineStartMs = playheadMs,
                    durationMs = 3500L,
                    animation = StickerAnimationType.POP
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Stickers & Motion Graphics", style = MaterialTheme.typography.titleLarge)

        Text("Studio Badges", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BuiltInStickerLibrary.badgePresets, key = { it.assetKey }) { badge ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(badge.startColorHex.toInt()), Color(badge.endColorHex.toInt()))
                            )
                        )
                        .border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(20.dp))
                        .clickable {
                            onAddSticker(
                                StickerOverlayItem(
                                    label = badge.label,
                                    sourceType = StickerSourceType.BUILT_IN_BADGE,
                                    assetKey = badge.assetKey,
                                    timelineStartMs = playheadMs,
                                    durationMs = 3500L,
                                    animation = StickerAnimationType.POP
                                )
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(badge.badgeText, color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Text("Emoji Stickers", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BuiltInStickerLibrary.emojis) { em ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioSurfaceElevated)
                        .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            onAddSticker(
                                StickerOverlayItem(
                                    label = em,
                                    sourceType = StickerSourceType.EMOJI,
                                    emoji = em,
                                    timelineStartMs = playheadMs,
                                    durationMs = 3000L,
                                    animation = StickerAnimationType.PULSE
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(em, fontSize = 22.sp)
                }
            }
        }

        OutlinedButton(
            onClick = {
                customStickerPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Import Custom PNG / WEBP Sticker")
        }

        if (stickers.isNotEmpty()) {
            Text("Active Timeline Stickers (${stickers.size})", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stickers, key = { it.id }) { st ->
                    FilterChip(
                        selected = st.id == activeSticker?.id,
                        onClick = { onSelectSticker(st.id) },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        if (activeSticker != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Edit: ${activeSticker.label}", style = MaterialTheme.typography.titleSmall, color = StudioCyan)
                IconButton(onClick = { onDeleteSticker(activeSticker.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete sticker", tint = StudioError)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StickerAnimationType.entries) { anim ->
                    FilterChip(
                        selected = activeSticker.animation == anim,
                        onClick = { onUpdateSticker(activeSticker.copy(animation = anim)) },
                        label = { Text(anim.label) }
                    )
                }
            }

            Text("Scale (${String.format("%.2fx", activeSticker.scale)}) • Rotation (${activeSticker.rotationDegrees.roundToInt()}°)", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = activeSticker.scale,
                onValueChange = { onUpdateSticker(activeSticker.copy(scale = it)) },
                valueRange = 0.35f..2.5f
            )
            Slider(
                value = activeSticker.rotationDegrees,
                onValueChange = { onUpdateSticker(activeSticker.copy(rotationDegrees = it)) },
                valueRange = -180f..180f
            )

            Text("Opacity (${(activeSticker.opacity * 100).roundToInt()}%) • Duration (${activeSticker.durationMs} ms)", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = activeSticker.opacity,
                onValueChange = { onUpdateSticker(activeSticker.copy(opacity = it)) },
                valueRange = 0.1f..1f
            )
            Slider(
                value = activeSticker.durationMs.toFloat(),
                onValueChange = { onUpdateSticker(activeSticker.copy(durationMs = it.toLong())) },
                valueRange = 500f..15000f
            )

            Text("Position X (${(activeSticker.posX * 100).roundToInt()}%) • Y (${(activeSticker.posY * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = activeSticker.posX,
                onValueChange = { onUpdateSticker(activeSticker.copy(posX = it)) },
                valueRange = 0.08f..0.92f
            )
            Slider(
                value = activeSticker.posY,
                onValueChange = { onUpdateSticker(activeSticker.copy(posY = it)) },
                valueRange = 0.08f..0.92f
            )
        }
    }
}
