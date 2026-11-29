package com.example.cv

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.example.domain.model.CvAnalysisResult
import com.example.domain.model.CvKeypoint
import com.example.domain.model.ExtractedPalette
import com.example.domain.model.PhotoSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object BitmapCvAnalyzer {

    private const val ANALYSIS_SIZE = 128
    private const val GRID_COLS = 22
    private const val GRID_ROWS = 22

    suspend fun loadBitmapForDisplay(
        context: Context,
        source: PhotoSource,
        maxDimension: Int = 720
    ): Bitmap? = withContext(Dispatchers.IO) {
        when (source) {
            is PhotoSource.SampleAsset -> {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, source.drawableRes, opts)
                val sampleSize = computeInSampleSize(opts.outWidth, opts.outHeight, maxDimension)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeResource(context.resources, source.drawableRes, decodeOpts)
            }
            is PhotoSource.PickedPhoto -> {
                val uri = Uri.parse(source.uriString)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                val sampleSize = computeInSampleSize(opts.outWidth, opts.outHeight, maxDimension)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            }
        }
    }

    suspend fun analyzePhoto(
        context: Context,
        source: PhotoSource
    ): CvAnalysisResult = withContext(Dispatchers.Default) {
        val rawBitmap = loadBitmapForDisplay(context, source, maxDimension = 320)
            ?: return@withContext fallbackAnalysis()

        val scaled = Bitmap.createScaledBitmap(rawBitmap, ANALYSIS_SIZE, ANALYSIS_SIZE, true)
        val pixels = IntArray(ANALYSIS_SIZE * ANALYSIS_SIZE)
        scaled.getPixels(pixels, 0, ANALYSIS_SIZE, 0, 0, ANALYSIS_SIZE, ANALYSIS_SIZE)

        val luma = FloatArray(ANALYSIS_SIZE * ANALYSIS_SIZE)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c) / 255f
            val g = Color.green(c) / 255f
            val b = Color.blue(c) / 255f
            luma[i] = 0.299f * r + 0.587f * g + 0.114f * b
        }

        // Compute Sobel gradient magnitude across image
        val edges = FloatArray(ANALYSIS_SIZE * ANALYSIS_SIZE)
        val candidateKeypoints = ArrayList<CvKeypoint>(256)
        var strongEdgePixels = 0

        for (y in 1 until ANALYSIS_SIZE - 1) {
            for (x in 1 until ANALYSIS_SIZE - 1) {
                val idx = y * ANALYSIS_SIZE + x
                val gx = -luma[(y - 1) * ANALYSIS_SIZE + (x - 1)] +
                    luma[(y - 1) * ANALYSIS_SIZE + (x + 1)] -
                    2f * luma[y * ANALYSIS_SIZE + (x - 1)] +
                    2f * luma[y * ANALYSIS_SIZE + (x + 1)] -
                    luma[(y + 1) * ANALYSIS_SIZE + (x - 1)] +
                    luma[(y + 1) * ANALYSIS_SIZE + (x + 1)]

                val gy = -luma[(y - 1) * ANALYSIS_SIZE + (x - 1)] -
                    2f * luma[(y - 1) * ANALYSIS_SIZE + x] -
                    luma[(y - 1) * ANALYSIS_SIZE + (x + 1)] +
                    luma[(y + 1) * ANALYSIS_SIZE + (x - 1)] +
                    2f * luma[(y + 1) * ANALYSIS_SIZE + x] +
                    luma[(y + 1) * ANALYSIS_SIZE + (x + 1)]

                val mag = min(1f, hypot(gx, gy) * 0.55f)
                edges[idx] = mag
                if (mag > 0.24f) {
                    strongEdgePixels++
                }
                if (x % 6 == 0 && y % 6 == 0 && mag > 0.18f) {
                    candidateKeypoints.add(
                        CvKeypoint(
                            xNorm = x.toFloat() / ANALYSIS_SIZE,
                            yNorm = y.toFloat() / ANALYSIS_SIZE,
                            strength = mag
                        )
                    )
                }
            }
        }

        val topKeypoints = candidateKeypoints
            .sortedByDescending { it.strength }
            .take(42)

        // Border average color for background-foreground separation cue
        var borderR = 0f
        var borderG = 0f
        var borderB = 0f
        var borderCount = 0
        for (x in 0 until ANALYSIS_SIZE) {
            for (y in listOf(0, ANALYSIS_SIZE - 1)) {
                val c = pixels[y * ANALYSIS_SIZE + x]
                borderR += Color.red(c)
                borderG += Color.green(c)
                borderB += Color.blue(c)
                borderCount++
            }
        }
        borderR /= max(1, borderCount)
        borderG /= max(1, borderCount)
        borderB /= max(1, borderCount)

        // Downsample into 22x22 depth, edge, and color grid for CV pipeline & 3D relief lifting
        val depthGrid = ArrayList<Float>(GRID_COLS * GRID_ROWS)
        val edgeGrid = ArrayList<Float>(GRID_COLS * GRID_ROWS)
        val colorGrid = ArrayList<Int>(GRID_COLS * GRID_ROWS)
        var fgCells = 0

        for (row in 0 until GRID_ROWS) {
            for (col in 0 until GRID_COLS) {
                val px = ((col + 0.5f) / GRID_COLS * ANALYSIS_SIZE).toInt().coerceIn(0, ANALYSIS_SIZE - 1)
                val py = ((row + 0.5f) / GRID_ROWS * ANALYSIS_SIZE).toInt().coerceIn(0, ANALYSIS_SIZE - 1)
                val idx = py * ANALYSIS_SIZE + px
                val c = pixels[idx]

                // Center-weighted foreground prior + color distance from border + luminance + edge
                val nx = (col.toFloat() / (GRID_COLS - 1)) * 2f - 1f
                val ny = (row.toFloat() / (GRID_ROWS - 1)) * 2f - 1f
                val radialPrior = (1f - min(1f, sqrt(nx * nx + ny * ny) * 0.85f)).coerceIn(0f, 1f)

                val colorDist = hypot(
                    (Color.red(c) - borderR) / 255f,
                    hypot((Color.green(c) - borderG) / 255f, (Color.blue(c) - borderB) / 255f)
                ).coerceIn(0f, 1f)

                val edgeVal = edges[idx]
                val lumVal = luma[idx]
                val depth = (0.45f * radialPrior + 0.32f * colorDist + 0.13f * lumVal + 0.10f * edgeVal)
                    .coerceIn(0.05f, 1f)

                if (depth > 0.42f) fgCells++

                depthGrid.add(depth)
                edgeGrid.add(edgeVal)
                colorGrid.add(c)
            }
        }

        val palette = extractPalette(pixels)
        val edgeDensity = ((strongEdgePixels.toFloat() / (ANALYSIS_SIZE * ANALYSIS_SIZE)) * 100f)
            .toInt().coerceIn(6, 94)
        val fgCoverage = ((fgCells.toFloat() / (GRID_COLS * GRID_ROWS)) * 100f)
            .toInt().coerceIn(18, 92)

        if (scaled != rawBitmap) {
            scaled.recycle()
        }

        CvAnalysisResult(
            widthPx = rawBitmap.width,
            heightPx = rawBitmap.height,
            depthGridCols = GRID_COLS,
            depthGridRows = GRID_ROWS,
            depthValues = depthGrid,
            edgeValues = edgeGrid,
            sampleColors = colorGrid,
            keypoints = topKeypoints,
            edgeDensityPercent = edgeDensity,
            foregroundCoveragePercent = fgCoverage,
            palette = palette
        )
    }

    private fun extractPalette(pixels: IntArray): ExtractedPalette {
        var bestSaturated = Color.rgb(60, 232, 255)
        var bestSatScore = -1f
        var avgR = 0L
        var avgG = 0L
        var avgB = 0L
        var count = 0L
        var darkest = Color.rgb(18, 25, 46)
        var minLum = 999f
        var brightest = Color.rgb(225, 235, 248)
        var maxLum = -1f

        val hsv = FloatArray(3)
        for (i in pixels.indices step 7) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            avgR += r
            avgG += g
            avgB += b
            count++

            Color.colorToHSV(c, hsv)
            val satScore = hsv[1] * (1f - abs(hsv[2] - 0.58f))
            if (satScore > bestSatScore && hsv[2] > 0.25f) {
                bestSatScore = satScore
                bestSaturated = c
            }
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            if (lum < minLum) {
                minLum = lum
                darkest = c
            }
            if (lum > maxLum) {
                maxLum = lum
                brightest = c
            }
        }

        val meanColor = if (count > 0) {
            Color.rgb((avgR / count).toInt(), (avgG / count).toInt(), (avgB / count).toInt())
        } else {
            Color.rgb(90, 110, 140)
        }

        return ExtractedPalette(
            primaryHex = toHex(meanColor),
            secondaryHex = toHex(brightest),
            accentHex = toHex(bestSaturated),
            surfaceHex = toHex(darkest)
        )
    }

    private fun toHex(color: Int): String =
        String.format("#%06X", 0xFFFFFF and color)

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while (width / inSampleSize > maxDim * 2 || height / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }
        return max(1, inSampleSize)
    }

    private fun fallbackAnalysis(): CvAnalysisResult {
        val count = GRID_COLS * GRID_ROWS
        val depths = List(count) { idx ->
            val r = idx / GRID_COLS
            val c = idx % GRID_COLS
            val nx = (c.toFloat() / (GRID_COLS - 1)) * 2f - 1f
            val ny = (r.toFloat() / (GRID_ROWS - 1)) * 2f - 1f
            (1f - sqrt(nx * nx + ny * ny) * 0.7f).coerceIn(0.15f, 1f)
        }
        return CvAnalysisResult(
            widthPx = 1024,
            heightPx = 768,
            depthGridCols = GRID_COLS,
            depthGridRows = GRID_ROWS,
            depthValues = depths,
            edgeValues = List(count) { 0.2f },
            sampleColors = List(count) { Color.rgb(72, 160, 210) },
            keypoints = emptyList(),
            edgeDensityPercent = 28,
            foregroundCoveragePercent = 56,
            palette = ExtractedPalette("#3CE8FF", "#E2E8F0", "#FF7A59", "#11182B")
        )
    }
}
