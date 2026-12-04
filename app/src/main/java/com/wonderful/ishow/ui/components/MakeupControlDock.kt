package com.wonderful.ishow.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.ishow.studio.BlushPlacement
import com.wonderful.ishow.studio.CuratedLook
import com.wonderful.ishow.studio.CustomColorTarget
import com.wonderful.ishow.studio.EyeShadowStyle
import com.wonderful.ishow.studio.EyelinerStyle
import com.wonderful.ishow.studio.LipFinish
import com.wonderful.ishow.studio.MakeupCatalog
import com.wonderful.ishow.studio.MakeupCategory
import com.wonderful.ishow.studio.MakeupConfig
import com.wonderful.ishow.studio.SkinToneAnalyzer
import com.wonderful.ishow.studio.StudioLighting
import com.wonderful.ishow.studio.StudioUiState
import com.wonderful.ishow.studio.ToneAnalysisResult
import com.wonderful.ishow.ui.theme.AtelierColors

@Composable
fun MakeupControlDock(
    state: StudioUiState,
    onSelectCategory: (MakeupCategory) -> Unit,
    onApplyLook: (CuratedLook) -> Unit,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit,
    onAnalyzeLiveTone: () -> Unit,
    onApplyMatchedComplexion: () -> Unit,
    onSwitchToStudio: () -> Unit,
    modifier: Modifier = Modifier,
    applyNavPadding: Boolean = true
) {
    val cfg = state.config
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AtelierColors.VelvetSurface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (applyNavPadding) Modifier.navigationBarsPadding() else Modifier)
                .padding(top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state.activeCategory) {
                MakeupCategory.LOOKS -> LooksPanel(cfg = cfg, tone = state.toneAnalysis, onApplyLook = onApplyLook)
                MakeupCategory.TONE -> ToneComplexionPanel(state, onAnalyzeLiveTone, onApplyMatchedComplexion, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.LIPS -> LipsPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.EYESHADOW -> EyeshadowPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.EYELINER -> EyelinerPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.LASHES -> LashesPanel(cfg, onUpdateConfig)
                MakeupCategory.BROWS -> BrowsPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.BLUSH -> BlushPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.SCULPT -> ContourPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.HIGHLIGHT -> HighlightPanel(cfg, onUpdateConfig, onOpenColorPicker)
                MakeupCategory.SKIN -> SkinRetouchPanel(cfg, onUpdateConfig)
                MakeupCategory.RESHAPE -> ReshapePanel(state, onUpdateConfig, onSwitchToStudio)
                MakeupCategory.LENSES -> LensesPanel(cfg, onUpdateConfig)
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(MakeupCategory.entries) { category ->
                    CategoryTabPill(
                        category = category,
                        selected = state.activeCategory == category,
                        hasActiveEffect = isCategoryActive(cfg, category),
                        onClick = { onSelectCategory(category) }
                    )
                }
            }
        }
    }
}

private fun isCategoryActive(cfg: MakeupConfig, category: MakeupCategory): Boolean = when (category) {
    MakeupCategory.LOOKS -> cfg.hasAnyMakeup()
    MakeupCategory.TONE -> cfg.foundationEnabled || cfg.concealerIntensity > 0.01f || cfg.studioLighting != StudioLighting.NATURAL
    MakeupCategory.LIPS -> cfg.lipEnabled || cfg.lipLinerEnabled
    MakeupCategory.EYESHADOW -> cfg.shadowEnabled
    MakeupCategory.EYELINER -> cfg.linerEnabled
    MakeupCategory.LASHES -> cfg.lashesEnabled || cfg.lowerLashIntensity > 0.01f
    MakeupCategory.BROWS -> cfg.browsEnabled
    MakeupCategory.BLUSH -> cfg.blushEnabled
    MakeupCategory.SCULPT -> cfg.contourEnabled
    MakeupCategory.HIGHLIGHT -> cfg.highlightEnabled
    MakeupCategory.SKIN -> cfg.skinSmooth > 0.01f || cfg.skinBrighten > 0.01f || cfg.teethWhiten > 0.01f || cfg.frecklesIntensity > 0.01f
    MakeupCategory.RESHAPE -> cfg.sculpt.isActive()
    MakeupCategory.LENSES -> cfg.lensEnabled
}

