package com.vortexstudio.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.JavaRuntime
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceGroup
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.components.VortexGradientButton
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette

private val JAVA_17_MC_VERSIONS = listOf(
    "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.17.1", "1.16.5"
)

private val JAVA_21_MC_VERSIONS = listOf(
    "1.21.11", "1.21.10", "1.21.9", "1.21.8", "1.21.7", "1.21.6",
    "1.21.5", "1.21.4", "1.21.3", "1.21.2", "1.21.1", "1.21",
    "1.20.6", "1.20.5"
)

private val JAVA_25_MC_VERSIONS = listOf(
    "26.3", "26.2", "26.1.2", "26.1"
)

private fun minecraftVersionsForJava(runtime: JavaRuntime): List<String> = when {
    runtime.name.contains("17") || runtime.label.contains("17") -> JAVA_17_MC_VERSIONS
    runtime.name.contains("21") || runtime.label.contains("21") -> JAVA_21_MC_VERSIONS
    runtime.name.contains("25") || runtime.label.contains("25") -> JAVA_25_MC_VERSIONS
    else -> JAVA_21_MC_VERSIONS
}

private fun defaultRangeForJava(runtime: JavaRuntime): String = when {
    runtime.name.contains("17") || runtime.label.contains("17") -> "1.16.5 – 1.20.4"
    runtime.name.contains("21") || runtime.label.contains("21") -> "1.20.5 – 1.21.11"
    runtime.name.contains("25") || runtime.label.contains("25") -> "26.1 – 26.3"
    else -> "1.20.5 – 1.21.11"
}

private fun gradleVersionForJava(runtime: JavaRuntime): String = when {
    runtime.name.contains("17") || runtime.label.contains("17") -> "8.5"
    runtime.name.contains("21") || runtime.label.contains("21") -> "8.9"
    runtime.name.contains("25") || runtime.label.contains("25") -> "8.12"
    else -> "8.9"
}

