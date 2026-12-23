package com.termiusx.ui.monitor

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StopCircle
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.monitor.ProcessItem
import com.termiusx.monitor.ProcessSnapshot
import com.termiusx.monitor.ProcessSortMode
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
internal fun ServerProcessesTab(
    snapshot: ProcessSnapshot,
    busyPid: Int?,
    onRefresh: () -> Unit,
    onKill: (ProcessItem, Boolean) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(ProcessSortMode.CPU) }
    var confirmKill by remember { mutableStateOf<Pair<ProcessItem, Boolean>?>(null) }

    val visibleProcesses = remember(snapshot.processes, query, sortMode) {
        val q = query.trim()
        val filtered = if (q.isEmpty()) snapshot.processes else snapshot.processes.filter { p ->
            p.command.contains(q, ignoreCase = true) ||
                p.args.contains(q, ignoreCase = true) ||
                p.user.contains(q, ignoreCase = true) ||
                p.pid.toString().contains(q)
        }
        when (sortMode) {
            ProcessSortMode.CPU -> filtered.sortedByDescending { it.cpuPercent }
            ProcessSortMode.MEM -> filtered.sortedByDescending { it.memPercent }
            ProcessSortMode.PID -> filtered.sortedBy { it.pid }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "proc_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "${snapshot.processes.size} PROCESSES",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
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
                    modifier = Modifier.testTag("btn_processes_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh processes",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item(key = "proc_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search command, user, or PID…") },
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
                        .testTag("input_process_search")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProcessSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sortMode == mode,
                            onClick = { sortMode = mode },
                            label = { Text("Sort: ${mode.label}", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("chip_proc_sort_${mode.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }
        }

        if (!snapshot.errorMessage.isNullOrBlank()) {
            item(key = "proc_error") {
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
        } else if (snapshot.isLoading && snapshot.processes.isEmpty()) {
            item(key = "proc_loading") {
                MonitorLoadingCard("Sampling live process table…")
            }
        } else if (visibleProcesses.isEmpty()) {
            item(key = "proc_empty") {
                MonitorEmptyCard(
                    icon = Icons.Filled.Memory,
                    title = "No matching processes",
                    subtitle = "Clear your filter or refresh to inspect running tasks.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            }
        } else {
            items(visibleProcesses, key = { it.pid }) { proc ->
                ProcessRowCard(
                    proc = proc,
                    isBusy = busyPid == proc.pid,
                    onRequestKill = { force -> confirmKill = proc to force }
                )
            }
        }
    }

    confirmKill?.let { (target, force) ->
        AlertDialog(
            onDismissRequest = { confirmKill = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (force) "Force Kill (SIGKILL)?" else "Terminate Process?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Send ${if (force) "SIGKILL (-9)" else "SIGTERM (-15)"} to ${target.command} (PID ${target.pid}, user ${target.user}).",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmKill = null
                        onKill(target, force)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (force) "Force Kill" else "Terminate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmKill = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProcessRowCard(
    proc: ProcessItem,
    isBusy: Boolean,
    onRequestKill: (Boolean) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val cpuColor = metricSeverityColor(proc.cpuPercent, MaterialTheme.colorScheme.primary)
    val memColor = metricSeverityColor(proc.memPercent, MaterialTheme.colorScheme.secondary)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("proc_row_${proc.pid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = proc.command,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "PID ${proc.pid}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = proc.user,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = proc.args,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CPU ${String.format(Locale.US, "%.1f%%", proc.cpuPercent)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cpuColor
                    )
                    Text(
                        text = "RAM ${String.format(Locale.US, "%.1f%%", proc.memPercent)} (${formatByteCount(proc.rssKb * 1024L)})",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = memColor
                    )
                    Text(
                        text = proc.state,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Actions for PID ${proc.pid}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        DropdownMenuItem(
                            text = { Text("Terminate (SIGTERM)") },
                            leadingIcon = { Icon(Icons.Filled.StopCircle, contentDescription = null) },
                            onClick = { menuOpen = false; onRequestKill(false) }
                        )
                        DropdownMenuItem(
                            text = { Text("Force Kill (SIGKILL)", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Filled.Dangerous, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onRequestKill(true) }
                        )
                    }
                }
            }
        }
    }
}
