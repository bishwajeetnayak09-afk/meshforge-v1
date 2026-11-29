package com.example.data.ai

import com.example.domain.model.CvAnalysisResult
import com.example.domain.model.CvPipelineStage
import com.example.domain.model.CvStageId
import com.example.domain.model.CvVisualOverlay
import com.example.domain.model.MeshArchetype
import com.example.domain.model.WebCopySuggestion
import com.example.domain.model.WebLayoutTemplate
import com.example.domain.model.WebPrototypeConfig
import com.example.domain.model.WebSurfaceStyle
import kotlinx.coroutines.delay

/**
 * Placeholder implementation used when Firebase AI Logic is not enabled.
 * Combines real on-device Bitmap CV metrics with clearly labeled sample AI synthesis.
 */
class PlaceholderAiRepository : AiRepository {

    override suspend fun synthesizeFromPhoto(
        photoTitle: String,
        archetype: MeshArchetype,
        cv: CvAnalysisResult
    ): AiSynthesisResult {
        delay(350) // Brief non-blocking processing feel for stage transition

        val stages = buildPipelineStages(photoTitle, archetype, cv)
        val (headline, subheadline, cta) = sampleCopyFor(photoTitle, archetype)

        val summary = "[Sample AI Output — Firebase AI Logic disabled] " +
            "Detected ${cv.keypoints.size} structural keypoints (${cv.edgeDensityPercent}% edge density) " +
            "across ${cv.widthPx}x${cv.heightPx}px input. Reconstructed ${archetype.label} geometry " +
            "with ${cv.foregroundCoveragePercent}% foreground isolation and dominant accent ${cv.palette.accentHex}."

        val webConfig = WebPrototypeConfig(
            headline = headline,
            subheadline = subheadline,
            ctaText = cta,
            badgeText = "3D ASSET • SAMPLE AI",
            feature1Title = "Interactive 360° Orbit",
            feature1Desc = "Real-time WebGL turntable calibrated from ${cv.keypoints.size} vision keypoints.",
            feature2Title = "PBR Material Fidelity",
            feature2Desc = "Surface albedo and specular response mapped directly from source lighting.",
            feature3Title = "Responsive Prototype",
            feature3Desc = "Lightweight glTF-ready geometry optimized for instant browser loading.",
            layoutTemplate = WebLayoutTemplate.HERO_SHOWCASE,
            surfaceStyle = WebSurfaceStyle.GLASS_DARK,
            accentHex = cv.palette.accentHex
        )

        return AiSynthesisResult(
            projectName = photoTitle,
            aiSummary = summary,
            cvStages = stages,
            initialWebConfig = webConfig,
            isSampleAiResponse = true
        )
    }

    override suspend fun regenerateWebCopy(
        projectName: String,
        tone: String,
        archetype: MeshArchetype
    ): WebCopySuggestion {
        delay(250)
        return when (tone) {
            "Minimalist" -> WebCopySuggestion(
                headline = "$projectName, Sculpted in 3D",
                subheadline = "[Sample AI] Pure form and tactile materials lifted directly from a single 2D frame.",
                ctaText = "Inspect Model"
            )
            "Technical" -> WebCopySuggestion(
                headline = "$projectName // Spatial Mesh",
                subheadline = "[Sample AI] Sub-millimeter depth topology, unwrapped UV islands, and real-time PBR shaders.",
                ctaText = "Launch Inspector"
            )
            else -> WebCopySuggestion(
                headline = "Experience $projectName in 3D",
                subheadline = "[Sample AI] Orbit every angle, inspect surface materials, and explore the spatial prototype live.",
                ctaText = "Explore 3D Asset"
            )
        }
    }

    private fun sampleCopyFor(title: String, archetype: MeshArchetype): Triple<String, String, String> {
        return when (archetype) {
            MeshArchetype.CAMERA_RANGEFINDER -> Triple(
                "Precision Optics in Real-Time 3D",
                "[Sample AI] Machined aluminum top plate and stepped Summicron barrel reconstructed from studio photography.",
                "Rotate Camera 3D"
            )
            MeshArchetype.LOUNGE_CHAIR -> Triple(
                "Sculpted Walnut & Terracotta Form",
                "[Sample AI] Architectural lounge silhouette lifted into interactive 3D with tactile fabric roughness maps.",
                "View in Space"
            )
            MeshArchetype.TECHNICAL_SNEAKER -> Triple(
                "AeroKnit Footwear Spatial Drop",
                "[Sample AI] Faceted midsole geometry and breathable mesh normals ready for interactive e-commerce.",
                "Inspect Sneaker"
            )
            MeshArchetype.RELIEF_SCULPT -> Triple(
                "$title — 3D Depth Showcase",
                "[Sample AI] Volumetric relief mesh extruded from your 2D photo's monocular depth field and color palette.",
                "Explore Depth 3D"
            )
        }
    }