@Composable
fun BuildScreen(
    state: VortexUiState,
    onSelectWorkspaceGroup: (WorkspaceGroup) -> Unit,
    onSelectMode: (BuildMode) -> Unit,
    onUpdatePluginPlatform: (PluginPlatform) -> Unit,
    onUpdateModLoader: (ModLoader) -> Unit,
    onUpdateScriptRuntime: (ScriptRuntime) -> Unit,
    onUpdateMinecraftVersion: (String) -> Unit,
    onUpdateJavaRuntime: (JavaRuntime) -> Unit,
    onUpdateUniversalMode: (Boolean) -> Unit,
    onUpdateGodotGamePreset: (GodotGamePreset) -> Unit,
    onUpdateGodotGraphicsTier: (GodotGraphicsTier) -> Unit,
    onUpdateGodotRealismPreset: (GodotRealismPreset) -> Unit,
    onUpdateRepoName: (String) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onStartBuild: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val mode = state.selectedMode
    val config = state.workspaceConfig
    val activeGroup = mode.workspaceGroup
    val activeModel = remember(state.activeModel) { VortexDefaults.sanitizeModel(state.activeModel) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (state.editingProjectId != null) {
            item(key = "editing_banner") {
                EditingProjectBanner(
                    repoName = state.repoNameInput,
                    onCancelEdit = onCancelEdit
                )
            }
        }

        item(key = "workspace_selector") {
            GlassCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "WORKSPACE TARGET",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    }
                    Text(
                        text = mode.timeoutShortLabel,
                        color = accents.secondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accents.secondary.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(WorkspaceGroup.entries, key = { it.name }) { group ->
                        val selected = group == activeGroup
                        SelectorPill(
                            label = group.label,
                            subtitle = group.subtitle,
                            selected = selected,
                            onClick = { onSelectWorkspaceGroup(group) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = activeGroup == WorkspaceGroup.APP_GAME,
                    enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompactModeTab(
                                label = "Android App",
                                selected = mode == BuildMode.ANDROID_APP,
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectMode(BuildMode.ANDROID_APP) }
                            )
                            CompactModeTab(
                                label = "Godot 4 3D",
                                selected = mode == BuildMode.GODOT_GAME,
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectMode(BuildMode.GODOT_GAME) }
                            )
                        }
                    }
                }
            }
        }

        if (mode == BuildMode.PLUGIN || mode == BuildMode.MOD) {
            item(key = "minecraft_config") {
                MinecraftBuildConfigCard(
                    mode = mode,
                    pluginPlatform = config.pluginPlatform,
                    modLoader = config.modLoader,
                    selectedJava = config.selectedJavaRuntime,
                    minecraftVersion = config.minecraftVersion,
                    universalMode = config.universalMode,
                    onUpdatePluginPlatform = onUpdatePluginPlatform,
                    onUpdateModLoader = onUpdateModLoader,
                    onUpdateJavaRuntime = onUpdateJavaRuntime,
                    onUpdateMinecraftVersion = onUpdateMinecraftVersion,
                    onUpdateUniversalMode = onUpdateUniversalMode
                )
            }
        }

        if (mode == BuildMode.SCRIPT) {
            item(key = "script_config") {
                ScriptConfigCard(
                    selectedRuntime = config.scriptRuntime,
                    onUpdateScriptRuntime = onUpdateScriptRuntime
                )
            }
        }

        if (mode == BuildMode.GODOT_GAME) {
            item(key = "godot_config") {
                GodotConfigCard(
                    preset = config.godotGamePreset,
                    graphicsTier = config.godotGraphicsTier,
                    realismPreset = config.godotRealismPreset,
                    onUpdateGodotGamePreset = onUpdateGodotGamePreset,
                    onUpdateGodotGraphicsTier = onUpdateGodotGraphicsTier,
                    onUpdateGodotRealismPreset = onUpdateGodotRealismPreset
                )
            }
        }

        if (mode == BuildMode.MY_EDITION) {
            item(key = "my_edition_info") {
                MyEditionInfoCard(timeoutLabel = mode.timeoutLabel)
            }
        }

        item(key = "project_inputs") {
            GlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "PROJECT BLUEPRINT",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Repository Name",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.repoNameInput,
                    onValueChange = onUpdateRepoName,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !state.isBuilding,
                    placeholder = {
                        Text(
                            text = when (mode) {
                                BuildMode.PLUGIN -> "e.g. VortexEconomyPlugin"
                                BuildMode.MOD -> "e.g. VortexSkyblockMod"
                                BuildMode.GODOT_GAME -> "e.g. VortexDrift3D"
                                BuildMode.SCRIPT -> "e.g. VortexAutoBackup"
                                BuildMode.MY_EDITION -> "e.g. MyVortexLauncher"
                                BuildMode.ANDROID_APP -> "e.g. VortexNotesApp"
                            },
                            color = VortexPalette.TextMuted
                        )
                    },
                    colors = vortexFieldColors(accents.primary),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Build Prompt",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.promptInput,
                    onValueChange = onUpdatePrompt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 148.dp),
                    enabled = !state.isBuilding,
                    placeholder = {
                        Text(
                            text = mode.placeholderHint,
                            color = VortexPalette.TextMuted,
                            fontSize = 13.sp
                        )
                    },
                    colors = vortexFieldColors(accents.primary),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = activeModel,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = mode.timeoutLabel,
                        color = VortexPalette.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(Modifier.height(14.dp))

                val canBuild = !state.isBuilding &&
                    state.repoNameInput.isNotBlank() &&
                    state.promptInput.isNotBlank()

                VortexGradientButton(
                    text = when {
                        state.isBuilding -> "Forging Build Pipeline..."
                        state.editingProjectId != null -> "Rebuild & Push Update"
                        else -> "Forge & Push to GitHub"
                    },
                    onClick = onStartBuild,
                    enabled = canBuild,
                    isLoading = state.isBuilding,
                    icon = Icons.Rounded.RocketLaunch
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MinecraftBuildConfigCard(
    mode: BuildMode,
    pluginPlatform: PluginPlatform,
    modLoader: ModLoader,
    selectedJava: JavaRuntime,
    minecraftVersion: String,
    universalMode: Boolean,
    onUpdatePluginPlatform: (PluginPlatform) -> Unit,
    onUpdateModLoader: (ModLoader) -> Unit,
    onUpdateJavaRuntime: (JavaRuntime) -> Unit,
    onUpdateMinecraftVersion: (String) -> Unit,
    onUpdateUniversalMode: (Boolean) -> Unit
) {
    val accents = LocalVortexAccents.current
    var javaMenuExpanded by remember { mutableStateOf(false) }
    var mcMenuExpanded by remember { mutableStateOf(false) }

    val compatibleMcVersions = remember(selectedJava) {
        minecraftVersionsForJava(selectedJava)
    }
    val effectiveMcVersion = remember(minecraftVersion, compatibleMcVersions) {
        if (minecraftVersion in compatibleMcVersions) {
            minecraftVersion
        } else {
            compatibleMcVersions.first()
        }
    }
    val resolvedToolchain = remember(effectiveMcVersion, selectedJava, universalMode) {
        MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = effectiveMcVersion,
            javaRuntime = selectedJava,
            universalMode = universalMode
        )
    }

    GlassCard(highlighted = universalMode) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = accents.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (mode == BuildMode.PLUGIN) {
                        "MC PLUGIN PLATFORM"
                    } else {
                        "MC MOD LOADER"
                    },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
            Text(
                text = if (mode == BuildMode.PLUGIN) pluginPlatform.label else modLoader.label,
                color = accents.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accents.primary.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        if (mode == BuildMode.PLUGIN) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PluginPlatform.entries.forEach { platform ->
                    CompactModeTab(
                        label = platform.label,
                        selected = platform == pluginPlatform,
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdatePluginPlatform(platform) }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModLoader.entries.forEach { loader ->
                    CompactModeTab(
                        label = loader.label,
                        selected = loader == modLoader,
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateModLoader(loader) }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Spacer(Modifier.height(14.dp))

        val toggleShape = RoundedCornerShape(14.dp)
        val toggleBorder = if (universalMode) {
            accents.borderBrush
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        }
        val toggleBg = if (universalMode) {
            Brush.horizontalGradient(
                listOf(
                    accents.primary.copy(alpha = 0.18f),
                    accents.secondary.copy(alpha = 0.14f)
                )
            )
        } else {
            Brush.horizontalGradient(
                listOf(
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.03f)
                )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(toggleShape)
                .background(toggleBg)
                .border(width = if (universalMode) 1.2.dp else 1.dp, brush = toggleBorder, shape = toggleShape)
                .clickable {
                    val next = !universalMode
                    if (next) {
                        javaMenuExpanded = false
                        mcMenuExpanded = false
                    }
                    onUpdateUniversalMode(next)
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (universalMode) {
                                accents.primary.copy(alpha = 0.22f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (universalMode) accents.primary else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Universal Mode (All Versions)",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (universalMode) {
                            "Broad multi-version compatibility enabled for AI & CI"
                        } else {
                            "Off — pick an exact Java runtime & Minecraft version"
                        },
                        color = if (universalMode) {
                            Color.White.copy(alpha = 0.85f)
                        } else {
                            VortexPalette.TextMuted
                        },
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = universalMode,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        javaMenuExpanded = false
                        mcMenuExpanded = false
                    }
                    onUpdateUniversalMode(enabled)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accents.primary,
                    uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                    uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                    uncheckedBorderColor = Color.White.copy(alpha = 0.24f)
                )
            )
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (universalMode) 0.42f else 1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TwoStepDropdownField(
                stepBadge = "STEP A",
                label = "Java Runtime",
                displayValue = "${selectedJava.label}  (${defaultRangeForJava(selectedJava)})",
                supportingText = "Gradle ${gradleVersionForJava(selectedJava)} compatible runtime",
                enabled = !universalMode,
                expanded = javaMenuExpanded && !universalMode,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = accents.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onToggleExpand = {
                    if (!universalMode) {
                        mcMenuExpanded = false
                        javaMenuExpanded = !javaMenuExpanded
                    }
                },
                onDismiss = { javaMenuExpanded = false }
            ) {
                JavaRuntime.entries.forEach { runtime ->
                    val isSelected = runtime == selectedJava
                    val range = defaultRangeForJava(runtime)
                    val count = minecraftVersionsForJava(runtime).size
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = "${runtime.label}  ·  $range",
                                    color = if (isSelected) accents.primary else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = "$count versions · Gradle ${gradleVersionForJava(runtime)}",
                                    color = VortexPalette.TextMuted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        },
                        trailingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = accents.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = {
                            javaMenuExpanded = false
                            onUpdateJavaRuntime(runtime)
                            val nextVersions = minecraftVersionsForJava(runtime)
                            if (minecraftVersion !in nextVersions) {
                                onUpdateMinecraftVersion(nextVersions.first())
                            }
                        }
                    )
                }
            }

            TwoStepDropdownField(
                stepBadge = "STEP B",
                label = "Minecraft Version (${selectedJava.label})",
                displayValue = "Minecraft $effectiveMcVersion",
                supportingText = "${compatibleMcVersions.size} versions supported by ${selectedJava.label}",
                enabled = !universalMode,
                expanded = mcMenuExpanded && !universalMode,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = accents.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onToggleExpand = {
                    if (!universalMode) {
                        javaMenuExpanded = false
                        mcMenuExpanded = !mcMenuExpanded
                    }
                },
                onDismiss = { mcMenuExpanded = false }
            ) {
                compatibleMcVersions.forEach { version ->
                    val isSelected = version == effectiveMcVersion
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Minecraft $version",
                                color = if (isSelected) accents.primary else Color.White,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        trailingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = accents.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = {
                            mcMenuExpanded = false
                            onUpdateMinecraftVersion(version)
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (universalMode) {
                        accents.primary.copy(alpha = 0.12f)
                    } else {
                        accents.secondary.copy(alpha = 0.10f)
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (universalMode) {
                        accents.primary.copy(alpha = 0.36f)
                    } else {
                        accents.secondary.copy(alpha = 0.30f)
                    },
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = if (universalMode) accents.primary else accents.secondary,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (universalMode) {
                        "GITHUB ACTIONS · UNIVERSAL COMPATIBILITY"
                    } else {
                        "GITHUB ACTIONS · EXACT TOOLCHAIN"
                    },
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )
                Text(
                    text = if (universalMode) {
                        "Targets MC 1.16.5 – 1.21.11 / 26.x with cross-version-safe APIs. Builds with Java ${resolvedToolchain.javaVersion} (bytecode ${resolvedToolchain.bytecodeTarget}) & Gradle ${resolvedToolchain.gradleVersion}."
                    } else {
                        "MC $effectiveMcVersion · Java ${resolvedToolchain.javaVersion} (bytecode ${resolvedToolchain.bytecodeTarget}) · Gradle ${resolvedToolchain.gradleVersion}"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontFamily = if (universalMode) FontFamily.Default else FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun TwoStepDropdownField(
    stepBadge: String,
    label: String,
    displayValue: String,
    supportingText: String,
    enabled: Boolean,
    expanded: Boolean,
    leadingIcon: @Composable () -> Unit,
    onToggleExpand: () -> Unit,
    onDismiss: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(12.dp)
    val borderColor = when {
        !enabled -> Color.White.copy(alpha = 0.10f)
        expanded -> accents.primary.copy(alpha = 0.85f)
        else -> Color.White.copy(alpha = 0.16f)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stepBadge,
                color = if (enabled) accents.primary else VortexPalette.TextMuted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (enabled) {
                            accents.primary.copy(alpha = 0.16f)
                        } else {
                            Color.White.copy(alpha = 0.06f)
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = label,
                color = if (enabled) Color.White.copy(alpha = 0.9f) else VortexPalette.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(6.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Color(0xB30F162A))
                    .border(width = if (expanded) 1.3.dp else 1.dp, color = borderColor, shape = shape)
                    .clickable(enabled = enabled, onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leadingIcon()
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = displayValue,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (enabled) supportingText else "Disabled while Universal Mode is ON",
                            color = VortexPalette.TextMuted,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Select",
                    tint = if (enabled) Color.White.copy(alpha = 0.8f) else VortexPalette.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = onDismiss,
                modifier = Modifier
                    .background(Color(0xFF131A2E))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    .heightIn(max = 280.dp)
            ) {
                menuContent()
            }
        }
    }
}

@Composable
private fun ScriptConfigCard(
    selectedRuntime: ScriptRuntime,
    onUpdateScriptRuntime: (ScriptRuntime) -> Unit
) {
    val accents = LocalVortexAccents.current
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = accents.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "SCRIPT RUNTIME",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScriptRuntime.entries.forEach { runtime ->
                CompactModeTab(
                    label = "${runtime.label} (.${runtime.fileExt})",
                    selected = runtime == selectedRuntime,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateScriptRuntime(runtime) }
                )
            }
        }
    }
}

@Composable
private fun GodotConfigCard(
    preset: GodotGamePreset,
    graphicsTier: GodotGraphicsTier,
    realismPreset: GodotRealismPreset,
    onUpdateGodotGamePreset: (GodotGamePreset) -> Unit,
    onUpdateGodotGraphicsTier: (GodotGraphicsTier) -> Unit,
    onUpdateGodotRealismPreset: (GodotRealismPreset) -> Unit
) {
    val accents = LocalVortexAccents.current
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = accents.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "GODOT 4 3D CONFIGURATION",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Game Preset",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GodotGamePreset.entries, key = { it.name }) { item ->
                CompactChip(
                    label = item.label,
                    selected = item == preset,
                    onClick = { onUpdateGodotGamePreset(item) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Graphics Tier",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GodotGraphicsTier.entries, key = { it.name }) { item ->
                CompactChip(
                    label = item.label,
                    selected = item == graphicsTier,
                    onClick = { onUpdateGodotGraphicsTier(item) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Realism Profile",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GodotRealismPreset.entries, key = { it.name }) { item ->
                CompactChip(
                    label = item.label,
                    selected = item == realismPreset,
                    onClick = { onUpdateGodotRealismPreset(item) }
                )
            }
        }
    }
}

@Composable
private fun MyEditionInfoCard(timeoutLabel: String) {
    val accents = LocalVortexAccents.current
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = accents.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "MY EDITION · LAUNCHER PIPELINE",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Extended $timeoutLabel AI generation window enabled with persistent keystore signing for seamless in-place APK upgrades.",
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun EditingProjectBanner(
    repoName: String,
    onCancelEdit: () -> Unit
) {
    val accents = LocalVortexAccents.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accents.primary.copy(alpha = 0.14f))
            .border(1.dp, accents.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "EDITING EXISTING PROJECT",
                color = accents.primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
            Text(
                text = repoName.ifBlank { "Unnamed Repository" },
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onCancelEdit) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancel Edit",
                tint = Color.White
            )
        }
    }
}

@Composable
private fun SelectorPill(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) {
                    accents.buttonBrush
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.04f)
                        )
                    )
                }
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = if (selected) Color.White.copy(alpha = 0.88f) else VortexPalette.TextMuted,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactModeTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) accents.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f)
            )
            .border(
                width = 1.dp,
                color = if (selected) accents.primary else Color.White.copy(alpha = 0.12f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else VortexPalette.TextMuted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accents = LocalVortexAccents.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) accents.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f)
            )
            .border(
                width = 1.dp,
                color = if (selected) accents.primary else Color.White.copy(alpha = 0.12f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else VortexPalette.TextMuted,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun vortexFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedPlaceholderColor = VortexPalette.TextMuted,
    unfocusedPlaceholderColor = VortexPalette.TextMuted,
    cursorColor = accent,
    focusedContainerColor = Color(0xB30F162A),
    unfocusedContainerColor = Color(0x990F162A)
)
