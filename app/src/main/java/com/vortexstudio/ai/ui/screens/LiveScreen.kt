package com.vortexstudio.ai.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortexstudio.ai.model.LogEntry
import com.vortexstudio.ai.model.LogFilter
import com.vortexstudio.ai.model.LogLevel
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.getModelSpec
import com.vortexstudio.ai.state.VortexUiState
import com.vortexstudio.ai.ui.components.GlassCard
import com.vortexstudio.ai.ui.theme.LocalVortexAccents
import com.vortexstudio.ai.ui.theme.VortexPalette
import java.io.File

private val StatusEmerald = Color(0xFF10B981)
private val StatusAmber = Color(0xFFF59E0B)
private val StatusRose = Color(0xFFF43F5E)
private val StatusCyan = Color(0xFF06B6D4)

@Composable
fun LiveScreen(
    state: VortexUiState,
    onFilterChange: (LogFilter) -> Unit,
    onClearLogs: () -> Unit,
    onSelectModel: (String) -> Unit = {},
    onToggleFallback: (Boolean) -> Unit = {},
    onProjectFilterChange: (String?) -> Unit = {},
    onDownloadApk: (String) -> Unit = {},
    onOpenApk: (File) -> Unit = {}
) {
    val accents = LocalVortexAccents.current
    val listState = rememberLazyListState()

    val filteredLogs = remember(state.logs, state.activeLogFilter, state.activeProjectLogFilterId) {
        state.logs.filter { entry ->
            val matchesProject = state.activeProjectLogFilterId == null || entry.projectId == state.activeProjectLogFilterId
            val matchesFilter = when (state.activeLogFilter) {
                LogFilter.ALL -> true
                LogFilter.AI -> entry.tag.equals("AI", ignoreCase = true)
                LogFilter.BUILD -> entry.tag.equals("Build", ignoreCase = true) || entry.tag.equals("APK", ignoreCase = true)
                LogFilter.SYSTEM -> entry.tag.equals("System", ignoreCase = true)
                LogFilter.ERROR -> entry.level == LogLevel.ERROR || entry.level == LogLevel.WARNING
            }
            matchesProject && matchesFilter
        }
    }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // AI Model selector / fallback banner
        GlassCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ACTIVE AI ENGINE",
                        color = accents.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    val activeSpec = getModelSpec(state.activeModel)
                    Text(
                        text = activeSpec.name,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Fallback",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = state.fallbackEnabled,
                        onCheckedChange = onToggleFallback,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = accents.primary,
                            checkedTrackColor = accents.primary.copy(alpha = 0.35f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(state.modelPriorityOrder) { model: String ->
                    val spec = getModelSpec(model)
                    val isSelected = model == state.activeModel
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) accents.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) accents.primary else Color.White.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier.clickable { onSelectModel(model) }
                    ) {
                        Text(
                            text = spec.name,
                            color = if (isSelected) accents.primary else Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // APK Download Progress Bar (if active)
        if (state.apkDownloadState.isDownloading || state.apkDownloadState.completedFilePath != null) {
            GlassCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (state.apkDownloadState.isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = accents.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.apkDownloadState.statusMessage.ifBlank { state.apkDownloadState.fileName },
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val completed = state.apkDownloadState.completedFilePath
                    if (completed != null) {
                        IconButton(
                            onClick = { onOpenApk(File(completed)) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Install APK",
                                tint = accents.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (state.apkDownloadState.isDownloading) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (state.apkDownloadState.totalBytes > 0) {
                        LinearProgressIndicator(
                            progress = { state.apkDownloadState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = accents.primary,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = accents.primary,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Filters and controls bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(LogFilter.entries.toTypedArray()) { filter ->
                    val isSelected = filter == state.activeLogFilter
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) accents.primary.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) accents.primary else Color.White.copy(alpha = 0.10f)
                        ),
                        modifier = Modifier.clickable { onFilterChange(filter) }
                    ) {
                        Text(
                            text = filter.label,
                            color = if (isSelected) accents.primary else Color.White.copy(alpha = 0.70f),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onClearLogs,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = "Clear Logs",
                    tint = Color.White.copy(alpha = 0.50f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Log List
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            color = Color(0xCC0E1424),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            if (filteredLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No logs recorded for this view.",
                        color = Color.White.copy(alpha = 0.40f),
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { log ->
                        LogItemRow(log = log)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogItemRow(log: LogEntry) {
    val (badgeColor, badgeIcon) = when (log.level) {
        LogLevel.INFO -> Pair(StatusCyan, Icons.Rounded.Info)
        LogLevel.WARNING -> Pair(StatusAmber, Icons.Rounded.WarningAmber)
        LogLevel.ERROR -> Pair(StatusRose, Icons.Rounded.ErrorOutline)
        LogLevel.SUCCESS -> Pair(StatusEmerald, Icons.Rounded.CheckCircle)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = log.timestamp,
            color = Color.White.copy(alpha = 0.40f),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = badgeColor.copy(alpha = 0.16f),
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Text(
                text = log.tag.uppercase(),
                color = badgeColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = log.message,
            color = when (log.level) {
                LogLevel.ERROR -> StatusRose
                LogLevel.WARNING -> StatusAmber
                LogLevel.SUCCESS -> StatusEmerald
                LogLevel.INFO -> Color.White.copy(alpha = 0.88f)
            },
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
