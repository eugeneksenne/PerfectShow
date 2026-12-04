package com.wonderful.ishow.studio

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

enum class StudioMode {
    AR_MIRROR,
    PHOTO_STUDIO
}

enum class CustomColorTarget(val title: String) {
    NONE(""),
    FOUNDATION("Custom Foundation"),
    LIPS("Custom Lip Shade"),
    LIP_OMBRE("Custom Ombré Core"),
    LIP_LINER("Custom Lip Liner"),
    SHADOW_LID("Custom Lid Pigment"),
    SHADOW_CREASE("Custom Crease Depth"),
    SHADOW_SHIMMER("Custom Shimmer Pop"),
    LINER("Custom Liner Ink"),
    BROWS("Custom Brow Tint"),
    BLUSH("Custom Blush Flush"),
    CONTOUR("Custom Contour Shade"),
    HIGHLIGHT("Custom Glow Tint")
}

data class StudioUiState(
    val mode: StudioMode = StudioMode.PHOTO_STUDIO,
    val isFrontCamera: Boolean = true,
    val selectedModelId: String? = "aria",
    val originalBitmap: Bitmap? = null,
    val renderedBitmap: Bitmap? = null,
    val comparisonBitmap: Bitmap? = null,
    val comparisonLookConfig: MakeupConfig? = null,
    val photoAnalysis: FaceAnalysis? = null,
    val liveAnalysis: FaceAnalysis? = null,
    val toneAnalysis: ToneAnalysisResult? = null,
    val isDetectingFace: Boolean = false,
    val faceNotFoundWarning: Boolean = false,
    val config: MakeupConfig = MakeupCatalog.curatedLooks[1].config, // Quiet Luxury default
    val activeCategory: MakeupCategory = MakeupCategory.LOOKS,
    val splitEnabled: Boolean = false,
    val splitPosition: Float = 0.5f,
    val holdCompareOriginal: Boolean = false,
    val showMeshOverlay: Boolean = false,
    val showRecipeSheet: Boolean = false,
    val colorPickerTarget: CustomColorTarget = CustomColorTarget.NONE,
    val canUndo: Boolean = false,
    val isSaving: Boolean = false
)

sealed interface StudioEvent {
    data class ShowMessage(val message: String) : StudioEvent
    data class LaunchShare(val uri: Uri) : StudioEvent
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val faceEngine = FaceMeshEngine()
    val renderer = MakeupRenderer(application)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StudioEvent>()
    val events: SharedFlow<StudioEvent> = _events.asSharedFlow()

    private val undoStack = ArrayDeque<MakeupConfig>()
    private var renderJob: Job? = null
    private var detectJob: Job? = null
    private var smoothedLive: FaceAnalysis? = null

    init {
        selectStudioModel(MakeupCatalog.studioModels.first())
    }

    fun setMode(mode: StudioMode) {
        if (mode == StudioMode.PHOTO_STUDIO && _uiState.value.originalBitmap == null) {
            selectStudioModel(MakeupCatalog.studioModels.first())
        }
        _uiState.update { it.copy(mode = mode) }
    }

