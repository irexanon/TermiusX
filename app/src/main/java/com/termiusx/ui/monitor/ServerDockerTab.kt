package com.termiusx.ui.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.monitor.DockerAction
import com.termiusx.monitor.DockerContainerItem
import com.termiusx.monitor.DockerFilterMode
import com.termiusx.monitor.DockerSnapshot
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServerDockerTab(
    snapshot: DockerSnapshot,
    busyContainerId: String?,
    onRefresh: () -> Unit,
    onAction: (DockerContainerItem, DockerAction) -> Unit,
    onViewLogs: (DockerContainerItem) -> Unit
) {
    val extras = TermiVaultThemeExtras
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(DockerFilterMode.ALL) }
    var confirmRemoveTarget by remember { mutableStateOf<DockerContainerItem?>(null) }

    val runningCount = remember(snapshot.containers) { snapshot.containers.count { it.isRunning } }
    val filtered = remember(snapshot.containers, query, filterMode) {
        snapshot.containers.filter { c ->
            val matchesFilter = when (filterMode) {
                DockerFilterMode.ALL -> true
                DockerFilterMode.RUNNING -> c.isRunning
                DockerFilterMode.STOPPED -> !c.isRunning
            }
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                c.name.contains(q, ignoreCase = true) ||
                c.image.contains(q, ignoreCase = true) ||
                c.id.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "docker_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "${snapshot.runtime.uppercase(Locale.US)} • $runningCount/${snapshot.containers.size} UP",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (snapshot.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("btn_docker_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh containers",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (!snapshot.isUnavailable) {
            item(key = "docker_search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search containers or images…") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_docker_search")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DockerFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("chip_docker_${mode.name.lowercase(Locale.US)}")
                            )
                        }
                    }
                }
            }
        }

        if (snapshot.isUnavailable) {
            item(key = "docker_unavailable") {
                MonitorEmptyCard(
                    icon = Icons.Filled.Inventory2,
                    title = "Docker / Podman not installed",
                    subtitle = "Install Docker or Podman on this host to manage containers, stats, and logs right here.",
                    actionLabel = "Re-check",
                    onAction = onRefresh
                )
            }
        } else if (!snapshot.errorMessage.isNullOrBlank()) {
            item(key = "docker_error") {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = snapshot.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = onRefresh) {
                            Text("Retry")
                        }
                    }
                }
            }
        } else if (snapshot.isLoading && snapshot.containers.isEmpty()) {
            item(key = "docker_loading") {
                MonitorLoadingCard("Loading ${snapshot.runtime} containers & stats…")
            }
        } else if (filtered.isEmpty()) {
            item(key = "docker_empty") {
                MonitorEmptyCard(
                    icon = Icons.Filled.Inventory2,
                    title = if (snapshot.containers.isEmpty()) "No containers found" else "No matching containers",
                    subtitle = if (snapshot.containers.isEmpty()) "Start a container on the server and tap Refresh."
                    else "Try adjusting your search or filter.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            }
        } else {
            items(filtered, key = { it.id }) { container ->
                DockerContainerCard(
                    container = container,
                    isBusy = busyContainerId == container.id,
                    statusRunningColor = extras.statusConnected,
                    statusPausedColor = extras.statusConnecting,
                    onAction = { action ->
                        if (action == DockerAction.REMOVE) confirmRemoveTarget = container
                        else onAction(container, action)
                    },
                    onViewLogs = { onViewLogs(container) }
                )
            }
        }
    }

    confirmRemoveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmRemoveTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remove Container?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This will forcefully stop and remove '${target.name}' (${target.image}). Any non-persisted container data will be lost.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemoveTarget = null
                        onAction(target, DockerAction.REMOVE)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DockerContainerCard(
    container: DockerContainerItem,
    isBusy: Boolean,
    statusRunningColor: androidx.compose.ui.graphics.Color,
    statusPausedColor: androidx.compose.ui.graphics.Color,
    onAction: (DockerAction) -> Unit,
    onViewLogs: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val stateColor = when {
        container.isRunning -> statusRunningColor
        container.isPaused -> statusPausedColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            0.9.dp,
            if (container.isRunning) stateColor.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("docker_card_${container.name}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(stateColor)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = container.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = container.image,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More actions for ${container.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("View Logs") },
                            leadingIcon = { Icon(Icons.Filled.Article, contentDescription = null) },
                            onClick = { menuOpen = false; onViewLogs() }
                        )
                        if (container.isRunning) {
                            DropdownMenuItem(
                                text = { Text("Pause") },
                                leadingIcon = { Icon(Icons.Filled.Pause, contentDescription = null) },
                                onClick = { menuOpen = false; onAction(DockerAction.PAUSE) }
                            )
                        } else if (container.isPaused) {
                            DropdownMenuItem(
                                text = { Text("Unpause") },
                                leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                                onClick = { menuOpen = false; onAction(DockerAction.UNPAUSE) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onAction(DockerAction.REMOVE) }
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                InfoChip(container.statusText.ifBlank { container.state })
                if (container.isRunning && container.cpuPercent >= 0f) {
                    InfoChip("CPU ${String.format(Locale.US, "%.1f%%", container.cpuPercent)}")
                }
                if (container.isRunning && container.memUsageText.isNotBlank()) {
                    InfoChip("RAM ${container.memUsageText.substringBefore(" /")}")
                }
                if (container.pids > 0) {
                    InfoChip("${container.pids} PIDs")
                }
            }

            if (container.ports.isNotBlank()) {
                Text(
                    text = container.ports,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (container.isRunning) {
                    FilledTonalButton(
                        onClick = { onAction(DockerAction.RESTART) },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Restart", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onAction(DockerAction.STOP) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Stop", maxLines = 1)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onAction(DockerAction.START) },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Start", maxLines = 1)
                    }
                }
                FilledTonalButton(
                    onClick = onViewLogs,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Article, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Logs", maxLines = 1)
                }
            }
        }
    }
}
