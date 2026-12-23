package com.termiusx.ui.monitor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MiscellaneousServices
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.filled.ToggleOn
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
import com.termiusx.monitor.ServiceAction
import com.termiusx.monitor.ServiceFilterMode
import com.termiusx.monitor.ServicesSnapshot
import com.termiusx.monitor.SystemdServiceItem
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import java.util.Locale

@Composable
internal fun ServerServicesTab(
    snapshot: ServicesSnapshot,
    busyUnit: String?,
    onRefresh: () -> Unit,
    onAction: (SystemdServiceItem, ServiceAction) -> Unit,
    onViewLogs: (SystemdServiceItem) -> Unit
) {
    val extras = TermiVaultThemeExtras
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(ServiceFilterMode.ALL) }
    var confirmStopTarget by remember { mutableStateOf<SystemdServiceItem?>(null) }

    val activeCount = remember(snapshot.services) { snapshot.services.count { it.isActive } }
    val failedCount = remember(snapshot.services) { snapshot.services.count { it.isFailed } }

    val filtered = remember(snapshot.services, query, filterMode) {
        val q = query.trim()
        snapshot.services.filter { svc ->
            val matchesFilter = when (filterMode) {
                ServiceFilterMode.ALL -> true
                ServiceFilterMode.ACTIVE -> svc.isActive
                ServiceFilterMode.FAILED -> svc.isFailed
                ServiceFilterMode.INACTIVE -> !svc.isActive && !svc.isFailed
            }
            val matchesQuery = q.isEmpty() ||
                svc.unit.contains(q, ignoreCase = true) ||
                svc.description.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "svc_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "$activeCount ACTIVE" + if (failedCount > 0) " • $failedCount FAILED" else "",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (failedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onTertiaryContainer,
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
                    modifier = Modifier.testTag("btn_services_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh systemd services",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (!snapshot.isUnavailable) {
            item(key = "svc_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search services (nginx, docker, ssh)…") },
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
                            .testTag("input_services_search")
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ServiceFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("chip_svc_${mode.name.lowercase(Locale.US)}")
                            )
                        }
                    }
                }
            }
        }

        if (snapshot.isUnavailable) {
            item(key = "svc_unavailable") {
                MonitorEmptyCard(
                    icon = Icons.Filled.MiscellaneousServices,
                    title = "systemd not available",
                    subtitle = "This server does not expose systemctl (e.g., Alpine OpenRC or minimal container).",
                    actionLabel = "Re-check",
                    onAction = onRefresh
                )
            }
        } else if (!snapshot.errorMessage.isNullOrBlank()) {
            item(key = "svc_error") {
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
                        FilledTonalButton(onClick = onRefresh) { Text("Retry") }
                    }
                }
            }
        } else if (snapshot.isLoading && snapshot.services.isEmpty()) {
            item(key = "svc_loading") {
                MonitorLoadingCard("Reading systemd service units…")
            }
        } else if (filtered.isEmpty()) {
            item(key = "svc_empty") {
                MonitorEmptyCard(
                    icon = Icons.Filled.MiscellaneousServices,
                    title = "No matching services",
                    subtitle = "Try a different filter or refresh the unit list.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            }
        } else {
            items(filtered, key = { it.unit }) { svc ->
                ServiceRowCard(
                    service = svc,
                    isBusy = busyUnit == svc.unit,
                    activeColor = extras.statusConnected,
                    onAction = { action ->
                        if (action == ServiceAction.STOP) confirmStopTarget = svc
                        else onAction(svc, action)
                    },
                    onViewLogs = { onViewLogs(svc) }
                )
            }
        }
    }

    confirmStopTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmStopTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Stop ${target.shortName}?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Stopping '${target.unit}' may interrupt running apps or SSH access if it's a critical service.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmStopTarget = null
                        onAction(target, ServiceAction.STOP)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Stop Service", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStopTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ServiceRowCard(
    service: SystemdServiceItem,
    isBusy: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    onAction: (ServiceAction) -> Unit,
    onViewLogs: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val stateColor = when {
        service.isFailed -> MaterialTheme.colorScheme.error
        service.isActive -> activeColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            0.8.dp,
            if (service.isFailed) stateColor.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("svc_row_${service.shortName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(stateColor)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = service.shortName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = stateColor.copy(alpha = 0.14f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${service.activeState} (${service.subState})",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = stateColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (service.description.isNotBlank()) {
                        Text(
                            text = service.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More actions for ${service.shortName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("Reload Config") },
                                leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                onClick = { menuOpen = false; onAction(ServiceAction.RELOAD) }
                            )
                            DropdownMenuItem(
                                text = { Text("Enable at Boot") },
                                leadingIcon = { Icon(Icons.Filled.ToggleOn, contentDescription = null) },
                                onClick = { menuOpen = false; onAction(ServiceAction.ENABLE) }
                            )
                            DropdownMenuItem(
                                text = { Text("Disable at Boot") },
                                leadingIcon = { Icon(Icons.Filled.ToggleOff, contentDescription = null) },
                                onClick = { menuOpen = false; onAction(ServiceAction.DISABLE) }
                            )
                            DropdownMenuItem(
                                text = { Text("Journal Logs") },
                                leadingIcon = { Icon(Icons.Filled.Article, contentDescription = null) },
                                onClick = { menuOpen = false; onViewLogs() }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (service.isActive) {
                    FilledTonalButton(
                        onClick = { onAction(ServiceAction.RESTART) },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restart", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = { onAction(ServiceAction.STOP) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { onAction(ServiceAction.START) },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Start", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
                FilledTonalButton(
                    onClick = onViewLogs,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Article, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Logs", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
