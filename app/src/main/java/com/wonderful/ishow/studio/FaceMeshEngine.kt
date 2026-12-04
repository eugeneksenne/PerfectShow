package com.wonderful.ishow.studio

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.facemesh.FaceMesh
import com.google.mlkit.vision.facemesh.FaceMeshDetection
import com.google.mlkit.vision.facemesh.FaceMeshDetector
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.hypot

data class EyeGeometry(
    val contour: List<PointF>,
    val upperLid: List<PointF>, // Ordered innerCorner -> outerCorner
    val lowerLid: List<PointF>, // Ordered innerCorner -> outerCorner
    val innerCorner: PointF,
    val outerCorner: PointF,
    val center: PointF,
    val width: Float,
    val height: Float,
    val irisRadius: Float
)

data class BrowGeometry(
    val polygon: List<PointF>,
    val upperArc: List<PointF>, // Ordered inner -> outer tail
    val lowerArc: List<PointF>, // Ordered inner -> outer tail
    val innerPoint: PointF,
    val peakPoint: PointF,
    val outerTail: PointF
)

data class FaceAnalysis(
    val boundingBox: RectF,
    val faceOval: List<PointF>,
    val eyeA: EyeGeometry, // Subject's left or viewer's left
    val eyeB: EyeGeometry, // Opposite eye
    val browA: BrowGeometry?,
    val browB: BrowGeometry?,
    val outerLipPolygon: List<PointF>,
    val innerMouthPolygon: List<PointF>,
    val upperLipTopArc: List<PointF>,
    val lowerLipBottomArc: List<PointF>,
    val mouthLeft: PointF,
    val mouthRight: PointF,
    val noseBridge: List<PointF>,
    val noseTip: PointF,
    val faceCenter: PointF,
    val faceRight: PointF, // Unit vector from eyeA -> eyeB
    val faceDown: PointF,  // Unit vector perpendicular toward chin
    val interOcularDist: Float,
    val meshPoints: List<PointF> = emptyList(),
    val meshTriangles: List<IntArray> = emptyList()
)

class FaceMeshEngine {

    val meshDetector: FaceMeshDetector = FaceMeshDetection.getClient(
        FaceMeshDetectorOptions.Builder()
            .setUseCase(FaceMeshDetectorOptions.FACE_MESH)
            .build()
    )

