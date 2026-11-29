package com.example.domain.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

@Immutable
sealed interface PhotoSource {
    val displayTitle: String

    @Immutable
    data class SampleAsset(
        val key: String,
        @DrawableRes val drawableRes: Int,
        override val displayTitle: String,
        val category: String,
        val archetype: MeshArchetype
    ) : PhotoSource

    @Immutable
    data class PickedPhoto(
        val uriString: String,
        override val displayTitle: String
    ) : PhotoSource
}

enum class MeshArchetype(val label: String) {
    CAMERA_RANGEFINDER("Rangefinder Optics"),
    LOUNGE_CHAIR("Sculpted Furniture"),
    TECHNICAL_SNEAKER("Technical Footwear"),
    RELIEF_SCULPT("Depth-Lifted Relief")
}

enum class RenderMode(val label: String) {
    SHADED_PBR("Shaded PBR"),
    WIREFRAME("Wireframe"),
    DEPTH_HEATMAP("Depth Map"),
    POINT_CLOUD("Point Cloud"),
    CLAY_NORMAL("Normals")
}

enum class CvVisualOverlay(val label: String) {
    ORIGINAL("Photo"),
    KEYPOINTS("Keypoints"),
    EDGES("Edges"),
    DEPTH_MAP("Depth Field"),
    UV_GRID("UV Topology")
}

enum class CvStageId {
    NORMALIZE_KEYPOINTS,
    MONOCULAR_DEPTH,
    POINT_CLOUD_LIFT,
    MESH_RECONSTRUCTION,
    PBR_UV_UNWRAP,
    WEB_OPTIMIZATION
}

@Immutable
data class CvKeypoint(
    val xNorm: Float,
    val yNorm: Float,
    val strength: Float
)

@Immutable
data class CvPipelineStage(
    val id: CvStageId,
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
    val algorithmName: String,
    val howItWorks: String,
    val mathSummary: String,
    val durationMs: Int,
    val confidencePercent: Int,
    val overlayMode: CvVisualOverlay,
    val metrics: List<Pair<String, String>>
)

@Immutable
data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float
)

@Immutable
data class MeshFace(
    val indices: IntArray,
    val argbColor: Int,
    val roughness: Float = 0.45f,
    val metallic: Float = 0.2f
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MeshFace) return false
        return indices.contentEquals(other.indices) &&
            argbColor == other.argbColor &&
            roughness == other.roughness &&
            metallic == other.metallic
    }

    override fun hashCode(): Int {
        var result = indices.contentHashCode()
        result = 31 * result + argbColor
        result = 31 * result + roughness.hashCode()
        result = 31 * result + metallic.hashCode()
        return result
    }
}

@Immutable
data class Mesh3DData(
    val vertices: List<Vec3>,
    val faces: List<MeshFace>,
    val vertexColors: List<Int>,
    val vertexCount: Int,
    val triangleCount: Int,
    val uvCoveragePercent: Int,
    val avgRoughness: Float,
    val avgMetallic: Float,
    val gltfEstimateKb: Int
)

@Immutable
data class ExtractedPalette(
    val primaryHex: String,
    val secondaryHex: String,
    val accentHex: String,
    val surfaceHex: String
)

@Immutable
data class CvAnalysisResult(
    val widthPx: Int,
    val heightPx: Int,
    val depthGridCols: Int,
    val depthGridRows: Int,
    val depthValues: List<Float>,
    val edgeValues: List<Float>,
    val sampleColors: List<Int>,
    val keypoints: List<CvKeypoint>,
    val edgeDensityPercent: Int,
    val foregroundCoveragePercent: Int,
    val palette: ExtractedPalette
)

enum class WebLayoutTemplate(val label: String, val description: String) {
    HERO_SHOWCASE("Hero Showcase", "Full-bleed 3D stage with floating CTA"),
    EDITORIAL_SPLIT("Editorial Split", "Asymmetric spec column + live viewport"),
    PRODUCT_LOOKBOOK("Product Lookbook", "Card-driven gallery + interactive specs")
}

enum class WebSurfaceStyle(val label: String, val bgHex: String, val cardHex: String, val textHex: String) {
    GLASS_DARK("Obsidian Glass", "#0A0F1D", "#151F38", "#F1F5FF"),
    SWISS_LIGHT("Swiss Studio", "#F6F8FC", "#FFFFFF", "#0F172A"),
    NEON_BRUTAL("Cyber Grid", "#06080F", "#101626", "#E2F8FF")
}

@Immutable
data class WebPrototypeConfig(
    val headline: String,
    val subheadline: String,
    val ctaText: String,
    val badgeText: String,
    val feature1Title: String,
    val feature1Desc: String,
    val feature2Title: String,
    val feature2Desc: String,
    val feature3Title: String,
    val feature3Desc: String,
    val layoutTemplate: WebLayoutTemplate = WebLayoutTemplate.HERO_SHOWCASE,
    val surfaceStyle: WebSurfaceStyle = WebSurfaceStyle.GLASS_DARK,
    val accentHex: String = "#3CE8FF",
    val cornerRadiusDp: Int = 18,
    val showTurntableControls: Boolean = true,
    val showSpecsTable: Boolean = true,
    val showWireframeToggle: Boolean = true,
    val autoRotate3D: Boolean = true
)

@Immutable
data class WebCopySuggestion(
    val headline: String,
    val subheadline: String,
    val ctaText: String
)

@Immutable
data class ForgeProject(
    val id: Long = 0L,
    val name: String,
    val source: PhotoSource,
    val archetype: MeshArchetype,
    val cvAnalysis: CvAnalysisResult,
    val meshData: Mesh3DData,
    val cvStages: List<CvPipelineStage>,
    val aiSummary: String,
    val isSampleAiResponse: Boolean,
    val webConfig: WebPrototypeConfig,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class AppDestination(val label: String) {
    STUDIO("Studio"),
    PIPELINE("CV Pipeline"),
    WEB_BUILDER("Web Builder"),
    PROJECTS("Projects")
}
