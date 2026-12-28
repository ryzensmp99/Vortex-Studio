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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vortexstudio.ai.VortexApplication
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexTab
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.state.VortexViewModel
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.SplashOverlay
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.components.VortexLogo
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import kotlinx.coroutines.launch

@Composable
fun VortexApp(viewModel: VortexViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as? VortexApplication }
    val scope = rememberCoroutineScope()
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
                        onTabSelected = { tab ->
                            app?.soundEffects?.play(SfxType.TAB_SWITCH)
                            viewModel.selectTab(tab)
                        }
                    )
                }
            ) { innerPadding ->
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) togetherWith
                            fadeOut(animationSpec = tween(140))
                    },
                    label = "vortex_tab_content",
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(innerPadding)
                ) { tab ->
                    when (tab) {
                        VortexTab.BUILD -> VortexBuildOverview(
                            state = state,
                            onOpenSettings = { viewModel.selectTab(VortexTab.SETTINGS) },
                            onOpenProjects = { viewModel.selectTab(VortexTab.PROJECTS) }
                        )

                        VortexTab.PROJECTS -> VortexProjectsOverview(
                            state = state,
                            onOpenBuild = { viewModel.selectTab(VortexTab.BUILD) },
                            onOpenLive = { viewModel.selectTab(VortexTab.LIVE) }
                        )

                        VortexTab.LIVE -> VortexLiveOverview(
                            state = state,
                            onOpenBuild = { viewModel.selectTab(VortexTab.BUILD) },
                            onOpenSettings = { viewModel.selectTab(VortexTab.SETTINGS) }
                        )

                        VortexTab.SETTINGS -> VortexSettingsOverview(
                            state = state,
                            onSaveCredentials = { apiKey, ghToken, ghOwner ->
                                app?.soundEffects?.play(SfxType.BUTTON_TAP)
                                val saved = app?.preferences?.saveCredentials(
                                    openRouterKey = apiKey,
                                    githubToken = ghToken,
                                    githubOwner = ghOwner
                                ) ?: false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (saved) "Credentials saved." else "Unable to save credentials."
                                    )
                                }
                            },
                            onSelectActiveModel = { model ->
                                app?.soundEffects?.play(SfxType.BUTTON_TAP)
                                app?.preferences?.setActiveModel(model)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Default model set to $model")
                                }
                            },
                            onMoveModel = { model, moveUp ->
                                app?.soundEffects?.play(SfxType.BUTTON_TAP)
                                viewModel.moveModelInPriorityOrder(model, moveUp)
                            }
                        )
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
private fun VortexHeader(
    title: String,
    subtitle: String
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VortexLogo(size = 38.dp, animate = true)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                text = subtitle,
                color = accents.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun VortexBuildOverview(
    state: VortexUiState,
    onOpenSettings: () -> Unit,
    onOpenProjects: () -> Unit
) {
    val accents = LocalVortexAccents.current
    var previewMode by remember(state.selectedMode) { mutableStateOf(state.selectedMode) }
    var repoDraft by remember(state.repoNameInput) { mutableStateOf(state.repoNameInput) }
    var promptDraft by remember(state.promptInput) { mutableStateOf(state.promptInput) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VortexHeader(
                title = "VORTEX STUDIO",
                subtitle = "AI App, Game & Minecraft Forge"
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BuildMode.entries) { mode ->
                    val selected = mode == previewMode
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(
                                if (selected) accents.primary.copy(alpha = 0.24f)
                                else Color(0x66161E34)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) accents.primary else Color.White.copy(alpha = 0.14f),
                                shape = shape
                            )
                            .clickable { previewMode = mode }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = mode.shortLabel,
                            color = if (selected) Color.White else Color(0xFFB8C4E0),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        item {
            GlassCard(highlighted = true) {
                Text(
                    text = previewMode.label,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${previewMode.targetTag}  •  Timeout ${previewMode.timeoutLabel}",
                    color = accents.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = previewMode.placeholderHint,
                    color = Color(0xFFB8C4E0),
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = repoDraft,
                    onValueChange = { repoDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Repository Name") },
                    colors = vortexFieldColors(accents.primary)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = promptDraft,
                    onValueChange = { promptDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    label = { Text("Project Prompt") },
                    colors = vortexFieldColors(accents.primary)
                )
            }
        }

        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active AI Model",
                            color = Color(0xFFB8C4E0),
                            fontSize = 11.sp
                        )
                        Text(
                            text = state.activeModel,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (state.isBuilding) "BUILDING" else "READY",
                        color = if (state.isBuilding) accents.secondary else accents.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VortexGradientButton(
                        text = "Projects (${state.projects.size})",
                        onClick = onOpenProjects,
                        modifier = Modifier.weight(1f)
                    )
                    VortexGradientButton(
                        text = "Configure Keys",
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VortexProjectsOverview(
    state: VortexUiState,
    onOpenBuild: () -> Unit,
    onOpenLive: () -> Unit
) {
    val accents = LocalVortexAccents.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VortexHeader(
                title = "PROJECTS",
                subtitle = "${state.projects.size} tracked repositories"
            )
        }

        state.buildSuccessBadge?.let { badge ->
            item {
                GlassCard(highlighted = true) {
                    Text(
                        text = badge,
                        color = accents.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            GlassCard {
                Text(
                    text = if (state.projects.isEmpty()) "No projects generated yet" else "${state.projects.size} projects available",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.projects.isEmpty()) {
                        "Configure your API credentials in Settings and start building a project."
                    } else {
                        "Project builds are tracked with live logs and APK download support."
                    },
                    color = Color(0xFFB8C4E0),
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VortexGradientButton(
                        text = "Open Build",
                        onClick = onOpenBuild,
                        modifier = Modifier.weight(1f)
                    )
                    VortexGradientButton(
                        text = "Live Status",
                        onClick = onOpenLive,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VortexLiveOverview(
    state: VortexUiState,
    onOpenBuild: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val accents = LocalVortexAccents.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VortexHeader(
                title = "LIVE CONSOLE",
                subtitle = "${state.logs.size} log entries recorded"
            )
        }

        item {
            GlassCard(highlighted = state.isBuilding || state.isDiagnosing) {
                StatusRow(label = "Build Engine", value = if (state.isBuilding) "Active" else "Idle", accent = accents.primary)
                Spacer(Modifier.height(8.dp))
                StatusRow(label = "Diagnostics", value = if (state.isDiagnosing) "Running" else "Standby", accent = accents.secondary)
                Spacer(Modifier.height(8.dp))
                StatusRow(label = "Auto Fallback", value = if (state.fallbackEnabled) "Enabled" else "Disabled", accent = accents.primary)
                Spacer(Modifier.height(8.dp))
                StatusRow(label = "Auto-Fix", value = if (state.autoFixEnabled) "Enabled" else "Disabled", accent = accents.primary)
                Spacer(Modifier.height(8.dp))
                StatusRow(label = "Log Entries", value = state.logs.size.toString(), accent = accents.secondary)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VortexGradientButton(
                        text = "Build Tab",
                        onClick = onOpenBuild,
                        modifier = Modifier.weight(1f)
                    )
                    VortexGradientButton(
                        text = "Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VortexSettingsOverview(
    state: VortexUiState,
    onSaveCredentials: (String, String, String) -> Unit,
    onSelectActiveModel: (String) -> Unit,
    onMoveModel: (String, Boolean) -> Unit
) {
    val accents = LocalVortexAccents.current
    var apiKey by remember(state.openRouterApiKey) { mutableStateOf(state.openRouterApiKey) }
    var githubToken by remember(state.githubToken) { mutableStateOf(state.githubToken) }
    var githubOwner by remember(state.githubOwner) { mutableStateOf(state.githubOwner) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VortexHeader(
                title = "SETTINGS",
                subtitle = "Credentials & model priority"
            )
        }

        item {
            GlassCard(highlighted = true) {
                Text(
                    text = "API Credentials",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("OpenRouter API Key") },
                    colors = vortexFieldColors(accents.primary)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("GitHub Personal Access Token") },
                    colors = vortexFieldColors(accents.primary)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = githubOwner,
                    onValueChange = { githubOwner = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("GitHub Owner / Username") },
                    colors = vortexFieldColors(accents.primary)
                )
                Spacer(Modifier.height(14.dp))
                VortexGradientButton(
                    text = "Save Credentials",
                    icon = Icons.Rounded.Save,
                    onClick = { onSaveCredentials(apiKey, githubToken, githubOwner) }
                )
            }
        }

        item {
            GlassCard {
                Text(
                    text = "Model Priority Order",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Active: ${state.activeModel}",
                    color = accents.primary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.height(10.dp))
                state.modelPriorityOrder.forEachIndexed { index, model ->
                    val isCurrent = model == state.activeModel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isCurrent) accents.primary.copy(alpha = 0.16f) else Color(0x44161E34))
                            .clickable { onSelectActiveModel(model) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}.",
                            color = accents.secondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(24.dp)
                        )
                        Text(
                            text = model,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active",
                                tint = accents.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveModel(model, true) },
                            enabled = index > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) Color.White else Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveModel(model, false) },
                            enabled = index < state.modelPriorityOrder.lastIndex,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                tint = if (index < state.modelPriorityOrder.lastIndex) Color.White else Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFB8C4E0),
            fontSize = 13.sp
        )
        Text(
            text = value,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun vortexFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = accent,
    unfocusedLabelColor = Color(0xFFB8C4E0),
    cursorColor = accent
)

@Composable
private fun VortexBottomNav(
    currentTab: VortexTab,
    onTabSelected: (VortexTab) -> Unit
) {
    val accents = LocalVortexAccents.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = Color(0xEE0C1120),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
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
                val tint = if (selected) accents.primary else Color(0xFF94A3B8)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) accents.primary.copy(alpha = 0.16f)
                            else Color.Transparent
                        )
                        .clickable { onTabSelected(tab) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = tab.label,
                            color = if (selected) Color.White else tint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
