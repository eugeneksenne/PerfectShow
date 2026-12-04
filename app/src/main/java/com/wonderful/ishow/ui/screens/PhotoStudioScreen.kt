package com.wonderful.ishow.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.ishow.studio.MakeupCatalog
import com.wonderful.ishow.studio.StudioModel
import com.wonderful.ishow.studio.StudioUiState
import com.wonderful.ishow.ui.components.SplitCompareOverlay
import com.wonderful.ishow.ui.theme.AtelierColors

@Composable
fun PhotoStudioScreen(
    state: StudioUiState,
    onSelectModel: (StudioModel) -> Unit,
    onPickPhoto: () -> Unit,
    onCropPhoto: () -> Unit,
    onSplitChange: (Float) -> Unit,
    onHoldCompareChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AtelierColors.Obsidian)
    ) {
        val original = state.originalBitmap
        val leftBase = if (state.comparisonLookConfig != null && state.comparisonBitmap != null && !state.holdCompareOriginal) {
            state.comparisonBitmap
        } else {
            original
        }
        val rendered = state.renderedBitmap ?: original
        val containerW = maxWidth
        val containerH = maxHeight

        // Portrait stage (perfectly fitted so Before/After split aligns 1:1 with bitmap bounds)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 60.dp, bottom = 72.dp, start = 8.dp, end = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (leftBase != null && rendered != null) {
                val aspect = leftBase.width.toFloat() / leftBase.height.toFloat().coerceAtLeast(1f)
                val maxW = (containerW - 16.dp).coerceAtLeast(100.dp)
                val maxH = (containerH - 132.dp).coerceAtLeast(100.dp)
                val boxAspect = maxW.value / maxH.value
                val fitW = if (aspect > boxAspect) maxW else maxH * aspect
                val fitH = if (aspect > boxAspect) maxW / aspect else maxH

                Box(
                    modifier = Modifier
                        .size(width = fitW, height = fitH)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, AtelierColors.HairlineStroke, RoundedCornerShape(22.dp))
                ) {
                    // Base BEFORE / Look A photo
                    Image(
                        bitmap = leftBase.asImageBitmap(),
                        contentDescription = if (state.comparisonLookConfig != null) "Look A portrait" else "Original portrait",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // AFTER / Look B rendered makeup photo (clipped cleanly by split divider unless holding compare)
                    if (!state.holdCompareOriginal) {
                        Image(
                            bitmap = rendered.asImageBitmap(),
                            contentDescription = "Makeup preview portrait",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val clipLeft = if (state.splitEnabled) size.width * state.splitPosition else 0f
                                    clipRect(left = clipLeft, top = 0f, right = size.width, bottom = size.height) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        )
                    }

                    if (state.splitEnabled) {
                        SplitCompareOverlay(
                            splitFraction = state.splitPosition,
                            onSplitChange = onSplitChange,
                            leftLabel = if (state.comparisonLookConfig != null) "LOOK A" else "BEFORE",
                            rightLabel = if (state.comparisonLookConfig != null) "LOOK B" else "AFTER"
                        )
                    }
                }
            }

            if (state.isDetectingFace) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = AtelierColors.ChampagneGold,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Mapping 468 face points...",
                            style = MaterialTheme.typography.labelLarge,
                            color = AtelierColors.IvoryText
                        )
                    }
                }
            }

            if (state.faceNotFoundWarning && !state.isDetectingFace) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AtelierColors.VelvetCrimson.copy(alpha = 0.88f))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "No face detected — try a front-facing portrait",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Bottom Studio Bar: Model Switcher + Pick Photo + Crop + Hold-to-Compare
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 8.dp, start = 10.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    ActionAvatarPill(
                        label = "Gallery",
                        onClick = onPickPhoto,
                        testTag = "studio_pick_photo_btn",
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Pick photo from gallery",
                                tint = AtelierColors.ChampagneGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
                items(MakeupCatalog.studioModels, key = { it.id }) { model ->
                    val selected = state.selectedModelId == model.id
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectModel(model) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("model_${model.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(model.drawableRes),
                            contentDescription = "${model.name} portrait",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) AtelierColors.ChampagneGold else AtelierColors.HairlineStroke,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = model.name,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = if (selected) AtelierColors.ChampagneGold else AtelierColors.MutedTaupe
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = onCropPhoto,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AtelierColors.VelvetCard)
                        .border(1.dp, AtelierColors.HairlineStroke, CircleShape)
                        .testTag("studio_crop_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Crop,
                        contentDescription = "Crop portrait",
                        tint = AtelierColors.IvoryText
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.holdCompareOriginal) AtelierColors.ChampagneGold
                            else AtelierColors.VelvetCard
                        )
                        .border(1.dp, AtelierColors.HairlineStroke, CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onHoldCompareChange(true)
                                    tryAwaitRelease()
                                    onHoldCompareChange(false)
                                }
                            )
                        }
                        .testTag("studio_hold_compare_btn")
                        .semantics { contentDescription = "Hold to view bare original portrait" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = if (state.holdCompareOriginal) Color(0xFF1F130D) else AtelierColors.IvoryText
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionAvatarPill(
    label: String,
    onClick: () -> Unit,
    testTag: String,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(AtelierColors.VelvetElevated)
                .border(1.dp, AtelierColors.ChampagneGold.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = AtelierColors.ChampagneGold
        )
    }
}
