package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.domain.model.CvAnalysisResult
import com.example.domain.model.CvVisualOverlay

@Composable
fun CvVisualInspector(
    bitmap: Bitmap?,
    cvAnalysis: CvAnalysisResult,
    overlay: CvVisualOverlay,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0E1526))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "2D source photo under computer vision inspection",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = cvAnalysis.depthGridCols
            val rows = cvAnalysis.depthGridRows
            val cellW = size.width / cols
            val cellH = size.height / rows

            when (overlay) {
                CvVisualOverlay.ORIGINAL -> Unit

                CvVisualOverlay.KEYPOINTS -> {
                    // Subtle dark scrim to make keypoints pop
                    drawRect(Color.Black.copy(alpha = 0.25f))
                    val pts = cvAnalysis.keypoints
                    for (i in pts.indices) {
                        val kp = pts[i]
                        val center = Offset(kp.xNorm * size.width, kp.yNorm * size.height)
                        // Connect nearby keypoints to illustrate feature matching graph
                        if (i + 1 < pts.size) {
                            val next = pts[i + 1]
                            val nextPt = Offset(next.xNorm * size.width, next.yNorm * size.height)
                            if ((center - nextPt).getDistance() < size.width * 0.28f) {
                                drawLine(
                                    color = Color(0xFF3CE8FF).copy(alpha = 0.45f),
                                    start = center,
                                    end = nextPt,
                                    strokeWidth = 1.5f
                                )
                            }
                        }
                        drawCircle(
                            color = Color(0xFFFF7A59),
                            radius = 5f + kp.strength * 5f,
                            center = center,
                            style = Stroke(width = 2.2f)
                        )
                        drawCircle(
                            color = Color(0xFF3CE8FF),
                            radius = 3.2f,
                            center = center
                        )
                    }
                }

                CvVisualOverlay.EDGES -> {
                    drawRect(Color(0xFF070B16).copy(alpha = 0.72f))
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val edge = cvAnalysis.edgeValues.getOrElse(r * cols + c) { 0f }
                            if (edge > 0.14f) {
                                drawRect(
                                    color = Color(0xFF3CE8FF).copy(alpha = (edge * 1.15f).coerceIn(0.15f, 0.95f)),
                                    topLeft = Offset(c * cellW, r * cellH),
                                    size = Size(cellW * 0.9f, cellH * 0.9f),
                                    style = Stroke(width = 1.6f)
                                )
                            }
                        }
                    }
                }

                CvVisualOverlay.DEPTH_MAP -> {
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val d = cvAnalysis.depthValues.getOrElse(r * cols + c) { 0.3f }
                            val heat = when {
                                d < 0.4f -> Color(0xFF1D358A).copy(alpha = 0.75f)
                                d < 0.7f -> Color(0xFF00D4C8).copy(alpha = 0.72f)
                                else -> Color(0xFFFF7A59).copy(alpha = 0.78f)
                            }
                            drawRect(
                                color = heat,
                                topLeft = Offset(c * cellW, r * cellH),
                                size = Size(cellW + 1f, cellH + 1f)
                            )
                        }
                    }
                }

                CvVisualOverlay.UV_GRID -> {
                    drawRect(Color(0xFF0A0F1D).copy(alpha = 0.35f))
                    for (r in 0..rows) {
                        val y = r * cellH
                        drawLine(
                            color = Color(0xFFA78BFA).copy(alpha = 0.55f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.2f
                        )
                    }
                    for (c in 0..cols) {
                        val x = c * cellW
                        drawLine(
                            color = Color(0xFF3CE8FF).copy(alpha = 0.55f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.2f
                        )
                    }
                }
            }
        }

        Surface(
            color = Color(0xFF0A0F1D).copy(alpha = 0.8f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                text = "CV LAYER: ${overlay.label.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
