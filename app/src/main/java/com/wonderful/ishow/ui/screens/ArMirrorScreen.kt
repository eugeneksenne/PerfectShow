package com.wonderful.ishow.ui.screens

import android.graphics.Bitmap
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wonderful.ishow.studio.FaceAnalysis
import com.wonderful.ishow.studio.MakeupRenderer
import com.wonderful.ishow.studio.StudioUiState
import com.wonderful.ishow.ui.components.SplitCompareOverlay
import com.wonderful.ishow.ui.theme.AtelierColors
import java.util.concurrent.Executors

@Composable
fun ArMirrorScreen(
    state: StudioUiState,
    hasCameraPermission: Boolean,
    renderer: MakeupRenderer,
    liveMeshDetector: com.google.mlkit.vision.facemesh.FaceMeshDetector,
    convertLiveMesh: (com.google.mlkit.vision.facemesh.FaceMesh) -> FaceAnalysis?,
    onLiveAnalysisUpdate: (FaceAnalysis?) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onSwitchToStudio: () -> Unit,
    onToggleCamera: () -> Unit,
    onSplitChange: (Float) -> Unit,
    onHoldCompareChange: (Boolean) -> Unit,
    onCaptureToStudio: (Bitmap) -> Unit,
    onOpenRecipe: () -> Unit,
    onPreviewViewReady: ((() -> Bitmap?)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraError by remember { mutableStateOf<String?>(null) }

    if (!hasCameraPermission) {
        onPreviewViewReady(null)
        PermissionPromptStage(
            onRequestPermission = onRequestCameraPermission,
            onSwitchToStudio = onSwitchToStudio,
            modifier = modifier
        )
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS or CameraController.IMAGE_CAPTURE)
            cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        }
    }

    LaunchedEffect(state.isFrontCamera) {
        cameraController.cameraSelector = if (state.isFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    DisposableEffect(lifecycleOwner, previewView, cameraController) {
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val analyzer = MlKitAnalyzer(
            listOf(liveMeshDetector),
            ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
            mainExecutor
        ) { result ->
            val meshes = result.getValue(liveMeshDetector)
            val primary = meshes?.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
            val analysis = primary?.let { convertLiveMesh(it) }
            onLiveAnalysisUpdate(analysis)
        }

        try {
            cameraController.setImageAnalysisAnalyzer(analysisExecutor, analyzer)
            cameraController.bindToLifecycle(lifecycleOwner)
            previewView.controller = cameraController
            onPreviewViewReady { previewView.bitmap }
        } catch (e: Exception) {
            cameraError = e.localizedMessage ?: "Camera unavailable"
        }

        onDispose {
            onPreviewViewReady(null)
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
            analysisExecutor.shutdown()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AtelierColors.Obsidian)
            .clipToBounds()
    ) {
        if (cameraError != null) {
            CameraUnavailableFallback(
                message = cameraError ?: "Camera unavailable",
                onSwitchToStudio = onSwitchToStudio
            )
        } else {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Real-time 468-point makeup overlay canvas (supports Look A vs Look B live AR split!)
            if (!state.holdCompareOriginal) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val splitX = if (state.splitEnabled) size.width * state.splitPosition else 0f
                    val compCfg = state.comparisonLookConfig
                    if (state.splitEnabled && compCfg != null) {
                        clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                            drawIntoCanvas { canvas ->
                                renderer.drawLiveOverlay(
                                    canvas = canvas.nativeCanvas,
                                    analysis = state.liveAnalysis,
                                    config = compCfg,
                                    showMeshOverlay = state.showMeshOverlay
                                )
                            }
                        }
                    }
                    clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                        drawIntoCanvas { canvas ->
                            renderer.drawLiveOverlay(
                                canvas = canvas.nativeCanvas,
                                analysis = state.liveAnalysis,
                                config = state.config,
                                showMeshOverlay = state.showMeshOverlay
                            )
                        }
                    }
                }
            }

            // Before / After or Look A / Look B split divider when enabled
            if (state.splitEnabled) {
                SplitCompareOverlay(
                    splitFraction = state.splitPosition,
                    onSplitChange = onSplitChange,
                    leftLabel = if (state.comparisonLookConfig != null) "LOOK A" else "BEFORE",
                    rightLabel = if (state.comparisonLookConfig != null) "LOOK B" else "AFTER"
                )
            }

            // Live Tracking & Look Recipe Pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 58.dp, start = 16.dp)
                    .height(48.dp)
                    .clickable(onClick = onOpenRecipe)
                    .testTag("ar_recipe_pill"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.54f))
                        .border(1.dp, AtelierColors.HairlineStroke, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.liveAnalysis != null) AtelierColors.SuccessMint
                                else AtelierColors.ChampagneGold
                            )
                    )
                    Text(
                        text = if (state.liveAnalysis != null) "468-Pt AR · Look Bag" else "Center face · Look Bag",
                        style = MaterialTheme.typography.labelMedium,
                        color = AtelierColors.IvoryText
                    )
                }
            }

            // Bottom Mirror Quick Actions (Flip Camera, Shutter Snap, Hold-to-Compare)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp, start = 20.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                IconButton(
                    onClick = onToggleCamera,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .testTag("ar_flip_camera_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Flip camera",
                        tint = AtelierColors.IvoryText
                    )
                }

                // Capture snapshot directly into Photo Studio
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(2.5.dp, AtelierColors.ChampagneGold, CircleShape)
                        .clickable {
                            previewView.bitmap?.let { snap ->
                                onCaptureToStudio(snap)
                            }
                        }
                        .padding(6.dp)
                        .testTag("ar_capture_btn")
                        .semantics { contentDescription = "Capture look into Studio" },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(AtelierColors.IvoryText)
                    )
                }

                // Hold to preview bare skin
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.holdCompareOriginal) AtelierColors.ChampagneGold
                            else Color.Black.copy(alpha = 0.52f)
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onHoldCompareChange(true)
                                    tryAwaitRelease()
                                    onHoldCompareChange(false)
                                }
                            )
                        }
                        .testTag("ar_hold_compare_btn")
                        .semantics { contentDescription = "Hold to compare bare skin" },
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
private fun PermissionPromptStage(
    onRequestPermission: () -> Unit,
    onSwitchToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AtelierColors.VelvetCard,
                        AtelierColors.Obsidian
                    )
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(AtelierColors.VelvetElevated)
                    .border(1.5.dp, AtelierColors.ChampagneGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Camera icon",
                    tint = AtelierColors.ChampagneGold,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "Live 468-Point AR Mirror",
                style = MaterialTheme.typography.headlineMedium,
                color = AtelierColors.IvoryText,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Grant camera access to try lipstick finishes, winged liner, lashes, blush draping, and sculpting in real time.",
                style = MaterialTheme.typography.bodyMedium,
                color = AtelierColors.MutedTaupe,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("enable_camera_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AtelierColors.ChampagneGold,
                    contentColor = Color(0xFF1F130D)
                )
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Enable Live Mirror")
            }
            OutlinedButton(
                onClick = onSwitchToStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("fallback_studio_btn")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Use Studio Models & Photos")
            }
        }
    }
}

@Composable
private fun CameraUnavailableFallback(
    message: String,
    onSwitchToStudio: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Camera Unavailable",
            style = MaterialTheme.typography.headlineMedium,
            color = AtelierColors.IvoryText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = AtelierColors.MutedTaupe,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onSwitchToStudio,
            modifier = Modifier
                .height(48.dp)
                .testTag("camera_error_studio_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AtelierColors.ChampagneGold,
                contentColor = Color(0xFF1F130D)
            )
        ) {
            Text("Switch to Photo Studio")
        }
    }
}