    fun toggleCameraLens() {
        smoothedLive = null
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera, liveAnalysis = null) }
    }

    val liveMeshDetector get() = faceEngine.meshDetector

    fun convertLiveMesh(mesh: com.google.mlkit.vision.facemesh.FaceMesh): FaceAnalysis? =
        faceEngine.fromFaceMesh(mesh)

    fun updateLiveAnalysis(raw: FaceAnalysis?) {
        val next = if (raw == null) {
            null
        } else {
            val s = FaceMeshEngine.smooth(smoothedLive, raw)
            smoothedLive = s
            s
        }
        _uiState.update { it.copy(liveAnalysis = next) }
    }

    fun selectCategory(category: MakeupCategory) {
        _uiState.update { it.copy(activeCategory = category) }
    }

    fun toggleSplitCompare() {
        _uiState.update { it.copy(splitEnabled = !it.splitEnabled, splitPosition = 0.5f) }
    }

    fun setSplitPosition(fraction: Float) {
        _uiState.update { it.copy(splitPosition = fraction.coerceIn(0.06f, 0.94f)) }
    }

    fun setHoldCompareOriginal(holding: Boolean) {
        _uiState.update { it.copy(holdCompareOriginal = holding) }
    }

    fun toggleMeshOverlay() {
        _uiState.update { it.copy(showMeshOverlay = !it.showMeshOverlay) }
        if (_uiState.value.mode == StudioMode.PHOTO_STUDIO) {
            schedulePhotoRender()
        }
    }

    fun openRecipeSheet() {
        _uiState.update { it.copy(showRecipeSheet = true) }
    }

    fun closeRecipeSheet() {
        _uiState.update { it.copy(showRecipeSheet = false) }
    }

    fun pinCurrentAsLookA() {
        val state = _uiState.value
        val lookA = state.config
        viewModelScope.launch {
            val compBmp = if (state.mode == StudioMode.PHOTO_STUDIO && state.originalBitmap != null) {
                withContext(Dispatchers.Default) {
                    renderer.renderToBitmap(state.originalBitmap, state.photoAnalysis, lookA, state.showMeshOverlay)
                }
            } else null
            _uiState.update {
                it.copy(
                    comparisonLookConfig = lookA,
                    comparisonBitmap = compBmp,
                    splitEnabled = true,
                    splitPosition = 0.5f
                )
            }
            _events.emit(StudioEvent.ShowMessage("Pinned '${lookA.activeLookName}' as Look A — pick Look B to compare"))
        }
    }

    fun clearLookAComparison() {
        _uiState.update { it.copy(comparisonLookConfig = null, comparisonBitmap = null) }
    }

    fun analyzeLiveTone(frameBitmap: Bitmap?) {
        val analysis = _uiState.value.liveAnalysis ?: return
        val bmp = frameBitmap ?: return
        viewModelScope.launch {
            val tone = withContext(Dispatchers.Default) {
                SkinToneAnalyzer.analyze(bmp, analysis)
            }
            _uiState.update { it.copy(toneAnalysis = tone) }
            _events.emit(StudioEvent.ShowMessage("${tone.depth.label} · ${tone.undertone.label} detected (${tone.matchScorePercent}%)"))
        }
    }

    fun applyMatchedComplexion() {
        val tone = _uiState.value.toneAnalysis ?: return
        updateConfig(recordUndo = true) { cfg ->
            cfg.copy(
                foundationEnabled = true,
                foundationColor = tone.matchedFoundationColor,
                foundationIntensity = 0.36f,
                concealerColor = tone.matchedConcealerColor,
                concealerIntensity = 0.32f,
                activeLookName = "Tone-Matched"
            )
        }
    }

    fun openColorPicker(target: CustomColorTarget) {
        _uiState.update { it.copy(colorPickerTarget = target) }
    }

    fun closeColorPicker() {
        _uiState.update { it.copy(colorPickerTarget = CustomColorTarget.NONE) }
    }

    fun applyCustomColor(color: Color) {
        val target = _uiState.value.colorPickerTarget
        if (target == CustomColorTarget.NONE) return
        updateConfig(recordUndo = true) { cfg ->
            when (target) {
                CustomColorTarget.FOUNDATION -> cfg.copy(
                    foundationEnabled = true,
                    foundationColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.LIPS -> cfg.copy(
                    lipEnabled = true,
                    lipColor = color,
                    lipShadeName = "Custom Shade",
                    activeLookName = "Custom"
                )
                CustomColorTarget.LIP_OMBRE -> cfg.copy(
                    lipEnabled = true,
                    lipFinish = LipFinish.OMBRE,
                    lipOmbreInnerColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.LIP_LINER -> cfg.copy(
                    lipLinerEnabled = true,
                    lipLinerColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.SHADOW_LID -> cfg.copy(
                    shadowEnabled = true,
                    shadowLidColor = color,
                    shadowPaletteName = "Custom Palette",
                    activeLookName = "Custom"
                )
                CustomColorTarget.SHADOW_CREASE -> cfg.copy(
                    shadowEnabled = true,
                    shadowCreaseColor = color,
                    shadowPaletteName = "Custom Palette",
                    activeLookName = "Custom"
                )
                CustomColorTarget.SHADOW_SHIMMER -> cfg.copy(
                    shadowEnabled = true,
                    shadowShimmerColor = color,
                    shadowPaletteName = "Custom Palette",
                    activeLookName = "Custom"
                )
                CustomColorTarget.LINER -> cfg.copy(
                    linerEnabled = true,
                    linerColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.BROWS -> cfg.copy(
                    browsEnabled = true,
                    browColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.BLUSH -> cfg.copy(
                    blushEnabled = true,
                    blushColor = color,
                    blushShadeName = "Custom Flush",
                    activeLookName = "Custom"
                )
                CustomColorTarget.CONTOUR -> cfg.copy(
                    contourEnabled = true,
                    contourColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.HIGHLIGHT -> cfg.copy(
                    highlightEnabled = true,
                    highlightColor = color,
                    activeLookName = "Custom"
                )
                CustomColorTarget.NONE -> cfg
            }
        }
        closeColorPicker()
    }

    fun applyLook(look: CuratedLook) {
        updateConfig(recordUndo = true) { look.config }
    }

    fun resetAll() {
        updateConfig(recordUndo = true) { MakeupConfig(activeLookName = "Bare Skin") }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        _uiState.update { it.copy(config = prev, canUndo = undoStack.isNotEmpty()) }
        if (_uiState.value.mode == StudioMode.PHOTO_STUDIO) {
            schedulePhotoRender()
        }
    }

    fun updateConfig(recordUndo: Boolean = false, transform: (MakeupConfig) -> MakeupConfig) {
        val current = _uiState.value.config
        val next = transform(current)
        if (next == current) return
        if (recordUndo) {
            if (undoStack.size >= 20) undoStack.removeFirst()
            undoStack.addLast(current)
        }
        _uiState.update { it.copy(config = next, canUndo = undoStack.isNotEmpty()) }
        if (_uiState.value.mode == StudioMode.PHOTO_STUDIO) {
            schedulePhotoRender()
        }
    }

    fun selectStudioModel(model: StudioModel) {
        detectJob?.cancel()
        detectJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedModelId = model.id,
                    isDetectingFace = true,
                    faceNotFoundWarning = false
                )
            }
            val bitmap = withContext(Dispatchers.IO) {
                decodeSampledDrawable(model.drawableRes, maxDim = 1440)
            }
            if (bitmap != null) {
                processLoadedPhoto(bitmap, modelId = model.id)
            } else {
                _uiState.update { it.copy(isDetectingFace = false) }
            }
        }
    }

    fun loadPickedPhoto(uri: Uri, switchToStudio: Boolean = true) {
        detectJob?.cancel()
        detectJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    mode = if (switchToStudio) StudioMode.PHOTO_STUDIO else it.mode,
                    selectedModelId = null,
                    isDetectingFace = true,
                    faceNotFoundWarning = false
                )
            }
            val bitmap = withContext(Dispatchers.IO) {
                decodeSampledUri(uri, maxDim = 1600)
            }
            if (bitmap != null) {
                processLoadedPhoto(bitmap, modelId = null)
            } else {
                _uiState.update { it.copy(isDetectingFace = false) }
                _events.emit(StudioEvent.ShowMessage("Unable to open selected image"))
            }
        }
    }

    fun onArSnapshotCaptured(bitmap: Bitmap) {
        detectJob?.cancel()
        detectJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    mode = StudioMode.PHOTO_STUDIO,
                    selectedModelId = null,
                    isDetectingFace = true,
                    faceNotFoundWarning = false
                )
            }
            processLoadedPhoto(bitmap, modelId = null)
            _events.emit(StudioEvent.ShowMessage("Look captured into Studio"))
        }
    }

    private suspend fun processLoadedPhoto(bitmap: Bitmap, modelId: String?) {
        val analysis = withContext(Dispatchers.Default) {
            faceEngine.detectBitmap(bitmap)
        }
        val tone = if (analysis != null) {
            withContext(Dispatchers.Default) {
                SkinToneAnalyzer.analyze(bitmap, analysis)
            }
        } else null
        val state = _uiState.value
        val rendered = withContext(Dispatchers.Default) {
            renderer.renderToBitmap(bitmap, analysis, state.config, state.showMeshOverlay)
        }
        val compBmp = if (state.comparisonLookConfig != null) {
            withContext(Dispatchers.Default) {
                renderer.renderToBitmap(bitmap, analysis, state.comparisonLookConfig, state.showMeshOverlay)
            }
        } else null
        _uiState.update {
            it.copy(
                selectedModelId = modelId,
                originalBitmap = bitmap,
                renderedBitmap = rendered,
                comparisonBitmap = compBmp,
                photoAnalysis = analysis,
                toneAnalysis = tone,
                isDetectingFace = false,
                faceNotFoundWarning = analysis == null
            )
        }
    }

    private fun schedulePhotoRender() {
        val original = _uiState.value.originalBitmap ?: return
        val analysis = _uiState.value.photoAnalysis
        val config = _uiState.value.config
        val showMesh = _uiState.value.showMeshOverlay

        renderJob?.cancel()
        renderJob = viewModelScope.launch(Dispatchers.Default) {
            val out = renderer.renderToBitmap(original, analysis, config, showMesh)
            _uiState.update { it.copy(renderedBitmap = out) }
        }
    }

    fun prepareCropUris(): Pair<Uri, Uri>? {
        val src = _uiState.value.originalBitmap ?: return null
        return ImageExportHelper.writeTempBitmapForCrop(getApplication(), src)
    }

    fun saveLookToGallery(arFrameBitmap: Bitmap? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val resultBitmap = buildExportBitmap(arFrameBitmap)
            if (resultBitmap == null) {
                _uiState.update { it.copy(isSaving = false) }
                _events.emit(StudioEvent.ShowMessage("No portrait ready to save yet"))
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                ImageExportHelper.saveToGallery(getApplication(), resultBitmap)
            }
            _uiState.update { it.copy(isSaving = false) }
            res.fold(
                onSuccess = { path -> _events.emit(StudioEvent.ShowMessage("Saved to $path")) },
                onFailure = { err -> _events.emit(StudioEvent.ShowMessage("Save failed: ${err.localizedMessage}")) }
            )
        }
    }

    fun shareCurrentLook(arFrameBitmap: Bitmap? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val resultBitmap = buildExportBitmap(arFrameBitmap)
            if (resultBitmap == null) {
                _uiState.update { it.copy(isSaving = false) }
                _events.emit(StudioEvent.ShowMessage("No portrait ready to share yet"))
                return@launch
            }
            val res = withContext(Dispatchers.IO) {
                ImageExportHelper.createShareUri(getApplication(), resultBitmap)
            }
            _uiState.update { it.copy(isSaving = false) }
            res.fold(
                onSuccess = { uri -> _events.emit(StudioEvent.LaunchShare(uri)) },
                onFailure = { err -> _events.emit(StudioEvent.ShowMessage("Share failed: ${err.localizedMessage}")) }
            )
        }
    }

    private suspend fun buildExportBitmap(arFrameBitmap: Bitmap?): Bitmap? {
        val state = _uiState.value
        return withContext(Dispatchers.Default) {
            if (state.mode == StudioMode.AR_MIRROR && arFrameBitmap != null) {
                val analysis = faceEngine.detectBitmap(arFrameBitmap)
                renderer.renderToBitmap(arFrameBitmap, analysis, state.config, false)
            } else {
                val src = state.originalBitmap ?: return@withContext null
                renderer.renderToBitmap(src, state.photoAnalysis, state.config, false)
            }
        }
    }

    private fun decodeSampledDrawable(resId: Int, maxDim: Int): Bitmap? {
        val res = getApplication<Application>().resources
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(res, resId, opts)
        opts.inSampleSize = calcSampleSize(opts.outWidth, opts.outHeight, maxDim)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888
        return BitmapFactory.decodeResource(res, resId, opts)
    }

    private fun decodeSampledUri(uri: Uri, maxDim: Int): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxDim && largest > 0) {
                        val scale = maxDim.toFloat() / largest
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calcSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun calcSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (max(w, h) > maxDim) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample.coerceAtLeast(1)
    }

    override fun onCleared() {
        super.onCleared()
        faceEngine.meshDetector.close()
    }
}