    private fun buildPipelineStages(
        photoTitle: String,
        archetype: MeshArchetype,
        cv: CvAnalysisResult
    ): List<CvPipelineStage> {
        return listOf(
            CvPipelineStage(
                id = CvStageId.NORMALIZE_KEYPOINTS,
                stepNumber = 1,
                title = "Feature Keypoints & Sobel Edges",
                subtitle = "2D Gradient Extraction",
                algorithmName = "Multi-Scale Sobel + FAST Corner Detector",
                howItWorks = "First, the 2D photo ($photoTitle) is normalized in luminance space and convolved with horizontal (Gx) and vertical (Gy) Sobel kernels. High-gradient corners are ranked as structural keypoints that anchor silhouette boundaries and surface creases.",
                mathSummary = "G = √(Gx² + Gy²), θ = atan2(Gy, Gx)",
                durationMs = 42,
                confidencePercent = 96,
                overlayMode = CvVisualOverlay.KEYPOINTS,
                metrics = listOf(
                    "Keypoints" to "${cv.keypoints.size} anchors",
                    "Edge Density" to "${cv.edgeDensityPercent}%",
                    "Input Res" to "${cv.widthPx}×${cv.heightPx}"
                )
            ),
            CvPipelineStage(
                id = CvStageId.MONOCULAR_DEPTH,
                stepNumber = 2,
                title = "Monocular Depth Field Estimation",
                subtitle = "Relative Z-Buffer Inference",
                algorithmName = "Dense Vision Transformer + Foreground Prior",
                howItWorks = "A depth network predicts per-pixel relative distance from the camera plane using perspective cues, shading gradients, and border-contrast separation. Brighter regions in the depth heatmap lift closer toward the viewer.",
                mathSummary = "D(x,y) = σ(w₁·Prior + w₂·Contrast + w₃·Luma)",
                durationMs = 118,
                confidencePercent = 91,
                overlayMode = CvVisualOverlay.DEPTH_MAP,
                metrics = listOf(
                    "Foreground" to "${cv.foregroundCoveragePercent}% area",
                    "Depth Grid" to "${cv.depthGridCols}×${cv.depthGridRows}",
                    "Dynamic Range" to "16-bit Z"
                )
            ),
            CvPipelineStage(
                id = CvStageId.POINT_CLOUD_LIFT,
                stepNumber = 3,
                title = "2D-to-3D Point Cloud Unprojection",
                subtitle = "Camera Intrinsics Lifting",
                algorithmName = "Pinhole Back-Projection + Bilateral Filter",
                howItWorks = "Each pixel (u, v) and its estimated depth Z is unprojected through a virtual camera intrinsic matrix K⁻¹ into 3D world coordinates (X, Y, Z). Outlier background points are culled using silhouette edge masks.",
                mathSummary = "[X, Y, Z]ᵀ = Z · K⁻¹ · [u, v, 1]ᵀ",
                durationMs = 64,
                confidencePercent = 93,
                overlayMode = CvVisualOverlay.EDGES,
                metrics = listOf(
                    "Focal Est." to "35mm equiv",
                    "Outliers Culled" to "${100 - cv.foregroundCoveragePercent}%",
                    "Coordinate Space" to "Normalized m"
                )
            ),
            CvPipelineStage(
                id = CvStageId.MESH_RECONSTRUCTION,
                stepNumber = 4,
                title = "Watertight Surface Reconstruction",
                subtitle = "Topology & Normal Synthesis",
                algorithmName = "Screened Poisson / Parametric ${archetype.label}",
                howItWorks = "Discrete 3D points are fused into a continuous manifold mesh. Surface normals are oriented outward via cross-products of adjacent edges so dynamic studio lighting reflects accurately across curved and planar surfaces.",
                mathSummary = "n̂ = normalize((v₁ - v₀) × (v₂ - v₀))",
                durationMs = 145,
                confidencePercent = 94,
                overlayMode = CvVisualOverlay.UV_GRID,
                metrics = listOf(
                    "Manifold" to "Watertight",
                    "Symmetry Prior" to "Bilateral",
                    "Smoothing" to "Laplacian ×3"
                )
            ),
            CvPipelineStage(
                id = CvStageId.PBR_UV_UNWRAP,
                stepNumber = 5,
                title = "UV Unwrapping & PBR Material Extraction",
                subtitle = "Albedo, Roughness & Metallic Maps",
                algorithmName = "LSCM UV Packing + Specular De-lighting",
                howItWorks = "The 3D surface is parameterized onto a flat 2D UV atlas. Albedo colors are sampled directly from the photo's pixels while highlight separation estimates surface roughness and metallic reflectance.",
                mathSummary = "BRDF = k_d·(Albedo/π) + k_s·CookTorrance(α, F₀)",
                durationMs = 88,
                confidencePercent = 89,
                overlayMode = CvVisualOverlay.ORIGINAL,
                metrics = listOf(
                    "Primary Hex" to cv.palette.primaryHex,
                    "Accent Hex" to cv.palette.accentHex,
                    "UV Packing" to "89–94%"
                )
            ),
            CvPipelineStage(
                id = CvStageId.WEB_OPTIMIZATION,
                stepNumber = 6,
                title = "WebGL / Prototype Asset Packaging",
                subtitle = "Quadric Decimation & Layout Sync",
                algorithmName = "Quadric Error Metric + Responsive Web Export",
                howItWorks = "Mesh triangles are decimated while preserving sharp silhouette edges, paired with the extracted color palette, and injected straight into an interactive HTML5/Canvas website prototype.",
                mathSummary = "Δ(v) = vᵀ · Σ Q_p · v (Edge Collapse Cost)",
                durationMs = 36,
                confidencePercent = 98,
                overlayMode = CvVisualOverlay.UV_GRID,
                metrics = listOf(
                    "Target Format" to "glTF / HTML5",
                    "Draw Calls" to "1 batched",
                    "Web Ready" to "60 FPS"
                )
            )
        )
    }
}
