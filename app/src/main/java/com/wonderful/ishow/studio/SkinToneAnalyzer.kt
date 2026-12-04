package com.wonderful.ishow.studio

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

enum class SkinDepth(val label: String) {
    PORCELAIN("Porcelain"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    TAN("Tan"),
    RICH("Rich"),
    DEEP("Deep")
}

enum class SkinUndertone(val label: String, val summary: String) {
    COOL("Cool Rose", "Rosy & blue-pink undertones shine in berry, ruby, and mauve tones."),
    NEUTRAL("Neutral", "Balanced undertones harmonize effortlessly with soft rose, mocha, and classic red."),
    WARM("Warm Golden", "Golden-peach undertones glow in terracotta, coral, bronze, and caramel."),
    OLIVE("Olive Neutral", "Muted golden-green undertones elevate spiced plum, rosewood, and champagne.")
}

data class ToneAnalysisResult(
    val depth: SkinDepth,
    val undertone: SkinUndertone,
    val itaAngle: Float,
    val contrastLabel: String,
    val matchedFoundationColor: Color,
    val matchedConcealerColor: Color,
    val recommendedLookIds: List<String>,
    val matchScorePercent: Int
)

object SkinToneAnalyzer {

    fun analyze(bitmap: Bitmap, analysis: FaceAnalysis): ToneAnalysisResult {
        val samplePoints = buildSamplePoints(analysis)
        var sumL = 0.0
        var sumA = 0.0
        var sumB = 0.0
        var sumR = 0.0
        var sumG = 0.0
        var sumBlue = 0.0
        var count = 0

        for (pt in samplePoints) {
            val x = pt.x.roundToInt().coerceIn(0, bitmap.width - 1)
            val y = pt.y.roundToInt().coerceIn(0, bitmap.height - 1)
            val px = bitmap.getPixel(x, y)
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val lab = rgbToLab(r, g, b)
            // Ignore blown specular whites or deep dark hair/shadows
            if (lab[0] in 18.0..92.0) {
                sumL += lab[0]
                sumA += lab[1]
                sumB += lab[2]
                sumR += r
                sumG += g
                sumBlue += b
                count++
            }
        }

        if (count == 0) {
            return ToneAnalysisResult(
                depth = SkinDepth.MEDIUM,
                undertone = SkinUndertone.NEUTRAL,
                itaAngle = 32f,
                contrastLabel = "Medium Contrast",
                matchedFoundationColor = Color(0xFFD6AE92),
                matchedConcealerColor = Color(0xFFE6C6AF),
                recommendedLookIds = listOf("quiet_luxury", "parisian_red"),
                matchScorePercent = 94
            )
        }

        val avgL = (sumL / count).toFloat()
        val avgA = (sumA / count).toFloat()
        val avgB = (sumB / count).toFloat()

        // ITA° = arctan((L* - 50) / b*) * 180 / PI
        val ita = (atan2((avgL - 50f).toDouble(), avgB.coerceAtLeast(1f).toDouble()) * 180.0 / PI).toFloat()
        val depth = when {
            ita > 55f -> SkinDepth.PORCELAIN
            ita > 41f -> SkinDepth.LIGHT
            ita > 28f -> SkinDepth.MEDIUM
            ita > 10f -> SkinDepth.TAN
            ita > -30f -> SkinDepth.RICH
            else -> SkinDepth.DEEP
        }

        // Undertone from a* (red-green) vs b* (yellow-blue) chromaticity
        val ratio = avgB / avgA.coerceAtLeast(2f)
        val undertone = when {
            ratio > 1.85f && avgB > 18f -> SkinUndertone.WARM
            avgA > 13f && ratio < 1.28f -> SkinUndertone.COOL
            avgA < 11.5f && ratio in 1.25f..1.85f -> SkinUndertone.OLIVE
            else -> SkinUndertone.NEUTRAL
        }

        // Contrast check between cheek lightness and brow area lightness
        val browLum = sampleBrowLightness(bitmap, analysis)
        val contrastDiff = (avgL - browLum).coerceAtLeast(0f)
        val contrastLabel = when {
            contrastDiff > 32f -> "High Contrast"
            contrastDiff > 18f -> "Medium Contrast"
            else -> "Soft Contrast"
        }

        val rAvg = (sumR / count).roundToInt().coerceIn(0, 255)
        val gAvg = (sumG / count).roundToInt().coerceIn(0, 255)
        val bAvg = (sumBlue / count).roundToInt().coerceIn(0, 255)

        val foundation = Color(rAvg, gAvg, bAvg)
        val concealer = Color(
            red = (rAvg + 22).coerceAtMost(255),
            green = (gAvg + 18).coerceAtMost(255),
            blue = (bAvg + 15).coerceAtMost(255)
        )

        val recommendedLooks = when (undertone) {
            SkinUndertone.WARM -> listOf("espresso_glam", "seoul_glass", "quiet_luxury")
            SkinUndertone.COOL -> listOf("parisian_red", "velvet_berry", "seoul_glass")
            SkinUndertone.OLIVE -> listOf("quiet_luxury", "espresso_glam", "velvet_berry")
            SkinUndertone.NEUTRAL -> listOf("quiet_luxury", "parisian_red", "seoul_glass")
        }

        val score = (93 + ((count.coerceAtMost(30) / 30f) * 6f)).roundToInt().coerceIn(90, 99)

        return ToneAnalysisResult(
            depth = depth,
            undertone = undertone,
            itaAngle = ita,
            contrastLabel = contrastLabel,
            matchedFoundationColor = foundation,
            matchedConcealerColor = concealer,
            recommendedLookIds = recommendedLooks,
            matchScorePercent = score
        )
    }

