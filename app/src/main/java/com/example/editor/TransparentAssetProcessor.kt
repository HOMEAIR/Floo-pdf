package com.example.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class AssetKind(val title: String, val folderName: String, val defaultLabel: String) {
    STAMP("Stamp", "custom_stamps", "Custom Stamp"),
    SIGNATURE("Signature", "custom_signatures", "My Signature")
}

enum class BgRemovalMode(val label: String) {
    SMART_PAPER("Smart Paper"),
    COLOR_KEY("Color BG"),
    KEEP_ORIGINAL("Original")
}

enum class AssetInkMode(val label: String, val tintArgb: Int?) {
    ORIGINAL("Original", null),
    DEEP_BLACK("Black Ink", 0xFF111827.toInt()),
    ROYAL_BLUE("Blue Ink", 0xFF1D4ED8.toInt()),
    STAMP_RED("Red Seal", 0xFFDC2626.toInt()),
    EMERALD_INK("Green Seal", 0xFF15803D.toInt()),
    VIOLET_INK("Purple Seal", 0xFF6D28D9.toInt())
}

data class AssetBrushStroke(
    val points: List<Pair<Float, Float>>,
    val radiusNorm: Float,
    val isRestore: Boolean = false
)

data class AssetRefineConfig(
    val bgMode: BgRemovalMode = BgRemovalMode.SMART_PAPER,
    val threshold: Float = 0.56f,
    val edgeSoftness: Float = 0.26f,
    val inkBoldness: Float = 1.18f,
    val inkMode: AssetInkMode = AssetInkMode.ORIGINAL,
    val rotationDegrees: Int = 0,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val despeckleClean: Boolean = true,
    val autoTrimMargins: Boolean = true,
    val brushStrokes: List<AssetBrushStroke> = emptyList()
)

/**
 * High-Precision On-Device Transparent Background Remover & Ink Refinement Engine
 * for uploaded PDF Stamps, Official Seals, and Handwritten Signatures.
 *
 * Uses local illumination paper estimation (kills uneven phone camera shadows),
 * chroma-aware ink matting (preserves red/blue/multi-color seals & stamps),
 * edge RGB color decontamination (eliminates white halos on dark/sepia pages),
 * despeckle noise removal, manual Erase/Restore brushes, and automatic alpha bounding-box trim.
 */
object TransparentAssetProcessor {

    const val IMAGE_PREFIX = "IMG:"

    fun isImageEncoded(value: String): Boolean = value.startsWith(IMAGE_PREFIX)

    fun extractImagePath(value: String): String = value.removePrefix(IMAGE_PREFIX)

