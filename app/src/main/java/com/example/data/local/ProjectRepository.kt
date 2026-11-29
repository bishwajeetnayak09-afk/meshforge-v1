package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.domain.model.ForgeProject
import com.example.domain.model.MeshArchetype
import com.example.domain.model.PhotoSource
import com.example.domain.model.WebLayoutTemplate
import com.example.domain.model.WebPrototypeConfig
import com.example.domain.model.WebSurfaceStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object StudioSampleCatalog {
    val samples: List<PhotoSource.SampleAsset> = listOf(
        PhotoSource.SampleAsset(
            key = "sample_camera",
            drawableRes = R.drawable.img_studio_camera,
            displayTitle = "M-Rangefinder Optics",
            category = "Hardware • Precision",
            archetype = MeshArchetype.CAMERA_RANGEFINDER
        ),
        PhotoSource.SampleAsset(
            key = "sample_chair",
            drawableRes = R.drawable.img_studio_chair,
            displayTitle = "Walnut Lounge Chair",
            category = "Furniture • Industrial",
            archetype = MeshArchetype.LOUNGE_CHAIR
        ),
        PhotoSource.SampleAsset(
            key = "sample_sneaker",
            drawableRes = R.drawable.img_studio_sneaker,
            displayTitle = "AeroKnit Runner",
            category = "Footwear • Product",
            archetype = MeshArchetype.TECHNICAL_SNEAKER
        )
    )

    fun findByKey(key: String): PhotoSource.SampleAsset =
        samples.firstOrNull { it.key == key } ?: samples.first()
}

class ProjectRepository(
    private val dao: ForgeProjectDao,
    private val appContext: Context
) {
    val savedProjects: Flow<List<ForgeProjectEntity>> = dao.observeAll()

    suspend fun saveProject(project: ForgeProject): Long {
        val (sourceType, sourceRef) = when (val src = project.source) {
            is PhotoSource.SampleAsset -> "SAMPLE" to src.key
            is PhotoSource.PickedPhoto -> "FILE" to src.uriString
        }
        val entity = ForgeProjectEntity(
            id = project.id,
            name = project.name,
            sourceType = sourceType,
            sourceRef = sourceRef,
            archetypeName = project.archetype.name,
            vertexCount = project.meshData.vertexCount,
            triangleCount = project.meshData.triangleCount,
            edgeDensityPercent = project.cvAnalysis.edgeDensityPercent,
            aiSummary = project.aiSummary,
            headline = project.webConfig.headline,
            subheadline = project.webConfig.subheadline,
            ctaText = project.webConfig.ctaText,
            badgeText = project.webConfig.badgeText,
            feature1Title = project.webConfig.feature1Title,
            feature1Desc = project.webConfig.feature1Desc,
            feature2Title = project.webConfig.feature2Title,
            feature2Desc = project.webConfig.feature2Desc,
            feature3Title = project.webConfig.feature3Title,
            feature3Desc = project.webConfig.feature3Desc,
            layoutTemplateName = project.webConfig.layoutTemplate.name,
            surfaceStyleName = project.webConfig.surfaceStyle.name,
            accentHex = project.webConfig.accentHex,
            cornerRadiusDp = project.webConfig.cornerRadiusDp,
            showTurntableControls = project.webConfig.showTurntableControls,
            showSpecsTable = project.webConfig.showSpecsTable,
            showWireframeToggle = project.webConfig.showWireframeToggle,
            autoRotate3D = project.webConfig.autoRotate3D,
            createdAtMillis = System.currentTimeMillis()
        )
        return dao.upsert(entity)
    }

    suspend fun deleteProject(id: Long) {
        dao.deleteById(id)
    }

    suspend fun persistPickedPhoto(uri: Uri): PhotoSource.PickedPhoto = withContext(Dispatchers.IO) {
        val dir = File(appContext.filesDir, "picked_photos").apply { mkdirs() }
        val outFile = File(dir, "photo_${UUID.randomUUID()}.jpg")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        PhotoSource.PickedPhoto(
            uriString = Uri.fromFile(outFile).toString(),
            displayTitle = "Custom Photo Scan"
        )
    }

    fun entityToSource(entity: ForgeProjectEntity): PhotoSource {
        return if (entity.sourceType == "SAMPLE") {
            StudioSampleCatalog.findByKey(entity.sourceRef)
        } else {
            PhotoSource.PickedPhoto(entity.sourceRef, entity.name)
        }
    }

    fun entityToArchetype(entity: ForgeProjectEntity): MeshArchetype =
        MeshArchetype.entries.firstOrNull { it.name == entity.archetypeName }
            ?: MeshArchetype.RELIEF_SCULPT

    fun entityToWebConfig(entity: ForgeProjectEntity): WebPrototypeConfig = WebPrototypeConfig(
        headline = entity.headline,
        subheadline = entity.subheadline,
        ctaText = entity.ctaText,
        badgeText = entity.badgeText,
        feature1Title = entity.feature1Title,
        feature1Desc = entity.feature1Desc,
        feature2Title = entity.feature2Title,
        feature2Desc = entity.feature2Desc,
        feature3Title = entity.feature3Title,
        feature3Desc = entity.feature3Desc,
        layoutTemplate = WebLayoutTemplate.entries.firstOrNull { it.name == entity.layoutTemplateName }
            ?: WebLayoutTemplate.HERO_SHOWCASE,
        surfaceStyle = WebSurfaceStyle.entries.firstOrNull { it.name == entity.surfaceStyleName }
            ?: WebSurfaceStyle.GLASS_DARK,
        accentHex = entity.accentHex,
        cornerRadiusDp = entity.cornerRadiusDp,
        showTurntableControls = entity.showTurntableControls,
        showSpecsTable = entity.showSpecsTable,
        showWireframeToggle = entity.showWireframeToggle,
        autoRotate3D = entity.autoRotate3D
    )
}
