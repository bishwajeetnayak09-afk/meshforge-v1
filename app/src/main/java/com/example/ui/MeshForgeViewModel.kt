package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cv.BitmapCvAnalyzer
import com.example.cv.MeshGenerator3D
import com.example.data.ai.AiRepository
import com.example.data.ai.PlaceholderAiRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ForgeProjectEntity
import com.example.data.local.ProjectRepository
import com.example.data.local.StudioSampleCatalog
import com.example.domain.model.AppDestination
import com.example.domain.model.CvVisualOverlay
import com.example.domain.model.ForgeProject
import com.example.domain.model.MeshArchetype
import com.example.domain.model.PhotoSource
import com.example.domain.model.RenderMode
import com.example.domain.model.WebPrototypeConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MeshForgeUiState(
    val currentDestination: AppDestination = AppDestination.STUDIO,
    val selectedSource: PhotoSource = StudioSampleCatalog.samples.first(),
    val selectedArchetype: MeshArchetype = MeshArchetype.CAMERA_RANGEFINDER,
    val activeBitmap: Bitmap? = null,
    val activeProject: ForgeProject? = null,
    val isProcessing: Boolean = false,
    val processingStepIndex: Int = 0,
    val processingLabel: String = "",
    val renderMode: RenderMode = RenderMode.SHADED_PBR,
    val autoRotate: Boolean = true,
    val lightAzimuthDeg: Float = 38f,
    val zoomFactor: Float = 1.0f,
    val selectedStageIndex: Int = 0,
    val customOverlay: CvVisualOverlay? = null,
    val isRegeneratingCopy: Boolean = false,
    val statusMessage: String? = null
)

class MeshForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val aiRepository: AiRepository = PlaceholderAiRepository()
    private val projectRepository: ProjectRepository = ProjectRepository(
        dao = AppDatabase.getInstance(appContext).forgeProjectDao(),
        appContext = appContext
    )

    private val _uiState = MutableStateFlow(MeshForgeUiState())
    val uiState: StateFlow<MeshForgeUiState> = _uiState.asStateFlow()

    val savedProjects: StateFlow<List<ForgeProjectEntity>> = projectRepository.savedProjects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val stageLabels = listOf(
        "1/6 Extracting Sobel Edges & Keypoints…",
        "2/6 Estimating Monocular Depth Field…",
        "3/6 Lifting 2D Pixels to 3D Point Cloud…",
        "4/6 Reconstructing Watertight Mesh…",
        "5/6 Unwrapping UVs & PBR Materials…",
        "6/6 Packaging Asset & Website Prototype…"
    )

    init {
        val initialSample = StudioSampleCatalog.samples.first()
        runReconstruction(
            source = initialSample,
            archetype = initialSample.archetype,
            animateSteps = false
        )
    }

    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun selectSample(sample: PhotoSource.SampleAsset) {
        runReconstruction(
            source = sample,
            archetype = sample.archetype,
            animateSteps = true
        )
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingStepIndex = 0, processingLabel = "Loading selected photo…") }
            val persisted = projectRepository.persistPickedPhoto(uri)
            runReconstruction(
                source = persisted,
                archetype = MeshArchetype.RELIEF_SCULPT,
                animateSteps = true
            )
        }
    }

    fun selectArchetype(archetype: MeshArchetype) {
        val current = _uiState.value
        runReconstruction(
            source = current.selectedSource,
            archetype = archetype,
            animateSteps = true
        )
    }

    fun triggerReforge() {
        val current = _uiState.value
        runReconstruction(
            source = current.selectedSource,
            archetype = current.selectedArchetype,
            animateSteps = true,
            existingProjectId = current.activeProject?.id ?: 0L
        )
    }

    private fun runReconstruction(
        source: PhotoSource,
        archetype: MeshArchetype,
        animateSteps: Boolean,
        existingProjectId: Long = 0L,
        overrideWebConfig: WebPrototypeConfig? = null
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedSource = source,
                    selectedArchetype = archetype,
                    isProcessing = true,
                    processingStepIndex = 0,
                    processingLabel = stageLabels.first()
                )
            }

            val bitmap = BitmapCvAnalyzer.loadBitmapForDisplay(appContext, source)
            val cvAnalysis = BitmapCvAnalyzer.analyzePhoto(appContext, source)

            if (animateSteps) {
                for (i in stageLabels.indices) {
                    _uiState.update {
                        it.copy(
                            activeBitmap = bitmap,
                            processingStepIndex = i,
                            processingLabel = stageLabels[i]
                        )
                    }
                    delay(170L)
                }
            }

            val meshData = MeshGenerator3D.buildMesh(archetype, cvAnalysis)
            val aiResult = aiRepository.synthesizeFromPhoto(
                photoTitle = source.displayTitle,
                archetype = archetype,
                cv = cvAnalysis
            )

            val project = ForgeProject(
                id = existingProjectId,
                name = aiResult.projectName,
                source = source,
                archetype = archetype,
                cvAnalysis = cvAnalysis,
                meshData = meshData,
                cvStages = aiResult.cvStages,
                aiSummary = aiResult.aiSummary,
                isSampleAiResponse = aiResult.isSampleAiResponse,
                webConfig = overrideWebConfig ?: aiResult.initialWebConfig
            )

            _uiState.update {
                it.copy(
                    activeBitmap = bitmap,
                    activeProject = project,
                    isProcessing = false,
                    processingStepIndex = 5,
                    processingLabel = "3D Reconstruction Complete",
                    selectedStageIndex = 0,
                    customOverlay = null
                )
            }
        }
    }

    fun setRenderMode(mode: RenderMode) {
        _uiState.update { it.copy(renderMode = mode) }
    }

    fun toggleAutoRotate() {
        _uiState.update { it.copy(autoRotate = !it.autoRotate) }
    }

    fun setLightAzimuth(degrees: Float) {
        _uiState.update { it.copy(lightAzimuthDeg = degrees) }
    }

    fun setZoomFactor(zoom: Float) {
        _uiState.update { it.copy(zoomFactor = zoom.coerceIn(0.65f, 1.6f)) }
    }

    fun selectPipelineStage(index: Int) {
        _uiState.update { it.copy(selectedStageIndex = index, customOverlay = null) }
    }

    fun selectCvOverlay(overlay: CvVisualOverlay) {
        _uiState.update { it.copy(customOverlay = overlay) }
    }

    fun updateWebConfig(transform: (WebPrototypeConfig) -> WebPrototypeConfig) {
        _uiState.update { state ->
            val project = state.activeProject ?: return@update state
            state.copy(activeProject = project.copy(webConfig = transform(project.webConfig)))
        }
    }

    fun regenerateWebCopy(tone: String) {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRegeneratingCopy = true) }
            val suggestion = aiRepository.regenerateWebCopy(
                projectName = project.name,
                tone = tone,
                archetype = project.archetype
            )
            _uiState.update { state ->
                val active = state.activeProject ?: return@update state
                state.copy(
                    isRegeneratingCopy = false,
                    activeProject = active.copy(
                        webConfig = active.webConfig.copy(
                            headline = suggestion.headline,
                            subheadline = suggestion.subheadline,
                            ctaText = suggestion.ctaText
                        )
                    )
                )
            }
        }
    }

    fun saveCurrentProject() {
        val project = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val savedId = projectRepository.saveProject(project)
            _uiState.update { state ->
                state.copy(
                    activeProject = state.activeProject?.copy(id = savedId),
                    statusMessage = "Saved \"${project.name}\" to local studio library"
                )
            }
        }
    }

    fun loadSavedProject(entity: ForgeProjectEntity) {
        val source = projectRepository.entityToSource(entity)
        val archetype = projectRepository.entityToArchetype(entity)
        val webConfig = projectRepository.entityToWebConfig(entity)
        _uiState.update { it.copy(currentDestination = AppDestination.STUDIO) }
        runReconstruction(
            source = source,
            archetype = archetype,
            animateSteps = false,
            existingProjectId = entity.id,
            overrideWebConfig = webConfig
        )
    }

    fun deleteSavedProject(id: Long) {
        viewModelScope.launch {
            projectRepository.deleteProject(id)
            _uiState.update { it.copy(statusMessage = "Project deleted") }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
