package com.wonderful.ishow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.wonderful.ishow.studio.CustomColorTarget
import com.wonderful.ishow.studio.MakeupCatalog
import com.wonderful.ishow.studio.MakeupConfig
import com.wonderful.ishow.studio.SculptConfig
import com.wonderful.ishow.studio.StudioLighting
import com.wonderful.ishow.studio.StudioMode
import com.wonderful.ishow.studio.StudioUiState
import com.wonderful.ishow.ui.theme.AtelierColors

@Composable
internal fun ToneComplexionPanel(
    state: StudioUiState,
    onAnalyzeLiveTone: () -> Unit,
    onApplyMatchedComplexion: () -> Unit,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    val cfg = state.config
    val tone = state.toneAnalysis

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Tone Diagnostic Summary + 1-Tap Match Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (tone != null) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(tone.matchedFoundationColor)
                            .border(1.dp, AtelierColors.ChampagneGold, CircleShape)
                    )
                    Text(
                        text = "${tone.depth.label} · ${tone.undertone.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AtelierColors.ChampagneGold
                    )
                } else {
                    Text(
                        text = "Foundation & Studio Light",
                        style = MaterialTheme.typography.labelLarge,
                        color = AtelierColors.IvoryText
                    )
                }
            }
            if (tone != null) {
                StudioStyleChip(
                    label = "Auto-Match",
                    selected = false,
                    onClick = onApplyMatchedComplexion,
                    testTag = "tone_auto_match_btn"
                )
            } else if (state.mode == StudioMode.AR_MIRROR) {
                StudioStyleChip(
                    label = "Scan Tone",
                    selected = true,
                    onClick = onAnalyzeLiveTone,
                    testTag = "tone_scan_live_btn"
                )
            }
        }

        // Studio Lighting Mode Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(StudioLighting.entries) { light ->
                StudioStyleChip(
                    label = light.label,
                    selected = cfg.studioLighting == light,
                    onClick = {
                        onUpdateConfig(true) { it.copy(studioLighting = light, activeLookName = "Custom") }
                    },
                    testTag = "lighting_${light.name.lowercase()}"
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MicroSliderRow(
                label = "Foundation Veil",
                value = if (cfg.foundationEnabled) cfg.foundationIntensity else 0f,
                onValueChange = { v ->
                    onUpdateConfig(false) {
                        it.copy(
                            foundationEnabled = v > 0.02f,
                            foundationIntensity = v.coerceAtLeast(0.05f),
                            activeLookName = "Custom"
                        )
                    }
                },
                tag = "foundation_slider"
            )
            MicroSliderRow(
                label = "Under-Eye Lift",
                value = cfg.concealerIntensity,
                onValueChange = { v ->
                    onUpdateConfig(false) { it.copy(concealerIntensity = v, activeLookName = "Custom") }
                },
                tag = "concealer_slider"
            )
        }

        ShadeSwatchRow(
            swatches = MakeupCatalog.foundationShades,
            activeColor = cfg.foundationColor,
            isEnabled = cfg.foundationEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) {
                    it.copy(foundationEnabled = true, foundationColor = swatch.color, activeLookName = "Custom")
                }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.FOUNDATION) },
            tagPrefix = "foundation_swatch"
        )
    }
}

@Composable
internal fun SkinRetouchPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        MicroSliderRow(
            label = "Porcelain Smooth",
            value = cfg.skinSmooth,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(skinSmooth = v, activeLookName = "Custom") } },
            tag = "skin_smooth_slider"
        )
        MicroSliderRow(
            label = "Skin Radiance",
            value = cfg.skinBrighten,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(skinBrighten = v, activeLookName = "Custom") } },
            tag = "skin_brighten_slider"
        )
        MicroSliderRow(
            label = "Teeth Whiten",
            value = cfg.teethWhiten,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(teethWhiten = v, activeLookName = "Custom") } },
            tag = "teeth_whiten_slider"
        )
        MicroSliderRow(
            label = "Faux Freckles",
            value = cfg.frecklesIntensity,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(frecklesIntensity = v, activeLookName = "Custom") } },
            tag = "freckles_slider"
        )
    }
}

@Composable
internal fun ReshapePanel(
    state: StudioUiState,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onSwitchToStudio: () -> Unit
) {
    val sculpt = state.config.sculpt
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (state.mode == StudioMode.AR_MIRROR) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AtelierColors.VelvetCard)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "3D Mesh Reshape renders in Photo Studio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AtelierColors.MutedTaupe,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onSwitchToStudio,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("reshape_open_studio_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AtelierColors.ChampagneGold,
                        contentColor = Color(0xFF1F130D)
                    )
                ) {
                    Text("Studio")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "3D Mesh Sculpt",
                    style = MaterialTheme.typography.labelLarge,
                    color = AtelierColors.ChampagneGold
                )
                if (sculpt.isActive()) {
                    StudioStyleChip(
                        label = "Reset Sculpt",
                        selected = false,
                        onClick = {
                            onUpdateConfig(true) { it.copy(sculpt = SculptConfig(), activeLookName = "Custom") }
                        },
                        testTag = "reset_sculpt_btn"
                    )
                }
            }
        }

        MicroSliderRow(
            label = "Jawline Slim",
            value = sculpt.jawSlim,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(sculpt = it.sculpt.copy(jawSlim = v), activeLookName = "Custom") } },
            tag = "sculpt_jaw_slider"
        )
        MicroSliderRow(
            label = "Eye Enlarge",
            value = sculpt.eyeEnhance,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(sculpt = it.sculpt.copy(eyeEnhance = v), activeLookName = "Custom") } },
            tag = "sculpt_eyes_slider"
        )
        MicroSliderRow(
            label = "Nose Refine",
            value = sculpt.noseRefine,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(sculpt = it.sculpt.copy(noseRefine = v), activeLookName = "Custom") } },
            tag = "sculpt_nose_slider"
        )
        MicroSliderRow(
            label = "Lip Plump",
            value = sculpt.lipPlump,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(sculpt = it.sculpt.copy(lipPlump = v), activeLookName = "Custom") } },
            tag = "sculpt_lips_slider"
        )
        MicroSliderRow(
            label = "Cheek Lift",
            value = sculpt.cheekLift,
            onValueChange = { v -> onUpdateConfig(false) { it.copy(sculpt = it.sculpt.copy(cheekLift = v), activeLookName = "Custom") } },
            tag = "sculpt_cheek_slider"
        )
    }
}
