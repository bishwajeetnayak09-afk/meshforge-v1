package com.example.data.ai

import com.example.domain.model.CvAnalysisResult
import com.example.domain.model.CvPipelineStage
import com.example.domain.model.MeshArchetype
import com.example.domain.model.WebCopySuggestion
import com.example.domain.model.WebPrototypeConfig

data class AiSynthesisResult(
    val projectName: String,
    val aiSummary: String,
    val cvStages: List<CvPipelineStage>,
    val initialWebConfig: WebPrototypeConfig,
    val isSampleAiResponse: Boolean
)

interface AiRepository {
    suspend fun synthesizeFromPhoto(
        photoTitle: String,
        archetype: MeshArchetype,
        cv: CvAnalysisResult
    ): AiSynthesisResult

    suspend fun regenerateWebCopy(
        projectName: String,
        tone: String,
        archetype: MeshArchetype
    ): WebCopySuggestion
}
