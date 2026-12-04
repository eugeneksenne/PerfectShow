package com.wonderful.ishow.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.ishow.studio.ShadeSwatch
import com.wonderful.ishow.ui.theme.AtelierColors
import kotlin.math.roundToInt

@Composable
internal fun IntensityHeader(
    label: String,
    enabled: Boolean,
    intensity: Float,
    onToggle: (Boolean) -> Unit,
    onIntensityChange: (Float) -> Unit,
    toggleTag: String,
    sliderTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) AtelierColors.ChampagneGold else AtelierColors.MutedTaupe,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${(intensity * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = AtelierColors.IvoryText
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag(toggleTag),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF1F130D),
                        checkedTrackColor = AtelierColors.ChampagneGold,
                        uncheckedThumbColor = AtelierColors.MutedTaupe,
                        uncheckedTrackColor = AtelierColors.VelvetCard
                    )
                )
            }
        }
        Slider(
            value = intensity,
            onValueChange = onIntensityChange,
            valueRange = 0.05f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag(sliderTag),
            colors = SliderDefaults.colors(
                thumbColor = AtelierColors.ChampagneGold,
                activeTrackColor = AtelierColors.ChampagneGold,
                inactiveTrackColor = AtelierColors.HairlineStroke
            )
        )
    }
}

@Composable
internal fun MicroSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AtelierColors.IvoryText,
            modifier = Modifier.width(108.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = AtelierColors.ChampagneGold,
                activeTrackColor = AtelierColors.ChampagneGold,
                inactiveTrackColor = AtelierColors.HairlineStroke
            )
        )
        Text(
            text = "${(value * 100f).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = AtelierColors.ChampagneGold,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
internal fun StudioStyleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        modifier = Modifier.testTag(testTag),
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = AtelierColors.ChampagneGold,
            selectedLabelColor = Color(0xFF1F130D),
            containerColor = AtelierColors.VelvetCard,
            labelColor = AtelierColors.IvoryText
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AtelierColors.HairlineStroke,
            selectedBorderColor = AtelierColors.ChampagneGold
        )
    )
}

@Composable
internal fun ShadeSwatchRow(
    swatches: List<ShadeSwatch>,
    activeColor: Color,
    isEnabled: Boolean,
    onSelectSwatch: (ShadeSwatch) -> Unit,
    onCustomColorClick: () -> Unit,
    tagPrefix: String
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            CustomWheelButton(
                onClick = onCustomColorClick,
                testTag = "${tagPrefix}_custom"
            )
        }
        itemsIndexed(swatches) { index, swatch ->
            val isSelected = isEnabled && swatch.color == activeColor
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.08f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "swatchScale"
            )
            Column(
                modifier = Modifier
                    .scale(scale)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectSwatch(swatch) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("${tagPrefix}_$index"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) AtelierColors.ChampagneGold else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(
                            if (swatch.secondaryColor != null) {
                                Brush.linearGradient(listOf(swatch.color, swatch.secondaryColor))
                            } else {
                                Brush.linearGradient(listOf(swatch.color, swatch.color))
                            }
                        )
                )
                Text(
                    text = swatch.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = if (isSelected) AtelierColors.ChampagneGold else AtelierColors.MutedTaupe,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun CustomWheelButton(
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF5964),
                            Color(0xFFFFD166),
                            Color(0xFF06D6A0),
                            Color(0xFF4EA8DE),
                            Color(0xFFC77DFF),
                            Color(0xFFFF5964)
                        )
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(AtelierColors.VelvetCard),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = "Custom shade picker",
                    tint = AtelierColors.IvoryText,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Text(
            text = "Custom",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = AtelierColors.IvoryText
        )
    }
}
