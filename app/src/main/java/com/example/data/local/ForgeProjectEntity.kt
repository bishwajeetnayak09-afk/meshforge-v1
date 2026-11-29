package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "forge_projects")
data class ForgeProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sourceType: String, // "SAMPLE" or "FILE"
    val sourceRef: String,  // sample key or local file URI
    val archetypeName: String,
    val vertexCount: Int,
    val triangleCount: Int,
    val edgeDensityPercent: Int,
    val aiSummary: String,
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
    val layoutTemplateName: String,
    val surfaceStyleName: String,
    val accentHex: String,
    val cornerRadiusDp: Int,
    val showTurntableControls: Boolean,
    val showSpecsTable: Boolean,
    val showWireframeToggle: Boolean,
    val autoRotate3D: Boolean,
    val createdAtMillis: Long = System.currentTimeMillis()
)
