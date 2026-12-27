package com.vortexstudio.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vortexstudio.ai.model.VortexTab
import com.vortexstudio.ai.state.VortexViewModel
import com.vortexstudio.ai.ui.components.SplashOverlay
import com.vortexstudio.ai.ui.components.VortexLogo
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
                        label = "vortex_tab_content"
                    ) { tab ->
                        when (tab) {
                            VortexTab.BUILD -> BuildScreen(
                                state = state,
                                onModeChange = { viewModel.selectMode(it) },
                                onWorkspaceConfigChange = { viewModel.setWorkspaceConfig(it) },
                                onRepoNameChange = { viewModel.setRepoName(it) },
                                onPromptChange = { viewModel.setPrompt(it) },
                                onStartBuild = { viewModel.startBuild() },
                                onCancelBuild = { viewModel.cancelBuild() }
                            )
                            VortexTab.PROJECTS -> ProjectsScreen(
                                state = state,
                                onDownloadApk = { viewModel.downloadApk(it) },
                                onOpenApk = { viewModel.openApk(it) },
                                onDeleteProject = { viewModel.deleteProject(it) }
                            )
                            VortexTab.LIVE -> LiveScreen(
                                state = state,
                                onFilterChange = { viewModel.setLogFilter(it) },
                                onClearLogs = { viewModel.clearLogs() },
                                onSelectModel = { viewModel.setActiveModel(it) },
                                onToggleFallback = { viewModel.setFallbackEnabled(it) },
                                onProjectFilterChange = { viewModel.setProjectLogFilter(it) },
                                onDownloadApk = { viewModel.downloadApk(it) },
                                onOpenApk = { viewModel.openApk(it) }
                            )
                            VortexTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onOpenRouterKeyChange = { viewModel.setOpenRouterApiKey(it) },
                                onGitHubTokenChange = { viewModel.setGitHubToken(it) },
                                onGitHubOwnerChange = { viewModel.setGitHubOwner(it) },
                                onActiveModelChange = { viewModel.setActiveModel(it) },
                                onFallbackToggled = { viewModel.setFallbackEnabled(it) },
                                onAutoFixToggled = { viewModel.setAutoFixEnabled(it) },
                                onSfxToggled = { viewModel.setSfxEnabled(it) },
                                onTimeoutModeChange = { viewModel.setTimeoutMode(it) },
                                onTestOpenRouter = { viewModel.testOpenRouterConnection() },
                                onTestGitHub = { viewModel.testGitHubConnection() },
                                onMoveModel = { _, _ -> }
                            )
                        }
                    }
                }
            }

            if (showSplash) {
                SplashOverlay(onFinished = { showSplash = false })
            }
        }
    }
}

@Composable
private fun VortexBottomNav(
    currentTab: VortexTab,
    onTabSelected: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = Color(0xCC0B1020),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VortexNavItem(
                tab = VortexTab.BUILD,
                icon = Icons.Rounded.Build,
                isSelected = currentTab == VortexTab.BUILD,
                onClick = { onTabSelected(VortexTab.BUILD) }
            )
            VortexNavItem(
                tab = VortexTab.PROJECTS,
                icon = Icons.Rounded.Folder,
                isSelected = currentTab == VortexTab.PROJECTS,
                onClick = { onTabSelected(VortexTab.PROJECTS) }
            )
            VortexNavItem(
                tab = VortexTab.LIVE,
                icon = Icons.Rounded.Terminal,
                isSelected = currentTab == VortexTab.LIVE,
                onClick = { onTabSelected(VortexTab.LIVE) }
            )
            VortexNavItem(
                tab = VortexTab.SETTINGS,
                icon = Icons.Rounded.Settings,
                isSelected = currentTab == VortexTab.SETTINGS,
                onClick = { onTabSelected(VortexTab.SETTINGS) }
            )
        }
    }
}

@Composable
private fun VortexNavItem(
    tab: VortexTab,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val contentColor = if (isSelected) accents.primary else Color.White.copy(alpha = 0.60f)
    val bgModifier = if (isSelected) {
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accents.primary.copy(alpha = 0.14f))
    } else {
        Modifier.clip(RoundedCornerShape(14.dp))
    }

    Row(
        modifier = bgModifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        if (isSelected) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = tab.label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