@Composable
private fun LooksPanel(
    cfg: MakeupConfig,
    tone: ToneAnalysisResult?,
    onApplyLook: (CuratedLook) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Curated Editorial Looks",
                style = MaterialTheme.typography.labelLarge,
                color = AtelierColors.ChampagneGold
            )
            if (tone != null) {
                Text(
                    text = "${tone.depth.label} · ${tone.undertone.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AtelierColors.MutedTaupe
                )
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(MakeupCatalog.curatedLooks, key = { it.id }) { look ->
                val isSelected = cfg.activeLookName == look.name
                val matchPct = SkinToneAnalyzer.scoreLookMatch(look, tone)
                val borderColor by animateColorAsState(
                    if (isSelected) AtelierColors.ChampagneGold else AtelierColors.HairlineStroke,
                    label = "lookBorder"
                )
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) AtelierColors.VelvetElevated else AtelierColors.VelvetCard)
                        .border(1.5.dp, borderColor, RoundedCornerShape(18.dp))
                        .clickable { onApplyLook(look) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("look_card_${look.id}"),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(look.accentColor)
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            )
                            Text(
                                text = look.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = AtelierColors.IvoryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (tone != null && look.id != "bare") {
                            Text(
                                text = "$matchPct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (matchPct >= 96) AtelierColors.SuccessMint else AtelierColors.ChampagneGold
                            )
                        }
                    }
                    Text(
                        text = look.subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = AtelierColors.MutedTaupe,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LipsPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.lipEnabled) "${cfg.lipShadeName} · ${cfg.lipFinish.label}" else "Lip Color Off",
            enabled = cfg.lipEnabled,
            intensity = cfg.lipIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(lipEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(lipEnabled = true, lipIntensity = v, activeLookName = "Custom") } },
            toggleTag = "lips_toggle",
            sliderTag = "lips_intensity_slider"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LipFinish.entries) { finish ->
                StudioStyleChip(
                    label = finish.label,
                    selected = cfg.lipFinish == finish,
                    onClick = {
                        onUpdateConfig(true) { it.copy(lipEnabled = true, lipFinish = finish, activeLookName = "Custom") }
                    },
                    testTag = "lip_finish_${finish.name.lowercase()}"
                )
            }
            item {
                StudioStyleChip(
                    label = if (cfg.lipLinerEnabled) "Lip Liner On" else "Lip Liner",
                    selected = cfg.lipLinerEnabled,
                    onClick = {
                        onUpdateConfig(true) { it.copy(lipLinerEnabled = !it.lipLinerEnabled, activeLookName = "Custom") }
                    },
                    testTag = "lip_liner_toggle_chip"
                )
            }
            if (cfg.lipLinerEnabled) {
                item {
                    StudioStyleChip(
                        label = "Liner Shade",
                        selected = true,
                        onClick = { onOpenColorPicker(CustomColorTarget.LIP_LINER) },
                        testTag = "lip_liner_color_btn"
                    )
                }
            }
            if (cfg.lipFinish == LipFinish.OMBRE) {
                item {
                    StudioStyleChip(
                        label = "Core Shade",
                        selected = true,
                        onClick = { onOpenColorPicker(CustomColorTarget.LIP_OMBRE) },
                        testTag = "lip_ombre_core_btn"
                    )
                }
            }
        }

        ShadeSwatchRow(
            swatches = MakeupCatalog.lipShades,
            activeColor = cfg.lipColor,
            isEnabled = cfg.lipEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) {
                    it.copy(
                        lipEnabled = true,
                        lipColor = swatch.color,
                        lipOmbreInnerColor = swatch.secondaryColor ?: swatch.color,
                        lipLinerColor = swatch.secondaryColor ?: swatch.color,
                        lipShadeName = swatch.name,
                        activeLookName = "Custom"
                    )
                }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.LIPS) },
            tagPrefix = "lip_swatch"
        )
    }
}

