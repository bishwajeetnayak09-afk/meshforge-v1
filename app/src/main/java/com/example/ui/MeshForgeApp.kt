package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.AppDestination
import com.example.ui.screens.PipelineScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.WebBuilderScreen

@Composable
fun MeshForgeApp(
    viewModel: MeshForgeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    if (uiState.currentDestination != AppDestination.STUDIO) {
        BackHandler {
            viewModel.navigateTo(AppDestination.STUDIO)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = iconFor(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = iconFor(dest, selected),
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                when (uiState.currentDestination) {
                    AppDestination.STUDIO -> StudioScreen(
                        uiState = uiState,
                        onSelectSample = viewModel::selectSample,
                        onPhotoPicked = viewModel::onPhotoPicked,
                        onSelectArchetype = viewModel::selectArchetype,
                        onReforge = viewModel::triggerReforge,
                        onRenderModeChange = viewModel::setRenderMode,
                        onToggleAutoRotate = viewModel::toggleAutoRotate,
                        onLightAzimuthChange = viewModel::setLightAzimuth,
                        onZoomChange = viewModel::setZoomFactor,
                        onSaveProject = viewModel::saveCurrentProject,
                        onNavigate = viewModel::navigateTo,
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.PIPELINE -> PipelineScreen(
                        uiState = uiState,
                        onSelectStage = viewModel::selectPipelineStage,
                        onSelectOverlay = viewModel::selectCvOverlay,
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.WEB_BUILDER -> WebBuilderScreen(
                        uiState = uiState,
                        onUpdateWebConfig = viewModel::updateWebConfig,
                        onRegenerateCopy = viewModel::regenerateWebCopy,
                        onSaveProject = viewModel::saveCurrentProject,
                        modifier = Modifier.weight(1f)
                    )
                    AppDestination.PROJECTS -> ProjectsScreen(
                        projects = savedProjects,
                        onLoadProject = viewModel::loadSavedProject,
                        onDeleteProject = viewModel::deleteSavedProject,
                        onNavigateToStudio = { viewModel.navigateTo(AppDestination.STUDIO) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun iconFor(dest: AppDestination, selected: Boolean) = when (dest) {
    AppDestination.STUDIO -> if (selected) Icons.Rounded.ViewInAr else Icons.Outlined.ViewInAr
    AppDestination.PIPELINE -> if (selected) Icons.Rounded.Insights else Icons.Outlined.Insights
    AppDestination.WEB_BUILDER -> if (selected) Icons.Rounded.Web else Icons.Outlined.Web
    AppDestination.PROJECTS -> if (selected) Icons.Rounded.Bookmarks else Icons.Outlined.Bookmarks
}
