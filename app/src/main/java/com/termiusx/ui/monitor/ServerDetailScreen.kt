package com.termiusx.ui.monitor

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.HostEntity
import com.termiusx.monitor.MonitorRefreshInterval
import com.termiusx.monitor.MonitoredHostState
import com.termiusx.monitor.ServerConnStatus
import com.termiusx.monitor.ServerTelemetryParser
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MiscellaneousServices
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.rememberCoroutineScope
import com.termiusx.monitor.DockerContainerItem
import com.termiusx.monitor.DockerSnapshot
import com.termiusx.monitor.ProcessSnapshot
import com.termiusx.monitor.ServerDetailTab
import com.termiusx.monitor.ServicesSnapshot
import com.termiusx.monitor.SystemdServiceItem
import com.termiusx.monitor.WakeOnLanSender
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServerDetailScreen(
    host: HostEntity,
    viewModel: TermiVaultViewModel,
    onBack: () -> Unit,
    onOpenSsh: (HostEntity) -> Unit,
    onOpenSftp: (HostEntity) -> Unit
) {
    val monitor = viewModel.sessionManager.serverMonitor
    val states by monitor.states.collectAsStateWithLifecycle()
    val dockerStates by monitor.dockerStates.collectAsStateWithLifecycle()
    val processStates by monitor.processStates.collectAsStateWithLifecycle()
    val serviceStates by monitor.serviceStates.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val refreshInterval by monitor.refreshInterval.collectAsStateWithLifecycle()
    val extras = TermiVaultThemeExtras
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val state = states[host.id] ?: MonitoredHostState(host = host)
    val snap = state.snapshot
    val dockerSnap = dockerStates[host.id] ?: DockerSnapshot()
    val processSnap = processStates[host.id] ?: ProcessSnapshot()
    val serviceSnap = serviceStates[host.id] ?: ServicesSnapshot()
    val wolConfig = prefs.wolConfigs[host.id]

    var selectedTab by remember { mutableStateOf(ServerDetailTab.OVERVIEW) }
    var intervalMenuOpen by remember { mutableStateOf(false) }
    var busyContainerId by remember { mutableStateOf<String?>(null) }
    var busyPid by remember { mutableStateOf<Int?>(null) }
    var busyServiceUnit by remember { mutableStateOf<String?>(null) }
    var isPowerBusy by remember { mutableStateOf(false) }

    // Shared Logs Bottom Sheet state
    var logTitle by remember { mutableStateOf<String?>(null) }
    var logSubtitle by remember { mutableStateOf("") }
    var logContent by remember { mutableStateOf("") }
    var logLoading by remember { mutableStateOf(false) }
    var logError by remember { mutableStateOf<String?>(null) }
    var logReloader by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun showToast(message: String) {
        scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    fun openDockerLogs(container: DockerContainerItem) {
        logTitle = container.name
        logSubtitle = "${dockerSnap.runtime} logs --tail 200 ${container.id.take(12)}"
        logContent = ""
        logError = null
        val loader = {
            logLoading = true
            logError = null
            scope.launch {
                val res = monitor.fetchDockerLogs(host, dockerSnap.runtime, container.id, 200)
                logLoading = false
                res.onSuccess { logContent = it }
                    .onFailure { logError = it.message ?: "Failed to load container logs." }
            }
            Unit
        }
        logReloader = loader
        loader()
    }

    fun openServiceLogs(service: SystemdServiceItem) {
        logTitle = service.shortName
        logSubtitle = "journalctl -u ${service.unit} -n 150"
        logContent = ""
        logError = null
        val loader = {
            logLoading = true
            logError = null
            scope.launch {
                val res = monitor.fetchServiceLogs(host, service.unit, 150)
                logLoading = false
                res.onSuccess { logContent = it }
                    .onFailure { logError = it.message ?: "Failed to load journal logs." }
            }
            Unit
        }
        logReloader = loader
        loader()
    }

    BackHandler { onBack() }

    LaunchedEffect(host.id) {
        monitor.startMonitoringSingleHost(host)
    }

    LaunchedEffect(selectedTab, host.id) {
        when (selectedTab) {
            ServerDetailTab.OVERVIEW -> Unit
            ServerDetailTab.DOCKER -> if (dockerSnap.lastUpdatedMs == 0L && !dockerSnap.isLoading) monitor.refreshDocker(host)
            ServerDetailTab.PROCESSES -> if (processSnap.lastUpdatedMs == 0L && !processSnap.isLoading) monitor.refreshProcesses(host)
            ServerDetailTab.SERVICES -> if (serviceSnap.lastUpdatedMs == 0L && !serviceSnap.isLoading) monitor.refreshServices(host)
        }
    }

    DisposableEffect(host.id) {
        onDispose {
            monitor.stopPolling()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // Detail Header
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
                    modifier = Modifier.testTag("btn_monitor_detail_back")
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
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ServerStatusDot(status = state.status, size = 8.dp)
                        Text(
                            text = host.label.ifBlank { host.address },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${host.username.ifBlank { "root" }}@${host.address}:${host.port ?: 22}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Surface(
                        onClick = { intervalMenuOpen = true },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                        modifier = Modifier.minimumInteractiveComponentSize()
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = refreshInterval.label,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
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
                                        if (option == MonitorRefreshInterval.PAUSED) "Pause auto-refresh"
                                        else "Refresh every ${option.label}"
                                    )
                                },
                                trailingIcon = if (refreshInterval == option) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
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
                    onClick = {
                        when (selectedTab) {
                            ServerDetailTab.OVERVIEW -> monitor.refreshHost(host)
                            ServerDetailTab.DOCKER -> monitor.refreshDocker(host)
                            ServerDetailTab.PROCESSES -> monitor.refreshProcesses(host)
                            ServerDetailTab.SERVICES -> monitor.refreshServices(host)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh current view",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Sleek M3 Pill Tabs: Overview | Docker | Processes | Services
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ServerDetailTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    val icon = when (tab) {
                        ServerDetailTab.OVERVIEW -> Icons.Filled.Dashboard
                        ServerDetailTab.DOCKER -> Icons.Filled.Inventory2
                        ServerDetailTab.PROCESSES -> Icons.Filled.Memory
                        ServerDetailTab.SERVICES -> Icons.Filled.MiscellaneousServices
                    }
                    Surface(
                        onClick = { selectedTab = tab },
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = CircleShape,
                        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        else BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tab_detail_${tab.name.lowercase(Locale.US)}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        when (selectedTab) {
            ServerDetailTab.DOCKER -> {
                ServerDockerTab(
                    snapshot = dockerSnap,
                    busyContainerId = busyContainerId,
                    onRefresh = { monitor.refreshDocker(host) },
                    onAction = { container, action ->
                        busyContainerId = container.id
                        scope.launch {
                            val res = monitor.runDockerAction(host, dockerSnap.runtime, container.id, action)
                            busyContainerId = null
                            res.onSuccess { showToast("${container.name}: ${action.label} done") }
                                .onFailure { showToast(it.message ?: "Action failed") }
                        }
                    },
                    onViewLogs = { openDockerLogs(it) }
                )
            }
            ServerDetailTab.PROCESSES -> {
                ServerProcessesTab(
                    snapshot = processSnap,
                    busyPid = busyPid,
                    onRefresh = { monitor.refreshProcesses(host) },
                    onKill = { proc, force ->
                        busyPid = proc.pid
                        scope.launch {
                            val res = monitor.killProcess(host, proc.pid, force)
                            busyPid = null
                            res.onSuccess { showToast(it) }
                                .onFailure { showToast(it.message ?: "Kill failed") }
                        }
                    }
                )
            }
            ServerDetailTab.SERVICES -> {
                ServerServicesTab(
                    snapshot = serviceSnap,
                    busyUnit = busyServiceUnit,
                    onRefresh = { monitor.refreshServices(host) },
                    onAction = { svc, action ->
                        busyServiceUnit = svc.unit
                        scope.launch {
                            val res = monitor.runServiceAction(host, svc.unit, action)
                            busyServiceUnit = null
                            res.onSuccess { showToast(it) }
                                .onFailure { showToast(it.message ?: "Service action failed") }
                        }
                    },
                    onViewLogs = { openServiceLogs(it) }
                )
            }
            ServerDetailTab.OVERVIEW -> LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Quick Jump Action Row
            item(key = "actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenSsh(host) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_detail_open_ssh")
                    ) {
                        Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("SSH Terminal")
                    }
                    FilledTonalButton(
                        onClick = { onOpenSftp(host) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_detail_open_sftp")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("SFTP Files")
                    }
                }
            }

            if (snap == null && state.status == ServerConnStatus.CONNECTING) {
                item(key = "loading") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Connecting & sampling system telemetry…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (state.status == ServerConnStatus.ERROR && !state.errorMessage.isNullOrBlank()) {
                item(key = "error") {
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
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(onClick = { monitor.refreshHost(host) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            if (snap != null) {
                // System Info Hero Card
                item(key = "sysinfo") {
                    MonitorSectionCard(
                        title = snap.osName.ifBlank { snap.hostname.ifBlank { "Linux Host" } },
                        icon = Icons.Filled.Dns,
                        accent = extras.statusConnected,
                        trailingText = "up ${ServerTelemetryParser.formatUptime(snap.uptimeSeconds)}"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (snap.hostname.isNotBlank()) InfoChip("Host: ${snap.hostname}")
                            if (snap.kernel.isNotBlank()) InfoChip("Kernel: ${snap.kernel}")
                            if (snap.arch.isNotBlank()) InfoChip(snap.arch)
                            InfoChip(
                                "Load: ${String.format(Locale.US, "%.2f / %.2f / %.2f", snap.load1, snap.load5, snap.load15)}"
                            )
                        }
                    }
                }

                // CPU Card with Live Sparkline + Per-Core Breakdown
                item(key = "cpu") {
                    MonitorSectionCard(
                        title = "CPU Usage",
                        icon = Icons.Filled.Speed,
                        accent = MaterialTheme.colorScheme.primary,
                        trailingText = ServerTelemetryParser.formatPercent(snap.cpu.totalPercent)
                    ) {
                        if (snap.cpu.modelName.isNotBlank()) {
                            Text(
                                text = snap.cpu.modelName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SparklineAreaChart(
                                samples = snap.cpuHistory,
                                lineColor = metricSeverityColor(snap.cpu.totalPercent, MaterialTheme.colorScheme.primary),
                                maxValueOverride = 100f,
                                height = 74.dp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BreakdownPill("User", ServerTelemetryParser.formatPercent(snap.cpu.userPercent), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            BreakdownPill("System", ServerTelemetryParser.formatPercent(snap.cpu.systemPercent), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                            BreakdownPill("IO Wait", ServerTelemetryParser.formatPercent(snap.cpu.iowaitPercent), extras.statusConnecting, Modifier.weight(1f))
                        }

                        if (snap.cpu.corePercents.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Text(
                                text = "Per-Core Utilization (${snap.cpu.coreCount})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val chunkedCores = snap.cpu.corePercents.withIndex().toList().chunked(2)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                chunkedCores.forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { (coreIdx, corePct) ->
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Core $coreIdx",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = ServerTelemetryParser.formatPercent(corePct),
                                                        fontFamily = JetBrainsMonoFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                AnimatedMetricBar(
                                                    percent = corePct,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    height = 6.dp
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Memory & Swap Card
                item(key = "memory") {
                    val mem = snap.memory
                    MonitorSectionCard(
                        title = "Memory & Swap",
                        icon = Icons.Filled.Memory,
                        accent = MaterialTheme.colorScheme.secondary,
                        trailingText = ServerTelemetryParser.formatPercent(mem.usedPercent)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "RAM Used",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${formatByteCount(mem.usedBytes)} / ${formatByteCount(mem.totalBytes)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            AnimatedMetricBar(
                                percent = mem.usedPercent,
                                color = MaterialTheme.colorScheme.secondary,
                                height = 9.dp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BreakdownPill("Avail", formatByteCount(mem.availableBytes), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                            BreakdownPill("Cache", formatByteCount(mem.cachedBytes), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                            BreakdownPill("Buffers", formatByteCount(mem.buffersBytes), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        }

                        if (mem.swapTotalBytes > 0L) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Swap",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${formatByteCount(mem.swapUsedBytes)} / ${formatByteCount(mem.swapTotalBytes)} (${ServerTelemetryParser.formatPercent(mem.swapPercent)})",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                AnimatedMetricBar(
                                    percent = mem.swapPercent,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    height = 7.dp
                                )
                            }
                        }
                    }
                }

                // Network Card with Dual RX/TX Sparkline
                item(key = "network") {
                    MonitorSectionCard(
                        title = "Network",
                        icon = Icons.Filled.NetworkCheck,
                        accent = extras.statusTunnel,
                        trailingText = "↓${ServerTelemetryParser.formatSpeedBps(snap.totalRxBytesPerSec)}  ↑${ServerTelemetryParser.formatSpeedBps(snap.totalTxBytesPerSec)}"
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DualSparklineChart(
                                rxSamples = snap.netRxHistory,
                                txSamples = snap.netTxHistory,
                                rxColor = extras.statusConnected,
                                txColor = MaterialTheme.colorScheme.primary,
                                height = 68.dp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        if (snap.netInterfaces.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                snap.netInterfaces.forEach { iface ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = iface.name,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Total ↓${formatByteCount(iface.rxBytes)} • ↑${formatByteCount(iface.txBytes)}",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = extras.statusConnected, modifier = Modifier.size(12.dp))
                                                    Text(ServerTelemetryParser.formatSpeedBps(iface.rxSpeedBytesPerSec), fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                                                    Text(ServerTelemetryParser.formatSpeedBps(iface.txSpeedBytesPerSec), fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Disk Mounts & I/O Card
                item(key = "disks") {
                    MonitorSectionCard(
                        title = "Disks & I/O",
                        icon = Icons.Filled.Storage,
                        accent = MaterialTheme.colorScheme.tertiary,
                        trailingText = "R ${ServerTelemetryParser.formatSpeedBps(snap.diskIo.readBytesPerSec)} • W ${ServerTelemetryParser.formatSpeedBps(snap.diskIo.writeBytesPerSec)}"
                    ) {
                        if (snap.disks.isEmpty()) {
                            Text(
                                text = "No mounted block partitions reported.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                snap.disks.forEach { disk ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = disk.mount,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${disk.filesystem} • ${formatByteCount(disk.availBytes)} free",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${formatByteCount(disk.usedBytes)} / ${formatByteCount(disk.totalBytes)} (${ServerTelemetryParser.formatPercent(disk.usedPercent)})",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        AnimatedMetricBar(
                                            percent = disk.usedPercent,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            height = 8.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Temperature Sensors Card
                if (snap.temps.isNotEmpty()) {
                    item(key = "temps") {
                        MonitorSectionCard(
                            title = "Temperatures",
                            icon = Icons.Filled.Thermostat,
                            accent = extras.statusConnecting,
                            trailingText = snap.maxTempCelsius?.let { "Peak ${ServerTelemetryParser.formatCelsius(it)}" }
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                snap.temps.forEach { sensor ->
                                    val hot = sensor.celsius >= 75f
                                    Surface(
                                        color = if (hot) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = sensor.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = ServerTelemetryParser.formatCelsius(sensor.celsius),
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hot) MaterialTheme.colorScheme.error else extras.statusConnecting
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "quick_actions") {
                    ServerQuickActionsCard(
                        hostLabel = host.label.ifBlank { host.address },
                        wolConfig = wolConfig,
                        isBusy = isPowerBusy,
                        onPowerAction = { action ->
                            isPowerBusy = true
                            scope.launch {
                                val res = monitor.runPowerAction(host, action)
                                isPowerBusy = false
                                res.onSuccess { showToast(it) }
                                    .onFailure { showToast(it.message ?: "${action.label} failed") }
                            }
                        },
                        onSendWol = { cfg ->
                            isPowerBusy = true
                            scope.launch {
                                val res = WakeOnLanSender.send(cfg)
                                isPowerBusy = false
                                res.onSuccess { showToast(it) }
                                    .onFailure { showToast(it.message ?: "Failed to send WoL packet") }
                            }
                        },
                        onSaveWolConfig = { cfg ->
                            viewModel.saveWolConfig(host.id, cfg)
                            showToast(if (cfg == null) "Wake-on-LAN cleared" else "Saved MAC ${cfg.macAddress}")
                        }
                    )
                }

                item(key = "footer") {
                    Spacer(Modifier.height(24.dp))
                }
            }
            if (snap == null) {
                item(key = "quick_actions_offline") {
                    ServerQuickActionsCard(
                        hostLabel = host.label.ifBlank { host.address },
                        wolConfig = wolConfig,
                        isBusy = isPowerBusy,
                        onPowerAction = { action ->
                            isPowerBusy = true
                            scope.launch {
                                val res = monitor.runPowerAction(host, action)
                                isPowerBusy = false
                                res.onSuccess { showToast(it) }
                                    .onFailure { showToast(it.message ?: "${action.label} failed") }
                            }
                        },
                        onSendWol = { cfg ->
                            isPowerBusy = true
                            scope.launch {
                                val res = WakeOnLanSender.send(cfg)
                                isPowerBusy = false
                                res.onSuccess { showToast(it) }
                                    .onFailure { showToast(it.message ?: "Failed to send WoL packet") }
                            }
                        },
                        onSaveWolConfig = { cfg ->
                            viewModel.saveWolConfig(host.id, cfg)
                            showToast(if (cfg == null) "Wake-on-LAN cleared" else "Saved MAC ${cfg.macAddress}")
                        }
                    )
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

        if (logTitle != null) {
            ServerLogsBottomSheet(
                title = logTitle.orEmpty(),
                subtitle = logSubtitle,
                logsText = logContent,
                isLoading = logLoading,
                errorMessage = logError,
                onRefresh = { logReloader?.invoke() },
                onDismiss = {
                    logTitle = null
                    logReloader = null
                },
                onCopied = { showToast("Logs copied to clipboard") }
            )
        }
    }
}

@Composable
internal fun MonitorSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    trailingText: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!trailingText.isNullOrBlank()) {
                    Text(
                        text = trailingText,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun InfoChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = CircleShape
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun BreakdownPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
