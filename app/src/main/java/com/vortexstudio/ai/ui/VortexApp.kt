package com.vortexstudio.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vortexstudio.ai.model.VortexTab
import com.vortexstudio.ai.state.VortexViewModel
import com.vortexstudio.ai.ui.components.SplashOverlay
import com.vortexstudio.ai.ui.screens.BuildScreen
import com.vortexstudio.ai.ui.screens.LiveScreen
import com.vortexstudio.ai.ui.screens.ProjectsScreen
import com.vortexstudio.ai.ui.screens.SettingsScreen
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

@Composable
fun VortexApp(viewModel: VortexViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    VortexTheme(gradientTheme = state.gradientTheme) {
        val accents = LocalVortexAccents.current
        val bgBrush = remember(accents.primary, accents.secondary) {
            Brush.verticalGradient(
                colors = listOf(
                    accents.primary.copy(alpha = 0.14f),
                    VortexPalette.VoidBg,
                    accents.secondary.copy(alpha = 0.12f)
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(color = VortexPalette.VoidBg)
                .background(brush = bgBrush)
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    VortexBottomNav(
                        currentTab = state.selectedTab,
                        onTabSelected = { viewModel.selectTab(it) }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                        },
                        label = "tab_transition"
                    ) { tab ->
                        when (tab) {
                            VortexTab.BUILD -> BuildScreen(
                                state = state,
                                onRepoNameChange = { viewModel.updateRepoName(it) },
                                onPromptChange = { viewModel.updatePrompt(it) },
                                onModeChange = { viewModel.selectMode(it) },
                                onWorkspaceConfigChange = { viewModel.updateWorkspaceConfig(it) },
                                onStartBuild = { viewModel.startBuild() },
                                onCancelBuild = { viewModel.cancelBuild() },
                                onCancelEdit = { viewModel.cancelEdit() }
                            )
                            VortexTab.PROJECTS -> ProjectsScreen(
                                state = state,
                                onSelectProject = { viewModel.selectProject(it) },
                                onDeleteProject = { viewModel.deleteProject(it) },
                                onRetryProject = { viewModel.retryBuild(it) },
                                onDownloadApk = { viewModel.downloadApk(it.id) }
                            )
                            VortexTab.LIVE -> LiveScreen(
                                state = state,
                                onFilterChange = { viewModel.setLogFilter(it) },
                                onProjectFilterChange = { viewModel.setProjectLogFilter(it) },
                                onClearLogs = { viewModel.clearLogs() },
                                onDiagnose = { viewModel.diagnoseProject(it) },
                                onAutoFix = { viewModel.triggerAutoFix(it) }
                            )
                            VortexTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onApiKeyChange = { viewModel.updateOpenRouterKey(it) },
                                onGithubTokenChange = { viewModel.updateGitHubToken(it) },
                                onGithubOwnerChange = { viewModel.updateGitHubOwner(it) },
                                onSaveCredentials = { key, token, owner ->
                                    viewModel.saveCredentials(key, token, owner)
                                },
                                onTestOpenRouter = { viewModel.testOpenRouterKey() },
                                onTestGitHub = { viewModel.testGitHubToken() },
                                onModelChange = { viewModel.selectModel(it) },
                                onFallbackToggle = { viewModel.setFallbackEnabled(it) },
                                onAutoFixToggle = { viewModel.setAutoFixEnabled(it) },
                                onSfxToggle = { viewModel.setSfxEnabled(it) },
                                onTimeoutModeChange = { viewModel.setTimeoutMode(it) },
                                onThemeChange = { viewModel.setGradientTheme(it) },
                                onMoveModelPriority = { model, moveUp ->
                                    viewModel.moveModelInPriorityOrder(model, moveUp)
                                },
                                onResetModelPriority = { viewModel.resetModelPriorityOrder() }
                            )
                        }
                    }
                }
            }

            if (showSplash) {
                SplashOverlay(
                    onFinished = { showSplash = false }
                )
            }
        }
    }
}

@Composable
private fun VortexBottomNav(
    currentTab: VortexTab,
    onTabSelected: (VortexTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalVortexAccents.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xEE141C30),
                            Color(0xF50D1322)
                        )
                    )
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VortexTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val icon = when (tab) {
                        VortexTab.BUILD -> Icons.Rounded.Build
                        VortexTab.PROJECTS -> Icons.Rounded.Folder
                        VortexTab.LIVE -> Icons.Rounded.Terminal
                        VortexTab.SETTINGS -> Icons.Rounded.Settings
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onTabSelected(tab) }
                            .then(
                                if (selected) {
                                    Modifier.background(accents.buttonBrush)
                                } else {
                                    Modifier.background(Color.Transparent)
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = if (selected) Color.White else VortexPalette.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            if (selected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