    fun scoreLookMatch(look: CuratedLook, tone: ToneAnalysisResult?): Int {
        if (tone == null) return 92
        val idx = tone.recommendedLookIds.indexOf(look.id)
        return when (idx) {
            0 -> 99
            1 -> 96
            2 -> 93
            else -> if (look.id == "bare") 95 else 89
        }
    }

    private fun buildSamplePoints(analysis: FaceAnalysis): List<PointF> {
        val d = analysis.interOcularDist
        val r = analysis.faceRight
        val down = analysis.faceDown
        val pts = mutableListOf<PointF>()

        // Sample left/right cheek grids + forehead center (safe from eyes/brows/lips)
        val anchors = listOf(
            PointF(analysis.eyeA.center.x - r.x * d * 0.05f + down.x * d * 0.48f, analysis.eyeA.center.y - r.y * d * 0.05f + down.y * d * 0.48f),
            PointF(analysis.eyeB.center.x + r.x * d * 0.05f + down.x * d * 0.48f, analysis.eyeB.center.y + r.y * d * 0.05f + down.y * d * 0.48f),
            PointF(
                (analysis.eyeA.center.x + analysis.eyeB.center.x) * 0.5f - down.x * d * 0.45f,
                (analysis.eyeA.center.y + analysis.eyeB.center.y) * 0.5f - down.y * d * 0.45f
            )
        )
        for (a in anchors) {
            for (dx in -1..1) {
                for (dy in -1..1) {
                    val step = d * 0.06f
                    pts.add(PointF(a.x + dx * step, a.y + dy * step))
                }
            }
        }
        return pts
    }

    private fun sampleBrowLightness(bitmap: Bitmap, analysis: FaceAnalysis): Float {
        val pts = listOfNotNull(analysis.browA?.peakPoint, analysis.browB?.peakPoint)
        if (pts.isEmpty()) return 30f
        var sum = 0.0
        for (p in pts) {
            val x = p.x.roundToInt().coerceIn(0, bitmap.width - 1)
            val y = p.y.roundToInt().coerceIn(0, bitmap.height - 1)
            val px = bitmap.getPixel(x, y)
            sum += rgbToLab((px ushr 16) and 0xFF, (px ushr 8) and 0xFF, px and 0xFF)[0]
        }
        return (sum / pts.size).toFloat()
    }

    private fun rgbToLab(r8: Int, g8: Int, b8: Int): DoubleArray {
        fun lin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = lin(r8)
        val g = lin(g8)
        val b = lin(b8)

        // sRGB -> XYZ (D65)
        val x = (r * 0.4124564 + g * 0.3575761 + b * 0.1804375) / 0.95047
        val y = (r * 0.2126729 + g * 0.7151522 + b * 0.0721750) / 1.00000
        val z = (r * 0.0193339 + g * 0.1191920 + b * 0.9503041) / 1.08883

        fun f(t: Double): Double = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
        val fx = f(x)
        val fy = f(y)
        val fz = f(z)

        val lStar = 116.0 * fy - 16.0
        val aStar = 500.0 * (fx - fy)
        val bStar = 200.0 * (fy - fz)
        return doubleArrayOf(lStar, aStar, bStar)
    }
}
