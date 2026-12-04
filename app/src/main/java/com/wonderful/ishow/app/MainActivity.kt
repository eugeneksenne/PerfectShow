package com.wonderful.ishow.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wonderful.ishow.studio.CustomColorTarget
import com.wonderful.ishow.studio.StudioEvent
import com.wonderful.ishow.studio.StudioMode
import com.wonderful.ishow.studio.StudioUiState
import com.wonderful.ishow.studio.StudioViewModel
import com.wonderful.ishow.ui.components.CustomColorPickerSheet
import com.wonderful.ishow.ui.components.LookRecipeSheet
import com.wonderful.ishow.ui.components.MakeupControlDock
import com.wonderful.ishow.ui.screens.ArMirrorScreen
import com.wonderful.ishow.ui.screens.PhotoStudioScreen
import com.wonderful.ishow.ui.theme.AtelierColors
import com.wonderful.ishow.ui.theme.PerfectShowTheme
import com.yalantis.ucrop.UCrop

class MainActivity : ComponentActivity() {

    private val viewModel: StudioViewModel by viewModels()
    private var hasCameraPermissionState by mutableStateOf(false)

    private val pickMediaLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadPickedPhoto(uri, switchToStudio = true)
        }
    }

    private val cropLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            UCrop.getOutput(result.data!!)?.let { croppedUri ->
                viewModel.loadPickedPhoto(croppedUri, switchToStudio = true)
            }
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermissionState = granted
        if (granted) {
            viewModel.setMode(StudioMode.AR_MIRROR)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        hasCameraPermissionState = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCameraPermissionState) {
            viewModel.setMode(StudioMode.AR_MIRROR)
        }

        setContent {
            PerfectShowTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                var arBitmapProvider by remember { mutableStateOf<(() -> Bitmap?)?>(null) }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is StudioEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                            is StudioEvent.LaunchShare -> {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/jpeg"
                                    putExtra(Intent.EXTRA_STREAM, event.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(Intent.createChooser(intent, "Share PerfectShow Look"))
                            }
                        }
                    }
                }

                PerfectShowApp(
                    state = state,
                    hasCameraPermission = hasCameraPermissionState,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onRequestCameraPermission = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onPickPhoto = {
                        pickMediaLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onCropPhoto = { launchCropper() },
                    onSaveLook = {
                        viewModel.saveLookToGallery(arBitmapProvider?.invoke())
                    },
                    onShareLook = {
                        viewModel.shareCurrentLook(arBitmapProvider?.invoke())
                    },
                    onAnalyzeLiveTone = {
                        viewModel.analyzeLiveTone(arBitmapProvider?.invoke())
                    },
                    onPreviewViewReady = { provider ->
                        arBitmapProvider = provider
                    }
                )
            }
        }
    }

    private fun launchCropper() {
        val uris = viewModel.prepareCropUris() ?: return
        val options = UCrop.Options().apply {
            setCompressionFormat(Bitmap.CompressFormat.PNG)
            setToolbarColor(AtelierColors.VelvetSurface.toArgb())
            setToolbarWidgetColor(AtelierColors.IvoryText.toArgb())
            setActiveControlsWidgetColor(AtelierColors.ChampagneGold.toArgb())
            setRootViewBackgroundColor(AtelierColors.Obsidian.toArgb())
            setFreeStyleCropEnabled(true)
            setToolbarTitle("Refine Portrait")
        }
        val intent = UCrop.of(uris.first, uris.second)
            .withOptions(options)
            .getIntent(this)
        cropLauncher.launch(intent)
    }
}