    private val contourDetector: FaceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
    )

    suspend fun detectBitmap(bitmap: Bitmap): FaceAnalysis? {
        val image = InputImage.fromBitmap(bitmap, 0)
        val meshList = detectFaceMesh(image)
        val primaryMesh = meshList.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        if (primaryMesh != null) {
            fromFaceMesh(primaryMesh)?.let { return it }
        }
        val faces = detectFaceContours(image)
        val primaryFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        return primaryFace?.let { fromMlKitFace(it) }
    }

    private suspend fun detectFaceMesh(image: InputImage): List<FaceMesh> =
        suspendCancellableCoroutine { cont ->
            meshDetector.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private suspend fun detectFaceContours(image: InputImage): List<com.google.mlkit.vision.face.Face> =
        suspendCancellableCoroutine { cont ->
            contourDetector.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    fun fromFaceMesh(mesh: FaceMesh): FaceAnalysis? {
        val faceOval = mesh.getPoints(FaceMesh.FACE_OVAL).map { PointF(it.position.x, it.position.y) }
        val eyeAPts = mesh.getPoints(FaceMesh.LEFT_EYE).map { PointF(it.position.x, it.position.y) }
        val eyeBPts = mesh.getPoints(FaceMesh.RIGHT_EYE).map { PointF(it.position.x, it.position.y) }
        val browATop = mesh.getPoints(FaceMesh.LEFT_EYEBROW_TOP).map { PointF(it.position.x, it.position.y) }
        val browABot = mesh.getPoints(FaceMesh.LEFT_EYEBROW_BOTTOM).map { PointF(it.position.x, it.position.y) }
        val browBTop = mesh.getPoints(FaceMesh.RIGHT_EYEBROW_TOP).map { PointF(it.position.x, it.position.y) }
        val browBBot = mesh.getPoints(FaceMesh.RIGHT_EYEBROW_BOTTOM).map { PointF(it.position.x, it.position.y) }
        val upperLipTop = mesh.getPoints(FaceMesh.UPPER_LIP_TOP).map { PointF(it.position.x, it.position.y) }
        val upperLipBot = mesh.getPoints(FaceMesh.UPPER_LIP_BOTTOM).map { PointF(it.position.x, it.position.y) }
        val lowerLipTop = mesh.getPoints(FaceMesh.LOWER_LIP_TOP).map { PointF(it.position.x, it.position.y) }
        val lowerLipBot = mesh.getPoints(FaceMesh.LOWER_LIP_BOTTOM).map { PointF(it.position.x, it.position.y) }
        val noseBridge = mesh.getPoints(FaceMesh.NOSE_BRIDGE).map { PointF(it.position.x, it.position.y) }

        val allMeshPts = mesh.allPoints.map { PointF(it.position.x, it.position.y) }
        val triangles = mesh.allTriangles.mapNotNull { tri ->
            val pts = tri.allPoints
            if (pts.size == 3) intArrayOf(pts[0].index, pts[1].index, pts[2].index) else null
        }

        return buildAnalysis(
            boundingBox = RectF(mesh.boundingBox),
            faceOval = faceOval,
            eyeAPts = eyeAPts,
            eyeBPts = eyeBPts,
            browATop = browATop,
            browABot = browABot,
            browBTop = browBTop,
            browBBot = browBBot,
            upperLipTop = upperLipTop,
            upperLipBot = upperLipBot,
            lowerLipTop = lowerLipTop,
            lowerLipBot = lowerLipBot,
            noseBridge = noseBridge,
            meshPoints = allMeshPts,
            meshTriangles = triangles
        )
    }

    private fun fromMlKitFace(face: com.google.mlkit.vision.face.Face): FaceAnalysis? {
        fun pts(type: Int): List<PointF> =
            face.getContour(type)?.points?.map { PointF(it.x, it.y) } ?: emptyList()

        return buildAnalysis(
            boundingBox = RectF(face.boundingBox),
            faceOval = pts(FaceContour.FACE),
            eyeAPts = pts(FaceContour.LEFT_EYE),
            eyeBPts = pts(FaceContour.RIGHT_EYE),
            browATop = pts(FaceContour.LEFT_EYEBROW_TOP),
            browABot = pts(FaceContour.LEFT_EYEBROW_BOTTOM),
            browBTop = pts(FaceContour.RIGHT_EYEBROW_TOP),
            browBBot = pts(FaceContour.RIGHT_EYEBROW_BOTTOM),
            upperLipTop = pts(FaceContour.UPPER_LIP_TOP),
            upperLipBot = pts(FaceContour.UPPER_LIP_BOTTOM),
            lowerLipTop = pts(FaceContour.LOWER_LIP_TOP),
            lowerLipBot = pts(FaceContour.LOWER_LIP_BOTTOM),
            noseBridge = pts(FaceContour.NOSE_BRIDGE),
            meshPoints = emptyList(),
            meshTriangles = emptyList()
        )
    }

    private fun buildAnalysis(
        boundingBox: RectF,
        faceOval: List<PointF>,
        eyeAPts: List<PointF>,
        eyeBPts: List<PointF>,
        browATop: List<PointF>,
        browABot: List<PointF>,
        browBTop: List<PointF>,
        browBBot: List<PointF>,
        upperLipTop: List<PointF>,
        upperLipBot: List<PointF>,
        lowerLipTop: List<PointF>,
        lowerLipBot: List<PointF>,
        noseBridge: List<PointF>,
        meshPoints: List<PointF>,
        meshTriangles: List<IntArray>
    ): FaceAnalysis? {
        if (eyeAPts.size < 4 || eyeBPts.size < 4 || upperLipTop.size < 3 || lowerLipBot.size < 3) {
            return null
        }

        val centerA = centroid(eyeAPts)
        val centerB = centroid(eyeBPts)
        val rawDx = centerB.x - centerA.x
        val rawDy = centerB.y - centerA.y
        val interOcular = hypot(rawDx, rawDy).coerceAtLeast(12f)

        // Ensure faceRight always points from eyeA -> eyeB, and faceDown points toward mouth/chin
        val dirX = rawDx / interOcular
        val dirY = rawDy / interOcular
        var downX = -dirY
        var downY = dirX

        val mouthCentroid = centroid(upperLipTop + lowerLipBot)
        val eyeMid = PointF((centerA.x + centerB.x) * 0.5f, (centerA.y + centerB.y) * 0.5f)
        if ((mouthCentroid.x - eyeMid.x) * downX + (mouthCentroid.y - eyeMid.y) * downY < 0f) {
            downX = -downX
            downY = -downY
        }
        val faceRight = PointF(dirX, dirY)
        val faceDown = PointF(downX, downY)

        val noseTip = noseBridge.lastOrNull() ?: PointF(
            eyeMid.x + faceDown.x * interOcular * 0.45f,
            eyeMid.y + faceDown.y * interOcular * 0.45f
        )
        val faceCenter = PointF(
            (eyeMid.x + mouthCentroid.x) * 0.5f,
            (eyeMid.y + mouthCentroid.y) * 0.5f
        )

        val eyeA = buildEyeGeometry(eyeAPts, centerB, faceRight, faceDown)
        val eyeB = buildEyeGeometry(eyeBPts, centerA, faceRight, faceDown)

        val browA = buildBrowGeometry(browATop, browABot, eyeA.innerCorner, eyeA.outerCorner, faceRight, faceDown)
        val browB = buildBrowGeometry(browBTop, browBBot, eyeB.innerCorner, eyeB.outerCorner, faceRight, faceDown)

        val outerLipPolygon = connectContours(upperLipTop, lowerLipBot)
        val innerMouthPolygon = if (upperLipBot.size >= 3 && lowerLipTop.size >= 3) {
            connectContours(upperLipBot, lowerLipTop)
        } else {
            emptyList()
        }

        val lipAll = outerLipPolygon.ifEmpty { upperLipTop + lowerLipBot }
        val mouthLeft = lipAll.minByOrNull { dot(it, faceRight) } ?: upperLipTop.first()
        val mouthRight = lipAll.maxByOrNull { dot(it, faceRight) } ?: upperLipTop.last()

        return FaceAnalysis(
            boundingBox = boundingBox,
            faceOval = faceOval,
            eyeA = eyeA,
            eyeB = eyeB,
            browA = browA,
            browB = browB,
            outerLipPolygon = outerLipPolygon,
            innerMouthPolygon = innerMouthPolygon,
            upperLipTopArc = upperLipTop,
            lowerLipBottomArc = lowerLipBot,
            mouthLeft = mouthLeft,
            mouthRight = mouthRight,
            noseBridge = noseBridge,
            noseTip = noseTip,
            faceCenter = faceCenter,
            faceRight = faceRight,
            faceDown = faceDown,
            interOcularDist = interOcular,
            meshPoints = meshPoints,
            meshTriangles = meshTriangles
        )
    }

    private fun buildEyeGeometry(
        contour: List<PointF>,
        oppositeEyeCenter: PointF,
        faceRight: PointF,
        faceDown: PointF
    ): EyeGeometry {
        val eyeCenter = centroid(contour)
        // Axis pointing from this eye toward the opposite eye (innerward)
        val toOppositeX = oppositeEyeCenter.x - eyeCenter.x
        val toOppositeY = oppositeEyeCenter.y - eyeCenter.y
        val len = hypot(toOppositeX, toOppositeY).coerceAtLeast(1f)
        val innerAxis = PointF(toOppositeX / len, toOppositeY / len)

        val innerCorner = contour.maxBy { dot(it, innerAxis) }
        val outerCorner = contour.minBy { dot(it, innerAxis) }

        val eyeAxisX = outerCorner.x - innerCorner.x
        val eyeAxisY = outerCorner.y - innerCorner.y
        val eyeWidth = hypot(eyeAxisX, eyeAxisY).coerceAtLeast(8f)
        val eyeDir = PointF(eyeAxisX / eyeWidth, eyeAxisY / eyeWidth)

        // Classify contour points into upper vs lower eyelid relative to the inner-outer line
        val upper = mutableListOf<PointF>()
        val lower = mutableListOf<PointF>()
        for (pt in contour) {
            val relX = pt.x - innerCorner.x
            val relY = pt.y - innerCorner.y
            val projAlong = relX * eyeDir.x + relY * eyeDir.y
            val projDown = relX * faceDown.x + relY * faceDown.y
            // Compare with line between innerCorner and outerCorner
            val lineDown = (projAlong / eyeWidth) *
                ((outerCorner.x - innerCorner.x) * faceDown.x + (outerCorner.y - innerCorner.y) * faceDown.y)
            if (projDown <= lineDown + 0.5f) {
                upper.add(pt)
            } else {
                lower.add(pt)
            }
        }
        val sortedUpper = (listOf(innerCorner) + upper + listOf(outerCorner))
            .distinctBy { "${(it.x * 10).toInt()}_${(it.y * 10).toInt()}" }
            .sortedBy { (it.x - innerCorner.x) * eyeDir.x + (it.y - innerCorner.y) * eyeDir.y }

        val sortedLower = (listOf(innerCorner) + lower + listOf(outerCorner))
            .distinctBy { "${(it.x * 10).toInt()}_${(it.y * 10).toInt()}" }
            .sortedBy { (it.x - innerCorner.x) * eyeDir.x + (it.y - innerCorner.y) * eyeDir.y }

        val upperMid = if (sortedUpper.isNotEmpty()) sortedUpper[sortedUpper.size / 2] else eyeCenter
        val lowerMid = if (sortedLower.isNotEmpty()) sortedLower[sortedLower.size / 2] else eyeCenter
        val eyeHeight = hypot(lowerMid.x - upperMid.x, lowerMid.y - upperMid.y).coerceAtLeast(eyeWidth * 0.18f)
        val irisCenter = PointF((upperMid.x + lowerMid.x) * 0.5f, (upperMid.y + lowerMid.y) * 0.5f)
        val irisRadius = (eyeHeight * 0.56f).coerceIn(eyeWidth * 0.21f, eyeWidth * 0.28f)

        return EyeGeometry(
            contour = contour,
            upperLid = sortedUpper,
            lowerLid = sortedLower,
            innerCorner = innerCorner,
            outerCorner = outerCorner,
            center = irisCenter,
            width = eyeWidth,
            height = eyeHeight,
            irisRadius = irisRadius
        )
    }

    private fun buildBrowGeometry(
        topPts: List<PointF>,
        botPts: List<PointF>,
        eyeInner: PointF,
        eyeOuter: PointF,
        faceRight: PointF,
        faceDown: PointF
    ): BrowGeometry? {
        if (topPts.size < 3) return null
        val eyeVecX = eyeOuter.x - eyeInner.x
        val eyeVecY = eyeOuter.y - eyeInner.y
        val len = hypot(eyeVecX, eyeVecY).coerceAtLeast(1f)
        val innerToOuter = PointF(eyeVecX / len, eyeVecY / len)

        val orderedTop = topPts.sortedBy { (it.x - eyeInner.x) * innerToOuter.x + (it.y - eyeInner.y) * innerToOuter.y }
        val orderedBot = if (botPts.size >= 3) {
            botPts.sortedBy { (it.x - eyeInner.x) * innerToOuter.x + (it.y - eyeInner.y) * innerToOuter.y }
        } else {
            orderedTop.map { PointF(it.x + faceDown.x * len * 0.14f, it.y + faceDown.y * len * 0.14f) }
        }

        val polygon = orderedTop + orderedBot.reversed()
        val innerPoint = orderedTop.first()
        val outerTail = orderedTop.last()
        val peakPoint = orderedTop.minByOrNull { dot(it, faceDown) } ?: orderedTop[orderedTop.size / 2]

        return BrowGeometry(
            polygon = polygon,
            upperArc = orderedTop,
            lowerArc = orderedBot,
            innerPoint = innerPoint,
            peakPoint = peakPoint,
            outerTail = outerTail
        )
    }

    private fun connectContours(a: List<PointF>, b: List<PointF>): List<PointF> {
        if (a.isEmpty()) return b
        if (b.isEmpty()) return a
        val dLastFirst = dist(a.last(), b.first())
        val dLastLast = dist(a.last(), b.last())
        return if (dLastLast <= dLastFirst) {
            a + b.reversed()
        } else {
            a + b
        }
    }

    private fun centroid(pts: List<PointF>): PointF {
        if (pts.isEmpty()) return PointF(0f, 0f)
        var sx = 0f
        var sy = 0f
        for (p in pts) {
            sx += p.x
            sy += p.y
        }
        return PointF(sx / pts.size, sy / pts.size)
    }

    private fun dot(p: PointF, axis: PointF): Float = p.x * axis.x + p.y * axis.y

    private fun dist(a: PointF, b: PointF): Float = hypot(b.x - a.x, b.y - a.y)

    companion object {
        /**
         * Exponential temporal smoothing for jitter-free 60fps Live AR tracking.
         */
        fun smooth(previous: FaceAnalysis?, current: FaceAnalysis, alpha: Float = 0.58f): FaceAnalysis {
            if (previous == null) return current
            // Jump cut if face moved drastically or point count changed
            val jumpDist = hypot(current.faceCenter.x - previous.faceCenter.x, current.faceCenter.y - previous.faceCenter.y)
            if (jumpDist > current.interOcularDist * 0.35f) return current

            fun lerp(a: Float, b: Float) = a + (b - a) * alpha
            fun lerpPt(p1: PointF, p2: PointF) = PointF(lerp(p1.x, p2.x), lerp(p1.y, p2.y))
            fun lerpList(l1: List<PointF>, l2: List<PointF>): List<PointF> {
                if (l1.size != l2.size) return l2
                return l1.indices.map { i -> lerpPt(l1[i], l2[i]) }
            }

            fun smoothEye(e1: EyeGeometry, e2: EyeGeometry): EyeGeometry = e2.copy(
                contour = lerpList(e1.contour, e2.contour),
                upperLid = lerpList(e1.upperLid, e2.upperLid),
                lowerLid = lerpList(e1.lowerLid, e2.lowerLid),
                innerCorner = lerpPt(e1.innerCorner, e2.innerCorner),
                outerCorner = lerpPt(e1.outerCorner, e2.outerCorner),
                center = lerpPt(e1.center, e2.center),
                width = lerp(e1.width, e2.width),
                height = lerp(e1.height, e2.height),
                irisRadius = lerp(e1.irisRadius, e2.irisRadius)
            )

            fun smoothBrow(b1: BrowGeometry?, b2: BrowGeometry?): BrowGeometry? {
                if (b1 == null || b2 == null) return b2
                return b2.copy(
                    polygon = lerpList(b1.polygon, b2.polygon),
                    upperArc = lerpList(b1.upperArc, b2.upperArc),
                    lowerArc = lerpList(b1.lowerArc, b2.lowerArc),
                    innerPoint = lerpPt(b1.innerPoint, b2.innerPoint),
                    peakPoint = lerpPt(b1.peakPoint, b2.peakPoint),
                    outerTail = lerpPt(b1.outerTail, b2.outerTail)
                )
            }

            return current.copy(
                faceOval = lerpList(previous.faceOval, current.faceOval),
                eyeA = smoothEye(previous.eyeA, current.eyeA),
                eyeB = smoothEye(previous.eyeB, current.eyeB),
                browA = smoothBrow(previous.browA, current.browA),
                browB = smoothBrow(previous.browB, current.browB),
                outerLipPolygon = lerpList(previous.outerLipPolygon, current.outerLipPolygon),
                innerMouthPolygon = lerpList(previous.innerMouthPolygon, current.innerMouthPolygon),
                upperLipTopArc = lerpList(previous.upperLipTopArc, current.upperLipTopArc),
                lowerLipBottomArc = lerpList(previous.lowerLipBottomArc, current.lowerLipBottomArc),
                mouthLeft = lerpPt(previous.mouthLeft, current.mouthLeft),
                mouthRight = lerpPt(previous.mouthRight, current.mouthRight),
                noseBridge = lerpList(previous.noseBridge, current.noseBridge),
                noseTip = lerpPt(previous.noseTip, current.noseTip),
                faceCenter = lerpPt(previous.faceCenter, current.faceCenter),
                interOcularDist = lerp(previous.interOcularDist, current.interOcularDist),
                meshPoints = lerpList(previous.meshPoints, current.meshPoints)
            )
        }
    }
}