@Composable
private fun EyeshadowPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.shadowEnabled) "${cfg.shadowPaletteName} · ${cfg.shadowStyle.label}" else "Eyeshadow Off",
            enabled = cfg.shadowEnabled,
            intensity = cfg.shadowIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(shadowEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(shadowEnabled = true, shadowIntensity = v, activeLookName = "Custom") } },
            toggleTag = "shadow_toggle",
            sliderTag = "shadow_intensity_slider"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EyeShadowStyle.entries) { style ->
                StudioStyleChip(
                    label = style.label,
                    selected = cfg.shadowStyle == style,
                    onClick = {
                        onUpdateConfig(true) { it.copy(shadowEnabled = true, shadowStyle = style, activeLookName = "Custom") }
                    },
                    testTag = "shadow_style_${style.name.lowercase()}"
                )
            }
            item {
                StudioStyleChip(
                    label = if (cfg.shadowGlitter > 0.05f) "Sparkle On" else "Sparkle +",
                    selected = cfg.shadowGlitter > 0.05f,
                    onClick = {
                        onUpdateConfig(true) {
                            val next = if (it.shadowGlitter > 0.05f) 0f else 0.62f
                            it.copy(shadowEnabled = true, shadowGlitter = next, activeLookName = "Custom")
                        }
                    },
                    testTag = "shadow_sparkle_chip"
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                CustomWheelButton(
                    onClick = { onOpenColorPicker(CustomColorTarget.SHADOW_LID) },
                    testTag = "shadow_custom_color"
                )
            }
            itemsIndexed(MakeupCatalog.eyeShadowPalettes) { idx, palette ->
                val selected = cfg.shadowEnabled && cfg.shadowPaletteName == palette.name
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selected) AtelierColors.VelvetElevated else AtelierColors.VelvetCard)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) AtelierColors.ChampagneGold else AtelierColors.HairlineStroke,
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable {
                            onUpdateConfig(true) {
                                it.copy(
                                    shadowEnabled = true,
                                    shadowLidColor = palette.lidColor,
                                    shadowCreaseColor = palette.creaseColor,
                                    shadowShimmerColor = palette.shimmerColor,
                                    shadowPaletteName = palette.name,
                                    activeLookName = "Custom"
                                )
                            }
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("shadow_palette_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                        listOf(palette.shimmerColor, palette.lidColor, palette.creaseColor).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                    }
                    Text(
                        text = palette.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = AtelierColors.IvoryText
                    )
                }
            }
        }
    }
}

@Composable
private fun EyelinerPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.linerEnabled) "${cfg.linerStyle.label} Eyeliner" else "Eyeliner Off",
            enabled = cfg.linerEnabled,
            intensity = cfg.linerIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(linerEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(linerEnabled = true, linerIntensity = v, activeLookName = "Custom") } },
            toggleTag = "liner_toggle",
            sliderTag = "liner_intensity_slider"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EyelinerStyle.entries) { style ->
                StudioStyleChip(
                    label = style.label,
                    selected = cfg.linerStyle == style,
                    onClick = {
                        onUpdateConfig(true) { it.copy(linerEnabled = true, linerStyle = style, activeLookName = "Custom") }
                    },
                    testTag = "liner_style_${style.name.lowercase()}"
                )
            }
            items(listOf("Fine" to 0.70f, "Classic" to 1.0f, "Bold" to 1.40f)) { (weightLabel, weightVal) ->
                StudioStyleChip(
                    label = weightLabel,
                    selected = kotlin.math.abs(cfg.linerThickness - weightVal) < 0.12f,
                    onClick = {
                        onUpdateConfig(true) { it.copy(linerEnabled = true, linerThickness = weightVal, activeLookName = "Custom") }
                    },
                    testTag = "liner_weight_${weightLabel.lowercase()}"
                )
            }
        }

        ShadeSwatchRow(
            swatches = MakeupCatalog.linerShades,
            activeColor = cfg.linerColor,
            isEnabled = cfg.linerEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) { it.copy(linerEnabled = true, linerColor = swatch.color, activeLookName = "Custom") }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.LINER) },
            tagPrefix = "liner_swatch"
        )
    }
}

