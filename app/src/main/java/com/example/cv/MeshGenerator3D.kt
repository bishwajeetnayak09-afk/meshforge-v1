package com.example.cv

import android.graphics.Color
import com.example.domain.model.CvAnalysisResult
import com.example.domain.model.Mesh3DData
import com.example.domain.model.MeshArchetype
import com.example.domain.model.MeshFace
import com.example.domain.model.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object MeshGenerator3D {

    fun buildMesh(
        archetype: MeshArchetype,
        cv: CvAnalysisResult
    ): Mesh3DData {
        return when (archetype) {
            MeshArchetype.CAMERA_RANGEFINDER -> buildCameraMesh(cv)
            MeshArchetype.LOUNGE_CHAIR -> buildLoungeChairMesh(cv)
            MeshArchetype.TECHNICAL_SNEAKER -> buildSneakerMesh(cv)
            MeshArchetype.RELIEF_SCULPT -> buildPhotoReliefMesh(cv)
        }
    }

    private class MeshBuilder {
        val vertices = ArrayList<Vec3>()
        val vertexColors = ArrayList<Int>()
        val faces = ArrayList<MeshFace>()

        fun addBox(
            cx: Float,
            cy: Float,
            cz: Float,
            sx: Float,
            sy: Float,
            sz: Float,
            color: Int,
            roughness: Float = 0.45f,
            metallic: Float = 0.25f,
            tiltX: Float = 0f
        ) {
            val hx = sx / 2f
            val hy = sy / 2f
            val hz = sz / 2f
            val cosT = cos(tiltX)
            val sinT = sin(tiltX)

            val localCorners = listOf(
                Vec3(-hx, -hy, -hz),
                Vec3(hx, -hy, -hz),
                Vec3(hx, hy, -hz),
                Vec3(-hx, hy, -hz),
                Vec3(-hx, -hy, hz),
                Vec3(hx, -hy, hz),
                Vec3(hx, hy, hz),
                Vec3(-hx, hy, hz)
            )

            val base = vertices.size
            for (p in localCorners) {
                val ry = p.y * cosT - p.z * sinT
                val rz = p.y * sinT + p.z * cosT
                vertices.add(Vec3(cx + p.x, cy + ry, cz + rz))
                vertexColors.add(color)
            }

            // Outward-facing quads (CCW or consistent winding)
            val quadIndices = listOf(
                intArrayOf(base + 4, base + 5, base + 6, base + 7), // front (+Z)
                intArrayOf(base + 1, base + 0, base + 3, base + 2), // back (-Z)
                intArrayOf(base + 5, base + 1, base + 2, base + 6), // right (+X)
                intArrayOf(base + 0, base + 4, base + 7, base + 3), // left (-X)
                intArrayOf(base + 7, base + 6, base + 2, base + 3), // top (+Y)
                intArrayOf(base + 0, base + 1, base + 5, base + 4)  // bottom (-Y)
            )
            for (q in quadIndices) {
                faces.add(MeshFace(q, color, roughness, metallic))
            }
        }

        fun addCylinderZ(
            cx: Float,
            cy: Float,
            zStart: Float,
            zEnd: Float,
            radiusFront: Float,
            radiusBack: Float,
            segments: Int,
            color: Int,
            capColor: Int = color,
            roughness: Float = 0.32f,
            metallic: Float = 0.7f
        ) {
            val startIdx = vertices.size
            for (i in 0 until segments) {
                val angle = (2f * PI.toFloat() * i) / segments
                val ux = cos(angle)
                val uy = sin(angle)
                vertices.add(Vec3(cx + ux * radiusBack, cy + uy * radiusBack, zStart))
                vertexColors.add(color)
                vertices.add(Vec3(cx + ux * radiusFront, cy + uy * radiusFront, zEnd))
                vertexColors.add(color)
            }

            val centerBack = vertices.size
            vertices.add(Vec3(cx, cy, zStart))
            vertexColors.add(capColor)
            val centerFront = vertices.size
            vertices.add(Vec3(cx, cy, zEnd))
            vertexColors.add(capColor)

            for (i in 0 until segments) {
                val next = (i + 1) % segments
                val b0 = startIdx + i * 2
                val f0 = b0 + 1
                val b1 = startIdx + next * 2
                val f1 = b1 + 1

                faces.add(MeshFace(intArrayOf(b0, f0, f1, b1), color, roughness, metallic))
                faces.add(MeshFace(intArrayOf(centerFront, f0, f1), capColor, roughness * 0.7f, metallic))
                faces.add(MeshFace(intArrayOf(centerBack, b1, b0), color, roughness, metallic))
            }
        }

        fun addCylinderY(
            cx: Float,
            yBottom: Float,
            yTop: Float,
            cz: Float,
            radius: Float,
            segments: Int,
            color: Int,
            roughness: Float = 0.25f,
            metallic: Float = 0.85f
        ) {
            val startIdx = vertices.size
            for (i in 0 until segments) {
                val angle = (2f * PI.toFloat() * i) / segments
                val ux = cos(angle) * radius
                val uz = sin(angle) * radius
                vertices.add(Vec3(cx + ux, yBottom, cz + uz))
                vertexColors.add(color)
                vertices.add(Vec3(cx + ux, yTop, cz + uz))
                vertexColors.add(color)
            }
            val cBot = vertices.size
            vertices.add(Vec3(cx, yBottom, cz))
            vertexColors.add(color)
            val cTop = vertices.size
            vertices.add(Vec3(cx, yTop, cz))
            vertexColors.add(color)

            for (i in 0 until segments) {
                val next = (i + 1) % segments
                val b0 = startIdx + i * 2
                val t0 = b0 + 1
                val b1 = startIdx + next * 2
                val t1 = b1 + 1

                faces.add(MeshFace(intArrayOf(b0, b1, t1, t0), color, roughness, metallic))
                faces.add(MeshFace(intArrayOf(cTop, t0, t1), color, roughness, metallic))
                faces.add(MeshFace(intArrayOf(cBot, b1, b0), color, roughness, metallic))
            }
        }

        fun build(uvCoverage: Int, gltfKb: Int): Mesh3DData {
            val triCount = faces.sumOf { if (it.indices.size == 4) 2 else 1 }
            val avgRough = if (faces.isNotEmpty()) faces.map { it.roughness }.average().toFloat() else 0.5f
            val avgMetal = if (faces.isNotEmpty()) faces.map { it.metallic }.average().toFloat() else 0.3f
            return Mesh3DData(
                vertices = vertices,
                faces = faces,
                vertexColors = vertexColors,
                vertexCount = vertices.size,
                triangleCount = triCount,
                uvCoveragePercent = uvCoverage,
                avgRoughness = avgRough,
                avgMetallic = avgMetal,
                gltfEstimateKb = gltfKb
            )
        }
    }

    private fun buildCameraMesh(cv: CvAnalysisResult): Mesh3DData {
        val b = MeshBuilder()
        val bodyDark = Color.rgb(34, 38, 46)
        val silverMetal = Color.rgb(206, 212, 222)
        val lensBarrel = Color.rgb(28, 32, 40)
        val glassTint = Color.rgb(66, 152, 184)
        val accentRed = Color.rgb(218, 68, 55)

        // Main leatherette body
        b.addBox(0f, -0.10f, 0f, 1.72f, 0.78f, 0.48f, bodyDark, roughness = 0.72f, metallic = 0.1f)
        // Brushed aluminum top plate
        b.addBox(0f, 0.42f, 0f, 1.74f, 0.28f, 0.50f, silverMetal, roughness = 0.24f, metallic = 0.88f)
        // Bottom baseplate
        b.addBox(0f, -0.53f, 0f, 1.74f, 0.08f, 0.49f, silverMetal, roughness = 0.28f, metallic = 0.85f)
        // Viewfinder window & rangefinder patch
        b.addBox(0.52f, 0.42f, 0.26f, 0.24f, 0.16f, 0.04f, Color.rgb(45, 75, 105), roughness = 0.12f, metallic = 0.9f)
        b.addBox(-0.18f, 0.42f, 0.26f, 0.14f, 0.12f, 0.04f, Color.rgb(60, 82, 108), roughness = 0.12f, metallic = 0.9f)
        // Hot shoe
        b.addBox(0.05f, 0.59f, 0f, 0.26f, 0.06f, 0.24f, silverMetal, roughness = 0.22f, metallic = 0.9f)
        // Shutter speed dial & rewind knob
        b.addCylinderY(-0.38f, 0.56f, 0.66f, 0.02f, 0.14f, 14, silverMetal)
        b.addCylinderY(-0.66f, 0.56f, 0.64f, 0.0f, 0.10f, 12, Color.rgb(42, 46, 54))
        b.addCylinderY(0.68f, 0.56f, 0.65f, 0.0f, 0.11f, 12, silverMetal)
        // Stepped cylindrical lens assembly
        b.addCylinderZ(0.08f, -0.06f, 0.24f, 0.48f, 0.42f, 0.45f, 18, silverMetal, lensBarrel, roughness = 0.25f, metallic = 0.85f)
        b.addCylinderZ(0.08f, -0.06f, 0.48f, 0.78f, 0.36f, 0.40f, 18, lensBarrel, glassTint, roughness = 0.30f, metallic = 0.55f)
        b.addCylinderZ(0.08f, -0.06f, 0.78f, 0.92f, 0.33f, 0.36f, 18, Color.rgb(22, 24, 30), glassTint, roughness = 0.15f, metallic = 0.45f)
        // Iconic red mount dot & grip accent
        b.addBox(-0.34f, 0.10f, 0.25f, 0.07f, 0.07f, 0.03f, accentRed, roughness = 0.35f, metallic = 0.2f)
        // Strap lugs
        b.addBox(-0.90f, 0.26f, 0f, 0.08f, 0.10f, 0.10f, silverMetal, roughness = 0.25f, metallic = 0.9f)
        b.addBox(0.90f, 0.26f, 0f, 0.08f, 0.10f, 0.10f, silverMetal, roughness = 0.25f, metallic = 0.9f)

        return b.build(uvCoverage = 92, gltfKb = 384 + (cv.edgeDensityPercent * 3))
    }

    private fun buildLoungeChairMesh(cv: CvAnalysisResult): Mesh3DData {
        val b = MeshBuilder()
        val walnut = Color.rgb(108, 66, 40)
        val walnutDark = Color.rgb(82, 48, 28)
        val terracotta = Color.rgb(198, 90, 58)
        val terracottaShade = Color.rgb(174, 76, 48)

        // Seat frame & cushion
        b.addBox(0f, -0.18f, 0.05f, 1.18f, 0.10f, 1.05f, walnut, roughness = 0.48f, metallic = 0.05f, tiltX = -0.14f)
        b.addBox(0f, -0.03f, 0.07f, 1.06f, 0.20f, 0.96f, terracotta, roughness = 0.85f, metallic = 0.0f, tiltX = -0.14f)
        // Lower lumbar & upper backrest cushions + walnut shell
        b.addBox(0f, 0.42f, -0.46f, 1.12f, 0.94f, 0.10f, walnut, roughness = 0.46f, metallic = 0.05f, tiltX = 0.28f)
        b.addBox(0f, 0.28f, -0.35f, 1.02f, 0.38f, 0.22f, terracottaShade, roughness = 0.86f, metallic = 0.0f, tiltX = 0.28f)
        b.addBox(0f, 0.68f, -0.46f, 1.00f, 0.46f, 0.22f, terracotta, roughness = 0.86f, metallic = 0.0f, tiltX = 0.28f)
        // Sculpted armrests left & right
        b.addBox(-0.62f, 0.22f, -0.02f, 0.12f, 0.10f, 0.98f, walnut, roughness = 0.44f, metallic = 0.05f, tiltX = -0.12f)
        b.addBox(0.62f, 0.22f, -0.02f, 0.12f, 0.10f, 0.98f, walnut, roughness = 0.44f, metallic = 0.05f, tiltX = -0.12f)
        // Arm supports
        b.addBox(-0.62f, -0.02f, 0.34f, 0.10f, 0.44f, 0.12f, walnutDark, roughness = 0.48f, metallic = 0.05f)
        b.addBox(0.62f, -0.02f, 0.34f, 0.10f, 0.44f, 0.12f, walnutDark, roughness = 0.48f, metallic = 0.05f)
        // 4 Splayed legs
        b.addBox(-0.56f, -0.52f, 0.44f, 0.10f, 0.62f, 0.10f, walnutDark, roughness = 0.48f, metallic = 0.05f, tiltX = -0.15f)
        b.addBox(0.56f, -0.52f, 0.44f, 0.10f, 0.62f, 0.10f, walnutDark, roughness = 0.48f, metallic = 0.05f, tiltX = -0.15f)
        b.addBox(-0.56f, -0.54f, -0.46f, 0.10f, 0.66f, 0.10f, walnutDark, roughness = 0.48f, metallic = 0.05f, tiltX = 0.34f)
        b.addBox(0.56f, -0.54f, -0.46f, 0.10f, 0.66f, 0.10f, walnutDark, roughness = 0.48f, metallic = 0.05f, tiltX = 0.34f)

        return b.build(uvCoverage = 89, gltfKb = 310 + (cv.edgeDensityPercent * 2))
    }

    private fun buildSneakerMesh(cv: CvAnalysisResult): Mesh3DData {
        val b = MeshBuilder()
        val midsoleCyan = Color.rgb(142, 204, 218)
        val upperSlate = Color.rgb(78, 90, 106)
        val darkTrim = Color.rgb(42, 48, 58)
        val neonAccent = Color.rgb(60, 232, 255)

        // Sculpted geometric midsole (3 segments: forefoot, arch, wedge heel)
        b.addBox(-0.48f, -0.34f, 0f, 0.68f, 0.18f, 0.66f, midsoleCyan, roughness = 0.42f, metallic = 0.1f)
        b.addBox(0.06f, -0.31f, 0f, 0.48f, 0.24f, 0.64f, midsoleCyan, roughness = 0.42f, metallic = 0.1f)
        b.addBox(0.54f, -0.28f, 0f, 0.56f, 0.30f, 0.68f, midsoleCyan, roughness = 0.38f, metallic = 0.12f)
        // Outsole tread pods
        b.addBox(-0.48f, -0.45f, 0f, 0.66f, 0.06f, 0.62f, darkTrim, roughness = 0.78f, metallic = 0.0f)
        b.addBox(0.52f, -0.45f, 0f, 0.54f, 0.06f, 0.64f, darkTrim, roughness = 0.78f, metallic = 0.0f)
        // Upper toe box, midfoot knit, and heel counter
        b.addBox(-0.46f, -0.14f, 0f, 0.62f, 0.24f, 0.58f, upperSlate, roughness = 0.82f, metallic = 0.05f, tiltX = 0f)
        b.addBox(0.04f, -0.02f, 0f, 0.56f, 0.42f, 0.56f, upperSlate, roughness = 0.76f, metallic = 0.05f)
        b.addBox(0.50f, 0.08f, 0f, 0.46f, 0.50f, 0.56f, darkTrim, roughness = 0.55f, metallic = 0.15f)
        // Tongue & collar accent
        b.addBox(0.02f, 0.28f, 0f, 0.32f, 0.32f, 0.44f, upperSlate, roughness = 0.74f, metallic = 0.05f)
        b.addBox(0.50f, 0.36f, 0f, 0.38f, 0.12f, 0.48f, neonAccent, roughness = 0.30f, metallic = 0.25f)
        // Side cyber cage stripes
        b.addBox(0.08f, 0.02f, 0.29f, 0.44f, 0.08f, 0.04f, neonAccent, roughness = 0.28f, metallic = 0.35f)
        b.addBox(0.08f, 0.02f, -0.29f, 0.44f, 0.08f, 0.04f, neonAccent, roughness = 0.28f, metallic = 0.35f)

        return b.build(uvCoverage = 94, gltfKb = 412 + (cv.edgeDensityPercent * 3))
    }

    private fun buildPhotoReliefMesh(cv: CvAnalysisResult): Mesh3DData {
        val cols = cv.depthGridCols
        val rows = cv.depthGridRows
        val vertices = ArrayList<Vec3>(cols * rows * 2)
        val vertexColors = ArrayList<Int>(cols * rows * 2)
        val faces = ArrayList<MeshFace>()

        val aspect = if (cv.heightPx > 0) cv.widthPx.toFloat() / cv.heightPx else 1f
        val spanX = if (aspect >= 1f) 1.65f else 1.65f * aspect
        val spanY = if (aspect >= 1f) 1.65f / aspect else 1.65f

        // Front displaced surface vertices (0 .. cols*rows - 1)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                val u = c.toFloat() / (cols - 1) - 0.5f
                val v = 0.5f - r.toFloat() / (rows - 1)
                val depth = cv.depthValues.getOrElse(idx) { 0.3f }
                val zFront = 0.06f + depth * 0.62f
                val color = cv.sampleColors.getOrElse(idx) { Color.GRAY }

                vertices.add(Vec3(u * spanX, v * spanY, zFront))
                vertexColors.add(color)
            }
        }

        // Backplate vertices (cols*rows .. 2*cols*rows - 1) for watertight 360° orbit
        val backOffset = cols * rows
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                val u = c.toFloat() / (cols - 1) - 0.5f
                val v = 0.5f - r.toFloat() / (rows - 1)
                val depth = cv.depthValues.getOrElse(idx) { 0.3f }
                val zBack = -0.06f - depth * 0.22f
                val color = cv.sampleColors.getOrElse(idx) { Color.DKGRAY }
                val darkened = Color.rgb(
                    max(18, (Color.red(color) * 0.62f).toInt()),
                    max(18, (Color.green(color) * 0.62f).toInt()),
                    max(18, (Color.blue(color) * 0.62f).toInt())
                )
                vertices.add(Vec3(u * spanX, v * spanY, zBack))
                vertexColors.add(darkened)
            }
        }

        // Front & back faces
        for (r in 0 until rows - 1) {
            for (c in 0 until cols - 1) {
                val i00 = r * cols + c
                val i10 = i00 + 1
                val i01 = (r + 1) * cols + c
                val i11 = i01 + 1

                val avgColor = cv.sampleColors.getOrElse(i00) { Color.GRAY }
                // Skip very low-depth background rim cells near outer edge so silhouette looks sculpted!
                val dAvg = (cv.depthValues[i00] + cv.depthValues[i10] + cv.depthValues[i01] + cv.depthValues[i11]) / 4f
                if (dAvg > 0.14f) {
                    faces.add(MeshFace(intArrayOf(i00, i01, i11, i10), avgColor, roughness = 0.45f, metallic = 0.15f))
                    val b00 = backOffset + i00
                    val b10 = backOffset + i10
                    val b01 = backOffset + i01
                    val b11 = backOffset + i11
                    faces.add(MeshFace(intArrayOf(b00, b10, b11, b01), vertexColors[b00], roughness = 0.65f, metallic = 0.1f))
                }
            }
        }

        val triCount = faces.size * 2
        return Mesh3DData(
            vertices = vertices,
            faces = faces,
            vertexColors = vertexColors,
            vertexCount = vertices.size,
            triangleCount = triCount,
            uvCoveragePercent = 87,
            avgRoughness = 0.48f,
            avgMetallic = 0.16f,
            gltfEstimateKb = 520 + (cv.edgeDensityPercent * 4)
        )
    }
}