    fun decodeUriForEditor(context: Context, uri: Uri, maxDimPx: Int = 1400): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val largest = max(w, h)
                    if (largest > maxDimPx) {
                        val scale = maxDimPx.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                val rawW = boundsOpts.outWidth.coerceAtLeast(1)
                val rawH = boundsOpts.outHeight.coerceAtLeast(1)
                var sampleSize = 1
                while (max(rawW / sampleSize, rawH / sampleSize) > maxDimPx * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return null
                downscaleIfNeeded(decoded, maxDimPx)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun downscaleIfNeeded(src: Bitmap, maxDimPx: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDimPx) {
            return if (src.config == Bitmap.Config.ARGB_8888) src
            else src.copy(Bitmap.Config.ARGB_8888, false)
        }
        val scale = maxDimPx.toFloat() / largest.toFloat()
        val w = (src.width * scale).roundToInt().coerceAtLeast(1)
        val h = (src.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    /**
     * Runs the full background removal, ink refinement, manual erase/restore brush mask,
     * despeckle cleanup, and optional auto-trim bounding box crop.
     */
    fun processTransparentAsset(
        source: Bitmap,
        config: AssetRefineConfig,
        applyAutoTrim: Boolean = false
    ): Bitmap {
        // 1. Apply rotation + normalized user crop
        val oriented = applyRotateAndCrop(source, config)
        val w = oriented.width.coerceAtLeast(1)
        val h = oriented.height.coerceAtLeast(1)

        val srcPixels = IntArray(w * h)
        oriented.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)

        when (config.bgMode) {
            BgRemovalMode.KEEP_ORIGINAL -> {
                applyKeepOriginalWithInkEnhancement(srcPixels, outPixels, config)
            }
            BgRemovalMode.SMART_PAPER -> {
                applySmartPaperMatte(srcPixels, outPixels, w, h, config)
            }
            BgRemovalMode.COLOR_KEY -> {
                applyColorKeyMatte(srcPixels, outPixels, w, h, config)
            }
        }

        // 2. Despeckle isolated paper-grain noise specks (skip in KEEP_ORIGINAL)
        if (config.despeckleClean && config.bgMode != BgRemovalMode.KEEP_ORIGINAL && w >= 6 && h >= 6) {
            despeckleIsolatedPixels(outPixels, w, h)
        }

        // 3. Apply Manual Erase & Restore Brush Strokes (user pixel-level refinement)
        if (config.brushStrokes.isNotEmpty()) {
            applyBrushMasks(srcPixels, outPixels, w, h, config)
        }

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(outPixels, 0, w, 0, 0, w, h)

        // 4. Optional Auto-Trim empty transparent margins (always applied on final save when enabled)
        return if (applyAutoTrim && config.autoTrimMargins) {
            autoTrimTransparentBounds(result)
        } else {
            result
        }
    }

    private fun applyRotateAndCrop(source: Bitmap, config: AssetRefineConfig): Bitmap {
        val rot = ((config.rotationDegrees % 360) + 360) % 360
        val rotated = if (rot != 0) {
            val m = Matrix().apply { postRotate(rot.toFloat()) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        } else {
            source
        }

        val cl = config.cropLeft.coerceIn(0f, 0.85f)
        val ct = config.cropTop.coerceIn(0f, 0.85f)
        val cr = config.cropRight.coerceIn(cl + 0.10f, 1f)
        val cb = config.cropBottom.coerceIn(ct + 0.10f, 1f)

        val x = (cl * rotated.width).roundToInt().coerceIn(0, (rotated.width - 2).coerceAtLeast(0))
        val y = (ct * rotated.height).roundToInt().coerceIn(0, (rotated.height - 2).coerceAtLeast(0))
        val cw = ((cr - cl) * rotated.width).roundToInt().coerceIn(2, rotated.width - x)
        val ch = ((cb - ct) * rotated.height).roundToInt().coerceIn(2, rotated.height - y)

        if (x == 0 && y == 0 && cw == rotated.width && ch == rotated.height) {
            return if (rotated.config == Bitmap.Config.ARGB_8888) rotated
            else rotated.copy(Bitmap.Config.ARGB_8888, false)
        }
        return Bitmap.createBitmap(rotated, x, y, cw, ch)
    }

    private fun applyKeepOriginalWithInkEnhancement(
        src: IntArray,
        dst: IntArray,
        config: AssetRefineConfig
    ) {
        val tint = config.inkMode.tintArgb
        val tr = if (tint != null) Color.red(tint) else 0
        val tg = if (tint != null) Color.green(tint) else 0
        val tb = if (tint != null) Color.blue(tint) else 0
        val gamma = (1f / config.inkBoldness.coerceIn(0.65f, 2.2f))

        for (i in src.indices) {
            val p = src[i]
            val a = Color.alpha(p)
            if (a == 0) {
                dst[i] = 0
                continue
            }
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            if (tint != null) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                val inkShade = (1f - lum).pow(gamma).coerceIn(0f, 1f)
                val outR = (tr + (255 - tr) * (1f - inkShade) * 0.25f).roundToInt().coerceIn(0, 255)
                val outG = (tg + (255 - tg) * (1f - inkShade) * 0.25f).roundToInt().coerceIn(0, 255)
                val outB = (tb + (255 - tb) * (1f - inkShade) * 0.25f).roundToInt().coerceIn(0, 255)
                dst[i] = Color.argb(a, outR, outG, outB)
            } else {
                val outR = ((r / 255f).pow(gamma) * 255f).roundToInt().coerceIn(0, 255)
                val outG = ((g / 255f).pow(gamma) * 255f).roundToInt().coerceIn(0, 255)
                val outB = ((b / 255f).pow(gamma) * 255f).roundToInt().coerceIn(0, 255)
                dst[i] = Color.argb(a, outR, outG, outB)
            }
        }
    }

    /**
     * Studio-grade adaptive paper & shadow remover:
     * Computes a local background illumination map (85th-percentile regional paper RGB),
     * separates both dark ink AND colorful rubber-stamp pigment from uneven phone shadows,
     * applies smooth anti-aliased alpha feathering, and decontaminates white edge halos!
     */
    private fun applySmartPaperMatte(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        config: AssetRefineConfig
    ) {
        // Build coarse local paper illumination grid (max 24x24 cells)
        val gridW = min(24, max(4, w / 28))
        val gridH = min(24, max(4, h / 28))
        val cellR = FloatArray(gridW * gridH)
        val cellG = FloatArray(gridW * gridH)
        val cellB = FloatArray(gridW * gridH)

        val borderBg = estimateBorderBackgroundRgb(src, w, h)
        val globalBgR = borderBg[0]
        val globalBgG = borderBg[1]
        val globalBgB = borderBg[2]

        val lumaSample = FloatArray(64)
        val rSample = FloatArray(64)
        val gSample = FloatArray(64)
        val bSample = FloatArray(64)

        for (gy in 0 until gridH) {
            val y0 = (gy * h) / gridH
            val y1 = (((gy + 1) * h) / gridH).coerceAtLeast(y0 + 1)
            for (gx in 0 until gridW) {
                val x0 = (gx * w) / gridW
                val x1 = (((gx + 1) * w) / gridW).coerceAtLeast(x0 + 1)

                var count = 0
                val stepY = max(1, (y1 - y0) / 8)
                val stepX = max(1, (x1 - x0) / 8)
                var yy = y0
                while (yy < y1 && count < 64) {
                    var xx = x0
                    while (xx < x1 && count < 64) {
                        val px = src[yy * w + xx]
                        if (Color.alpha(px) > 200) {
                            val pr = Color.red(px).toFloat()
                            val pg = Color.green(px).toFloat()
                            val pb = Color.blue(px).toFloat()
                            lumaSample[count] = 0.299f * pr + 0.587f * pg + 0.114f * pb
                            rSample[count] = pr
                            gSample[count] = pg
                            bSample[count] = pb
                            count++
                        }
                        xx += stepX
                    }
                    yy += stepY
                }

                val idx = gy * gridW + gx
                if (count >= 4) {
                    // Pick top ~20% brightest pixels in this tile (true local paper tone, ignoring ink strokes!)
                    val sortedIdx = (0 until count).sortedBy { lumaSample[it] }
                    val pickStart = (count * 0.78f).toInt().coerceIn(0, count - 1)
                    var sr = 0f
                    var sg = 0f
                    var sb = 0f
                    var n = 0
                    for (k in pickStart until count) {
                        val si = sortedIdx[k]
                        sr += rSample[si]
                        sg += gSample[si]
                        sb += bSample[si]
                        n++
                    }
                    val localR = sr / n
                    val localG = sg / n
                    val localB = sb / n
                    // Guard against dense solid dark stamp tiles: never let paper estimate drop way below global paper
                    val localLum = 0.299f * localR + 0.587f * localG + 0.114f * localB
                    val globalLum = 0.299f * globalBgR + 0.587f * globalBgG + 0.114f * globalBgB
                    if (localLum < globalLum * 0.62f) {
                        cellR[idx] = globalBgR
                        cellG[idx] = globalBgG
                        cellB[idx] = globalBgB
                    } else {
                        cellR[idx] = localR * 0.80f + globalBgR * 0.20f
                        cellG[idx] = localG * 0.80f + globalBgG * 0.20f
                        cellB[idx] = localB * 0.80f + globalBgB * 0.20f
                    }
                } else {
                    cellR[idx] = globalBgR
                    cellG[idx] = globalBgG
                    cellB[idx] = globalBgB
                }
            }
        }

        // Smooth local paper grid once (3x3 box filter) so transitions are 100% seamless
        val smoothR = FloatArray(gridW * gridH)
        val smoothG = FloatArray(gridW * gridH)
        val smoothB = FloatArray(gridW * gridH)
        for (gy in 0 until gridH) {
            for (gx in 0 until gridW) {
                var sr = 0f; var sg = 0f; var sb = 0f; var cnt = 0
                for (dy in -1..1) {
                    val ny = (gy + dy).coerceIn(0, gridH - 1)
                    for (dx in -1..1) {
                        val nx = (gx + dx).coerceIn(0, gridW - 1)
                        val ni = ny * gridW + nx
                        sr += cellR[ni]; sg += cellG[ni]; sb += cellB[ni]; cnt++
                    }
                }
                val idx = gy * gridW + gx
                smoothR[idx] = sr / cnt
                smoothG[idx] = sg / cnt
                smoothB[idx] = sb / cnt
            }
        }

        // Matte curve parameters
        // Higher threshold => removes more gray/shadow paper (higher lowCut)
        val lowCut = (0.04f + config.threshold.coerceIn(0.05f, 0.95f) * 0.44f)
        val rampWidth = (0.04f + config.edgeSoftness.coerceIn(0.02f, 0.75f) * 0.36f)
        val highCut = (lowCut + rampWidth).coerceAtMost(0.98f)
        val boldness = config.inkBoldness.coerceIn(0.65f, 2.2f)
        val tint = config.inkMode.tintArgb
        val tintR = if (tint != null) Color.red(tint) else 0
        val tintG = if (tint != null) Color.green(tint) else 0
        val tintB = if (tint != null) Color.blue(tint) else 0

        for (y in 0 until h) {
            val fy = (y.toFloat() / h.toFloat()) * (gridH - 1)
            val gy0 = fy.toInt().coerceIn(0, gridH - 1)
            val gy1 = (gy0 + 1).coerceAtMost(gridH - 1)
            val wy = fy - gy0
            val rowOffset = y * w

            for (x in 0 until w) {
                val p = src[rowOffset + x]
                val srcAlpha = Color.alpha(p)
                if (srcAlpha < 8) {
                    dst[rowOffset + x] = 0
                    continue
                }

                val fx = (x.toFloat() / w.toFloat()) * (gridW - 1)
                val gx0 = fx.toInt().coerceIn(0, gridW - 1)
                val gx1 = (gx0 + 1).coerceAtMost(gridW - 1)
                val wx = fx - gx0

                val i00 = gy0 * gridW + gx0
                val i10 = gy0 * gridW + gx1
                val i01 = gy1 * gridW + gx0
                val i11 = gy1 * gridW + gx1

                val pR = bilinear(smoothR[i00], smoothR[i10], smoothR[i01], smoothR[i11], wx, wy)
                val pG = bilinear(smoothG[i00], smoothG[i10], smoothG[i01], smoothG[i11], wx, wy)
                val pB = bilinear(smoothB[i00], smoothB[i10], smoothB[i01], smoothB[i11], wx, wy)

                val r = Color.red(p).toFloat()
                val g = Color.green(p).toFloat()
                val b = Color.blue(p).toFloat()

                val paperLum = (0.299f * pR + 0.587f * pG + 0.114f * pB).coerceAtLeast(64f)
                val pxLum = 0.299f * r + 0.587f * g + 0.114f * b

                // 1) Normalized darkness below local paper
                val darkness = ((paperLum - pxLum) / paperLum).coerceAtLeast(0f)
                // 2) Chroma/color difference from local paper (preserves bright red/blue/green rubber stamps!)
                val dr = r - pR
                val dg = g - pG
                val db = b - pB
                val colorDist = sqrt(0.30f * dr * dr + 0.59f * dg * dg + 0.11f * db * db) / 225f
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val saturationBoost = ((maxCh - minCh) / 255f) * 0.45f

                val inkSignal = max(darkness * 1.24f, colorDist * 1.32f + saturationBoost * 0.40f)
                var alphaF = smoothstep(lowCut, highCut, inkSignal)

                // Boost ink density/boldness smoothly
                if (alphaF > 0f) {
                    alphaF = alphaF.pow(1f / boldness).coerceIn(0f, 1f)
                }
                val finalAlpha = ((alphaF * srcAlpha).roundToInt()).coerceIn(0, 255)
                if (finalAlpha <= 3) {
                    dst[rowOffset + x] = 0
                    continue
                }

                if (tint != null) {
                    // Clean solid ink recolor preserving crisp anti-aliased alpha
                    dst[rowOffset + x] = Color.argb(finalAlpha, tintR, tintG, tintB)
                } else {
                    // Un-premultiply RGB edge decontamination against local paper color => ZERO white halo!
                    val decontamAlpha = alphaF.coerceAtLeast(0.28f)
                    val cleanR = (pR + (r - pR) / decontamAlpha).coerceIn(0f, 255f)
                    val cleanG = (pG + (g - pG) / decontamAlpha).coerceIn(0f, 255f)
                    val cleanB = (pB + (b - pB) / decontamAlpha).coerceIn(0f, 255f)
                    // Subtle ink richness boost for washed-out phone camera stamps
                    val punch = (1f / boldness.coerceIn(0.8f, 1.55f))
                    val outR = ((cleanR / 255f).pow(punch) * 255f).roundToInt().coerceIn(0, 255)
                    val outG = ((cleanG / 255f).pow(punch) * 255f).roundToInt().coerceIn(0, 255)
                    val outB = ((cleanB / 255f).pow(punch) * 255f).roundToInt().coerceIn(0, 255)
                    dst[rowOffset + x] = Color.argb(finalAlpha, outR, outG, outB)
                }
            }
        }
    }

    /**
     * Border-sampled Chroma/Luma Color Key remover:
     * Detects any solid or near-solid backdrop color (white, gray, green, cream, blue)
     * and smoothly keys it out with anti-aliased edge feathering and halo decontamination.
     */
    private fun applyColorKeyMatte(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        config: AssetRefineConfig
    ) {
        val bg = estimateBorderBackgroundRgb(src, w, h)
        val bgR = bg[0]
        val bgG = bg[1]
        val bgB = bg[2]

        val lowCut = (0.04f + config.threshold.coerceIn(0.05f, 0.95f) * 0.56f)
        val ramp = (0.03f + config.edgeSoftness.coerceIn(0.02f, 0.75f) * 0.34f)
        val highCut = (lowCut + ramp).coerceAtMost(0.99f)
        val boldness = config.inkBoldness.coerceIn(0.65f, 2.2f)
        val tint = config.inkMode.tintArgb
        val tintR = if (tint != null) Color.red(tint) else 0
        val tintG = if (tint != null) Color.green(tint) else 0
        val tintB = if (tint != null) Color.blue(tint) else 0

        for (i in src.indices) {
            val p = src[i]
            val srcAlpha = Color.alpha(p)
            if (srcAlpha < 8) {
                dst[i] = 0
                continue
            }
            val r = Color.red(p).toFloat()
            val g = Color.green(p).toFloat()
            val b = Color.blue(p).toFloat()

            val dr = r - bgR
            val dg = g - bgG
            val db = b - bgB
            // Weighted perceptual RGB distance normalized to [0..1]
            val dist = sqrt(2.0f * dr * dr + 4.0f * dg * dg + 3.0f * db * db) / 765f

            var alphaF = smoothstep(lowCut, highCut, dist)
            if (alphaF > 0f) {
                alphaF = alphaF.pow(1f / boldness).coerceIn(0f, 1f)
            }
            val finalAlpha = (alphaF * srcAlpha).roundToInt().coerceIn(0, 255)
            if (finalAlpha <= 3) {
                dst[i] = 0
                continue
            }

            if (tint != null) {
                dst[i] = Color.argb(finalAlpha, tintR, tintG, tintB)
            } else {
                val decontamAlpha = alphaF.coerceAtLeast(0.30f)
                val outR = (bgR + (r - bgR) / decontamAlpha).roundToInt().coerceIn(0, 255)
                val outG = (bgG + (g - bgG) / decontamAlpha).roundToInt().coerceIn(0, 255)
                val outB = (bgB + (b - bgB) / decontamAlpha).roundToInt().coerceIn(0, 255)
                dst[i] = Color.argb(finalAlpha, outR, outG, outB)
            }
        }
    }

    private fun estimateBorderBackgroundRgb(src: IntArray, w: Int, h: Int): FloatArray {
        val rs = ArrayList<Int>(256)
        val gs = ArrayList<Int>(256)
        val bs = ArrayList<Int>(256)

        val stepX = max(1, w / 48)
        val stepY = max(1, h / 48)

        var x = 0
        while (x < w) {
            val topPx = src[x]
            val botPx = src[(h - 1) * w + x]
            if (Color.alpha(topPx) > 200) {
                rs.add(Color.red(topPx)); gs.add(Color.green(topPx)); bs.add(Color.blue(topPx))
            }
            if (Color.alpha(botPx) > 200) {
                rs.add(Color.red(botPx)); gs.add(Color.green(botPx)); bs.add(Color.blue(botPx))
            }
            x += stepX
        }
        var y = 0
        while (y < h) {
            val leftPx = src[y * w]
            val rightPx = src[y * w + (w - 1)]
            if (Color.alpha(leftPx) > 200) {
                rs.add(Color.red(leftPx)); gs.add(Color.green(leftPx)); bs.add(Color.blue(leftPx))
            }
            if (Color.alpha(rightPx) > 200) {
                rs.add(Color.red(rightPx)); gs.add(Color.green(rightPx)); bs.add(Color.blue(rightPx))
            }
            y += stepY
        }

        if (rs.isEmpty()) return floatArrayOf(255f, 255f, 255f)
        rs.sort(); gs.sort(); bs.sort()
        val mid = rs.size / 2
        return floatArrayOf(rs[mid].toFloat(), gs[mid].toFloat(), bs[mid].toFloat())
    }

    /**
     * Removes isolated 1-pixel stray paper-grain specks that have fewer than 2 opaque neighbors.
     */
    private fun despeckleIsolatedPixels(pixels: IntArray, w: Int, h: Int) {
        val alphaCopy = ByteArray(w * h) { i -> ((pixels[i] ushr 24) and 0xFF).toByte() }
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val a = alphaCopy[idx].toInt() and 0xFF
                if (a in 1..210) {
                    var strongNeighbors = 0
                    for (dy in -1..1) {
                        val nRow = (y + dy) * w
                        for (dx in -1..1) {
                            if (dx == 0 && dy == 0) continue
                            val na = alphaCopy[nRow + x + dx].toInt() and 0xFF
                            if (na > 32) strongNeighbors++
                        }
                    }
                    if (strongNeighbors <= 1) {
                        pixels[idx] = 0
                    }
                }
            }
        }
    }