@Composable
private fun PerfectShowApp(
    state: StudioUiState,
    hasCameraPermission: Boolean,
    viewModel: StudioViewModel,
    snackbarHostState: SnackbarHostState,
    onRequestCameraPermission: () -> Unit,
    onPickPhoto: () -> Unit,
    onCropPhoto: () -> Unit,
    onSaveLook: () -> Unit,
    onShareLook: () -> Unit,
    onAnalyzeLiveTone: () -> Unit,
    onPreviewViewReady: ((() -> Bitmap?)?) -> Unit
) {
    Scaffold(
        containerColor = AtelierColors.Obsidian,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

            if (isWide) {
                // Canonical Tablet / Foldable Side-by-Side Layout
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                    ) {
                        StudioViewport(
                            state = state,
                            hasCameraPermission = hasCameraPermission,
                            viewModel = viewModel,
                            onRequestCameraPermission = onRequestCameraPermission,
                            onPickPhoto = onPickPhoto,
                            onCropPhoto = onCropPhoto,
                            onPreviewViewReady = onPreviewViewReady
                        )
                        TopAtelierBar(
                            state = state,
                            hasCameraPermission = hasCameraPermission,
                            onSelectMode = { mode ->
                                if (mode == StudioMode.AR_MIRROR && !hasCameraPermission) {
                                    onRequestCameraPermission()
                                }
                                viewModel.setMode(mode)
                            },
                            onToggleSplit = viewModel::toggleSplitCompare,
                            onToggleMesh = viewModel::toggleMeshOverlay,
                            onSave = onSaveLook,
                            onShare = onShareLook,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                        if (state.mode == StudioMode.PHOTO_STUDIO) {
                            StudioLookRecipePill(
                                state = state,
                                onClick = viewModel::openRecipeSheet,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, start = 16.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .width(390.dp)
                            .fillMaxHeight()
                            .background(AtelierColors.VelvetSurface)
                            .statusBarsPadding()
                    ) {
                        StageQuickUndoBar(
                            state = state,
                            onUndo = viewModel::undo,
                            onReset = viewModel::resetAll,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                        MakeupControlDock(
                            state = state,
                            onSelectCategory = viewModel::selectCategory,
                            onApplyLook = viewModel::applyLook,
                            onUpdateConfig = viewModel::updateConfig,
                            onOpenColorPicker = viewModel::openColorPicker,
                            onAnalyzeLiveTone = onAnalyzeLiveTone,
                            onApplyMatchedComplexion = viewModel::applyMatchedComplexion,
                            onSwitchToStudio = { viewModel.setMode(StudioMode.PHOTO_STUDIO) },
                            modifier = Modifier.weight(1f),
                            applyNavPadding = true
                        )
                    }
                }
            } else {
                // Compact Vertical Mobile Layout
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        StudioViewport(
                            state = state,
                            hasCameraPermission = hasCameraPermission,
                            viewModel = viewModel,
                            onRequestCameraPermission = onRequestCameraPermission,
                            onPickPhoto = onPickPhoto,
                            onCropPhoto = onCropPhoto,
                            onPreviewViewReady = onPreviewViewReady
                        )

                        TopAtelierBar(
                            state = state,
                            hasCameraPermission = hasCameraPermission,
                            onSelectMode = { mode ->
                                if (mode == StudioMode.AR_MIRROR && !hasCameraPermission) {
                                    onRequestCameraPermission()
                                }
                                viewModel.setMode(mode)
                            },
                            onToggleSplit = viewModel::toggleSplitCompare,
                            onToggleMesh = viewModel::toggleMeshOverlay,
                            onSave = onSaveLook,
                            onShare = onShareLook,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        if (state.mode == StudioMode.PHOTO_STUDIO) {
                            StudioLookRecipePill(
                                state = state,
                                onClick = viewModel::openRecipeSheet,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp, start = 14.dp)
                            )
                        }

                        // Floating Undo & Reset pills on top-right when edits exist
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 64.dp, end = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            AnimatedVisibility(
                                visible = state.canUndo,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                FloatingMiniAction(
                                    icon = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = "Undo last change",
                                    onClick = viewModel::undo,
                                    testTag = "undo_btn"
                                )
                            }
                            AnimatedVisibility(
                                visible = state.config.hasAnyMakeup(),
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                FloatingMiniAction(
                                    icon = Icons.Rounded.Refresh,
                                    contentDescription = "Reset makeup",
                                    onClick = viewModel::resetAll,
                                    testTag = "reset_btn"
                                )
                            }
                        }
                    }

                    MakeupControlDock(
                        state = state,
                        onSelectCategory = viewModel::selectCategory,
                        onApplyLook = viewModel::applyLook,
                        onUpdateConfig = viewModel::updateConfig,
                        onOpenColorPicker = viewModel::openColorPicker,
                        onAnalyzeLiveTone = onAnalyzeLiveTone,
                        onApplyMatchedComplexion = viewModel::applyMatchedComplexion,
                        onSwitchToStudio = { viewModel.setMode(StudioMode.PHOTO_STUDIO) }
                    )
                }
            }

            if (state.isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AtelierColors.ChampagneGold)
                }
            }
        }
    }

    // Custom HSV Color Picker Sheet
    if (state.colorPickerTarget != CustomColorTarget.NONE) {
        val initial = when (state.colorPickerTarget) {
            CustomColorTarget.FOUNDATION -> state.config.foundationColor
            CustomColorTarget.LIPS -> state.config.lipColor
            CustomColorTarget.LIP_OMBRE -> state.config.lipOmbreInnerColor
            CustomColorTarget.LIP_LINER -> state.config.lipLinerColor
            CustomColorTarget.SHADOW_LID -> state.config.shadowLidColor
            CustomColorTarget.SHADOW_CREASE -> state.config.shadowCreaseColor
            CustomColorTarget.SHADOW_SHIMMER -> state.config.shadowShimmerColor
            CustomColorTarget.LINER -> state.config.linerColor
            CustomColorTarget.BROWS -> state.config.browColor
            CustomColorTarget.BLUSH -> state.config.blushColor
            CustomColorTarget.CONTOUR -> state.config.contourColor
            CustomColorTarget.HIGHLIGHT -> state.config.highlightColor
            CustomColorTarget.NONE -> AtelierColors.RoseBlush
        }
        CustomColorPickerSheet(
            title = state.colorPickerTarget.title,
            initialColor = initial,
            onDismiss = viewModel::closeColorPicker,
            onApplyColor = viewModel::applyCustomColor
        )
    }

    if (state.showRecipeSheet) {
        LookRecipeSheet(
            state = state,
            onDismiss = viewModel::closeRecipeSheet,
            onAnalyzeLiveTone = onAnalyzeLiveTone,
            onApplyMatchedComplexion = viewModel::applyMatchedComplexion,
            onPinLookA = viewModel::pinCurrentAsLookA,
            onClearLookA = viewModel::clearLookAComparison,
            onUpdateConfig = viewModel::updateConfig
        )
    }
}