@Composable
private fun LashesPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.lashesEnabled) {
                MakeupCatalog.lashStyles.getOrNull(cfg.lashStyleIndex)?.name ?: "Eyelashes"
            } else "Eyelashes Off",
            enabled = cfg.lashesEnabled,
            intensity = cfg.lashIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(lashesEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(lashesEnabled = true, lashIntensity = v, activeLookName = "Custom") } },
            toggleTag = "lashes_toggle",
            sliderTag = "lashes_intensity_slider"
        )

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            MicroSliderRow(
                label = "Lower Lashes",
                value = cfg.lowerLashIntensity,
                onValueChange = { v -> onUpdateConfig(false) { it.copy(lowerLashIntensity = v, activeLookName = "Custom") } },
                tag = "lower_lashes_slider"
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(MakeupCatalog.lashStyles) { index, lash ->
                val selected = cfg.lashesEnabled && cfg.lashStyleIndex == index
                Column(
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) AtelierColors.VelvetElevated else AtelierColors.VelvetCard)
                        .border(
                            1.5.dp,
                            if (selected) AtelierColors.ChampagneGold else AtelierColors.HairlineStroke,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            onUpdateConfig(true) { it.copy(lashesEnabled = true, lashStyleIndex = index, activeLookName = "Custom") }
                        }
                        .padding(8.dp)
                        .testTag("lash_style_$index"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Image(
                        painter = painterResource(lash.thumbRes),
                        contentDescription = lash.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.88f))
                            .padding(2.dp)
                    )
                    Text(
                        text = lash.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = AtelierColors.IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowsPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.browsEnabled) {
                MakeupCatalog.browStyles.getOrNull(cfg.browStyleIndex)?.name ?: "Eyebrows"
            } else "Eyebrows Off",
            enabled = cfg.browsEnabled,
            intensity = cfg.browIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(browsEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(browsEnabled = true, browIntensity = v, activeLookName = "Custom") } },
            toggleTag = "brows_toggle",
            sliderTag = "brows_intensity_slider"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(MakeupCatalog.browStyles) { idx, brow ->
                StudioStyleChip(
                    label = brow.name,
                    selected = cfg.browsEnabled && cfg.browStyleIndex == idx,
                    onClick = {
                        onUpdateConfig(true) { it.copy(browsEnabled = true, browStyleIndex = idx, activeLookName = "Custom") }
                    },
                    testTag = "brow_style_$idx"
                )
            }
        }

        ShadeSwatchRow(
            swatches = MakeupCatalog.browShades,
            activeColor = cfg.browColor,
            isEnabled = cfg.browsEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) { it.copy(browsEnabled = true, browColor = swatch.color, activeLookName = "Custom") }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.BROWS) },
            tagPrefix = "brow_swatch"
        )
    }
}

@Composable
private fun BlushPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.blushEnabled) "${cfg.blushShadeName} · ${cfg.blushPlacement.label}" else "Blush Off",
            enabled = cfg.blushEnabled,
            intensity = cfg.blushIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(blushEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(blushEnabled = true, blushIntensity = v, activeLookName = "Custom") } },
            toggleTag = "blush_toggle",
            sliderTag = "blush_intensity_slider"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(BlushPlacement.entries) { placement ->
                StudioStyleChip(
                    label = placement.label,
                    selected = cfg.blushPlacement == placement,
                    onClick = {
                        onUpdateConfig(true) { it.copy(blushEnabled = true, blushPlacement = placement, activeLookName = "Custom") }
                    },
                    testTag = "blush_placement_${placement.name.lowercase()}"
                )
            }
        }

        ShadeSwatchRow(
            swatches = MakeupCatalog.blushShades,
            activeColor = cfg.blushColor,
            isEnabled = cfg.blushEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) {
                    it.copy(
                        blushEnabled = true,
                        blushColor = swatch.color,
                        blushShadeName = swatch.name,
                        activeLookName = "Custom"
                    )
                }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.BLUSH) },
            tagPrefix = "blush_swatch"
        )
    }
}

@Composable
private fun ContourPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.contourEnabled) "3D Cheek & Nose Sculpt" else "Contour Off",
            enabled = cfg.contourEnabled,
            intensity = cfg.contourIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(contourEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(contourEnabled = true, contourIntensity = v, activeLookName = "Custom") } },
            toggleTag = "contour_toggle",
            sliderTag = "contour_intensity_slider"
        )

        ShadeSwatchRow(
            swatches = MakeupCatalog.contourShades,
            activeColor = cfg.contourColor,
            isEnabled = cfg.contourEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) { it.copy(contourEnabled = true, contourColor = swatch.color, activeLookName = "Custom") }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.CONTOUR) },
            tagPrefix = "contour_swatch"
        )
    }
}

