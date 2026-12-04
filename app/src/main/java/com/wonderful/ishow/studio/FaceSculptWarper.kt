package com.wonderful.ishow.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import kotlin.math.hypot
import kotlin.math.pow

data class SculptConfig(
    val jawSlim: Float = 0f,     // 0..1
    val eyeEnhance: Float = 0f,  // 0..1
    val noseRefine: Float = 0f,  // 0..1
    val lipPlump: Float = 0f,    // 0..1
    val cheekLift: Float = 0f    // 0..1
) {
    fun isActive(): Boolean =
        jawSlim > 0.01f || eyeEnhance > 0.01f || noseRefine > 0.01f || lipPlump > 0.01f || cheekLift > 0.01f
}

/**
 * Smooth continuous 2D mesh displacement field driving Canvas.drawBitmapMesh
 * AND synchronized FaceAnalysis landmark transformation so all makeup layers
 * remain 100% locked onto sculpted facial features.
 */
object FaceSculptWarper {

    private const val MESH_COLS = 30
    private const val MESH_ROWS = 40

    fun warpBitmap(
        source: Bitmap,
        analysis: FaceAnalysis?,
        sculpt: SculptConfig
    ): Bitmap {
        if (analysis == null || !sculpt.isActive()) return source

        val w = source.width.toFloat()
        val h = source.height.toFloat()
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val field = WarpField(analysis, sculpt)
        val verts = FloatArray((MESH_COLS + 1) * (MESH_ROWS + 1) * 2)
        var idx = 0
        for (row in 0..MESH_ROWS) {
            val y = h * row / MESH_ROWS
            for (col in 0..MESH_COLS) {
                val x = w * col / MESH_COLS
                if (row == 0 || row == MESH_ROWS || col == 0 || col == MESH_COLS) {
                    verts[idx++] = x
                    verts[idx++] = y
                } else {
                    val displaced = field.displace(x, y)
                    verts[idx++] = displaced.x.coerceIn(0f, w)
                    verts[idx++] = displaced.y.coerceIn(0f, h)
                }
            }
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmapMesh(source, MESH_COLS, MESH_ROWS, verts, 0, null, 0, paint)
        return out
    }

    fun warpAnalysis(analysis: FaceAnalysis, sculpt: SculptConfig): FaceAnalysis {
        if (!sculpt.isActive()) return analysis
        val field = WarpField(analysis, sculpt)

        fun mapPt(p: PointF): PointF = field.displace(p.x, p.y)
        fun mapList(pts: List<PointF>): List<PointF> = pts.map(::mapPt)

        fun mapEye(e: EyeGeometry): EyeGeometry {
            val newCenter = mapPt(e.center)
            val newInner = mapPt(e.innerCorner)
            val newOuter = mapPt(e.outerCorner)
            val scaleUp = 1f + sculpt.eyeEnhance * 0.14f
            return e.copy(
                contour = mapList(e.contour),
                upperLid = mapList(e.upperLid),
                lowerLid = mapList(e.lowerLid),
                innerCorner = newInner,
                outerCorner = newOuter,
                center = newCenter,
                width = hypot(newOuter.x - newInner.x, newOuter.y - newInner.y).coerceAtLeast(8f),
                height = e.height * scaleUp,
                irisRadius = e.irisRadius * scaleUp
            )
        }

        fun mapBrow(b: BrowGeometry?): BrowGeometry? = b?.copy(
            polygon = mapList(b.polygon),
            upperArc = mapList(b.upperArc),
            lowerArc = mapList(b.lowerArc),
            innerPoint = mapPt(b.innerPoint),
            peakPoint = mapPt(b.peakPoint),
            outerTail = mapPt(b.outerTail)
        )

        return analysis.copy(
            faceOval = mapList(analysis.faceOval),
            eyeA = mapEye(analysis.eyeA),
            eyeB = mapEye(analysis.eyeB),
            browA = mapBrow(analysis.browA),
            browB = mapBrow(analysis.browB),
            outerLipPolygon = mapList(analysis.outerLipPolygon),
            innerMouthPolygon = mapList(analysis.innerMouthPolygon),
            upperLipTopArc = mapList(analysis.upperLipTopArc),
            lowerLipBottomArc = mapList(analysis.lowerLipBottomArc),
            mouthLeft = mapPt(analysis.mouthLeft),
            mouthRight = mapPt(analysis.mouthRight),
            noseBridge = mapList(analysis.noseBridge),
            noseTip = mapPt(analysis.noseTip),
            faceCenter = mapPt(analysis.faceCenter),
            meshPoints = mapList(analysis.meshPoints)
        )
    }

    private class WarpField(
        private val analysis: FaceAnalysis,
        private val sculpt: SculptConfig
    ) {
        private val d = analysis.interOcularDist
        private val right = analysis.faceRight
        private val down = analysis.faceDown

        private val mouthCenter = PointF(
            (analysis.mouthLeft.x + analysis.mouthRight.x) * 0.5f,
            (analysis.mouthLeft.y + analysis.mouthRight.y) * 0.5f
        )

        // Jaw anchors along lower cheek / mandible
        private val leftJaw = PointF(
            analysis.mouthLeft.x - right.x * d * 0.45f + down.x * d * 0.14f,
            analysis.mouthLeft.y - right.y * d * 0.45f + down.y * d * 0.14f
        )
        private val rightJaw = PointF(
            analysis.mouthRight.x + right.x * d * 0.45f + down.x * d * 0.14f,
            analysis.mouthRight.y + right.y * d * 0.45f + down.y * d * 0.14f
        )

        // Nose alar anchors
        private val noseLeft = PointF(analysis.noseTip.x - right.x * d * 0.22f, analysis.noseTip.y - right.y * d * 0.22f)
        private val noseRight = PointF(analysis.noseTip.x + right.x * d * 0.22f, analysis.noseTip.y + right.y * d * 0.22f)

        // Cheek lift anchors
        private val leftCheek = PointF(
            analysis.eyeA.outerCorner.x + down.x * d * 0.36f,
            analysis.eyeA.outerCorner.y + down.y * d * 0.36f
        )
        private val rightCheek = PointF(
            analysis.eyeB.outerCorner.x + down.x * d * 0.36f,
            analysis.eyeB.outerCorner.y + down.y * d * 0.36f
        )

        fun displace(x: Float, y: Float): PointF {
            var ox = 0f
            var oy = 0f

            // 1. Eye Enlargement (radial expand around each eye center)
            if (sculpt.eyeEnhance > 0.01f) {
                val str = sculpt.eyeEnhance * 0.18f
                val rEye = d * 0.44f
                addRadialScale(x, y, analysis.eyeA.center, rEye, str) { dx, dy -> ox += dx; oy += dy }
                addRadialScale(x, y, analysis.eyeB.center, rEye, str) { dx, dy -> ox += dx; oy += dy }
            }

            // 2. Jaw Slimming (directional pull inward toward lower face center)
            if (sculpt.jawSlim > 0.01f) {
                val str = sculpt.jawSlim * d * 0.13f
                val rJaw = d * 0.65f
                addDirectionalPull(x, y, leftJaw, mouthCenter, rJaw, str) { dx, dy -> ox += dx; oy += dy }
                addDirectionalPull(x, y, rightJaw, mouthCenter, rJaw, str) { dx, dy -> ox += dx; oy += dy }
            }

            // 3. Nose Wing Refine (pull alar wings gently toward nose tip)
            if (sculpt.noseRefine > 0.01f) {
                val str = sculpt.noseRefine * d * 0.075f
                val rNose = d * 0.28f
                addDirectionalPull(x, y, noseLeft, analysis.noseTip, rNose, str) { dx, dy -> ox += dx; oy += dy }
                addDirectionalPull(x, y, noseRight, analysis.noseTip, rNose, str) { dx, dy -> ox += dx; oy += dy }
            }

            // 4. Lip Plump (radial expand around mouth center)
            if (sculpt.lipPlump > 0.01f) {
                val str = sculpt.lipPlump * 0.15f
                val rLip = d * 0.42f
                addRadialScale(x, y, mouthCenter, rLip, str) { dx, dy -> ox += dx; oy += dy }
            }

            // 5. Cheek Lift (upward temple lift along -faceDown)
            if (sculpt.cheekLift > 0.01f) {
                val str = sculpt.cheekLift * d * 0.08f
                val rCheek = d * 0.48f
                val targetL = PointF(leftCheek.x - down.x * d * 0.4f, leftCheek.y - down.y * d * 0.4f)
                val targetR = PointF(rightCheek.x - down.x * d * 0.4f, rightCheek.y - down.y * d * 0.4f)
                addDirectionalPull(x, y, leftCheek, targetL, rCheek, str) { dx, dy -> ox += dx; oy += dy }
                addDirectionalPull(x, y, rightCheek, targetR, rCheek, str) { dx, dy -> ox += dx; oy += dy }
            }

            return PointF(x + ox, y + oy)
        }

        private inline fun addRadialScale(
            x: Float,
            y: Float,
            center: PointF,
            radius: Float,
            strength: Float,
            accumulate: (Float, Float) -> Unit
        ) {
            val dx = x - center.x
            val dy = y - center.y
            val dist = hypot(dx, dy)
            if (dist < radius && dist > 0.001f) {
                val t = 1f - (dist / radius)
                val falloff = t * t * (3f - 2f * t)
                accumulate(dx * strength * falloff, dy * strength * falloff)
            }
        }

        private inline fun addDirectionalPull(
            x: Float,
            y: Float,
            anchor: PointF,
            target: PointF,
            radius: Float,
            maxShift: Float,
            accumulate: (Float, Float) -> Unit
        ) {
            val dist = hypot(x - anchor.x, y - anchor.y)
            if (dist < radius) {
                val dirX = target.x - anchor.x
                val dirY = target.y - anchor.y
                val dirLen = hypot(dirX, dirY).coerceAtLeast(1f)
                val norm = (1f - (dist / radius).pow(2)).pow(2)
                accumulate((dirX / dirLen) * maxShift * norm, (dirY / dirLen) * maxShift * norm)
            }
        }
    }
}
