package com.wonderful.ishow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.wonderful.ishow.studio.MakeupCatalog
import com.wonderful.ishow.studio.MakeupConfig
import com.wonderful.ishow.studio.SculptConfig
import com.wonderful.ishow.studio.StudioLighting
import com.wonderful.ishow.studio.StudioMode
import com.wonderful.ishow.studio.StudioUiState
import com.wonderful.ishow.ui.theme.AtelierColors
import kotlin.math.roundToInt

private data class RecipeEntry(
    val title: String,
    val detail: String,
    val swatch: Color?,
    val onRemove: (MakeupConfig) -> MakeupConfig
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookRecipeSheet(
    state: StudioUiState,
    onDismiss: () -> Unit,
    onAnalyzeLiveTone: () -> Unit,
    onApplyMatchedComplexion: () -> Unit,
    onPinLookA: () -> Unit,
    onClearLookA: () -> Unit,
    onUpdateConfig: (Boolean, (MakeupConfig) -> MakeupConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cfg = state.config
    val tone = state.toneAnalysis

    val entries = buildList {
        if (cfg.foundationEnabled) {
            add(RecipeEntry("Complexion Foundation", "${(cfg.foundationIntensity * 100).roundToInt()}% coverage · ${hexOf(cfg.foundationColor)}", cfg.foundationColor) {
                it.copy(foundationEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.concealerIntensity > 0.01f) {
            add(RecipeEntry("Under-Eye Brightener", "${(cfg.concealerIntensity * 100).roundToInt()}% lift", cfg.concealerColor) {
                it.copy(concealerIntensity = 0f, activeLookName = "Custom")
            })
        }
        if (cfg.lipEnabled) {
            add(RecipeEntry("Lip Color", "${cfg.lipShadeName} · ${cfg.lipFinish.label} · ${(cfg.lipIntensity * 100).roundToInt()}%", cfg.lipColor) {
                it.copy(lipEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.lipLinerEnabled) {
            add(RecipeEntry("Lip Contour Liner", "${(cfg.lipLinerIntensity * 100).roundToInt()}% · ${hexOf(cfg.lipLinerColor)}", cfg.lipLinerColor) {
                it.copy(lipLinerEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.shadowEnabled) {
            val sparkleNote = if (cfg.shadowGlitter > 0.01f) " + ${(cfg.shadowGlitter * 100).roundToInt()}% sparkle" else ""
            add(RecipeEntry("Eyeshadow", "${cfg.shadowPaletteName} · ${cfg.shadowStyle.label}$sparkleNote", cfg.shadowLidColor) {
                it.copy(shadowEnabled = false, shadowGlitter = 0f, activeLookName = "Custom")
            })
        }
        if (cfg.linerEnabled) {
            add(RecipeEntry("Eyeliner", "${cfg.linerStyle.label} · ${(cfg.linerIntensity * 100).roundToInt()}%", cfg.linerColor) {
                it.copy(linerEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.lashesEnabled || cfg.lowerLashIntensity > 0.01f) {
            val lashName = MakeupCatalog.lashStyles.getOrNull(cfg.lashStyleIndex)?.name ?: "Custom"
            add(RecipeEntry("Eyelashes", "$lashName · ${(cfg.lashIntensity * 100).roundToInt()}%", Color(0xFF1A1417)) {
                it.copy(lashesEnabled = false, lowerLashIntensity = 0f, activeLookName = "Custom")
            })
        }
        if (cfg.browsEnabled) {
            val browName = MakeupCatalog.browStyles.getOrNull(cfg.browStyleIndex)?.name ?: "Custom"
            add(RecipeEntry("Eyebrows", "$browName · ${(cfg.browIntensity * 100).roundToInt()}%", cfg.browColor) {
                it.copy(browsEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.blushEnabled) {
            add(RecipeEntry("Blush", "${cfg.blushShadeName} · ${cfg.blushPlacement.label}", cfg.blushColor) {
                it.copy(blushEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.contourEnabled) {
            add(RecipeEntry("3D Contour", "${(cfg.contourIntensity * 100).roundToInt()}% sculpt", cfg.contourColor) {
                it.copy(contourEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.highlightEnabled) {
            add(RecipeEntry("Highlighter", "${(cfg.highlightIntensity * 100).roundToInt()}% glow", cfg.highlightColor) {
                it.copy(highlightEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.lensEnabled) {
            val lens = MakeupCatalog.lensOptions.getOrNull(cfg.lensIndex)
            add(RecipeEntry("Contact Lenses", "${lens?.name ?: "Custom"} · ${(cfg.lensIntensity * 100).roundToInt()}%", lens?.accentColor) {
                it.copy(lensEnabled = false, activeLookName = "Custom")
            })
        }
        if (cfg.skinSmooth > 0.01f || cfg.skinBrighten > 0.01f || cfg.teethWhiten > 0.01f || cfg.frecklesIntensity > 0.01f) {
            add(RecipeEntry("Skin & Artistry", "Smooth ${(cfg.skinSmooth * 100).roundToInt()}% · Bright ${(cfg.skinBrighten * 100).roundToInt()}% · Freckles ${(cfg.frecklesIntensity * 100).roundToInt()}%", AtelierColors.ChampagneGold) {
                it.copy(skinSmooth = 0f, skinBrighten = 0f, teethWhiten = 0f, frecklesIntensity = 0f, activeLookName = "Custom")
            })
        }
        if (cfg.sculpt.isActive()) {
            add(RecipeEntry("3D Mesh Reshape", "Active studio geometry sculpt", AtelierColors.RoseBlush) {
                it.copy(sculpt = SculptConfig(), activeLookName = "Custom")
            })
        }
        if (cfg.studioLighting != StudioLighting.NATURAL) {
            add(RecipeEntry("Studio Lighting", cfg.studioLighting.label, cfg.studioLighting.tintColor) {
                it.copy(studioLighting = StudioLighting.NATURAL, activeLookName = "Custom")
            })
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AtelierColors.VelvetSurface,
        contentColor = AtelierColors.IvoryText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = cfg.activeLookName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = AtelierColors.IvoryText
                    )
                    Text(
                        text = "${entries.size} active artistry layers",
                        style = MaterialTheme.typography.labelMedium,
                        color = AtelierColors.ChampagneGold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("recipe_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close look recipe")
                }
            }

            // Skin Tone Colorimetry Diagnostic Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(AtelierColors.VelvetCard)
                    .border(1.dp, AtelierColors.HairlineStroke, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AtelierColors.ChampagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (tone != null) "${tone.depth.label} · ${tone.undertone.label}" else "Skin Colorimetry",
                            style = MaterialTheme.typography.titleMedium,
                            color = AtelierColors.IvoryText
                        )
                    }
                    if (tone != null) {
                        Text(
                            text = "${tone.matchScorePercent}% Match",
                            style = MaterialTheme.typography.labelLarge,
                            color = AtelierColors.SuccessMint
                        )
                    }
                }

                if (tone != null) {
                    Text(
                        text = "${tone.contrastLabel} (ITA ${tone.itaAngle.roundToInt()}°) · ${tone.undertone.summary}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AtelierColors.MutedTaupe
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ToneChipDot("Foundation", tone.matchedFoundationColor)
                        ToneChipDot("Concealer", tone.matchedConcealerColor)
                    }
                    Button(
                        onClick = onApplyMatchedComplexion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("recipe_apply_matched_tone_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtelierColors.ChampagneGold,
                            contentColor = Color(0xFF1F130D)
                        )
                    ) {
                        Text("Apply Matched Foundation & Concealer")
                    }
                } else {
                    Text(
                        text = if (state.mode == StudioMode.AR_MIRROR) {
                            "Center your face in the live mirror and scan to match your true CIE Lab undertone."
                        } else {
                            "Select a portrait with a visible face to compute CIE Lab depth and undertone."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = AtelierColors.MutedTaupe
                    )
                    if (state.mode == StudioMode.AR_MIRROR) {
                        Button(
                            onClick = onAnalyzeLiveTone,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("recipe_scan_live_tone_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AtelierColors.ChampagneGold,
                                contentColor = Color(0xFF1F130D)
                            )
                        ) {
                            Text("Scan My Undertone Now")
                        }
                    }
                }
            }

            // Head-to-Head Look A vs Look B Comparison Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AtelierColors.VelvetCard)
                    .border(1.dp, AtelierColors.HairlineStroke, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.comparisonLookConfig != null) {
                            "Comparing: ${state.comparisonLookConfig.activeLookName} vs Current"
                        } else {
                            "Head-to-Head Look Compare"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = AtelierColors.IvoryText
                    )
                    Text(
                        text = if (state.comparisonLookConfig != null) {
                            "Switch to any other look to compare side-by-side"
                        } else {
                            "Pin this look as Look A, then preview another look"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = AtelierColors.MutedTaupe
                    )
                }
                Spacer(modifier = Modifier.size(10.dp))
                if (state.comparisonLookConfig != null) {
                    OutlinedButton(
                        onClick = {
                            onClearLookA()
                            onDismiss()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("recipe_clear_look_a_btn")
                    ) {
                        Text("Clear A")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onPinLookA()
                            onDismiss()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("recipe_pin_look_a_btn")
                    ) {
                        Icon(Icons.Rounded.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Pin as A")
                    }
                }
            }

            // Active Vanity Layers
            Text(
                text = "In This Look",
                style = MaterialTheme.typography.titleMedium,
                color = AtelierColors.ChampagneGold
            )

            if (entries.isEmpty()) {
                Text(
                    text = "Bare skin — pick a look or customize any layer from the dock below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AtelierColors.MutedTaupe
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    entries.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AtelierColors.VelvetCard)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(entry.swatch ?: AtelierColors.VelvetElevated)
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AtelierColors.IvoryText
                                )
                                Text(
                                    text = entry.detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AtelierColors.MutedTaupe
                                )
                            }
                            IconButton(
                                onClick = { onUpdateConfig(true, entry.onRemove) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("recipe_remove_layer_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove ${entry.title}",
                                    tint = AtelierColors.MutedTaupe,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ToneChipDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(AtelierColors.VelvetSurface)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AtelierColors.IvoryText
        )
    }
}

private fun hexOf(color: Color): String = String.format("#%06X", 0xFFFFFF and color.toArgb())