@Composable
private fun StudioLookRecipePill(
    state: StudioUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tone = state.toneAnalysis
    val label = if (tone != null) {
        "${state.config.activeLookName} · ${tone.undertone.label}"
    } else {
        "${state.config.activeLookName} · Look Bag"
    }
    Row(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag("studio_recipe_pill"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.56f))
                .border(1.dp, AtelierColors.ChampagneGold.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Open look recipe and undertone diagnostics",
                tint = AtelierColors.ChampagneGold,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = AtelierColors.IvoryText
            )
        }
    }
}

@Composable
private fun StudioViewport(
    state: StudioUiState,
    hasCameraPermission: Boolean,
    viewModel: StudioViewModel,
    onRequestCameraPermission: () -> Unit,
    onPickPhoto: () -> Unit,
    onCropPhoto: () -> Unit,
    onPreviewViewReady: ((() -> Bitmap?)?) -> Unit
) {
    when (state.mode) {
        StudioMode.AR_MIRROR -> {
            ArMirrorScreen(
                state = state,
                hasCameraPermission = hasCameraPermission,
                renderer = viewModel.renderer,
                liveMeshDetector = viewModel.liveMeshDetector,
                convertLiveMesh = viewModel::convertLiveMesh,
                onLiveAnalysisUpdate = viewModel::updateLiveAnalysis,
                onRequestCameraPermission = onRequestCameraPermission,
                onSwitchToStudio = { viewModel.setMode(StudioMode.PHOTO_STUDIO) },
                onToggleCamera = viewModel::toggleCameraLens,
                onSplitChange = viewModel::setSplitPosition,
                onHoldCompareChange = viewModel::setHoldCompareOriginal,
                onCaptureToStudio = viewModel::onArSnapshotCaptured,
                onOpenRecipe = viewModel::openRecipeSheet,
                onPreviewViewReady = onPreviewViewReady
            )
        }
        StudioMode.PHOTO_STUDIO -> {
            onPreviewViewReady(null)
            PhotoStudioScreen(
                state = state,
                onSelectModel = viewModel::selectStudioModel,
                onPickPhoto = onPickPhoto,
                onCropPhoto = onCropPhoto,
                onSplitChange = viewModel::setSplitPosition,
                onHoldCompareChange = viewModel::setHoldCompareOriginal
            )
        }
    }
}

