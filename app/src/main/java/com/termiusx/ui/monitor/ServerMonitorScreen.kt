package com.termiusx.ui.monitor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.monitor.MonitorRefreshInterval
import com.termiusx.monitor.MonitoredHostState
import com.termiusx.monitor.ServerConnStatus
import com.termiusx.monitor.ServerTelemetryParser
import androidx.compose.runtime.rememberCoroutineScope
import com.termiusx.monitor.WakeOnLanSender
import com.termiusx.monitor.WolHostConfig
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.launch

@Composable
fun ServerMonitorScreen(
    viewModel: TermiVaultViewModel,
    onBack: () -> Unit,
    onOpenHostDetail: (HostEntity) -> Unit,
    onOpenSsh: (HostEntity) -> Unit,
    onOpenSftp: (HostEntity) -> Unit
) {
    val monitor = viewModel.sessionManager.serverMonitor
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val monitorStates by monitor.states.collectAsStateWithLifecycle()
    val refreshInterval by monitor.refreshInterval.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val extras = TermiVaultThemeExtras
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val sshHosts = remember(hosts) {
        hosts.filter { it.protocol == ConnectionProtocol.SSH.name || it.protocol == ConnectionProtocol.RESILIENT_SSH.name }
    }

    var intervalMenuOpen by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    LaunchedEffect(sshHosts) {
        monitor.startMonitoring(sshHosts)
    }

    DisposableEffect(Unit) {
        onDispose {
            monitor.stopPolling()
        }
    }

    val hostStates = remember(sshHosts, monitorStates) {
        sshHosts.map { host ->
            monitorStates[host.id] ?: MonitoredHostState(host = host)
        }
    }
    val onlineStates = remember(hostStates) {
        hostStates.filter { it.status == ServerConnStatus.ONLINE && it.snapshot != null }
    }
    val avgCpu = remember(onlineStates) {
        if (onlineStates.isEmpty()) 0f
        else onlineStates.mapNotNull { it.snapshot?.cpu?.totalPercent }.average().toFloat()
    }
    val totalRx = remember(onlineStates) {
        onlineStates.sumOf { it.snapshot?.totalRxBytesPerSec ?: 0L }
    }
    val totalTx = remember(onlineStates) {
        onlineStates.sumOf { it.snapshot?.totalTxBytesPerSec ?: 0L }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // Polished M3 Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_monitor_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Server Monitor",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (sshHosts.isNotEmpty()) {
                            Surface(
                                color = if (onlineStates.isNotEmpty()) {
                                    extras.statusConnected.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "${onlineStates.size}/${sshHosts.size}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (onlineStates.isNotEmpty()) extras.statusConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (refreshInterval == MonitorRefreshInterval.PAUSED) "Auto-refresh paused"
                        else "Live telemetry every ${refreshInterval.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Refresh Interval Selector Pill
                Box {
                    Surface(
                        onClick = { intervalMenuOpen = true },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_monitor_interval")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (refreshInterval == MonitorRefreshInterval.PAUSED) {
                                    Icons.Filled.Pause
                                } else {
                                    Icons.Filled.Schedule
                                },
                                contentDescription = "Refresh interval",
                                tint = if (refreshInterval == MonitorRefreshInterval.PAUSED) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = refreshInterval.label,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = intervalMenuOpen,
                        onDismissRequest = { intervalMenuOpen = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        MonitorRefreshInterval.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (option == MonitorRefreshInterval.PAUSED) "Pause auto-refresh"
                                        else "Refresh every ${option.label}"
                                    )
                                },
                                trailingIcon = if (refreshInterval == option) {
                                    {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    monitor.setRefreshInterval(option)
                                    intervalMenuOpen = false
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { monitor.refreshAll(sshHosts) },
                    enabled = sshHosts.isNotEmpty(),
                    modifier = Modifier.testTag("btn_monitor_refresh_all")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh all servers",
                        tint = if (sshHosts.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (sshHosts.isEmpty()) {
            EmptyOrFilteredState(
                icon = Icons.Filled.MonitorHeart,
                title = "No SSH Servers Yet",
                subtitle = "Add an SSH server in the Hosts screen to monitor live CPU, RAM, Disk, Network speeds, and temperatures here.",
                actionLabel = "Back to Hosts",
                onAction = onBack
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = when {
                    maxWidth >= 900.dp -> 3
                    maxWidth >= 600.dp -> 2
                    else -> 1
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Summary Strip Header
                    item(
                        key = "__summary__",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        MonitorSummaryStrip(
                            onlineCount = onlineStates.size,
                            totalCount = sshHosts.size,
                            avgCpu = avgCpu,
                            totalRxBps = totalRx,
                            totalTxBps = totalTx
                        )
                    }

                    items(hostStates, key = { it.host.id }) { state ->
                        val wolCfg = prefs.wolConfigs[state.host.id]
                        MonitorHostCard(
                            state = state,
                            wolConfig = wolCfg,
                            onWake = if (wolCfg?.isConfigured == true) {
                                {
                                    scope.launch {
                                        val res = WakeOnLanSender.send(wolCfg)
                                        snackbarHostState.showSnackbar(
                                            res.getOrElse { it.message ?: "Failed to send Wake-on-LAN packet" }
                                        )
                                    }
                                }
                            } else null,
                            onClick = { onOpenHostDetail(state.host) },
                            onRetry = { monitor.refreshHost(state.host) },
                            onOpenSsh = { onOpenSsh(state.host) },
                            onOpenSftp = { onOpenSftp(state.host) }
                        )
                    }

                    item(
                        key = "__bottom_spacer__",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun MonitorSummaryStrip(
    onlineCount: Int,
    totalCount: Int,
    avgCpu: Float,
    totalRxBps: Long,
    totalTxBps: Long
) {
    val extras = TermiVaultThemeExtras
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SummaryStatPill(
            label = "Online",
            value = "$onlineCount / $totalCount",
            accent = if (onlineCount > 0) extras.statusConnected else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        SummaryStatPill(
            label = "Avg CPU",
            value = if (onlineCount > 0) ServerTelemetryParser.formatPercent(avgCpu) else "--",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        SummaryStatPill(
            label = "Traffic",
            value = if (onlineCount > 0) "↓${ServerTelemetryParser.formatSpeedBps(totalRxBps)}" else "--",
            secondaryValue = if (onlineCount > 0) "↑${ServerTelemetryParser.formatSpeedBps(totalTxBps)}" else null,
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    secondaryValue: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryValue.isNullOrBlank()) {
                    Text(
                        text = secondaryValue,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun MonitorHostCard(
    state: MonitoredHostState,
    wolConfig: WolHostConfig? = null,
    onWake: (() -> Unit)? = null,
    onClick: () -> Unit,
    onRetry: () -> Unit,
    onOpenSsh: () -> Unit,
    onOpenSftp: () -> Unit
) {
    val host = state.host
    val snap = state.snapshot
    val extras = TermiVaultThemeExtras
    val isOnline = state.status == ServerConnStatus.ONLINE && snap != null
    val isError = state.status == ServerConnStatus.ERROR

    val borderStroke = when (state.status) {
        ServerConnStatus.ONLINE -> BorderStroke(1.dp, extras.statusConnected.copy(alpha = 0.35f))
        ServerConnStatus.ERROR -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
        else -> BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }

    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        border = borderStroke,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monitor_host_card_${host.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header: Status Dot + Name + OS/Uptime + Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            when (state.status) {
                                ServerConnStatus.ONLINE -> extras.statusConnected.copy(alpha = 0.14f)
                                ServerConnStatus.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Dns,
                        contentDescription = null,
                        tint = when (state.status) {
                            ServerConnStatus.ONLINE -> extras.statusConnected
                            ServerConnStatus.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ServerStatusDot(status = state.status, size = 8.dp)
                        Text(
                            text = host.label.ifBlank { host.address },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val sub = when {
                        snap != null -> buildString {
                            if (snap.osName.isNotBlank()) {
                                append(snap.osName)
                                append(" • ")
                            }
                            append("up ")
                            append(ServerTelemetryParser.formatUptime(snap.uptimeSeconds))
                        }
                        state.status == ServerConnStatus.CONNECTING -> "Connecting to ${host.address}…"
                        else -> "${host.username.ifBlank { "root" }}@${host.address}"
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenSsh) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = "Open SSH Terminal",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onOpenSftp) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = "Open SFTP",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = snap != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (snap != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // 3 Circular Cockpit Gauges
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            CircularMetricGauge(
                                label = "CPU",
                                percent = snap.cpu.totalPercent,
                                accentColor = MaterialTheme.colorScheme.primary,
                                subtitle = if (snap.cpu.coreCount > 0) "${snap.cpu.coreCount} cores" else null,
                                diameter = 66.dp
                            )
                            CircularMetricGauge(
                                label = "RAM",
                                percent = snap.memory.usedPercent,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                subtitle = formatByteCount(snap.memory.usedBytes),
                                diameter = 66.dp
                            )
                            CircularMetricGauge(
                                label = "Disk",
                                percent = snap.primaryDiskPercent,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                subtitle = formatByteCount(snap.totalDiskUsedBytes),
                                diameter = 66.dp
                            )
                        }

                        // Live CPU Sparkline Trend
                        if (snap.cpuHistory.size >= 2) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SparklineAreaChart(
                                    samples = snap.cpuHistory,
                                    lineColor = metricSeverityColor(snap.cpu.totalPercent, MaterialTheme.colorScheme.primary),
                                    maxValueOverride = 100f,
                                    height = 42.dp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Bottom telemetry chips: Load Avg + Net Speeds + Max Temp
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = "Download speed",
                                        tint = extras.statusConnected,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = ServerTelemetryParser.formatSpeedBps(snap.totalRxBytesPerSec),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "Upload speed",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = ServerTelemetryParser.formatSpeedBps(snap.totalTxBytesPerSec),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                snap.maxTempCelsius?.let { temp ->
                                    Surface(
                                        color = if (temp >= 75f) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = CircleShape
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Thermostat,
                                                contentDescription = null,
                                                tint = if (temp >= 75f) MaterialTheme.colorScheme.error else extras.statusConnecting,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = ServerTelemetryParser.formatCelsius(temp),
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "load ${String.format(java.util.Locale.US, "%.2f", snap.load1)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (snap == null && state.status == ServerConnStatus.CONNECTING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = extras.statusConnecting
                    )
                    Text(
                        text = "Reading live metrics over SSH…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isError && !state.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (wolConfig?.isConfigured == true && onWake != null) {
                            FilledTonalButton(
                                onClick = onWake,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Wake", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        FilledTonalButton(
                            onClick = onRetry,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Retry", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (!isOnline && state.status == ServerConnStatus.IDLE) {
                Text(
                    text = "Tap to inspect server metrics",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
