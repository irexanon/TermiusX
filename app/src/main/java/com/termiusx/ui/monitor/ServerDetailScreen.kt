package com.termiusx.ui.monitor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MiscellaneousServices
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.ViewList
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.HostEntity
import com.termiusx.monitor.DockerContainerItem
import com.termiusx.monitor.DockerSnapshot
import com.termiusx.monitor.MonitorRefreshInterval
import com.termiusx.monitor.MonitoredHostState
import com.termiusx.monitor.ProcessSnapshot
import com.termiusx.monitor.ServerConnStatus
import com.termiusx.monitor.ServerDetailTab
import com.termiusx.monitor.ServerTelemetryParser
import com.termiusx.monitor.ServicesSnapshot
import com.termiusx.monitor.SystemdServiceItem
import com.termiusx.monitor.WakeOnLanSender
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.formatByteCount
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.launch
import java.util.Locale

private enum class NetSortMode(val label: String) {
    DEVICE("device"),
    SPEED("speed")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServerDetailScreen(
    host: HostEntity,
    viewModel: TermiVaultViewModel,
    onBack: () -> Unit,
    onOpenSsh: (HostEntity) -> Unit,
    onOpenSftp: (HostEntity) -> Unit,
    onOpenSnippets: () -> Unit = {}
) {
    val context = LocalContext.current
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

    // Collapsible sections (ServerBox rhythm)
    var aboutExpanded by remember { mutableStateOf(true) }
    var coresExpanded by remember { mutableStateOf(false) }
    var networkExpanded by remember { mutableStateOf(true) }
    var diskExpanded by remember { mutableStateOf(true) }
    var tempExpanded by remember { mutableStateOf(true) }
    var netSortMode by remember { mutableStateOf(NetSortMode.DEVICE) }

    // Shared Logs Bottom Sheet state
    var logTitle by remember { mutableStateOf<String?>(null) }
    var logSubtitle by remember { mutableStateOf("") }
    var logContent by remember { mutableStateOf("") }
    var logLoading by remember { mutableStateOf(false) }
    var logError by remember { mutableStateOf<String?>(null) }
    var logReloader by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun showToast(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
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

    fun shareTelemetrySummary() {
        val label = host.label.ifBlank { host.address }
        val summary = if (snap != null) {
            buildString {
                appendLine("$label (${host.address})")
                if (snap.osName.isNotBlank()) appendLine("OS: ${snap.osName}")
                if (snap.hostname.isNotBlank()) appendLine("Host: ${snap.hostname}")
                appendLine("Uptime: ${ServerTelemetryParser.formatUptime(snap.uptimeSeconds)}")
                appendLine("CPU: ${ServerTelemetryParser.formatPercent(snap.cpu.totalPercent)} (${snap.cpu.coreCount} cores)")
                appendLine("RAM: ${ServerTelemetryParser.formatPercent(snap.memory.usedPercent)} of ${formatByteCount(snap.memory.totalBytes)}")
                appendLine("Net: ↑${ServerTelemetryParser.formatSpeedBps(snap.totalTxBytesPerSec)}  ↓${ServerTelemetryParser.formatSpeedBps(snap.totalRxBytesPerSec)}")
            }.trim()
        } else {
            "$label (${host.username.ifBlank { "root" }}@${host.address}:${host.port ?: 22})"
        }
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "$label — Server Status")
                putExtra(Intent.EXTRA_TEXT, summary)
            }
            context.startActivity(Intent.createChooser(intent, "Share server telemetry"))
        }.onFailure { showToast("Share failed: ${it.message}") }
    }

    BackHandler {
        if (selectedTab != ServerDetailTab.OVERVIEW) {
            selectedTab = ServerDetailTab.OVERVIEW
        } else {
            onBack()
        }
    }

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
        onDispose { monitor.stopPolling() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal ServerBox-style Top Header: Back | Centered Host Title | Share + Refresh/Interval
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedTab != ServerDetailTab.OVERVIEW) selectedTab = ServerDetailTab.OVERVIEW
                        else onBack()
                    },
                    modifier = Modifier.testTag("btn_monitor_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ServerStatusDot(status = state.status, size = 7.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = host.label.ifBlank { host.address },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { shareTelemetrySummary() },
                    modifier = Modifier.testTag("btn_detail_share")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Share server status",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { intervalMenuOpen = true },
                        modifier = Modifier.testTag("btn_detail_interval")
                    ) {
                        Icon(
                            imageVector = if (refreshInterval == MonitorRefreshInterval.PAUSED) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.Schedule
                            },
                            contentDescription = "Refresh interval (${refreshInterval.label})",
                            tint = if (refreshInterval == MonitorRefreshInterval.PAUSED) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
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
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Refresh now") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                intervalMenuOpen = false
                                when (selectedTab) {
                                    ServerDetailTab.OVERVIEW -> monitor.refreshHost(host)
                                    ServerDetailTab.DOCKER -> monitor.refreshDocker(host)
                                    ServerDetailTab.PROCESSES -> monitor.refreshProcesses(host)
                                    ServerDetailTab.SERVICES -> monitor.refreshServices(host)
                                }
                            }
                        )
                    }
                }
            }

            // ServerBox-style Top Quick Action Icon Strip: Terminal | SFTP | Container | Process | Services | Snippet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickIconStripItem(
                    icon = Icons.Filled.Terminal,
                    label = "Terminal",
                    active = false,
                    testTag = "btn_detail_open_ssh",
                    onClick = { onOpenSsh(host) }
                )
                QuickIconStripItem(
                    icon = Icons.Filled.Description,
                    label = "SFTP",
                    active = false,
                    testTag = "btn_detail_open_sftp",
                    onClick = { onOpenSftp(host) }
                )
                QuickIconStripItem(
                    icon = Icons.Filled.Inventory2,
                    label = "Container",
                    active = selectedTab == ServerDetailTab.DOCKER,
                    testTag = "tab_detail_docker",
                    onClick = {
                        selectedTab = if (selectedTab == ServerDetailTab.DOCKER) ServerDetailTab.OVERVIEW else ServerDetailTab.DOCKER
                    }
                )
                QuickIconStripItem(
                    icon = Icons.Filled.ViewList,
                    label = "Process",
                    active = selectedTab == ServerDetailTab.PROCESSES,
                    testTag = "tab_detail_processes",
                    onClick = {
                        selectedTab = if (selectedTab == ServerDetailTab.PROCESSES) ServerDetailTab.OVERVIEW else ServerDetailTab.PROCESSES
                    }
                )
                QuickIconStripItem(
                    icon = Icons.Filled.MiscellaneousServices,
                    label = "Services",
                    active = selectedTab == ServerDetailTab.SERVICES,
                    testTag = "tab_detail_services",
                    onClick = {
                        selectedTab = if (selectedTab == ServerDetailTab.SERVICES) ServerDetailTab.OVERVIEW else ServerDetailTab.SERVICES
                    }
                )
                QuickIconStripItem(
                    icon = Icons.Filled.Code,
                    label = "Snippet",
                    active = false,
                    testTag = "btn_detail_open_snippets",
                    onClick = onOpenSnippets
                )
            }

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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (snap == null && state.status == ServerConnStatus.CONNECTING) {
                        item(key = "loading") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(20.dp),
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
                                        text = "Connecting & sampling live telemetry…",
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
                        // 1. Collapsible "About" Card (exact ServerBox structure)
                        item(key = "about") {
                            CollapsibleServerBoxCard(
                                title = "About",
                                icon = Icons.Filled.Info,
                                iconTint = MaterialTheme.colorScheme.primary,
                                expanded = aboutExpanded,
                                onToggle = { aboutExpanded = !aboutExpanded }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (snap.osName.isNotBlank()) {
                                        KeyValueRow("System", snap.osName)
                                    }
                                    KeyValueRow("Host", snap.hostname.ifBlank { host.address })
                                    if (snap.kernel.isNotBlank()) {
                                        val kernelVal = if (snap.arch.isNotBlank()) "${snap.kernel} • ${snap.arch}" else snap.kernel
                                        KeyValueRow("Kernel", kernelVal)
                                    }
                                    KeyValueRow("Uptime", ServerTelemetryParser.formatUptime(snap.uptimeSeconds))
                                    KeyValueRow(
                                        "Load",
                                        String.format(Locale.US, "%.2f  %.2f  %.2f", snap.load1, snap.load5, snap.load15),
                                        monoValue = true
                                    )
                                }
                            }
                        }

                        // 2. Hero CPU Card (Large % + user/idle/sys/io + 0-100 Labeled Chart + Model x N)
                        item(key = "cpu") {
                            val cpuColor = metricSeverityColor(snap.cpu.totalPercent, MaterialTheme.colorScheme.primary)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 15.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = ServerTelemetryParser.formatPercent(snap.cpu.totalPercent),
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CompactStatPair(fmtDecimalPct(snap.cpu.userPercent), "user")
                                            CompactStatPair(fmtDecimalPct(snap.cpu.idlePercent), "idle")
                                            CompactStatPair(fmtDecimalPct(snap.cpu.systemPercent), "sys")
                                            CompactStatPair(fmtDecimalPct(snap.cpu.iowaitPercent), "io")
                                        }
                                    }

                                    LabeledCpuLineChart(
                                        samples = snap.cpuHistory,
                                        lineColor = cpuColor,
                                        height = 132.dp
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = snap.cpu.corePercents.isNotEmpty()) {
                                                coresExpanded = !coresExpanded
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = snap.cpu.modelName.ifBlank { "CPU" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (snap.cpu.coreCount > 0) {
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "x ${snap.cpu.coreCount}",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = coresExpanded && snap.cpu.corePercents.isNotEmpty(),
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                            val chunkedCores = snap.cpu.corePercents.withIndex().toList().chunked(2)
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
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                )
                                                            }
                                                            AnimatedMetricBar(
                                                                percent = corePct,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                height = 5.dp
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
                        }

                        // 3. Sleek RAM Card ("49% of 117.8 GB" + free / avail + bar)
                        item(key = "memory") {
                            val mem = snap.memory
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = ServerTelemetryParser.formatPercent(mem.usedPercent),
                                                fontSize = 28.sp,
                                                fontWeight = FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "of ${formatByteCount(mem.totalBytes)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(bottom = 3.dp)
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CompactStatPair(fmtDecimalPct(mem.freePercent), "free")
                                            CompactStatPair(fmtDecimalPct(mem.availPercent), "avail")
                                        }
                                    }
                                    AnimatedMetricBar(
                                        percent = mem.usedPercent,
                                        color = MaterialTheme.colorScheme.primary,
                                        height = 7.dp
                                    )
                                }
                            }
                        }

                        // 4. Sleek Swap / Cache Card ("86% of 4.7 GB" + cached + bar)
                        if (snap.memory.swapTotalBytes > 0L || snap.memory.cachedBytes > 0L) {
                            item(key = "swap_cache") {
                                val mem = snap.memory
                                val hasSwap = mem.swapTotalBytes > 0L
                                val headlinePct = if (hasSwap) mem.swapPercent else mem.cachedPercent
                                val totalLabel = if (hasSwap) formatByteCount(mem.swapTotalBytes) else formatByteCount(mem.totalBytes)
                                val rightValue = if (hasSwap) fmtDecimalPct(mem.cachedPercent) else formatByteCount(mem.buffersBytes)
                                val rightLabel = if (hasSwap) "cached" else "buffers"

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.Bottom,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = ServerTelemetryParser.formatPercent(headlinePct),
                                                    fontSize = 28.sp,
                                                    fontWeight = FontWeight.Normal,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (hasSwap) "of $totalLabel swap" else "cached of $totalLabel",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(bottom = 3.dp)
                                                )
                                            }
                                            CompactStatPair(rightValue, rightLabel)
                                        }
                                        AnimatedMetricBar(
                                            percent = headlinePct,
                                            color = MaterialTheme.colorScheme.secondary,
                                            height = 7.dp
                                        )
                                    }
                                }
                            }
                        }

                        // 5. Collapsible Network Card (Globe + "Network" + device/speed sort + TX|RX / ↑↓ rows)
                        item(key = "network") {
                            val sortedIfaces = remember(snap.netInterfaces, netSortMode) {
                                when (netSortMode) {
                                    NetSortMode.DEVICE -> snap.netInterfaces.sortedBy { it.name }
                                    NetSortMode.SPEED -> snap.netInterfaces.sortedByDescending {
                                        it.rxSpeedBytesPerSec + it.txSpeedBytesPerSec
                                    }
                                }
                            }
                            CollapsibleServerBoxCard(
                                title = "Network",
                                icon = Icons.Filled.Language,
                                iconTint = MaterialTheme.colorScheme.primary,
                                expanded = networkExpanded,
                                onToggle = { networkExpanded = !networkExpanded },
                                headerExtra = {
                                    Surface(
                                        onClick = {
                                            netSortMode = if (netSortMode == NetSortMode.DEVICE) NetSortMode.SPEED else NetSortMode.DEVICE
                                        },
                                        color = Color.Transparent,
                                        shape = CircleShape,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                                contentDescription = "Sort network interfaces",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = netSortMode.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            ) {
                                if (sortedIfaces.isEmpty()) {
                                    Text(
                                        text = "No active network interfaces reported.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        sortedIfaces.forEachIndexed { idx, iface ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = iface.name,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${formatByteCount(iface.txBytes)} | ${formatByteCount(iface.rxBytes)}",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "${ServerTelemetryParser.formatSpeedBps(iface.txSpeedBytesPerSec)} ↑",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${ServerTelemetryParser.formatSpeedBps(iface.rxSpeedBytesPerSec)} ↓",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Collapsible Disk Mounts & I/O Card
                        item(key = "disks") {
                            CollapsibleServerBoxCard(
                                title = "Disk",
                                icon = Icons.Filled.Storage,
                                iconTint = MaterialTheme.colorScheme.primary,
                                expanded = diskExpanded,
                                onToggle = { diskExpanded = !diskExpanded },
                                headerExtra = {
                                    Text(
                                        text = "R ${ServerTelemetryParser.formatSpeedBps(snap.diskIo.readBytesPerSec)} • W ${ServerTelemetryParser.formatSpeedBps(snap.diskIo.writeBytesPerSec)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            ) {
                                if (snap.disks.isEmpty()) {
                                    Text(
                                        text = "No mounted block partitions reported.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        snap.disks.forEach { disk ->
                                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = disk.mount,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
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
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                AnimatedMetricBar(
                                                    percent = disk.usedPercent,
                                                    color = MaterialTheme.colorScheme.tertiary,
                                                    height = 6.dp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 7. Collapsible Temperatures Card
                        if (snap.temps.isNotEmpty()) {
                            item(key = "temps") {
                                CollapsibleServerBoxCard(
                                    title = "Temperatures",
                                    icon = Icons.Filled.Thermostat,
                                    iconTint = extras.statusConnecting,
                                    expanded = tempExpanded,
                                    onToggle = { tempExpanded = !tempExpanded },
                                    headerExtra = {
                                        snap.maxTempCelsius?.let {
                                            Text(
                                                text = "Peak ${ServerTelemetryParser.formatCelsius(it)}",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.sp,
                                                color = extras.statusConnecting
                                            )
                                        }
                                    }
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
private fun QuickIconStripItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CollapsibleServerBoxCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    headerExtra: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevron_$title"
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (headerExtra != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        headerExtra()
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 15.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun KeyValueRow(
    label: String,
    value: String,
    monoValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            fontFamily = if (monoValue) JetBrainsMonoFamily else null,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun CompactStatPair(
    value: String,
    label: String
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun fmtDecimalPct(value: Float): String =
    String.format(Locale.US, "%.1f%%", value.coerceIn(0f, 100f))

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
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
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