@Composable
private fun HighlightPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit,
    onOpenColorPicker: (CustomColorTarget) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.highlightEnabled) "Cheek, Nose & Bow Dew" else "Highlighter Off",
            enabled = cfg.highlightEnabled,
            intensity = cfg.highlightIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(highlightEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(highlightEnabled = true, highlightIntensity = v, activeLookName = "Custom") } },
            toggleTag = "highlight_toggle",
            sliderTag = "highlight_intensity_slider"
        )

        ShadeSwatchRow(
            swatches = MakeupCatalog.highlightShades,
            activeColor = cfg.highlightColor,
            isEnabled = cfg.highlightEnabled,
            onSelectSwatch = { swatch ->
                onUpdateConfig(true) { it.copy(highlightEnabled = true, highlightColor = swatch.color, activeLookName = "Custom") }
            },
            onCustomColorClick = { onOpenColorPicker(CustomColorTarget.HIGHLIGHT) },
            tagPrefix = "highlight_swatch"
        )
    }
}

@Composable
private fun LensesPanel(
    cfg: MakeupConfig,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntensityHeader(
            label = if (cfg.lensEnabled) {
                MakeupCatalog.lensOptions.getOrNull(cfg.lensIndex)?.name ?: "Contact Lenses"
            } else "Contact Lenses Off",
            enabled = cfg.lensEnabled,
            intensity = cfg.lensIntensity,
            onToggle = { enabled -> onUpdateConfig(true) { it.copy(lensEnabled = enabled, activeLookName = "Custom") } },
            onIntensityChange = { v -> onUpdateConfig(false) { it.copy(lensEnabled = true, lensIntensity = v, activeLookName = "Custom") } },
            toggleTag = "lens_toggle",
            sliderTag = "lens_intensity_slider"
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(MakeupCatalog.lensOptions) { index, lens ->
                val selected = cfg.lensEnabled && cfg.lensIndex == index
                Column(
                    modifier = Modifier
                        .width(82.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) AtelierColors.VelvetElevated else AtelierColors.VelvetCard)
                        .border(
                            1.5.dp,
                            if (selected) AtelierColors.ChampagneGold else AtelierColors.HairlineStroke,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            onUpdateConfig(true) { it.copy(lensEnabled = true, lensIndex = index, activeLookName = "Custom") }
                        }
                        .padding(8.dp)
                        .testTag("lens_option_$index"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Image(
                        painter = painterResource(lens.thumbRes),
                        contentDescription = lens.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .border(1.dp, lens.accentColor, CircleShape)
                    )
                    Text(
                        text = lens.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = AtelierColors.IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryTabPill(
    category: MakeupCategory,
    selected: Boolean,
    hasActiveEffect: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) AtelierColors.ChampagneGold else AtelierColors.VelvetCard,
        label = "tabBg"
    )
    val fg = if (selected) Color(0xFF1F130D) else AtelierColors.IvoryText
    val icon: ImageVector = when (category) {
        MakeupCategory.LOOKS -> Icons.Rounded.AutoAwesome
        MakeupCategory.TONE -> Icons.Rounded.WbSunny
        MakeupCategory.LIPS -> Icons.Rounded.Spa
        MakeupCategory.EYESHADOW -> Icons.Rounded.Palette
        MakeupCategory.EYELINER -> Icons.Rounded.Create
        MakeupCategory.LASHES -> Icons.Rounded.Visibility
        MakeupCategory.BROWS -> Icons.Rounded.Brush
        MakeupCategory.BLUSH -> Icons.Rounded.Flare
        MakeupCategory.SCULPT -> Icons.Rounded.Contrast
        MakeupCategory.HIGHLIGHT -> Icons.Rounded.AutoAwesome
        MakeupCategory.SKIN -> Icons.Rounded.FaceRetouchingNatural
        MakeupCategory.RESHAPE -> Icons.Rounded.Tune
        MakeupCategory.LENSES -> Icons.Rounded.RemoveRedEye
    }

    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) AtelierColors.ChampagneGold else AtelierColors.HairlineStroke,
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag("tab_${category.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category.label,
            tint = fg,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = category.label,
            style = MaterialTheme.typography.labelLarge,
            color = fg
        )
        if (hasActiveEffect && !selected && category != MakeupCategory.LOOKS) {
            Spacer(modifier = Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AtelierColors.RoseBlush)
            )
        }
    }
}
