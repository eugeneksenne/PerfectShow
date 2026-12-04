package com.wonderful.ishow.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Luminance-preserving, 3D-pose-aware, PBR-inspired makeup & sculpt renderer.
 * Supports real-time transparent AR overlays (over CameraX PreviewView)
 * and full-resolution Bitmap compositing with 3D mesh reshaping (Photo Studio & Export).
 */
class MakeupRenderer(private val context: Context) {

    private val alphaMaskCache = mutableMapOf<Int, Bitmap>()
    private val rgbaBitmapCache = mutableMapOf<Int, Bitmap>()

    fun renderToBitmap(
        source: Bitmap,
        analysis: FaceAnalysis?,
        config: MakeupConfig,
        showMeshOverlay: Boolean = false
    ): Bitmap {
        val hasSculpt = analysis != null && config.sculpt.isActive()
        val workingSource = if (hasSculpt) {
            FaceSculptWarper.warpBitmap(source, analysis, config.sculpt)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val workingAnalysis = if (hasSculpt) {
            FaceSculptWarper.warpAnalysis(analysis!!, config.sculpt)
        } else {
            analysis
        }

        if (workingAnalysis == null || (!config.hasAnyMakeup() && !showMeshOverlay)) {
            return workingSource
        }
        val canvas = Canvas(workingSource)
        drawMakeupLayers(
            canvas = canvas,
            analysis = workingAnalysis,
            config = config,
            sourceBitmap = workingSource,
            hasOpaqueBackdrop = true,
            showMeshOverlay = showMeshOverlay
        )
        return workingSource
    }

    fun drawLiveOverlay(
        canvas: Canvas,
        analysis: FaceAnalysis?,
        config: MakeupConfig,
        showMeshOverlay: Boolean
    ) {
        if (analysis == null) return
        if (!config.hasAnyMakeup() && !showMeshOverlay) return
        drawMakeupLayers(
            canvas = canvas,
            analysis = analysis,
            config = config,
            sourceBitmap = null,
            hasOpaqueBackdrop = false,
            showMeshOverlay = showMeshOverlay
        )
    }

    private fun drawMakeupLayers(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        sourceBitmap: Bitmap?,
        hasOpaqueBackdrop: Boolean,
        showMeshOverlay: Boolean
    ) {
        // 3D Head-turn foreshortening ratio (>1 means eyeA is closer to camera)
        val eyeWidthRatio = (analysis.eyeA.width / analysis.eyeB.width.coerceAtLeast(1f)).coerceIn(0.65f, 1.35f)
        val weightA = eyeWidthRatio.coerceIn(0.70f, 1.0f)
        val weightB = (1f / eyeWidthRatio).coerceIn(0.70f, 1.0f)

        // 1. Skin Retouch + Foundation Veil + Under-Eye Brightening Concealer
        if (config.skinSmooth > 0.01f || config.skinBrighten > 0.01f ||
            config.foundationEnabled || config.concealerIntensity > 0.01f ||
            config.studioLighting != StudioLighting.NATURAL
        ) {
            drawSkinAndComplexion(canvas, analysis, config, sourceBitmap, hasOpaqueBackdrop)
        }

        // 2. Contour & Bronzer
        if (config.contourEnabled && config.contourIntensity > 0.01f) {
            drawContour(canvas, analysis, config, hasOpaqueBackdrop, weightA, weightB)
        }

        // 3. Blush
        if (config.blushEnabled && config.blushIntensity > 0.01f) {
            drawBlush(canvas, analysis, config, hasOpaqueBackdrop, weightA, weightB)
        }

        // 4. Sun-kissed Faux Freckles
        if (config.frecklesIntensity > 0.01f) {
            drawFauxFreckles(canvas, analysis, config.frecklesIntensity, hasOpaqueBackdrop)
        }

        // 5. Highlighter (with StudioLighting warmth modulation)
        if (config.highlightEnabled && config.highlightIntensity > 0.01f) {
            drawHighlighter(canvas, analysis, config, hasOpaqueBackdrop)
        }

        // 6. Contact Lenses + Studio Catchlight (clipped strictly inside open eye aperture)
        if ((config.lensEnabled && config.lensIntensity > 0.01f) ||
            config.studioLighting == StudioLighting.RING_LIGHT ||
            config.studioLighting == StudioLighting.GOLDEN_HOUR
        ) {
            drawLensesAndCatchlight(canvas, analysis, config, hasOpaqueBackdrop)
        }

        // 7. Eyebrows
        if (config.browsEnabled && config.browIntensity > 0.01f) {
            drawEyebrows(canvas, analysis, config, hasOpaqueBackdrop)
        }

        // 8. Eyeshadow + Micro-Glitter Particles
        if (config.shadowEnabled && config.shadowIntensity > 0.01f) {
            drawEyeshadow(canvas, analysis, config, hasOpaqueBackdrop)
        }

        // 9. Eyeliner
        if (config.linerEnabled && config.linerIntensity > 0.01f) {
            drawEyeliner(canvas, analysis, config)
        }

        // 10. Upper & Lower Eyelashes
        if ((config.lashesEnabled && config.lashIntensity > 0.01f) || config.lowerLashIntensity > 0.01f) {
            drawEyelashes(canvas, analysis, config)
        }

        // 11. Teeth Whitening (strictly inside inner mouth opening)
        if (config.teethWhiten > 0.01f && analysis.innerMouthPolygon.size >= 4) {
            drawTeethWhitening(canvas, analysis, config.teethWhiten, hasOpaqueBackdrop)
        }

        // 12. Lipstick + Precision Lip Contour Liner (outer lip minus inner mouth cavity)
        if ((config.lipEnabled && config.lipIntensity > 0.01f) ||
            (config.lipLinerEnabled && config.lipLinerIntensity > 0.01f)
        ) {
            drawLipstickAndLiner(canvas, analysis, config, hasOpaqueBackdrop)
        }

        // 13. Optional 468-Point Mesh Wireframe Inspector
        if (showMeshOverlay) {
            drawMeshInspector(canvas, analysis)
        }
    }

    // ============================================================================================
    // 1. SKIN RETOUCH, FOUNDATION VEIL, UNDER-EYE CONCEALER & LIGHTING GRADE
    // ============================================================================================
    private fun drawSkinAndComplexion(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        sourceBitmap: Bitmap?,
        hasOpaqueBackdrop: Boolean
    ) {
        if (analysis.faceOval.size < 8) return
        val faceMaskPath = buildSmoothClosedPath(analysis.faceOval)
        val eyeAPath = buildSmoothClosedPath(analysis.eyeA.contour)
        val eyeBPath = buildSmoothClosedPath(analysis.eyeB.contour)
        val lipPath = buildSmoothClosedPath(analysis.outerLipPolygon)

        faceMaskPath.op(eyeAPath, Path.Op.DIFFERENCE)
        faceMaskPath.op(eyeBPath, Path.Op.DIFFERENCE)
        faceMaskPath.op(lipPath, Path.Op.DIFFERENCE)
        analysis.browA?.let { faceMaskPath.op(buildSmoothClosedPath(it.polygon), Path.Op.DIFFERENCE) }
        analysis.browB?.let { faceMaskPath.op(buildSmoothClosedPath(it.polygon), Path.Op.DIFFERENCE) }

        canvas.save()
        canvas.clipPath(faceMaskPath)

        // Porcelain skin smoothing
        if (hasOpaqueBackdrop && sourceBitmap != null && config.skinSmooth > 0.01f) {
            val bounds = RectF()
            faceMaskPath.computeBounds(bounds, true)
            val left = bounds.left.toInt().coerceIn(0, sourceBitmap.width - 1)
            val top = bounds.top.toInt().coerceIn(0, sourceBitmap.height - 1)
            val right = bounds.right.toInt().coerceIn(left + 1, sourceBitmap.width)
            val bottom = bounds.bottom.toInt().coerceIn(top + 1, sourceBitmap.height)
            val cropW = (right - left).coerceAtLeast(4)
            val cropH = (bottom - top).coerceAtLeast(4)

            val blurredFace = createFastBlurredRegion(sourceBitmap, left, top, cropW, cropH, config.skinSmooth)
            val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (config.skinSmooth * 185f).roundToInt().coerceIn(0, 200)
            }
            canvas.drawBitmap(blurredFace, null, RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()), blurPaint)
            blurredFace.recycle()
        } else if (!hasOpaqueBackdrop && config.skinSmooth > 0.01f) {
            val veilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((config.skinSmooth * 24f).roundToInt().coerceIn(0, 28), 255, 240, 234)
                maskFilter = BlurMaskFilter(analysis.interOcularDist * 0.14f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(faceMaskPath, veilPaint)
        }

        // Undertone-matched Foundation Veil
        if (config.foundationEnabled && config.foundationIntensity > 0.01f) {
            val fRgb = config.foundationColor.toArgb() and 0x00FFFFFF
            val fAlpha = (config.foundationIntensity * if (hasOpaqueBackdrop) 92f else 58f).roundToInt().coerceIn(0, 115)
            val foundationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fRgb or (fAlpha shl 24)
                maskFilter = BlurMaskFilter(analysis.interOcularDist * 0.12f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(faceMaskPath, foundationPaint)
        }

        // Under-Eye Triangular Brightening Concealer
        if (config.concealerIntensity > 0.01f) {
            val cRgb = config.concealerColor.toArgb() and 0x00FFFFFF
            val cAlpha = (config.concealerIntensity * if (hasOpaqueBackdrop) 108f else 75f).roundToInt().coerceIn(0, 130)
            val d = analysis.interOcularDist
            val down = analysis.faceDown
            for (eye in listOf(analysis.eyeA, analysis.eyeB)) {
                val underCenter = PointF(
                    eye.center.x + down.x * d * 0.18f,
                    eye.center.y + down.y * d * 0.18f
                )
                val radius = d * 0.25f
                val concPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        underCenter.x, underCenter.y, radius,
                        intArrayOf(cRgb or (cAlpha shl 24), cRgb or ((cAlpha * 0.35f).roundToInt() shl 24), android.graphics.Color.TRANSPARENT),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(underCenter.x, underCenter.y, radius, concPaint)
            }
        }

        // Skin Radiance Brighten
        if (config.skinBrighten > 0.01f) {
            val brightenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                val center = analysis.faceCenter
                val radius = analysis.interOcularDist * 1.45f
                val alphaCenter = (config.skinBrighten * if (hasOpaqueBackdrop) 46f else 28f).roundToInt().coerceIn(0, 64)
                shader = RadialGradient(
                    center.x, center.y, radius,
                    android.graphics.Color.argb(alphaCenter, 255, 246, 238),
                    android.graphics.Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
                if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            canvas.drawCircle(analysis.faceCenter.x, analysis.faceCenter.y, analysis.interOcularDist * 1.45f, brightenPaint)
        }

        // Studio Lighting Ambient Mood
        if (config.studioLighting != StudioLighting.NATURAL) {
            val lightRgb = config.studioLighting.tintColor.toArgb() and 0x00FFFFFF
            val lightAlpha = when (config.studioLighting) {
                StudioLighting.GOLDEN_HOUR -> if (hasOpaqueBackdrop) 32 else 22
                StudioLighting.COOL_EDITORIAL -> if (hasOpaqueBackdrop) 26 else 18
                StudioLighting.RING_LIGHT -> if (hasOpaqueBackdrop) 22 else 14
                StudioLighting.NATURAL -> 0
            }
            if (lightAlpha > 0) {
                val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        analysis.faceCenter.x, analysis.faceCenter.y,
                        analysis.interOcularDist * 1.55f,
                        intArrayOf(lightRgb or (lightAlpha shl 24), android.graphics.Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                }
                canvas.drawCircle(analysis.faceCenter.x, analysis.faceCenter.y, analysis.interOcularDist * 1.55f, lightPaint)
            }
        }

        canvas.restore()
    }

    // ============================================================================================
    // 2. CONTOUR & BRONZER
    // ============================================================================================
    private fun drawContour(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean,
        weightA: Float,
        weightB: Float
    ) {
        val baseRgb = config.contourColor.toArgb() and 0x00FFFFFF
        val intensity = config.contourIntensity
        val d = analysis.interOcularDist
        val right = analysis.faceRight
        val down = analysis.faceDown

        val cheekBaseAlpha = intensity * if (hasOpaqueBackdrop) 95f else 68f
        val noseAlpha = (intensity * if (hasOpaqueBackdrop) 72f else 52f).roundToInt().coerceIn(0, 95)

        listOf(Triple(-1f, analysis.eyeA, weightA), Triple(1f, analysis.eyeB, weightB)).forEach { (sideSign, eye, sideW) ->
            val cheekAlpha = (cheekBaseAlpha * sideW).roundToInt().coerceIn(0, 125)
            val hollowCenter = PointF(
                eye.outerCorner.x + right.x * (sideSign * d * 0.18f) + down.x * (d * 0.62f),
                eye.outerCorner.y + right.y * (sideSign * d * 0.18f) + down.y * (d * 0.62f)
            )
            val mouthTarget = if (sideSign < 0f) analysis.mouthLeft else analysis.mouthRight
            val start = PointF(
                hollowCenter.x + right.x * (sideSign * d * 0.22f) - down.x * (d * 0.12f),
                hollowCenter.y + right.y * (sideSign * d * 0.22f) - down.y * (d * 0.12f)
            )
            val end = PointF(
                hollowCenter.x * 0.62f + mouthTarget.x * 0.38f,
                hollowCenter.y * 0.62f + mouthTarget.y * 0.38f
            )
            drawFeatheredStroke(
                canvas = canvas,
                start = start,
                end = end,
                radius = d * 0.28f,
                argbCenter = baseRgb or (cheekAlpha shl 24),
                multiply = hasOpaqueBackdrop
            )
        }

        if (analysis.noseBridge.size >= 2) {
            val noseTop = analysis.noseBridge.first()
            val noseEnd = analysis.noseTip
            val halfBridgeW = d * 0.10f
            for (side in listOf(-1f, 1f)) {
                val p1 = PointF(noseTop.x + right.x * halfBridgeW * side, noseTop.y + right.y * halfBridgeW * side)
                val p2 = PointF(noseEnd.x + right.x * halfBridgeW * side * 0.85f, noseEnd.y + right.y * halfBridgeW * side * 0.85f)
                drawFeatheredStroke(
                    canvas = canvas,
                    start = p1,
                    end = p2,
                    radius = d * 0.085f,
                    argbCenter = baseRgb or (noseAlpha shl 24),
                    multiply = hasOpaqueBackdrop
                )
            }
        }
    }

    // ============================================================================================
    // 3. BLUSH
    // ============================================================================================
    private fun drawBlush(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean,
        weightA: Float,
        weightB: Float
    ) {
        val baseRgb = config.blushColor.toArgb() and 0x00FFFFFF
        val baseAlpha = config.blushIntensity * if (hasOpaqueBackdrop) 115f else 82f
        val alphaA = (baseAlpha * weightA).roundToInt().coerceIn(0, 145)
        val alphaB = (baseAlpha * weightB).roundToInt().coerceIn(0, 145)
        val centerA = baseRgb or (alphaA shl 24)
        val midA = baseRgb or ((alphaA * 0.45f).roundToInt() shl 24)
        val centerB = baseRgb or (alphaB shl 24)
        val midB = baseRgb or ((alphaB * 0.45f).roundToInt() shl 24)

        val d = analysis.interOcularDist
        val right = analysis.faceRight
        val down = analysis.faceDown

        val leftCheek = PointF(
            analysis.eyeA.center.x - right.x * d * 0.08f + down.x * d * 0.46f,
            analysis.eyeA.center.y - right.y * d * 0.08f + down.y * d * 0.46f
        )
        val rightCheek = PointF(
            analysis.eyeB.center.x + right.x * d * 0.08f + down.x * d * 0.46f,
            analysis.eyeB.center.y + right.y * d * 0.08f + down.y * d * 0.46f
        )

        when (config.blushPlacement) {
            BlushPlacement.APPLE -> {
                drawSoftBlushEllipse(canvas, leftCheek, d * 0.34f, d * 0.27f, right, centerA, midA, hasOpaqueBackdrop)
                drawSoftBlushEllipse(canvas, rightCheek, d * 0.34f, d * 0.27f, right, centerB, midB, hasOpaqueBackdrop)
            }
            BlushPlacement.DRAPING -> {
                val leftDrape = PointF(
                    analysis.eyeA.outerCorner.x - right.x * d * 0.04f + down.x * d * 0.30f,
                    analysis.eyeA.outerCorner.y - right.y * d * 0.04f + down.y * d * 0.30f
                )
                val rightDrape = PointF(
                    analysis.eyeB.outerCorner.x + right.x * d * 0.04f + down.x * d * 0.30f,
                    analysis.eyeB.outerCorner.y + right.y * d * 0.04f + down.y * d * 0.30f
                )
                val axisA = PointF(right.x * 0.85f + down.x * 0.52f, right.y * 0.85f + down.y * 0.52f)
                val axisB = PointF(right.x * 0.85f - down.x * 0.52f, right.y * 0.85f - down.y * 0.52f)
                drawSoftBlushEllipse(canvas, leftDrape, d * 0.40f, d * 0.22f, axisA, centerA, midA, hasOpaqueBackdrop)
                drawSoftBlushEllipse(canvas, rightDrape, d * 0.40f, d * 0.22f, axisB, centerB, midB, hasOpaqueBackdrop)
            }
            BlushPlacement.SUNKISSED_W -> {
                val sunAlphaA = (alphaA * 0.82f).roundToInt()
                val sunAlphaB = (alphaB * 0.82f).roundToInt()
                val leftSun = PointF(leftCheek.x + right.x * d * 0.06f - down.x * d * 0.06f, leftCheek.y + right.y * d * 0.06f - down.y * d * 0.06f)
                val rightSun = PointF(rightCheek.x - right.x * d * 0.06f - down.x * d * 0.06f, rightCheek.y - right.y * d * 0.06f - down.y * d * 0.06f)
                val bridgeSpot = PointF(
                    (leftSun.x + rightSun.x) * 0.5f,
                    (leftSun.y + rightSun.y) * 0.5f - down.y * d * 0.03f
                )
                drawSoftBlushEllipse(canvas, leftSun, d * 0.32f, d * 0.22f, right, baseRgb or (sunAlphaA shl 24), baseRgb or ((sunAlphaA * 0.45f).roundToInt() shl 24), hasOpaqueBackdrop)
                drawSoftBlushEllipse(canvas, rightSun, d * 0.32f, d * 0.22f, right, baseRgb or (sunAlphaB shl 24), baseRgb or ((sunAlphaB * 0.45f).roundToInt() shl 24), hasOpaqueBackdrop)
                drawSoftBlushEllipse(canvas, bridgeSpot, d * 0.24f, d * 0.14f, right, baseRgb or (sunAlphaA shl 24), baseRgb or ((sunAlphaA * 0.45f).roundToInt() shl 24), hasOpaqueBackdrop)
            }
            BlushPlacement.SCULPTED -> {
                val leftSweep = PointF(leftCheek.x - right.x * d * 0.10f + down.x * d * 0.08f, leftCheek.y - right.y * d * 0.10f + down.y * d * 0.08f)
                val rightSweep = PointF(rightCheek.x + right.x * d * 0.10f + down.x * d * 0.08f, rightCheek.y + right.y * d * 0.10f + down.y * d * 0.08f)
                drawSoftBlushEllipse(canvas, leftSweep, d * 0.38f, d * 0.19f, right, centerA, midA, hasOpaqueBackdrop)
                drawSoftBlushEllipse(canvas, rightSweep, d * 0.38f, d * 0.19f, right, centerB, midB, hasOpaqueBackdrop)
            }
        }
    }

    private fun drawSoftBlushEllipse(
        canvas: Canvas,
        center: PointF,
        rx: Float,
        ry: Float,
        axisX: PointF,
        centerColor: Int,
        midColor: Int,
        hasOpaqueBackdrop: Boolean
    ) {
        val angleDeg = Math.toDegrees(atan2(axisX.y.toDouble(), axisX.x.toDouble())).toFloat()
        canvas.save()
        canvas.translate(center.x, center.y)
        canvas.rotate(angleDeg)
        canvas.scale(1f, (ry / rx).coerceIn(0.35f, 1.5f))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, rx,
                intArrayOf(centerColor, midColor, android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
        canvas.drawCircle(0f, 0f, rx, paint)
        canvas.restore()
    }

    // ============================================================================================
    // 4. FAUX SUN-KISSED FRECKLES
    // ============================================================================================
    private fun drawFauxFreckles(
        canvas: Canvas,
        analysis: FaceAnalysis,
        intensity: Float,
        hasOpaqueBackdrop: Boolean
    ) {
        val d = analysis.interOcularDist
        val right = analysis.faceRight
        val down = analysis.faceDown
        val rng = Random(1337)
        val baseAlpha = (intensity * if (hasOpaqueBackdrop) 115f else 90f).roundToInt().coerceIn(0, 140)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter((d * 0.008f).coerceAtLeast(0.8f), BlurMaskFilter.Blur.NORMAL)
            if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }

        val bridgeCenter = PointF(
            (analysis.eyeA.center.x + analysis.eyeB.center.x) * 0.5f + down.x * d * 0.26f,
            (analysis.eyeA.center.y + analysis.eyeB.center.y) * 0.5f + down.y * d * 0.26f
        )

        for (i in 0 until 34) {
            val u = (rng.nextFloat() - 0.5f) * 1.15f
            val v = (rng.nextFloat() - 0.5f) * 0.26f + kotlin.math.abs(u) * 0.09f
            val px = bridgeCenter.x + right.x * (u * d) + down.x * (v * d)
            val py = bridgeCenter.y + right.y * (u * d) + down.y * (v * d)
            val r = d * (0.009f + rng.nextFloat() * 0.011f)
            val alpha = (baseAlpha * (0.45f + rng.nextFloat() * 0.55f)).roundToInt()
            dotPaint.color = android.graphics.Color.argb(alpha, 128, 76, 48)
            canvas.drawCircle(px, py, r, dotPaint)
        }
    }

    // ============================================================================================
    // 5. HIGHLIGHTER
    // ============================================================================================
    private fun drawHighlighter(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean
    ) {
        val rgb = config.highlightColor.toArgb() and 0x00FFFFFF
        val boost = if (config.studioLighting == StudioLighting.RING_LIGHT) 1.15f else 1f
        val alpha = (config.highlightIntensity * boost * if (hasOpaqueBackdrop) 115f else 85f).roundToInt().coerceIn(0, 160)
        val d = analysis.interOcularDist
        val right = analysis.faceRight
        val down = analysis.faceDown

        val leftGlow = PointF(
            analysis.eyeA.outerCorner.x - right.x * d * 0.04f + down.x * d * 0.22f,
            analysis.eyeA.outerCorner.y - right.y * d * 0.04f + down.y * d * 0.22f
        )
        val rightGlow = PointF(
            analysis.eyeB.outerCorner.x + right.x * d * 0.04f + down.x * d * 0.22f,
            analysis.eyeB.outerCorner.y + right.y * d * 0.04f + down.y * d * 0.22f
        )
        drawGlowSpot(canvas, leftGlow, d * 0.24f, rgb, alpha, hasOpaqueBackdrop)
        drawGlowSpot(canvas, rightGlow, d * 0.24f, rgb, alpha, hasOpaqueBackdrop)

        if (analysis.noseBridge.size >= 2) {
            val midBridge = analysis.noseBridge[analysis.noseBridge.size / 2]
            drawGlowSpot(canvas, midBridge, d * 0.09f, rgb, (alpha * 0.72f).roundToInt(), hasOpaqueBackdrop)
        }
        drawGlowSpot(canvas, analysis.noseTip, d * 0.095f, rgb, (alpha * 0.85f).roundToInt(), hasOpaqueBackdrop)

        if (analysis.upperLipTopArc.size >= 3) {
            val cupids = analysis.upperLipTopArc[analysis.upperLipTopArc.size / 2]
            val cupidsAbove = PointF(cupids.x - down.x * d * 0.03f, cupids.y - down.y * d * 0.03f)
            drawGlowSpot(canvas, cupidsAbove, d * 0.09f, rgb, (alpha * 0.65f).roundToInt(), hasOpaqueBackdrop)
        }
    }

    private fun drawGlowSpot(
        canvas: Canvas,
        center: PointF,
        radius: Float,
        rgb: Int,
        alpha: Int,
        hasOpaqueBackdrop: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center.x, center.y, radius.coerceAtLeast(2f),
                intArrayOf(rgb or (alpha shl 24), rgb or ((alpha * 0.35f).roundToInt() shl 24), android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        canvas.drawCircle(center.x, center.y, radius, paint)
    }

    // ============================================================================================
    // 6. CONTACT LENSES & STUDIO RING CATCHLIGHT
    // ============================================================================================
    private fun drawLensesAndCatchlight(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean
    ) {
        val lensOption = MakeupCatalog.lensOptions.getOrNull(config.lensIndex)
        val irisBitmap = if (config.lensEnabled && config.lensIntensity > 0.01f && lensOption != null) {
            getRgbaBitmap(lensOption.textureRes)
        } else null

        val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (config.lensIntensity * if (hasOpaqueBackdrop) 215f else 175f).roundToInt().coerceIn(0, 235)
        }

        val catchlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = when (config.studioLighting) {
                StudioLighting.GOLDEN_HOUR -> android.graphics.Color.argb(95, 255, 224, 175)
                StudioLighting.RING_LIGHT -> android.graphics.Color.argb(125, 255, 255, 255)
                else -> android.graphics.Color.TRANSPARENT
            }
        }

        listOf(analysis.eyeA, analysis.eyeB).forEach { eye ->
            if (eye.contour.size >= 4) {
                val eyeClip = buildSmoothClosedPath(eye.contour)
                canvas.save()
                canvas.clipPath(eyeClip)
                val r = eye.irisRadius
                if (irisBitmap != null) {
                    val dst = RectF(eye.center.x - r, eye.center.y - r, eye.center.x + r, eye.center.y + r)
                    canvas.drawBitmap(irisBitmap, null, dst, irisPaint)
                }
                if (config.studioLighting == StudioLighting.RING_LIGHT ||
                    config.studioLighting == StudioLighting.GOLDEN_HOUR
                ) {
                    catchlightPaint.strokeWidth = (r * 0.14f).coerceAtLeast(1.2f)
                    canvas.drawCircle(eye.center.x, eye.center.y, r * 0.46f, catchlightPaint)
                }
                canvas.restore()
            }
        }
    }

    // ============================================================================================
    // 7. EYEBROWS
    // ============================================================================================
    private fun drawEyebrows(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean
    ) {
        val browOption = MakeupCatalog.browStyles.getOrNull(config.browStyleIndex)
        val browMask = browOption?.let { getAlphaMask(it.maskRes) }
        val colorInt = config.browColor.toArgb()

        listOfNotNull(
            analysis.browA?.let { it to analysis.eyeA },
            analysis.browB?.let { it to analysis.eyeB }
        ).forEach { (brow, eye) ->
            if (brow.polygon.size >= 4) {
                val browPath = buildSmoothClosedPath(brow.polygon)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = (colorInt and 0x00FFFFFF) or ((config.browIntensity * if (hasOpaqueBackdrop) 125f else 95f).roundToInt() shl 24)
                    maskFilter = BlurMaskFilter((eye.width * 0.055f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
                    if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                }
                canvas.drawPath(browPath, fillPaint)
            }

            if (browMask != null) {
                val mw = browMask.width.toFloat()
                val mh = browMask.height.toFloat()
                val srcPts = floatArrayOf(
                    mw * 0.88f, mh * 0.52f,
                    mw * 0.12f, mh * 0.56f,
                    mw * 0.48f, mh * 0.22f
                )
                val dstPts = floatArrayOf(
                    brow.innerPoint.x, brow.innerPoint.y,
                    brow.outerTail.x, brow.outerTail.y,
                    brow.peakPoint.x, brow.peakPoint.y
                )
                val matrix = Matrix()
                if (matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 3)) {
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        color = colorInt
                        alpha = (config.browIntensity * if (hasOpaqueBackdrop) 145f else 110f).roundToInt().coerceIn(0, 180)
                    }
                    canvas.drawBitmap(browMask, matrix, maskPaint)
                }
            }
        }
    }