    /**
     * Applies manual Erase (alpha -> 0) and Restore (bring back original pixel) strokes smoothly.
     */
    private fun applyBrushMasks(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        config: AssetRefineConfig
    ) {
        // Render erase/restore channels onto a single ARGB mask bitmap:
        // Red channel = Erase weight (0..255), Green channel = Restore weight (0..255)
        val maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(maskBmp)
        val maxDim = max(w, h).toFloat()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in config.brushStrokes) {
            if (stroke.points.isEmpty()) continue
            val strokePx = (stroke.radiusNorm * maxDim * 2f).coerceIn(6f, maxDim * 0.25f)
            paint.strokeWidth = strokePx
            paint.color = if (stroke.isRestore) Color.rgb(0, 255, 0) else Color.rgb(255, 0, 0)

            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                paint.style = Paint.Style.FILL
                canvas.drawCircle(pt.first * w, pt.second * h, strokePx * 0.5f, paint)
                paint.style = Paint.Style.STROKE
            } else {
                val path = Path()
                path.moveTo(stroke.points[0].first * w, stroke.points[0].second * h)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    path.quadTo(
                        prev.first * w,
                        prev.second * h,
                        (prev.first + curr.first) * 0.5f * w,
                        (prev.second + curr.second) * 0.5f * h
                    )
                }
                val last = stroke.points.last()
                path.lineTo(last.first * w, last.second * h)
                canvas.drawPath(path, paint)
            }
        }

        val maskPixels = IntArray(w * h)
        maskBmp.getPixels(maskPixels, 0, w, 0, 0, w, h)
        maskBmp.recycle()

        val tint = config.inkMode.tintArgb
        val tintR = if (tint != null) Color.red(tint) else 0
        val tintG = if (tint != null) Color.green(tint) else 0
        val tintB = if (tint != null) Color.blue(tint) else 0

        for (i in dst.indices) {
            val mp = maskPixels[i]
            if (Color.alpha(mp) < 12) continue
            val eraseW = Color.red(mp)
            val restoreW = Color.green(mp)
            if (eraseW > restoreW && eraseW > 20) {
                val keepFactor = 1f - (eraseW / 255f)
                val curA = Color.alpha(dst[i])
                val newA = (curA * keepFactor).roundToInt().coerceIn(0, 255)
                dst[i] = if (newA <= 4) 0 else (dst[i] and 0x00FFFFFF) or (newA shl 24)
            } else if (restoreW > 20) {
                val sp = src[i]
                val sa = Color.alpha(sp)
                val outA = max(Color.alpha(dst[i]), (sa * (restoreW / 255f)).roundToInt()).coerceIn(0, 255)
                dst[i] = if (tint != null) {
                    Color.argb(outA, tintR, tintG, tintB)
                } else {
                    Color.argb(outA, Color.red(sp), Color.green(sp), Color.blue(sp))
                }
            }
        }
    }

    /**
     * Automatically trims transparent outer borders down to the tight ink/stamp bounding box
     * with a tiny 2% breathing margin so placement & resizing on PDFs is crisp and centered.
     */
    fun autoTrimTransparentBounds(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val a = (pixels[row + x] ushr 24) and 0xFF
                if (a > 18) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX <= minX || maxY <= minY) return bitmap
        val pad = (max(maxX - minX, maxY - minY) * 0.025f).roundToInt().coerceIn(2, 18)
        val x0 = (minX - pad).coerceAtLeast(0)
        val y0 = (minY - pad).coerceAtLeast(0)
        val x1 = (maxX + pad).coerceAtMost(w - 1)
        val y1 = (maxY + pad).coerceAtMost(h - 1)
        val cropW = (x1 - x0 + 1).coerceAtLeast(2)
        val cropH = (y1 - y0 + 1).coerceAtLeast(2)
        if (x0 == 0 && y0 == 0 && cropW == w && cropH == h) return bitmap
        return Bitmap.createBitmap(bitmap, x0, y0, cropW, cropH)
    }

    fun saveTransparentAssetPng(
        context: Context,
        bitmap: Bitmap,
        kind: AssetKind,
        customName: String
    ): File {
        val dir = File(context.applicationContext.filesDir, kind.folderName).apply { mkdirs() }
        val safeName = customName.trim()
            .ifBlank { kind.defaultLabel }
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .take(32)
        val file = File(dir, "${safeName}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        return file
    }

    fun listCustomStampFiles(context: Context): List<File> {
        val dir = File(context.applicationContext.filesDir, AssetKind.STAMP.folderName)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".png", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun deleteCustomAssetFile(path: String) {
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    private fun bilinear(v00: Float, v10: Float, v01: Float, v11: Float, wx: Float, wy: Float): Float {
        val top = v00 + (v10 - v00) * wx
        val bot = v01 + (v11 - v01) * wx
        return top + (bot - top) * wy
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val denom = (edge1 - edge0).coerceAtLeast(0.0001f)
        val t = ((x - edge0) / denom).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
