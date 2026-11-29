package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.Mesh3DData
import com.example.domain.model.RenderMode
import com.example.domain.model.Vec3
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private data class ProjectedFace(
    val points: List<Offset>,
    val avgZ: Float,
    val fillColor: Color,
    val strokeColor: Color?,
    val strokeWidth: Float
)

@Composable
fun Interactive3DViewport(
    mesh: Mesh3DData,
    renderMode: RenderMode,
    autoRotate: Boolean,
    onToggleAutoRotate: () -> Unit,
    lightAzimuthDeg: Float = 35f,
    zoomFactor: Float = 1.0f,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    showHud: Boolean = true,
    modifier: Modifier = Modifier
) {
    var yawRad by remember { mutableFloatStateOf(0.58f) }
    var pitchRad by remember { mutableFloatStateOf(-0.28f) }

    LaunchedEffect(autoRotate) {
        while (autoRotate) {
            delay(16L)
            yawRad = (yawRad + 0.015f) % (2f * PI.toFloat())
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF17223B),
                        Color(0xFF0A0F1D)
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    yawRad += dragAmount.x * 0.009f
                    pitchRad = (pitchRad + dragAmount.y * 0.008f).coerceIn(-1.25f, 1.25f)
                }
            }
            .testTag("viewport_3d_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseScale = min(size.width, size.height) * 0.62f * zoomFactor
            val camDist = 3.25f

            val cosY = cos(yawRad)
            val sinY = sin(yawRad)
            val cosP = cos(pitchRad)
            val sinP = sin(pitchRad)

            fun transform(v: Vec3): Vec3 {
                // Rotate around Y (yaw)
                val x1 = v.x * cosY + v.z * sinY
                val z1 = -v.x * sinY + v.z * cosY
                // Rotate around X (pitch)
                val y2 = v.y * cosP - z1 * sinP
                val z2 = v.y * sinP + z1 * cosP
                return Vec3(x1, y2, z2)
            }

            fun project(tv: Vec3): Offset {
                val denom = max(0.65f, camDist - tv.z)
                val factor = baseScale / denom
                return Offset(cx + tv.x * factor, cy - tv.y * factor)
            }

            // Draw subtle 3D studio turntable grid at y = -0.68
            val gridY = -0.68f
            val gridSpan = 1.35f
            val gridSteps = 6
            for (i in -gridSteps..gridSteps) {
                val t = i.toFloat() / gridSteps * gridSpan
                val a1 = project(transform(Vec3(-gridSpan, gridY, t)))
                val a2 = project(transform(Vec3(gridSpan, gridY, t)))
                val b1 = project(transform(Vec3(t, gridY, -gridSpan)))
                val b2 = project(transform(Vec3(t, gridY, gridSpan)))
                val alpha = if (i == 0) 0.24f else 0.10f
                drawLine(accentColor.copy(alpha = alpha), a1, a2, strokeWidth = 1.2f)
                drawLine(accentColor.copy(alpha = alpha), b1, b2, strokeWidth = 1.2f)
            }

            // Transform all mesh vertices once per frame
            val transformed = ArrayList<Vec3>(mesh.vertices.size)
            val projected = ArrayList<Offset>(mesh.vertices.size)
            for (v in mesh.vertices) {
                val tv = transform(v)
                transformed.add(tv)
                projected.add(project(tv))
            }

            if (renderMode == RenderMode.POINT_CLOUD) {
                // Sort vertices back to front
                val indices = transformed.indices.sortedBy { transformed[it].z }
                for (idx in indices) {
                    val tv = transformed[idx]
                    val pt = projected[idx]
                    val depthNorm = ((tv.z + 1.1f) / 2.2f).coerceIn(0f, 1f)
                    val radius = (2.2f + depthNorm * 3.4f) * zoomFactor
                    val c = Color(mesh.vertexColors.getOrElse(idx) { AndroidColor.CYAN })
                    val pointColor = Color(
                        red = (c.red * 0.55f + accentColor.red * 0.45f).coerceIn(0f, 1f),
                        green = (c.green * 0.55f + accentColor.green * 0.45f).coerceIn(0f, 1f),
                        blue = (c.blue * 0.55f + accentColor.blue * 0.45f).coerceIn(0f, 1f),
                        alpha = 0.45f + 0.55f * depthNorm
                    )
                    drawCircle(color = pointColor, radius = radius, center = pt)
                }
                return@Canvas
            }

            val lightAzRad = lightAzimuthDeg * (PI.toFloat() / 180f)
            val lx = cos(lightAzRad) * 0.65f
            val ly = 0.62f
            val lz = sin(lightAzRad) * 0.65f + 0.35f
            val lLen = sqrt(lx * lx + ly * ly + lz * lz).coerceAtLeast(0.001f)
            val lightDir = Vec3(lx / lLen, ly / lLen, lz / lLen)

            val projectedFaces = ArrayList<ProjectedFace>(mesh.faces.size)
            for (face in mesh.faces) {
                if (face.indices.size < 3) continue
                val p0 = transformed[face.indices[0]]
                val p1 = transformed[face.indices[1]]
                val p2 = transformed[face.indices[2]]

                val ux = p1.x - p0.x
                val uy = p1.y - p0.y
                val uz = p1.z - p0.z
                val vx = p2.x - p0.x
                val vy = p2.y - p0.y
                val vz = p2.z - p0.z

                val nx = uy * vz - uz * vy
                val ny = uz * vx - ux * vz
                val nz = ux * vy - uy * vx
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                val normX = nx / nLen
                val normY = ny / nLen
                val normZ = nz / nLen

                var avgZ = 0f
                val pts = ArrayList<Offset>(face.indices.size)
                for (vi in face.indices) {
                    avgZ += transformed[vi].z
                    pts.add(projected[vi])
                }
                avgZ /= face.indices.size

                // Use double-sided abs(dot) so rotated faces never disappear unexpectedly
                val ndotl = abs(normX * lightDir.x + normY * lightDir.y + normZ * lightDir.z)
                val rim = (1f - abs(normZ)).pow(2.2f) * 0.28f
                val specPower = max(6f, (1f - face.roughness) * 32f)
                val spec = ndotl.pow(specPower) * (0.25f + face.metallic * 0.45f)

                val baseColor = Color(face.argbColor)

                when (renderMode) {
                    RenderMode.SHADED_PBR -> {
                        val shade = (0.34f + 0.66f * ndotl).coerceIn(0.25f, 1.05f)
                        val r = (baseColor.red * shade + spec + rim * accentColor.red * 0.35f).coerceIn(0f, 1f)
                        val g = (baseColor.green * shade + spec + rim * accentColor.green * 0.35f).coerceIn(0f, 1f)
                        val b = (baseColor.blue * shade + spec + rim * accentColor.blue * 0.35f).coerceIn(0f, 1f)
                        projectedFaces.add(
                            ProjectedFace(
                                points = pts,
                                avgZ = avgZ,
                                fillColor = Color(r, g, b, 1f),
                                strokeColor = Color(r * 0.85f, g * 0.85f, b * 0.85f, 0.35f),
                                strokeWidth = 0.8f
                            )
                        )
                    }
                    RenderMode.WIREFRAME -> {
                        projectedFaces.add(
                            ProjectedFace(
                                points = pts,
                                avgZ = avgZ,
                                fillColor = Color(0xFF0E172B).copy(alpha = 0.28f),
                                strokeColor = accentColor.copy(alpha = 0.85f),
                                strokeWidth = 1.6f
                            )
                        )
                    }
                    RenderMode.DEPTH_HEATMAP -> {
                        val dNorm = ((avgZ + 0.9f) / 1.8f).coerceIn(0f, 1f)
                        val heatColor = depthHeatmapColor(dNorm)
                        projectedFaces.add(
                            ProjectedFace(
                                points = pts,
                                avgZ = avgZ,
                                fillColor = heatColor,
                                strokeColor = Color.Black.copy(alpha = 0.18f),
                                strokeWidth = 0.7f
                            )
                        )
                    }
                    RenderMode.CLAY_NORMAL -> {
                        val nr = (normX * 0.5f + 0.5f).coerceIn(0f, 1f)
                        val ng = (normY * 0.5f + 0.5f).coerceIn(0f, 1f)
                        val nb = (abs(normZ) * 0.5f + 0.5f).coerceIn(0f, 1f)
                        projectedFaces.add(
                            ProjectedFace(
                                points = pts,
                                avgZ = avgZ,
                                fillColor = Color(nr, ng, nb, 1f),
                                strokeColor = Color.White.copy(alpha = 0.14f),
                                strokeWidth = 0.7f
                            )
                        )
                    }
                    RenderMode.POINT_CLOUD -> Unit
                }
            }

            // Painter's algorithm: farthest first
            projectedFaces.sortBy { it.avgZ }
            val path = Path()
            for (pf in projectedFaces) {
                path.reset()
                val first = pf.points.first()
                path.moveTo(first.x, first.y)
                for (i in 1 until pf.points.size) {
                    path.lineTo(pf.points[i].x, pf.points[i].y)
                }
                path.close()
                drawPath(path = path, color = pf.fillColor)
                pf.strokeColor?.let { sc ->
                    drawPath(path = path, color = sc, style = Stroke(width = pf.strokeWidth))
                }
            }
        }

        if (showHud) {
            // Top-left telemetry pill
            Surface(
                color = Color(0xFF0A0F1D).copy(alpha = 0.78f),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "${mesh.vertexCount} V  •  ${mesh.triangleCount} TRIS  •  ${mesh.gltfEstimateKb} KB",
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            // Bottom-right orbit controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Surface(
                    color = Color(0xFF0A0F1D).copy(alpha = 0.82f),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleAutoRotate,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("toggle_turntable_button")
                        ) {
                            Icon(
                                imageVector = if (autoRotate) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (autoRotate) "Pause turntable" else "Play turntable",
                                tint = accentColor
                            )
                        }
                        IconButton(
                            onClick = {
                                yawRad = 0.58f
                                pitchRad = -0.28f
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("reset_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = "Reset 3D camera",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Text(
                text = "DRAG TO ORBIT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            )
        }
    }
}

private fun depthHeatmapColor(t: Float): Color {
    // 0.0 (far) -> Deep Indigo, 0.5 -> Electric Cyan/Emerald, 1.0 (near) -> Warm Coral/Gold
    return when {
        t < 0.35f -> {
            val k = t / 0.35f
            Color(
                red = (0.10f + 0.05f * k),
                green = (0.12f + 0.42f * k),
                blue = (0.45f + 0.45f * k)
            )
        }
        t < 0.7f -> {
            val k = (t - 0.35f) / 0.35f
            Color(
                red = (0.15f + 0.20f * k),
                green = (0.54f + 0.36f * k),
                blue = (0.90f - 0.35f * k)
            )
        }
        else -> {
            val k = (t - 0.7f) / 0.3f
            Color(
                red = (0.35f + 0.65f * k).coerceIn(0f, 1f),
                green = (0.90f - 0.42f * k).coerceIn(0f, 1f),
                blue = (0.55f - 0.30f * k).coerceIn(0f, 1f)
            )
        }
    }
}