    // ============================================================================================
    // 8. EYESHADOW (3-zone editorial blend + seeded micro-glitter)
    // ============================================================================================
    private fun drawEyeshadow(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean
    ) {
        val eyesAndBrows = listOf(analysis.eyeA to analysis.browA, analysis.eyeB to analysis.browB)
        for ((eye, brow) in eyesAndBrows) {
            if (eye.upperLid.size < 3) continue
            val dirOut = normalize(eye.outerCorner.x - eye.innerCorner.x, eye.outerCorner.y - eye.innerCorner.y)
            val dirUp = upwardNormal(dirOut, analysis.faceDown)
            val lidSpan = eye.width

            val browClearance = if (brow != null) {
                val browMid = brow.lowerArc.getOrNull(brow.lowerArc.size / 2) ?: brow.peakPoint
                val eyeMid = eye.upperLid[eye.upperLid.size / 2]
                hypot(browMid.x - eyeMid.x, browMid.y - eyeMid.y).coerceIn(lidSpan * 0.25f, lidSpan * 0.72f)
            } else {
                lidSpan * 0.42f
            }

            val shadowHeight = when (config.shadowStyle) {
                EyeShadowStyle.SOFT_WASH -> browClearance * 0.58f
                EyeShadowStyle.HALO_SHIMMER -> browClearance * 0.64f
                EyeShadowStyle.CUT_CREASE -> browClearance * 0.68f
                EyeShadowStyle.SMOKY_GRADIENT -> browClearance * 0.78f
                EyeShadowStyle.GRAPHIC_FOIL -> browClearance * 0.72f
            }

            val outerWingPt = PointF(
                eye.outerCorner.x + dirOut.x * lidSpan * 0.24f + dirUp.x * shadowHeight * 0.55f,
                eye.outerCorner.y + dirOut.y * lidSpan * 0.24f + dirUp.y * shadowHeight * 0.55f
            )
            val creaseArc = eye.upperLid.indices.map { i ->
                val t = i.toFloat() / max(1, eye.upperLid.lastIndex)
                val base = eye.upperLid[i]
                val liftFactor = kotlin.math.sin(t * Math.PI).toFloat() * 0.75f + t * 0.45f
                val h = shadowHeight * (0.38f + 0.62f * liftFactor)
                PointF(
                    base.x + dirUp.x * h + dirOut.x * (lidSpan * 0.14f * t * t),
                    base.y + dirUp.y * h + dirOut.y * (lidSpan * 0.14f * t * t)
                )
            }

            val shadowPath = Path().apply {
                val first = eye.upperLid.first()
                moveTo(first.x, first.y)
                for (i in 1 until eye.upperLid.size) lineTo(eye.upperLid[i].x, eye.upperLid[i].y)
                lineTo(outerWingPt.x, outerWingPt.y)
                for (i in creaseArc.indices.reversed()) lineTo(creaseArc[i].x, creaseArc[i].y)
                close()
            }

            if (eye.contour.size >= 4) {
                shadowPath.op(buildSmoothClosedPath(eye.contour), Path.Op.DIFFERENCE)
            }

            val feather = (lidSpan * 0.11f).coerceAtLeast(3f)
            val intensity = config.shadowIntensity
            val lidRgb = config.shadowLidColor.toArgb() and 0x00FFFFFF
            val creaseRgb = config.shadowCreaseColor.toArgb() and 0x00FFFFFF
            val shimmerRgb = config.shadowShimmerColor.toArgb() and 0x00FFFFFF

            val lidAlpha = (intensity * if (hasOpaqueBackdrop) 145f else 115f).roundToInt().coerceIn(0, 175)
            val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lidRgb or (lidAlpha shl 24)
                maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            }
            canvas.drawPath(shadowPath, lidPaint)

            val creaseCenter = PointF(
                eye.outerCorner.x + dirUp.x * shadowHeight * 0.35f,
                eye.outerCorner.y + dirUp.y * shadowHeight * 0.35f
            )
            val creaseAlpha = (intensity * when (config.shadowStyle) {
                EyeShadowStyle.SMOKY_GRADIENT -> 170f
                EyeShadowStyle.CUT_CREASE, EyeShadowStyle.GRAPHIC_FOIL -> 155f
                else -> 125f
            }).roundToInt().coerceIn(0, 195)

            canvas.save()
            canvas.clipPath(shadowPath)
            val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                val r = lidSpan * 0.72f
                shader = RadialGradient(
                    creaseCenter.x, creaseCenter.y, r,
                    intArrayOf(creaseRgb or (creaseAlpha shl 24), android.graphics.Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            }
            canvas.drawCircle(creaseCenter.x, creaseCenter.y, lidSpan * 0.75f, creasePaint)

            if (config.shadowStyle != EyeShadowStyle.SMOKY_GRADIENT) {
                val shimmerAlpha = (intensity * when (config.shadowStyle) {
                    EyeShadowStyle.GRAPHIC_FOIL -> 165f
                    EyeShadowStyle.HALO_SHIMMER -> 140f
                    else -> 92f
                }).roundToInt().coerceIn(0, 185)
                val lidMid = eye.upperLid[eye.upperLid.size / 2]
                val haloCenter = PointF(
                    lidMid.x + dirUp.x * shadowHeight * 0.34f,
                    lidMid.y + dirUp.y * shadowHeight * 0.34f
                )
                val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        haloCenter.x, haloCenter.y, lidSpan * 0.38f,
                        intArrayOf(shimmerRgb or (shimmerAlpha shl 24), android.graphics.Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                }
                canvas.drawCircle(haloCenter.x, haloCenter.y, lidSpan * 0.40f, shimmerPaint)

                val innerPop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        eye.innerCorner.x, eye.innerCorner.y, lidSpan * 0.16f,
                        intArrayOf(shimmerRgb or ((shimmerAlpha * 0.75f).roundToInt() shl 24), android.graphics.Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(eye.innerCorner.x, eye.innerCorner.y, lidSpan * 0.16f, innerPop)
            }

            // Cut-Crease or Editorial Graphic Foil crisp arc
            if ((config.shadowStyle == EyeShadowStyle.CUT_CREASE || config.shadowStyle == EyeShadowStyle.GRAPHIC_FOIL) && creaseArc.size >= 3) {
                val creaseStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (lidSpan * if (config.shadowStyle == EyeShadowStyle.GRAPHIC_FOIL) 0.055f else 0.045f).coerceAtLeast(1.5f)
                    strokeCap = Paint.Cap.ROUND
                    color = if (config.shadowStyle == EyeShadowStyle.GRAPHIC_FOIL) {
                        shimmerRgb or ((intensity * 210f).roundToInt().coerceIn(0, 225) shl 24)
                    } else {
                        creaseRgb or ((intensity * 165f).roundToInt().coerceIn(0, 190) shl 24)
                    }
                    maskFilter = BlurMaskFilter((lidSpan * 0.025f).coerceAtLeast(0.8f), BlurMaskFilter.Blur.NORMAL)
                }
                val creaseLine = Path().apply {
                    moveTo(creaseArc.first().x, creaseArc.first().y)
                    for (i in 1 until creaseArc.size) lineTo(creaseArc[i].x, creaseArc[i].y)
                }
                canvas.drawPath(creaseLine, creaseStroke)
            }

            // Micro-Glitter Particles inside eyelid halo
            if (config.shadowGlitter > 0.01f) {
                val rng = Random(77)
                val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val count = (10 + (config.shadowGlitter * 18f).roundToInt()).coerceAtMost(28)
                for (i in 0 until count) {
                    val u = rng.nextFloat() * 0.78f + 0.10f
                    val v = rng.nextFloat() * 0.65f + 0.12f
                    val idx = (u * eye.upperLid.lastIndex).roundToInt().coerceIn(0, eye.upperLid.lastIndex)
                    val base = eye.upperLid[idx]
                    val sx = base.x + dirUp.x * (shadowHeight * v)
                    val sy = base.y + dirUp.y * (shadowHeight * v)
                    val sr = (lidSpan * (0.014f + rng.nextFloat() * 0.016f)).coerceAtLeast(0.9f)
                    val sa = (config.shadowGlitter * (145f + rng.nextFloat() * 100f)).roundToInt().coerceIn(0, 245)
                    sparkPaint.color = if (i % 3 == 0) android.graphics.Color.argb(sa, 255, 255, 255) else shimmerRgb or (sa shl 24)
                    canvas.drawCircle(sx, sy, sr, sparkPaint)
                }
            }

            canvas.restore()

            if (config.shadowStyle == EyeShadowStyle.SMOKY_GRADIENT && eye.lowerLid.size >= 3) {
                val lowerSmudge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (lidSpan * 0.09f).coerceAtLeast(2f)
                    strokeCap = Paint.Cap.ROUND
                    color = creaseRgb or ((intensity * 105f).roundToInt().coerceIn(0, 130) shl 24)
                    maskFilter = BlurMaskFilter((lidSpan * 0.055f).coerceAtLeast(1.5f), BlurMaskFilter.Blur.NORMAL)
                }
                val lowerPath = Path().apply {
                    val startIdx = eye.lowerLid.size / 3
                    moveTo(eye.lowerLid[startIdx].x, eye.lowerLid[startIdx].y)
                    for (i in (startIdx + 1) until eye.lowerLid.size) lineTo(eye.lowerLid[i].x, eye.lowerLid[i].y)
                }
                canvas.drawPath(lowerPath, lowerSmudge)
            }
        }
    }

    // ============================================================================================
    // 9. EYELINER
    // ============================================================================================
    private fun drawEyeliner(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig
    ) {
        val colorInt = config.linerColor.toArgb()
        val alpha = (config.linerIntensity * 235f).roundToInt().coerceIn(0, 245)
        val finalColor = (colorInt and 0x00FFFFFF) or (alpha shl 24)

        for (eye in listOf(analysis.eyeA, analysis.eyeB)) {
            if (eye.upperLid.size < 3) continue
            val dirOut = normalize(eye.outerCorner.x - eye.innerCorner.x, eye.outerCorner.y - eye.innerCorner.y)
            val dirUp = upwardNormal(dirOut, analysis.faceDown)
            val w = eye.width
            val baseThick = w * 0.068f * config.linerThickness

            val topPts = eye.upperLid.indices.map { i ->
                val t = i.toFloat() / max(1, eye.upperLid.lastIndex)
                val thick = baseThick * (0.28f + 0.85f * t)
                val pt = eye.upperLid[i]
                PointF(pt.x + dirUp.x * thick, pt.y + dirUp.y * thick)
            }

            val linerPath = Path().apply {
                moveTo(eye.upperLid.first().x, eye.upperLid.first().y)
                for (i in 1 until eye.upperLid.size) lineTo(eye.upperLid[i].x, eye.upperLid[i].y)

                when (config.linerStyle) {
                    EyelinerStyle.PUPPY_SOFT -> {
                        val softTip = PointF(
                            eye.outerCorner.x + dirOut.x * w * 0.14f + dirUp.x * baseThick * 0.25f,
                            eye.outerCorner.y + dirOut.y * w * 0.14f + dirUp.y * baseThick * 0.25f
                        )
                        lineTo(softTip.x, softTip.y)
                    }
                    EyelinerStyle.CLASSIC_WING -> {
                        val wingTip = PointF(
                            eye.outerCorner.x + dirOut.x * w * 0.26f + dirUp.x * w * 0.14f,
                            eye.outerCorner.y + dirOut.y * w * 0.26f + dirUp.y * w * 0.14f
                        )
                        lineTo(wingTip.x, wingTip.y)
                    }
                    EyelinerStyle.CAT_EYE, EyelinerStyle.DOUBLE_WING -> {
                        val wingTip = PointF(
                            eye.outerCorner.x + dirOut.x * w * 0.35f + dirUp.x * w * 0.21f,
                            eye.outerCorner.y + dirOut.y * w * 0.35f + dirUp.y * w * 0.21f
                        )
                        lineTo(wingTip.x, wingTip.y)
                    }
                }

                for (i in topPts.indices.reversed()) lineTo(topPts[i].x, topPts[i].y)
                close()
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = finalColor
                style = Paint.Style.FILL
                if (config.linerStyle == EyelinerStyle.PUPPY_SOFT) {
                    maskFilter = BlurMaskFilter((baseThick * 0.65f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                }
            }
            canvas.drawPath(linerPath, paint)

            if (config.linerStyle == EyelinerStyle.CAT_EYE) {
                val innerTip = PointF(
                    eye.innerCorner.x - dirOut.x * w * 0.10f - dirUp.x * w * 0.03f,
                    eye.innerCorner.y - dirOut.y * w * 0.10f - dirUp.y * w * 0.03f
                )
                val innerFlick = Path().apply {
                    moveTo(eye.innerCorner.x, eye.innerCorner.y)
                    lineTo(innerTip.x, innerTip.y)
                    lineTo(topPts.first().x, topPts.first().y)
                    close()
                }
                canvas.drawPath(innerFlick, paint)
            }

            if (config.linerStyle == EyelinerStyle.DOUBLE_WING) {
                val lowerStart = PointF(
                    eye.outerCorner.x + dirOut.x * w * 0.06f - dirUp.x * baseThick * 1.4f,
                    eye.outerCorner.y + dirOut.y * w * 0.06f - dirUp.y * baseThick * 1.4f
                )
                val lowerTip = PointF(
                    eye.outerCorner.x + dirOut.x * w * 0.31f + dirUp.x * w * 0.07f,
                    eye.outerCorner.y + dirOut.y * w * 0.31f + dirUp.y * w * 0.07f
                )
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = finalColor
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = (baseThick * 0.68f).coerceAtLeast(1.4f)
                }
                canvas.drawLine(lowerStart.x, lowerStart.y, lowerTip.x, lowerTip.y, strokePaint)
            }
        }
    }

    // ============================================================================================
    // 10. UPPER & LOWER EYELASHES
    // ============================================================================================
    private fun drawEyelashes(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig
    ) {
        if (config.lashesEnabled && config.lashIntensity > 0.01f) {
            val lashOption = MakeupCatalog.lashStyles.getOrNull(config.lashStyleIndex)
            val lashMask = lashOption?.let { getAlphaMask(it.maskRes) }
            if (lashMask != null) {
                val mw = lashMask.width.toFloat()
                val mh = lashMask.height.toFloat()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    color = android.graphics.Color.rgb(20, 15, 18)
                    alpha = (config.lashIntensity * 230f).roundToInt().coerceIn(0, 240)
                }

                for (eye in listOf(analysis.eyeA, analysis.eyeB)) {
                    if (eye.upperLid.size < 3) continue
                    val dirOut = normalize(eye.outerCorner.x - eye.innerCorner.x, eye.outerCorner.y - eye.innerCorner.y)
                    val dirUp = upwardNormal(dirOut, analysis.faceDown)
                    val upperMid = eye.upperLid[eye.upperLid.size / 2]

                    val innerRoot = PointF(eye.innerCorner.x - dirOut.x * eye.width * 0.04f, eye.innerCorner.y - dirOut.y * eye.width * 0.04f)
                    val outerRoot = PointF(eye.outerCorner.x + dirOut.x * eye.width * 0.14f + dirUp.x * eye.width * 0.04f, eye.outerCorner.y + dirOut.y * eye.width * 0.14f + dirUp.y * eye.width * 0.04f)
                    val tipsMid = PointF(upperMid.x + dirUp.x * eye.width * 0.36f, upperMid.y + dirUp.y * eye.width * 0.36f)

                    val srcPts = floatArrayOf(mw * 0.82f, mh * 0.68f, mw * 0.16f, mh * 0.68f, mw * 0.50f, mh * 0.18f)
                    val dstPts = floatArrayOf(innerRoot.x, innerRoot.y, outerRoot.x, outerRoot.y, tipsMid.x, tipsMid.y)
                    val matrix = Matrix()
                    if (matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 3)) {
                        canvas.drawBitmap(lashMask, matrix, paint)
                    }
                }
            }
        }

        // Delicate fanned lower lashes along outer 75% of lower lid
        if (config.lowerLashIntensity > 0.01f) {
            val lowerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                color = android.graphics.Color.argb(
                    (config.lowerLashIntensity * 175f).roundToInt().coerceIn(0, 200),
                    24, 18, 22
                )
            }
            for (eye in listOf(analysis.eyeA, analysis.eyeB)) {
                if (eye.lowerLid.size < 4) continue
                val dirOut = normalize(eye.outerCorner.x - eye.innerCorner.x, eye.outerCorner.y - eye.innerCorner.y)
                val dirUp = upwardNormal(dirOut, analysis.faceDown)
                val dirDown = PointF(-dirUp.x, -dirUp.y)
                lowerPaint.strokeWidth = (eye.width * 0.018f).coerceAtLeast(1f)
                val steps = 8
                for (i in 2..steps) {
                    val t = i.toFloat() / steps
                    val idx = (t * eye.lowerLid.lastIndex).roundToInt().coerceIn(0, eye.lowerLid.lastIndex)
                    val root = eye.lowerLid[idx]
                    val len = eye.width * (0.06f + 0.07f * t)
                    val tipX = root.x + dirDown.x * len + dirOut.x * (len * 0.38f * t)
                    val tipY = root.y + dirDown.y * len + dirOut.y * (len * 0.38f * t)
                    canvas.drawLine(root.x, root.y, tipX, tipY, lowerPaint)
                }
            }
        }
    }

    // ============================================================================================
    // 11. TEETH WHITENING
    // ============================================================================================
    private fun drawTeethWhitening(
        canvas: Canvas,
        analysis: FaceAnalysis,
        amount: Float,
        hasOpaqueBackdrop: Boolean
    ) {
        val innerPath = buildSmoothClosedPath(analysis.innerMouthPolygon)
        val alpha = (amount * if (hasOpaqueBackdrop) 95f else 60f).roundToInt().coerceIn(0, 120)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(alpha, 244, 248, 255)
            maskFilter = BlurMaskFilter(2.5f, BlurMaskFilter.Blur.NORMAL)
            if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        canvas.drawPath(innerPath, paint)
    }

    // ============================================================================================
    // 12. LIPSTICK & PRECISION LIP CONTOUR LINER
    // ============================================================================================
    private fun drawLipstickAndLiner(
        canvas: Canvas,
        analysis: FaceAnalysis,
        config: MakeupConfig,
        hasOpaqueBackdrop: Boolean
    ) {
        if (analysis.outerLipPolygon.size < 6) return
        val outerPath = buildSmoothClosedPath(analysis.outerLipPolygon)
        val lipPath = Path(outerPath)
        if (analysis.innerMouthPolygon.size >= 4) {
            lipPath.op(buildSmoothClosedPath(analysis.innerMouthPolygon), Path.Op.DIFFERENCE)
        }

        val lipWidth = hypot(
            analysis.mouthRight.x - analysis.mouthLeft.x,
            analysis.mouthRight.y - analysis.mouthLeft.y
        ).coerceAtLeast(16f)
        val lipCenter = PointF(
            (analysis.mouthLeft.x + analysis.mouthRight.x) * 0.5f,
            (analysis.mouthLeft.y + analysis.mouthRight.y) * 0.5f
        )

        val outerRgb = config.lipColor.toArgb() and 0x00FFFFFF
        val innerRgb = config.lipOmbreInnerColor.toArgb() and 0x00FFFFFF
        val intensity = config.lipIntensity
        val feather = (lipWidth * 0.032f).coerceIn(1.2f, 5f)

        if (config.lipEnabled && intensity > 0.01f) {
            canvas.save()
            canvas.clipPath(lipPath)

            when (config.lipFinish) {
                LipFinish.MATTE -> {
                    if (hasOpaqueBackdrop) {
                        canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = outerRgb or ((intensity * 155f).roundToInt().coerceIn(0, 180) shl 24)
                            maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                        })
                        canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = outerRgb or ((intensity * 165f).roundToInt().coerceIn(0, 195) shl 24)
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                        })
                    } else {
                        canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = outerRgb or ((intensity * 145f).roundToInt().coerceIn(0, 170) shl 24)
                            maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                        })
                    }
                }
                LipFinish.SATIN -> {
                    canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = outerRgb or ((intensity * if (hasOpaqueBackdrop) 165f else 135f).roundToInt().coerceIn(0, 185) shl 24)
                        maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                    })
                    if (hasOpaqueBackdrop) {
                        canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = outerRgb or ((intensity * 115f).roundToInt() shl 24)
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                        })
                    }
                    drawLipSheen(canvas, analysis, config.studioLighting, lipWidth, intensity * 0.45f, crisp = false)
                }
                LipFinish.GLOSS -> {
                    canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = outerRgb or ((intensity * if (hasOpaqueBackdrop) 150f else 125f).roundToInt().coerceIn(0, 175) shl 24)
                        maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                    })
                    if (hasOpaqueBackdrop) {
                        canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = outerRgb or ((intensity * 95f).roundToInt() shl 24)
                            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                        })
                    }
                    drawLipSheen(canvas, analysis, config.studioLighting, lipWidth, intensity * 0.92f, crisp = true)
                }
                LipFinish.OMBRE -> {
                    val innerAlpha = (intensity * if (hasOpaqueBackdrop) 205f else 175f).roundToInt().coerceIn(0, 220)
                    val midAlpha = (intensity * if (hasOpaqueBackdrop) 130f else 105f).roundToInt().coerceIn(0, 150)
                    val edgeAlpha = (intensity * 35f).roundToInt().coerceIn(0, 55)
                    canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            lipCenter.x, lipCenter.y, lipWidth * 0.56f,
                            intArrayOf(innerRgb or (innerAlpha shl 24), outerRgb or (midAlpha shl 24), outerRgb or (edgeAlpha shl 24)),
                            floatArrayOf(0f, 0.55f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    })
                    drawLipSheen(canvas, analysis, config.studioLighting, lipWidth, intensity * 0.52f, crisp = false)
                }
                LipFinish.METALLIC -> {
                    val baseAlpha = (intensity * if (hasOpaqueBackdrop) 170f else 145f).roundToInt().coerceIn(0, 190)
                    canvas.drawPath(lipPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = outerRgb or (baseAlpha shl 24)
                        maskFilter = BlurMaskFilter(feather, BlurMaskFilter.Blur.NORMAL)
                    })
                    val foilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        val pearlAlpha = (intensity * 135f).roundToInt().coerceIn(0, 165)
                        shader = RadialGradient(
                            lipCenter.x, lipCenter.y, lipWidth * 0.42f,
                            intArrayOf(
                                android.graphics.Color.argb(pearlAlpha, 255, 228, 212),
                                outerRgb or ((pearlAlpha * 0.25f).roundToInt() shl 24)
                            ),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                        if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    }
                    canvas.drawPath(lipPath, foilPaint)
                    drawLipSheen(canvas, analysis, config.studioLighting, lipWidth, intensity * 0.72f, crisp = true)
                }
            }
            canvas.restore()
        }

        // Precision Lip Contour Liner along outer perimeter
        if (config.lipLinerEnabled && config.lipLinerIntensity > 0.01f) {
            val linerRgb = config.lipLinerColor.toArgb() and 0x00FFFFFF
            val linerAlpha = (config.lipLinerIntensity * if (hasOpaqueBackdrop) 155f else 130f).roundToInt().coerceIn(0, 185)
            val linerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (lipWidth * 0.042f).coerceIn(1.5f, 5.5f)
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = linerRgb or (linerAlpha shl 24)
                maskFilter = BlurMaskFilter((lipWidth * 0.018f).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
                if (hasOpaqueBackdrop) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
            }
            canvas.drawPath(outerPath, linerPaint)
        }
    }

    private fun drawLipSheen(
        canvas: Canvas,
        analysis: FaceAnalysis,
        lighting: StudioLighting,
        lipWidth: Float,
        strength: Float,
        crisp: Boolean
    ) {
        if (analysis.lowerLipBottomArc.size < 3) return
        val down = analysis.faceDown
        val right = analysis.faceRight
        val lowerBottomMid = analysis.lowerLipBottomArc[analysis.lowerLipBottomArc.size / 2]
        val lowerCenter = PointF(
            lowerBottomMid.x - down.x * lipWidth * 0.11f,
            lowerBottomMid.y - down.y * lipWidth * 0.11f
        )
        val sheenTint = lighting.tintColor.toArgb() and 0x00FFFFFF

        val angleDeg = Math.toDegrees(atan2(right.y.toDouble(), right.x.toDouble())).toFloat()
        canvas.save()
        canvas.translate(lowerCenter.x, lowerCenter.y)
        canvas.rotate(angleDeg)

        val alphaMain = (strength * if (crisp) 145f else 75f).roundToInt().coerceIn(0, 175)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, lipWidth * 0.24f,
                intArrayOf(sheenTint or (alphaMain shl 24), android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        canvas.scale(1.4f, if (crisp) 0.36f else 0.48f)
        canvas.drawCircle(0f, 0f, lipWidth * 0.20f, sheenPaint)
        canvas.restore()

        if (crisp) {
            val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sheenTint or ((strength * 180f).roundToInt().coerceIn(0, 205) shl 24)
                maskFilter = BlurMaskFilter(1.2f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawRoundRect(
                RectF(-lipWidth * 0.13f, -lipWidth * 0.022f, -lipWidth * 0.02f, lipWidth * 0.015f),
                4f, 4f, glintPaint
            )
            canvas.drawRoundRect(
                RectF(lipWidth * 0.03f, -lipWidth * 0.018f, lipWidth * 0.11f, lipWidth * 0.014f),
                4f, 4f, glintPaint
            )
        }
        canvas.restore()
    }

    // ============================================================================================
    // 13. 468-POINT FACE MESH WIREFRAME INSPECTOR
    // ============================================================================================
    private fun drawMeshInspector(canvas: Canvas, analysis: FaceAnalysis) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(72, 230, 198, 168)
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(180, 250, 246, 244)
            style = Paint.Style.FILL
        }

        if (analysis.meshPoints.isNotEmpty() && analysis.meshTriangles.isNotEmpty()) {
            val path = Path()
            for (tri in analysis.meshTriangles) {
                val p0 = analysis.meshPoints.getOrNull(tri[0]) ?: continue
                val p1 = analysis.meshPoints.getOrNull(tri[1]) ?: continue
                val p2 = analysis.meshPoints.getOrNull(tri[2]) ?: continue
                path.moveTo(p0.x, p0.y)
                path.lineTo(p1.x, p1.y)
                path.lineTo(p2.x, p2.y)
                path.close()
            }
            canvas.drawPath(path, linePaint)
            for (i in analysis.meshPoints.indices step 3) {
                val pt = analysis.meshPoints[i]
                canvas.drawCircle(pt.x, pt.y, 1.8f, dotPaint)
            }
        } else {
            val contours = listOfNotNull(
                analysis.faceOval,
                analysis.eyeA.contour,
                analysis.eyeB.contour,
                analysis.outerLipPolygon,
                analysis.browA?.polygon,
                analysis.browB?.polygon
            )
            for (poly in contours) {
                if (poly.size >= 3) {
                    canvas.drawPath(buildSmoothClosedPath(poly), linePaint)
                    for (pt in poly) canvas.drawCircle(pt.x, pt.y, 2.5f, dotPaint)
                }
            }
        }
    }

    // ============================================================================================
    // GEOMETRY & BITMAP HELPERS
    // ============================================================================================
    private fun drawFeatheredStroke(
        canvas: Canvas,
        start: PointF,
        end: PointF,
        radius: Float,
        argbCenter: Int,
        multiply: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = radius * 1.4f
            color = argbCenter
            maskFilter = BlurMaskFilter(radius * 0.72f, BlurMaskFilter.Blur.NORMAL)
            if (multiply) xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
        canvas.drawLine(start.x, start.y, end.x, end.y, paint)
    }

    private fun buildSmoothClosedPath(points: List<PointF>): Path {
        val path = Path()
        if (points.size < 3) return path
        val count = points.size
        val startMidX = (points[count - 1].x + points[0].x) * 0.5f
        val startMidY = (points[count - 1].y + points[0].y) * 0.5f
        path.moveTo(startMidX, startMidY)
        for (i in 0 until count) {
            val curr = points[i]
            val next = points[(i + 1) % count]
            val midX = (curr.x + next.x) * 0.5f
            val midY = (curr.y + next.y) * 0.5f
            path.quadTo(curr.x, curr.y, midX, midY)
        }
        path.close()
        return path
    }

    private fun normalize(dx: Float, dy: Float): PointF {
        val len = hypot(dx, dy).coerceAtLeast(1e-4f)
        return PointF(dx / len, dy / len)
    }

    private fun upwardNormal(dirOut: PointF, faceDown: PointF): PointF {
        var nx = -dirOut.y
        var ny = dirOut.x
        if (nx * faceDown.x + ny * faceDown.y > 0f) {
            nx = -nx
            ny = -ny
        }
        return PointF(nx, ny)
    }

    private fun getAlphaMask(@DrawableRes resId: Int): Bitmap? {
        alphaMaskCache[resId]?.let { if (!it.isRecycled) return it }
        val decoded = BitmapFactory.decodeResource(context.resources, resId) ?: return null
        val w = decoded.width
        val h = decoded.height
        val pixels = IntArray(w * h)
        decoded.getPixels(pixels, 0, w, 0, 0, w, h)
        val alphaBytes = ByteArray(w * h)
        val hasAlpha = decoded.hasAlpha()
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 77 + g * 150 + b * 29) ushr 8
            val finalAlpha = if (hasAlpha && a < 255) min(a, max(lum, a)) else lum
            alphaBytes[i] = finalAlpha.coerceIn(0, 255).toByte()
        }
        val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        mask.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(alphaBytes))
        if (decoded !== mask) decoded.recycle()
        alphaMaskCache[resId] = mask
        return mask
    }

    private fun getRgbaBitmap(@DrawableRes resId: Int): Bitmap? {
        rgbaBitmapCache[resId]?.let { if (!it.isRecycled) return it }
        val decoded = BitmapFactory.decodeResource(context.resources, resId) ?: return null
        rgbaBitmapCache[resId] = decoded
        return decoded
    }

    private fun createFastBlurredRegion(
        source: Bitmap,
        left: Int,
        top: Int,
        width: Int,
        height: Int,
        strength: Float
    ): Bitmap {
        val scale = (0.16f + (1f - strength) * 0.14f).coerceIn(0.10f, 0.30f)
        val sw = (width * scale).roundToInt().coerceAtLeast(16)
        val sh = (height * scale).roundToInt().coerceAtLeast(16)
        val crop = Bitmap.createBitmap(source, left, top, width, height)
        val small = Bitmap.createScaledBitmap(crop, sw, sh, true)
        if (crop !== small) crop.recycle()

        val pixels = IntArray(sw * sh)
        val temp = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        val radius = (1 + (strength * 2.5f).roundToInt()).coerceIn(1, 4)

        repeat(2) {
            for (y in 0 until sh) {
                val rowOff = y * sw
                for (x in 0 until sw) {
                    var r = 0; var g = 0; var b = 0; var cnt = 0
                    val x0 = max(0, x - radius)
                    val x1 = min(sw - 1, x + radius)
                    for (kx in x0..x1) {
                        val c = pixels[rowOff + kx]
                        r += (c ushr 16) and 0xFF
                        g += (c ushr 8) and 0xFF
                        b += c and 0xFF
                        cnt++
                    }
                    temp[rowOff + x] = (0xFF shl 24) or ((r / cnt) shl 16) or ((g / cnt) shl 8) or (b / cnt)
                }
            }
            for (y in 0 until sh) {
                for (x in 0 until sw) {
                    var r = 0; var g = 0; var b = 0; var cnt = 0
                    val y0 = max(0, y - radius)
                    val y1 = min(sh - 1, y + radius)
                    for (ky in y0..y1) {
                        val c = temp[ky * sw + x]
                        r += (c ushr 16) and 0xFF
                        g += (c ushr 8) and 0xFF
                        b += c and 0xFF
                        cnt++
                    }
                    pixels[y * sw + x] = (0xFF shl 24) or ((r / cnt) shl 16) or ((g / cnt) shl 8) or (b / cnt)
                }
            }
        }
        small.setPixels(pixels, 0, sw, 0, 0, sw, sh)
        return small
    }
}