@Composable
private fun TopAtelierBar(
    state: StudioUiState,
    hasCameraPermission: Boolean,
    onSelectMode: (StudioMode) -> Unit,
    onToggleSplit: () -> Unit,
    onToggleMesh: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Segmented AR / Studio Switcher
        Row(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.56f))
                .border(1.dp, AtelierColors.HairlineStroke, RoundedCornerShape(50))
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeChip(
                label = "AR",
                icon = Icons.Rounded.CameraAlt,
                selected = state.mode == StudioMode.AR_MIRROR,
                onClick = { onSelectMode(StudioMode.AR_MIRROR) },
                testTag = "mode_ar_btn"
            )
            ModeChip(
                label = "Studio",
                icon = Icons.Rounded.PhotoLibrary,
                selected = state.mode == StudioMode.PHOTO_STUDIO,
                onClick = { onSelectMode(StudioMode.PHOTO_STUDIO) },
                testTag = "mode_studio_btn"
            )
        }

        // Action icons: Split, 468-Mesh, Save, Share
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TopBarIconButton(
                icon = Icons.Rounded.Compare,
                contentDescription = "Toggle before and after split comparison",
                active = state.splitEnabled,
                onClick = onToggleSplit,
                testTag = "top_split_btn"
            )
            TopBarIconButton(
                icon = Icons.Rounded.GridOn,
                contentDescription = "Toggle 468-point face mesh overlay",
                active = state.showMeshOverlay,
                onClick = onToggleMesh,
                testTag = "top_mesh_btn"
            )
            TopBarIconButton(
                icon = Icons.Rounded.Download,
                contentDescription = "Save portrait to gallery",
                active = false,
                onClick = onSave,
                testTag = "top_save_btn"
            )
            TopBarIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = "Share look",
                active = false,
                onClick = onShare,
                testTag = "top_share_btn"
            )
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) AtelierColors.ChampagneGold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFF1F130D) else AtelierColors.IvoryText,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = if (selected) Color(0xFF1F130D) else AtelierColors.IvoryText
        )
    }
}

@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (active) AtelierColors.ChampagneGold
                    else Color.Black.copy(alpha = 0.50f)
                )
                .border(
                    width = 1.dp,
                    color = if (active) AtelierColors.ChampagneGold else Color.White.copy(alpha = 0.14f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color(0xFF1F130D) else AtelierColors.IvoryText,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun FloatingMiniAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, AtelierColors.HairlineStroke, CircleShape)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = AtelierColors.IvoryText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun StageQuickUndoBar(
    state: StudioUiState,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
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
                text = state.config.activeLookName,
                style = MaterialTheme.typography.headlineMedium,
                color = AtelierColors.IvoryText
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.canUndo) {
                FloatingMiniAction(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    onClick = onUndo,
                    testTag = "tablet_undo_btn"
                )
            }
            if (state.config.hasAnyMakeup()) {
                FloatingMiniAction(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reset",
                    onClick = onReset,
                    testTag = "tablet_reset_btn"
                )
            }
        }
    }
}
