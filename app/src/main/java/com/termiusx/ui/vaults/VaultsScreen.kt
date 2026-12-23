package com.termiusx.ui.vaults

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.termiusx.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.RecentConnectionEntity
import com.termiusx.data.preferences.HostSortMode
import com.termiusx.terminal.SessionStatus
import com.termiusx.terminal.TerminalTabState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.VaultCategory
import com.termiusx.ui.components.AnimatedHostIconBadge
import com.termiusx.ui.components.ConfirmDestructiveDialog
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.ExpressiveIconMedallion
import com.termiusx.ui.components.SectionHeading
import com.termiusx.ui.components.StatusPillBadge
import com.termiusx.ui.components.expressiveCookieShape
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.theme.HostIconStyle
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.rememberReducedMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultsScreen(
    viewModel: TermiVaultViewModel,
    isExpandedScreen: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenTerminalWorkspace: () -> Unit,
    onOpenSftpWorkspace: () -> Unit,
    onOpenMonitor: (HostEntity) -> Unit
) {
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedTag by viewModel.selectedTagFilter.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val keychain by viewModel.keychain.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val portForwards by viewModel.portForwards.collectAsStateWithLifecycle()
    val knownHosts by viewModel.knownHosts.collectAsStateWithLifecycle()
    val sessionLogs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val pendingQuickConnectSpec by viewModel.pendingQuickConnectSpec.collectAsStateWithLifecycle()
    val activeTerminalTabs by viewModel.sessionManager.terminalTabs.collectAsStateWithLifecycle()
    val activeTunnels by viewModel.sessionManager.activeTunnels.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()
    val extras = TermiVaultThemeExtras
    val appName = stringResource(R.string.app_name)
    val allTags = remember(hosts) {
        hosts.flatMap { h -> h.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
            .distinct()
            .sorted()
    }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    var editingHost by remember { mutableStateOf<HostEntity?>(null) }
    var showNewHostSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<HostGroupEntity?>(null) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showQuickConnect by remember { mutableStateOf(false) }
    var inspectedHost by remember { mutableStateOf<HostEntity?>(null) }
    var pendingDeleteHost by remember { mutableStateOf<HostEntity?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<HostGroupEntity?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var bulkSelectMode by remember { mutableStateOf(false) }
    var selectedBulkHostIds by remember { mutableStateOf(setOf<Long>()) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var pendingAutoOpenTabId by remember { mutableStateOf<String?>(null) }

    // Returning known hosts animate their squircle icon ring on Vaults first,
    // then jump straight into Terminal the moment SSH connects (or opens the error sheet on failure).
    LaunchedEffect(activeTerminalTabs, pendingAutoOpenTabId) {
        val targetId = pendingAutoOpenTabId ?: return@LaunchedEffect
        val tab = activeTerminalTabs.firstOrNull { it.id == targetId }
        if (tab == null) {
            pendingAutoOpenTabId = null
        } else if (tab.status == SessionStatus.CONNECTED || tab.status == SessionStatus.ERROR) {
            viewModel.sessionManager.selectTerminalTab(tab.id)
            pendingAutoOpenTabId = null
            onOpenTerminalWorkspace()
        }
    }

    val sshConfigImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importSshConfigFromUri(uri)
    }
    val sshConfigExportCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportSshConfigToUri(uri)
    }

    // Intercept system Back to dismiss transient overlays or return from sub-tools to Hosts
    BackHandler(enabled = bulkSelectMode || fabMenuExpanded || showSearchBar || selectedCategory != VaultCategory.HOSTS) {
        when {
            bulkSelectMode -> {
                bulkSelectMode = false
                selectedBulkHostIds = emptySet()
            }
            fabMenuExpanded -> fabMenuExpanded = false
            showSearchBar -> {
                showSearchBar = false
                viewModel.updateSearchQuery("")
            }
            selectedCategory != VaultCategory.HOSTS -> {
                viewModel.updateSearchQuery("")
                viewModel.selectCategory(VaultCategory.HOSTS)
            }
        }
    }

    val fabRotation by animateFloatAsState(
        targetValue = if (fabMenuExpanded) 45f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fab_rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header — bulk selection action bar or clean single-row drawer header
            if (bulkSelectMode && selectedCategory == VaultCategory.HOSTS) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = {
                            bulkSelectMode = false
                            selectedBulkHostIds = emptySet()
                        }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Exit bulk selection",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "${selectedBulkHostIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showBulkMoveDialog = true },
                            enabled = selectedBulkHostIds.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Filled.DriveFileMove,
                                contentDescription = "Move selected hosts to group",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(
                            onClick = { confirmBulkDelete = true },
                            enabled = selectedBulkHostIds.isNotEmpty()
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete selected hosts",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (selectedCategory == VaultCategory.HOSTS) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("btn_open_drawer")
                        ) {
                            Icon(
                                Icons.Filled.Menu,
                                contentDescription = "Open navigation menu",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                showSearchBar = false
                                viewModel.updateSearchQuery("")
                                viewModel.selectCategory(VaultCategory.HOSTS)
                            },
                            modifier = Modifier.testTag("btn_back_hosts")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Hosts",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Text(
                        text = selectedCategory.label,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (selectedCategory != VaultCategory.HOSTS) {
                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) viewModel.updateSearchQuery("")
                            },
                            modifier = Modifier.testTag("btn_toggle_search")
                        ) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = if (showSearchBar) "Close search" else "Search",
                                tint = if (showSearchBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (selectedCategory == VaultCategory.HOSTS) {
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier.testTag("btn_sort_hosts")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort hosts",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                shape = RoundedCornerShape(18.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                HostSortMode.entries.forEach { mode ->
                                    val active = prefs.hostSortMode == mode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (active) "✓ ${mode.label}" else mode.label,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            viewModel.setHostSortMode(mode)
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.setHostsGridView(!prefs.hostsGridView) },
                            modifier = Modifier.testTag("btn_toggle_grid_list")
                        ) {
                            Icon(
                                imageVector = if (prefs.hostsGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                contentDescription = if (prefs.hostsGridView) "Switch to list view" else "Switch to grid view",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("btn_hosts_overflow")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More host tools",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                shape = RoundedCornerShape(18.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                if (hosts.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Select Multiple Hosts") },
                                        leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            bulkSelectMode = true
                                            selectedBulkHostIds = emptySet()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Import ~/.ssh/config") },
                                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        sshConfigImportPicker.launch(arrayOf("*/*"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export ~/.ssh/config") },
                                    leadingIcon = { Icon(Icons.Filled.Upload, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        sshConfigExportCreator.launch("ssh_config")
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Always-accessible Search & Quick Connect bar on Hosts; toggleable search on other sections
            val showInlineBar = selectedCategory == VaultCategory.HOSTS && !bulkSelectMode
            val canQuickConnectInline = selectedCategory == VaultCategory.HOSTS &&
                searchQuery.trim().let { q ->
                    q.contains('@') || q.contains('.') || q.contains(':') ||
                        q.startsWith("ssh ", true) || q.startsWith("telnet ", true)
                }

            AnimatedVisibility(
                visible = showInlineBar || showSearchBar,
                enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically() + fadeIn(),
                exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (canQuickConnectInline) Icons.Filled.Bolt else Icons.Filled.Search,
                            contentDescription = null,
                            tint = if (canQuickConnectInline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (canQuickConnectInline) ImeAction.Go else ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (canQuickConnectInline) {
                                        viewModel.setPendingQuickConnect(searchQuery.trim())
                                        viewModel.updateSearchQuery("")
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vault_search_input"),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        if (selectedCategory == VaultCategory.HOSTS) {
                                            "Search or connect (user@host)…"
                                        } else {
                                            "Search ${selectedCategory.label.lowercase()}…"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        )
                        if (canQuickConnectInline) {
                            Surface(
                                onClick = {
                                    viewModel.setPendingQuickConnect(searchQuery.trim())
                                    viewModel.updateSearchQuery("")
                                },
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .testTag("btn_inline_quick_connect")
                            ) {
                                Text(
                                    text = "Connect",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    }
                }
            }

            // Tag filter strip when Hosts have tags
            if (selectedCategory == VaultCategory.HOSTS && allTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedTag == null,
                        onClick = { if (selectedTag != null) viewModel.selectTagFilter(selectedTag) },
                        shape = CircleShape,
                        border = null,
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    allTags.forEach { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { viewModel.selectTagFilter(tag) },
                            shape = CircleShape,
                            border = null,
                            label = { Text("#$tag") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Section Content
            when (selectedCategory) {
                VaultCategory.HOSTS -> {
                    HostsSection(
                        hosts = hosts,
                        groups = groups,
                        activeTerminalTabs = activeTerminalTabs,
                        searchQuery = searchQuery,
                        selectedTag = selectedTag,
                        sortMode = prefs.hostSortMode,
                        gridView = prefs.hostsGridView,
                        isExpandedScreen = isExpandedScreen,
                        inspectedHost = inspectedHost,
                        bulkSelectMode = bulkSelectMode,
                        selectedBulkIds = selectedBulkHostIds,
                        onToggleBulkSelect = { hostId ->
                            selectedBulkHostIds = if (hostId in selectedBulkHostIds) {
                                selectedBulkHostIds - hostId
                            } else {
                                selectedBulkHostIds + hostId
                            }
                        },
                        onClearFilters = {
                            viewModel.updateSearchQuery("")
                            if (selectedTag != null) viewModel.selectTagFilter(selectedTag)
                        },
                        onToggleGroup = { viewModel.toggleGroupExpanded(it) },
                        onEditGroup = { editingGroup = it },
                        onConnectHost = { host ->
                            val proto = runCatching { ConnectionProtocol.valueOf(host.protocol) }
                                .getOrDefault(ConnectionProtocol.SSH)
                            val existingForHost = activeTerminalTabs.filter { it.hostId == host.id }
                            val alreadyConnectingOrLive = existingForHost.any {
                                it.status == SessionStatus.CONNECTED ||
                                    it.status == SessionStatus.CONNECTING ||
                                    it.status == SessionStatus.RECONNECTING
                            }
                            val existingErrorTab = existingForHost.firstOrNull { it.status == SessionStatus.ERROR }
                            val isFirstTimeHost = host.lastConnectedAt == null
                            if (proto == ConnectionProtocol.LOCAL || isFirstTimeHost || alreadyConnectingOrLive) {
                                pendingAutoOpenTabId = null
                                viewModel.connectHost(host, forceNewTab = false)
                                onOpenTerminalWorkspace()
                            } else if (existingErrorTab != null) {
                                viewModel.sessionManager.selectTerminalTab(existingErrorTab.id)
                                viewModel.sessionManager.reconnectTerminalTab(existingErrorTab.id, prefs.defaultThemeId)
                                pendingAutoOpenTabId = existingErrorTab.id
                            } else {
                                // Known returning host: animate the squircle ring right on the Hosts card,
                                // then auto-open Terminal as soon as SSH connects (or errors).
                                val tabId = viewModel.connectHost(host, forceNewTab = false)
                                pendingAutoOpenTabId = tabId
                            }
                        },
                        onConnectNewTab = { host ->
                            val proto = runCatching { ConnectionProtocol.valueOf(host.protocol) }
                                .getOrDefault(ConnectionProtocol.SSH)
                            if (proto == ConnectionProtocol.LOCAL || host.lastConnectedAt == null) {
                                pendingAutoOpenTabId = null
                                viewModel.connectHost(host, forceNewTab = true)
                                onOpenTerminalWorkspace()
                            } else {
                                val tabId = viewModel.connectHost(host, forceNewTab = true)
                                pendingAutoOpenTabId = tabId
                            }
                        },
                        onSelectActiveTab = { tabId ->
                            viewModel.sessionManager.selectTerminalTab(tabId)
                            onOpenTerminalWorkspace()
                        },
                        onCloseActiveTab = { tabId ->
                            viewModel.sessionManager.closeTerminalTab(tabId)
                        },
                        onOpenSftp = { host ->
                            viewModel.openSftpForHost(host)
                            onOpenSftpWorkspace()
                        },
                        onOpenMonitor = onOpenMonitor,
                        onEditHost = { editingHost = it },
                        onDuplicateHost = { viewModel.duplicateHost(it) },
                        onToggleFavorite = { viewModel.toggleHostFavorite(it) },
                        onDeleteHost = { pendingDeleteHost = it },
                        onInspectHost = { inspectedHost = it },
                        onNewHost = { showNewHostSheet = true }
                    )
                }
                VaultCategory.KEYCHAIN -> KeychainSection(keychain, hosts, searchQuery, viewModel)
                VaultCategory.PORT_FORWARDING -> PortForwardingSection(portForwards, hosts, activeTunnels, searchQuery, viewModel)
                VaultCategory.SNIPPETS -> SnippetsSection(snippets, hosts, activeTerminalTabs, searchQuery, viewModel, onOpenTerminalWorkspace)
                VaultCategory.KNOWN_HOSTS -> KnownHostsSection(knownHosts, searchQuery, viewModel)
                VaultCategory.LOGS -> SessionLogsSection(sessionLogs, searchQuery, viewModel)
            }
        }

        // Scrim when Expressive FAB Menu is open
        AnimatedVisibility(
            visible = fabMenuExpanded && selectedCategory == VaultCategory.HOSTS,
            enter = fadeIn(tween(if (reducedMotion) 0 else 160)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                    .semantics { contentDescription = "Close create menu" }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { fabMenuExpanded = false }
            )
        }

        // Standard Material 3 Expanding FAB Menu
        if (selectedCategory == VaultCategory.HOSTS) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = fabMenuExpanded,
                    enter = if (reducedMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = if (reducedMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.85f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FabMenuPill(
                            icon = Icons.Filled.Bolt,
                            label = "Quick Connect",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            fabMenuExpanded = false
                            showQuickConnect = true
                        }
                        FabMenuPill(
                            icon = Icons.Filled.CreateNewFolder,
                            label = "New Group",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            fabMenuExpanded = false
                            showNewGroupDialog = true
                        }
                        FabMenuPill(
                            icon = Icons.Filled.Dns,
                            label = "New Host",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            fabMenuExpanded = false
                            showNewHostSheet = true
                        }
                    }
                }

                Surface(
                    onClick = { fabMenuExpanded = !fabMenuExpanded },
                    color = if (fabMenuExpanded) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primary,
                    contentColor = if (fabMenuExpanded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                    shape = if (fabMenuExpanded) CircleShape else RoundedCornerShape(16.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("fab_termius_add")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = if (fabMenuExpanded) "Close create menu" else "Create host or group",
                            modifier = Modifier
                                .size(24.dp)
                                .rotate(fabRotation)
                        )
                    }
                }
            }
        }
    }

    if (showNewHostSheet || editingHost != null) {
        HostEditorSheet(
            initialHost = editingHost,
            groups = groups,
            hosts = hosts,
            keychain = keychain,
            snippets = snippets,
            onDismiss = { showNewHostSheet = false; editingHost = null },
            onSave = { host, rawPass, rawProxyPass ->
                viewModel.saveHost(host, rawPass, rawProxyPass)
                if (inspectedHost?.id == host.id) inspectedHost = host
            },
            onDelete = { target -> pendingDeleteHost = target }
        )
    }

    if (showNewGroupDialog || editingGroup != null) {
        GroupEditorDialog(
            initialGroup = editingGroup,
            keychain = keychain,
            hosts = hosts,
            snippets = snippets,
            onDismiss = { showNewGroupDialog = false; editingGroup = null },
            onSave = { viewModel.saveGroup(it) },
            onDelete = { target -> pendingDeleteGroup = target }
        )
    }

    if (showQuickConnect || pendingQuickConnectSpec != null) {
        QuickConnectDialog(
            keychain = keychain,
            initialTarget = pendingQuickConnectSpec ?: "",
            onDismiss = {
                showQuickConnect = false
                viewModel.setPendingQuickConnect(null)
            },
            onConnect = { target, protocol, pass, keyId, save, lbl ->
                showQuickConnect = false
                viewModel.setPendingQuickConnect(null)
                viewModel.quickConnect(target, protocol, pass, keyId, save, lbl)
                onOpenTerminalWorkspace()
            }
        )
    }

    if (showBulkMoveDialog) {
        AlertDialog(
            onDismissRequest = { showBulkMoveDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Move ${selectedBulkHostIds.size} Hosts", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = {
                            viewModel.bulkMoveHostsToGroup(selectedBulkHostIds.toList(), null)
                            showBulkMoveDialog = false
                            bulkSelectMode = false
                            selectedBulkHostIds = emptySet()
                        },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Ungrouped (No Group)",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    groups.forEach { group ->
                        Surface(
                            onClick = {
                                viewModel.bulkMoveHostsToGroup(selectedBulkHostIds.toList(), group.id)
                                showBulkMoveDialog = false
                                bulkSelectMode = false
                                selectedBulkHostIds = emptySet()
                            },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(group.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBulkMoveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmBulkDelete) {
        ConfirmDestructiveDialog(
            title = "Delete ${selectedBulkHostIds.size} Hosts?",
            message = "Permanently remove the selected hosts from $appName? This cannot be undone.",
            confirmLabel = "Delete Selected",
            onConfirm = {
                viewModel.bulkDeleteHosts(selectedBulkHostIds.toList())
                bulkSelectMode = false
                selectedBulkHostIds = emptySet()
            },
            onDismiss = { confirmBulkDelete = false }
        )
    }

    pendingDeleteHost?.let { host ->
        ConfirmDestructiveDialog(
            title = "Delete Host?",
            message = "Remove '${host.label.ifBlank { host.address }}' from $appName? This cannot be undone.",
            confirmLabel = "Delete Host",
            onConfirm = {
                viewModel.deleteHost(host)
                if (inspectedHost?.id == host.id) inspectedHost = null
            },
            onDismiss = { pendingDeleteHost = null }
        )
    }

    pendingDeleteGroup?.let { group ->
        ConfirmDestructiveDialog(
            title = "Delete Group?",
            message = "Remove '${group.name}'? Hosts inside it will be kept and moved to ungrouped Hosts.",
            confirmLabel = "Delete Group",
            onConfirm = { viewModel.deleteGroup(group) },
            onDismiss = { pendingDeleteGroup = null }
        )
    }
}


@Composable
private fun FabMenuPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = CircleShape,
        shadowElevation = 4.dp,
        modifier = Modifier.height(50.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

private fun parseCustomAccentColor(hex: String): Color? {
    if (hex.isBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

@Composable
private fun HostsSection(
    hosts: List<HostEntity>,
    groups: List<HostGroupEntity>,
    activeTerminalTabs: List<TerminalTabState>,
    searchQuery: String,
    selectedTag: String?,
    sortMode: HostSortMode,
    gridView: Boolean,
    isExpandedScreen: Boolean,
    inspectedHost: HostEntity?,
    bulkSelectMode: Boolean,
    selectedBulkIds: Set<Long>,
    onToggleBulkSelect: (Long) -> Unit,
    onClearFilters: () -> Unit,
    onToggleGroup: (HostGroupEntity) -> Unit,
    onEditGroup: (HostGroupEntity) -> Unit,
    onConnectHost: (HostEntity) -> Unit,
    onConnectNewTab: (HostEntity) -> Unit,
    onSelectActiveTab: (String) -> Unit,
    onCloseActiveTab: (String) -> Unit,
    onOpenSftp: (HostEntity) -> Unit,
    onOpenMonitor: (HostEntity) -> Unit,
    onEditHost: (HostEntity) -> Unit,
    onDuplicateHost: (HostEntity) -> Unit,
    onToggleFavorite: (HostEntity) -> Unit,
    onDeleteHost: (HostEntity) -> Unit,
    onInspectHost: (HostEntity) -> Unit,
    onNewHost: () -> Unit
) {
    val activeTabsByHostId = remember(activeTerminalTabs) {
        activeTerminalTabs
            .filter {
                it.hostId != null && (
                    it.status == SessionStatus.CONNECTED ||
                        it.status == SessionStatus.CONNECTING ||
                        it.status == SessionStatus.RECONNECTING ||
                        it.status == SessionStatus.ERROR
                    )
            }
            .groupBy { it.hostId!! }
    }
    val activeHostStatusMap = remember(activeTabsByHostId) {
        activeTabsByHostId.mapValues { (_, list) ->
            when {
                list.any { it.status == SessionStatus.CONNECTING || it.status == SessionStatus.RECONNECTING } ->
                    list.first { it.status == SessionStatus.CONNECTING || it.status == SessionStatus.RECONNECTING }.status
                list.any { it.status == SessionStatus.CONNECTED } -> SessionStatus.CONNECTED
                else -> list.first().status
            }
        }
    }

    val filteredHosts = remember(hosts, searchQuery, selectedTag, sortMode) {
        val matched = hosts.filter { h ->
            val matchesQuery = searchQuery.isBlank() ||
                h.label.contains(searchQuery, ignoreCase = true) ||
                h.address.contains(searchQuery, ignoreCase = true) ||
                h.username.contains(searchQuery, ignoreCase = true) ||
                h.tags.contains(searchQuery, ignoreCase = true)
            val matchesTag = selectedTag == null || h.tags.split(",").map { it.trim() }.contains(selectedTag)
            matchesQuery && matchesTag
        }
        val secondaryComparator: Comparator<HostEntity> = when (sortMode) {
            HostSortMode.RECENT -> compareByDescending<HostEntity> { it.lastConnectedAt ?: 0L }
                .thenBy { it.label.ifBlank { it.address }.lowercase() }
            HostSortMode.NAME_ASC -> compareBy { it.label.ifBlank { it.address }.lowercase() }
            HostSortMode.NAME_DESC -> compareByDescending { it.label.ifBlank { it.address }.lowercase() }
            HostSortMode.PROTOCOL -> compareBy<HostEntity> { it.protocol }
                .thenBy { it.label.ifBlank { it.address }.lowercase() }
        }
        matched.sortedWith(compareByDescending<HostEntity> { it.isFavorite }.then(secondaryComparator))
    }

    val ungroupedHosts = remember(filteredHosts, groups) {
        val groupIds = groups.map { it.id }.toSet()
        filteredHosts.filter { it.groupId == null || it.groupId !in groupIds }
    }

    val groupMap = remember(groups) { groups.associateBy { it.id } }
    val extras = TermiVaultThemeExtras
    val hasActiveFilter = searchQuery.isNotBlank() || selectedTag != null

    Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.Top
        ) {
            // Filter no-results state
            if (hasActiveFilter && filteredHosts.isEmpty()) {
                item(key = "hosts_no_matches") {
                    Box(modifier = Modifier.padding(top = 12.dp)) {
                        EmptyOrFilteredState(
                            icon = Icons.Filled.SearchOff,
                            title = "No matching hosts",
                            subtitle = "Try a different hostname, label, or clear your active filter.",
                            actionLabel = "Clear Filters",
                            onAction = onClearFilters
                        )
                    }
                }
            } else {
                // Groups rendered as Android 16 Expressive Segmented Containers
                if (groups.isNotEmpty()) {
                    val visibleGroups = groups.filter { g ->
                        !hasActiveFilter || filteredHosts.any { it.groupId == g.id } || g.name.contains(searchQuery, true)
                    }
                    if (visibleGroups.isNotEmpty()) {
                        item(key = "header_groups") {
                            SectionHeading(
                                title = "Groups",
                                modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                            )
                        }
                        visibleGroups.forEachIndexed { groupIdx, group ->
                            val children = filteredHosts.filter { it.groupId == group.id }
                            item(key = "group_hdr_${group.id}") {
                                Box(modifier = Modifier.padding(top = if (groupIdx == 0) 0.dp else 12.dp)) {
                                    GroupHeaderTile(
                                        group = group,
                                        hostCount = children.size,
                                        hasVisibleChildren = group.isExpanded && children.isNotEmpty() && !gridView,
                                        onToggle = { onToggleGroup(group) },
                                        onEdit = { onEditGroup(group) }
                                    )
                                }
                            }
                            if (group.isExpanded && children.isNotEmpty()) {
                                if (gridView) {
                                    val chunked = children.chunked(2)
                                    itemsIndexed(chunked, key = { idx, _ -> "grp_${group.id}_grid_$idx" }) { _, pair ->
                                        Box(modifier = Modifier.padding(top = 10.dp)) {
                                            HostGridRow(
                                                pair = pair,
                                                groupMap = groupMap,
                                                activeHostStatusMap = activeHostStatusMap,
                                                activeTabsByHostId = activeTabsByHostId,
                                                isExpandedScreen = isExpandedScreen,
                                                inspectedHost = inspectedHost,
                                                bulkSelectMode = bulkSelectMode,
                                                selectedBulkIds = selectedBulkIds,
                                                onTap = {
                                                    if (bulkSelectMode) onToggleBulkSelect(it.id)
                                                    else if (isExpandedScreen) onInspectHost(it)
                                                    else onConnectHost(it)
                                                },
                                                onConnect = onConnectHost,
                                                onConnectNewTab = onConnectNewTab,
                                                onSelectActiveTab = onSelectActiveTab,
                                                onCloseActiveTab = onCloseActiveTab,
                                                onSftp = onOpenSftp,
                                                onMonitor = onOpenMonitor,
                                                onEdit = onEditHost,
                                                onDuplicate = onDuplicateHost,
                                                onToggleFavorite = onToggleFavorite,
                                                onDelete = onDeleteHost
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(children, key = { _, h -> "grp_${group.id}_host_${h.id}" }) { idx, host ->
                                        Box(modifier = Modifier.padding(top = 3.dp)) {
                                            HostSegmentedRow(
                                                host = host,
                                                parentGroup = group,
                                                liveStatus = activeHostStatusMap[host.id],
                                                activeTabs = activeTabsByHostId[host.id].orEmpty(),
                                                index = idx + 1,
                                                count = children.size + 1,
                                                isSelected = if (bulkSelectMode) host.id in selectedBulkIds else (isExpandedScreen && inspectedHost?.id == host.id),
                                                bulkSelectMode = bulkSelectMode,
                                                onTap = {
                                                    if (bulkSelectMode) onToggleBulkSelect(host.id)
                                                    else if (isExpandedScreen) onInspectHost(host)
                                                    else onConnectHost(host)
                                                },
                                                onConnect = { onConnectHost(host) },
                                                onConnectNewTab = { onConnectNewTab(host) },
                                                onSelectActiveTab = onSelectActiveTab,
                                                onCloseActiveTab = onCloseActiveTab,
                                                onSftp = { onOpenSftp(host) },
                                                onMonitor = { onOpenMonitor(host) },
                                                onEdit = { onEditHost(host) },
                                                onDuplicate = { onDuplicateHost(host) },
                                                onToggleFavorite = { onToggleFavorite(host) },
                                                onDelete = { onDeleteHost(host) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Ungrouped Hosts
                if (ungroupedHosts.isNotEmpty() || groups.isNotEmpty()) {
                    item(key = "header_hosts") {
                        SectionHeading(
                            title = if (groups.isNotEmpty()) "Ungrouped Hosts" else "Saved Hosts",
                            modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)
                        )
                    }
                }

                if (ungroupedHosts.isEmpty() && groups.isEmpty()) {
                    item(key = "hosts_empty_card") {
                        Surface(
                            onClick = onNewHost,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(expressiveCookieShape(8, 0.08f))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Dns,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = "Add your first host",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Save SSH servers, jump hosts, and SFTP connections for one-tap access.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(20.dp))
                                Button(
                                    onClick = onNewHost,
                                    shape = CircleShape,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Add Host")
                                }
                            }
                        }
                    }
                } else if (gridView) {
                    val chunked = ungroupedHosts.chunked(2)
                    itemsIndexed(chunked, key = { idx, _ -> "host_grid_row_$idx" }) { idx, pair ->
                        Box(modifier = Modifier.padding(top = if (idx == 0) 0.dp else 10.dp)) {
                            HostGridRow(
                                pair = pair,
                                groupMap = groupMap,
                                activeHostStatusMap = activeHostStatusMap,
                                activeTabsByHostId = activeTabsByHostId,
                                isExpandedScreen = isExpandedScreen,
                                inspectedHost = inspectedHost,
                                bulkSelectMode = bulkSelectMode,
                                selectedBulkIds = selectedBulkIds,
                                onTap = {
                                    if (bulkSelectMode) onToggleBulkSelect(it.id)
                                    else if (isExpandedScreen) onInspectHost(it)
                                    else onConnectHost(it)
                                },
                                onConnect = onConnectHost,
                                onConnectNewTab = onConnectNewTab,
                                onSelectActiveTab = onSelectActiveTab,
                                onCloseActiveTab = onCloseActiveTab,
                                onSftp = onOpenSftp,
                                onMonitor = onOpenMonitor,
                                onEdit = onEditHost,
                                onDuplicate = onDuplicateHost,
                                onToggleFavorite = onToggleFavorite,
                                onDelete = onDeleteHost
                            )
                        }
                    }
                } else {
                    itemsIndexed(ungroupedHosts, key = { _, h -> "host_${h.id}" }) { idx, host ->
                        Box(modifier = Modifier.padding(top = if (idx == 0) 0.dp else 3.dp)) {
                            HostSegmentedRow(
                                host = host,
                                parentGroup = groupMap[host.groupId],
                                liveStatus = activeHostStatusMap[host.id],
                                activeTabs = activeTabsByHostId[host.id].orEmpty(),
                                index = idx,
                                count = ungroupedHosts.size,
                                isSelected = if (bulkSelectMode) host.id in selectedBulkIds else (isExpandedScreen && inspectedHost?.id == host.id),
                                bulkSelectMode = bulkSelectMode,
                                onTap = {
                                    if (bulkSelectMode) onToggleBulkSelect(host.id)
                                    else if (isExpandedScreen) onInspectHost(host)
                                    else onConnectHost(host)
                                },
                                onConnect = { onConnectHost(host) },
                                onConnectNewTab = { onConnectNewTab(host) },
                                onSelectActiveTab = onSelectActiveTab,
                                onCloseActiveTab = onCloseActiveTab,
                                onSftp = { onOpenSftp(host) },
                                onMonitor = { onOpenMonitor(host) },
                                onEdit = { onEditHost(host) },
                                onDuplicate = { onDuplicateHost(host) },
                                onToggleFavorite = { onToggleFavorite(host) },
                                onDelete = { onDeleteHost(host) }
                            )
                        }
                    }
                }
            }
        }

        // Tablet / Foldable Supporting Pane (borderless tonal container)
        if (isExpandedScreen) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight()
                    .padding(top = 8.dp, bottom = 12.dp, end = 12.dp)
            ) {
                val target = inspectedHost ?: filteredHosts.firstOrNull()
                if (target == null) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Select a host to inspect details",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val protocol = runCatching { ConnectionProtocol.valueOf(target.protocol) }.getOrDefault(ConnectionProtocol.SSH)
                    val badge = HostIconStyle.fromId(target.osIcon)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            ExpressiveIconMedallion(
                                icon = badge.icon,
                                containerColor = badge.containerFor(extras.isDark),
                                contentColor = badge.tintFor(extras.isDark),
                                size = 56.dp,
                                iconSize = 28.dp,
                                shape = expressiveCookieShape(8, 0.06f)
                            )
                            Column {
                                Text(
                                    target.label.ifBlank { target.address },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusPillBadge(
                                    label = protocol.label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        val resolvedUser = target.username.ifBlank {
                            groupMap[target.groupId]?.defaultUsername?.takeIf { it.isNotBlank() } ?: "root"
                        }
                        val resolvedPort = target.port ?: groupMap[target.groupId]?.defaultPort ?: protocol.defaultPort
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "ENDPOINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "$resolvedUser@${target.address}:$resolvedPort",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (target.tags.isNotBlank()) {
                            Text(
                                "Tags: ${target.tags}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (target.notes.isNotBlank()) {
                            Text(
                                target.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { onConnectHost(target) },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Terminal")
                        }
                        if (protocol == ConnectionProtocol.SSH || protocol == ConnectionProtocol.RESILIENT_SSH) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { onOpenSftp(target) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("SFTP")
                                }
                                FilledTonalButton(
                                    onClick = { onOpenMonitor(target) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("btn_host_pane_monitor")
                                ) {
                                    Icon(Icons.Filled.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Monitor")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onEditHost(target) },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit")
                            }
                            OutlinedButton(
                                onClick = { onDuplicateHost(target) },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Duplicate")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostGridRow(
    pair: List<HostEntity>,
    groupMap: Map<Long, HostGroupEntity>,
    activeHostStatusMap: Map<Long, SessionStatus>,
    activeTabsByHostId: Map<Long, List<TerminalTabState>>,
    isExpandedScreen: Boolean,
    inspectedHost: HostEntity?,
    bulkSelectMode: Boolean,
    selectedBulkIds: Set<Long>,
    onTap: (HostEntity) -> Unit,
    onConnect: (HostEntity) -> Unit,
    onConnectNewTab: (HostEntity) -> Unit,
    onSelectActiveTab: (String) -> Unit,
    onCloseActiveTab: (String) -> Unit,
    onSftp: (HostEntity) -> Unit,
    onMonitor: (HostEntity) -> Unit,
    onEdit: (HostEntity) -> Unit,
    onDuplicate: (HostEntity) -> Unit,
    onToggleFavorite: (HostEntity) -> Unit,
    onDelete: (HostEntity) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        pair.forEach { host ->
            Box(modifier = Modifier.weight(1f)) {
                HostGridCard(
                    host = host,
                    parentGroup = groupMap[host.groupId],
                    liveStatus = activeHostStatusMap[host.id],
                    activeTabs = activeTabsByHostId[host.id].orEmpty(),
                    isSelected = if (bulkSelectMode) host.id in selectedBulkIds else (isExpandedScreen && inspectedHost?.id == host.id),
                    bulkSelectMode = bulkSelectMode,
                    onTap = { onTap(host) },
                    onConnect = { onConnect(host) },
                    onConnectNewTab = { onConnectNewTab(host) },
                    onSelectActiveTab = onSelectActiveTab,
                    onCloseActiveTab = onCloseActiveTab,
                    onSftp = { onSftp(host) },
                    onMonitor = { onMonitor(host) },
                    onEdit = { onEdit(host) },
                    onDuplicate = { onDuplicate(host) },
                    onToggleFavorite = { onToggleFavorite(host) },
                    onDelete = { onDelete(host) }
                )
            }
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun HostGridCard(
    host: HostEntity,
    parentGroup: HostGroupEntity?,
    liveStatus: SessionStatus?,
    activeTabs: List<TerminalTabState>,
    isSelected: Boolean,
    bulkSelectMode: Boolean,
    onTap: () -> Unit,
    onConnect: () -> Unit,
    onConnectNewTab: () -> Unit,
    onSelectActiveTab: (String) -> Unit,
    onCloseActiveTab: (String) -> Unit,
    onSftp: () -> Unit,
    onMonitor: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var windowsMenuOpen by remember { mutableStateOf(false) }
    val protocol = runCatching { ConnectionProtocol.valueOf(host.protocol) }.getOrDefault(ConnectionProtocol.SSH)
    val badge = HostIconStyle.fromId(host.osIcon)
    val customAccent = remember(host.customColorHex) { parseCustomAccentColor(host.customColorHex) }
    val extras = TermiVaultThemeExtras
    val isLive = activeTabs.isNotEmpty()
    val resolvedUser = host.username.ifBlank {
        parentGroup?.defaultUsername?.takeIf { it.isNotBlank() } ?: "root"
    }

    Surface(
        onClick = onTap,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = when (liveStatus) {
            SessionStatus.CONNECTED -> BorderStroke(1.dp, extras.statusConnected.copy(alpha = 0.45f))
            SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> BorderStroke(1.dp, extras.statusConnecting.copy(alpha = 0.45f))
            SessionStatus.ERROR -> BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
            else -> null
        },
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("host_card_${host.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedHostIconBadge(
                    icon = badge.icon,
                    containerColor = customAccent?.copy(alpha = 0.22f) ?: badge.containerFor(extras.isDark),
                    contentColor = customAccent ?: badge.tintFor(extras.isDark),
                    status = liveStatus,
                    size = 44.dp,
                    iconSize = 22.dp,
                    cornerRadius = 15.dp,
                    ringStrokeWidth = 2.6.dp,
                    ringGap = 2.2.dp
                )

                if (bulkSelectMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onTap() }
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeTabs.isNotEmpty()) {
                            Box {
                                ActiveWindowCountButton(
                                    count = activeTabs.size,
                                    accentColor = extras.statusConnected,
                                    onClick = { windowsMenuOpen = true },
                                    modifier = Modifier.testTag("host_active_count_${host.id}")
                                )
                                ActiveHostWindowsMenu(
                                    expanded = windowsMenuOpen,
                                    hostLabel = host.label.ifBlank { host.address },
                                    activeTabs = activeTabs,
                                    onDismiss = { windowsMenuOpen = false },
                                    onSelectTab = onSelectActiveTab,
                                    onCloseTab = onCloseActiveTab,
                                    onOpenNewTab = onConnectNewTab
                                )
                            }
                        } else if (host.isFavorite) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = "Pinned favorite",
                                tint = extras.statusLocal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "Actions for ${host.label.ifBlank { host.address }}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            HostContextMenu(
                                expanded = menuOpen,
                                protocol = protocol,
                                isFavorite = host.isFavorite,
                                isLive = isLive,
                                onDismiss = { menuOpen = false },
                                onConnect = onConnect,
                                onConnectNewTab = onConnectNewTab,
                                onSftp = onSftp,
                                onMonitor = onMonitor,
                                onEdit = onEdit,
                                onDuplicate = onDuplicate,
                                onToggleFavorite = onToggleFavorite,
                                onDelete = onDelete
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = host.label.ifBlank { host.address },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp)
            )
            val sub = when (liveStatus) {
                SessionStatus.CONNECTED -> "Active"
                SessionStatus.CONNECTING -> "Connecting…"
                SessionStatus.RECONNECTING -> "Reconnecting…"
                SessionStatus.ERROR -> "Connection failed"
                else -> "${protocol.label.lowercase()}, $resolvedUser"
            }
            val subColor = when (liveStatus) {
                SessionStatus.CONNECTED -> extras.statusConnected
                SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(
                text = sub,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (liveStatus != null) FontWeight.SemiBold else FontWeight.Normal,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

@Composable
private fun HostSegmentedRow(
    host: HostEntity,
    parentGroup: HostGroupEntity?,
    liveStatus: SessionStatus?,
    activeTabs: List<TerminalTabState>,
    index: Int,
    count: Int,
    isSelected: Boolean,
    bulkSelectMode: Boolean,
    onTap: () -> Unit,
    onConnect: () -> Unit,
    onConnectNewTab: () -> Unit,
    onSelectActiveTab: (String) -> Unit,
    onCloseActiveTab: (String) -> Unit,
    onSftp: () -> Unit,
    onMonitor: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var windowsMenuOpen by remember { mutableStateOf(false) }
    val protocol = runCatching { ConnectionProtocol.valueOf(host.protocol) }.getOrDefault(ConnectionProtocol.SSH)
    val badge = HostIconStyle.fromId(host.osIcon)
    val customAccent = remember(host.customColorHex) { parseCustomAccentColor(host.customColorHex) }
    val extras = TermiVaultThemeExtras
    val isLive = activeTabs.isNotEmpty()
    val resolvedUser = host.username.ifBlank {
        parentGroup?.defaultUsername?.takeIf { it.isNotBlank() } ?: "root"
    }
    val resolvedPort = host.port ?: parentGroup?.defaultPort ?: protocol.defaultPort

    Surface(
        onClick = onTap,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("host_card_${host.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (bulkSelectMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onTap() }
                )
                Spacer(Modifier.width(6.dp))
            }
            AnimatedHostIconBadge(
                icon = badge.icon,
                containerColor = customAccent?.copy(alpha = 0.22f) ?: badge.containerFor(extras.isDark),
                contentColor = customAccent ?: badge.tintFor(extras.isDark),
                status = liveStatus,
                size = 46.dp,
                iconSize = 23.dp,
                cornerRadius = 14.dp,
                ringStrokeWidth = 2.8.dp,
                ringGap = 2.2.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        host.label.ifBlank { host.address },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (host.isFavorite) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Pinned favorite",
                            tint = extras.statusLocal,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (host.jumpHostId != null) {
                        Icon(
                            Icons.Filled.Lan,
                            contentDescription = "Uses jump host",
                            tint = extras.statusSftp,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                val sub = when (liveStatus) {
                    SessionStatus.CONNECTED -> "Active"
                    SessionStatus.CONNECTING -> "Connecting…"
                    SessionStatus.RECONNECTING -> "Reconnecting…"
                    SessionStatus.ERROR -> "Connection failed"
                    else -> buildString {
                        append(protocol.label.lowercase())
                        append(", ")
                        append(resolvedUser)
                        if (resolvedPort != protocol.defaultPort) append(":$resolvedPort")
                    }
                }
                val subColor = when (liveStatus) {
                    SessionStatus.CONNECTED -> extras.statusConnected
                    SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                    SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (liveStatus != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!bulkSelectMode) {
                if (activeTabs.isNotEmpty()) {
                    Box {
                        val countAccent = when (liveStatus) {
                            SessionStatus.CONNECTED -> extras.statusConnected
                            SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                            SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        ActiveWindowCountButton(
                            count = activeTabs.size,
                            accentColor = countAccent,
                            onClick = { windowsMenuOpen = true },
                            modifier = Modifier.testTag("host_active_count_${host.id}")
                        )
                        ActiveHostWindowsMenu(
                            expanded = windowsMenuOpen,
                            hostLabel = host.label.ifBlank { host.address },
                            activeTabs = activeTabs,
                            onDismiss = { windowsMenuOpen = false },
                            onSelectTab = onSelectActiveTab,
                            onCloseTab = onCloseActiveTab,
                            onOpenNewTab = onConnectNewTab
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Actions for ${host.label.ifBlank { host.address }}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HostContextMenu(
                        expanded = menuOpen,
                        protocol = protocol,
                        isFavorite = host.isFavorite,
                        isLive = isLive,
                        onDismiss = { menuOpen = false },
                        onConnect = onConnect,
                        onConnectNewTab = onConnectNewTab,
                        onSftp = onSftp,
                        onMonitor = onMonitor,
                        onEdit = onEdit,
                        onDuplicate = onDuplicate,
                        onToggleFavorite = onToggleFavorite,
                        onDelete = onDelete
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveWindowCountButton(
    count: Int,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "$count active terminal window${if (count == 1) "" else "s"}",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ActiveHostWindowsMenu(
    expanded: Boolean,
    hostLabel: String,
    activeTabs: List<TerminalTabState>,
    onDismiss: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenNewTab: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        activeTabs.forEachIndexed { idx, tab ->
            DropdownMenuItem(
                text = {
                    Column {
                        Text(
                            text = "Window ${idx + 1} • ${tab.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detail = tab.currentWorkingDir.ifBlank { tab.status.label }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tab.status == SessionStatus.CONNECTED) extras.statusConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = if (tab.status == SessionStatus.CONNECTED) extras.statusConnected else extras.statusConnecting
                    )
                },
                trailingIcon = {
                    IconButton(onClick = {
                        onCloseTab(tab.id)
                        if (activeTabs.size <= 1) onDismiss()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close window ${idx + 1}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                onClick = {
                    onDismiss()
                    onSelectTab(tab.id)
                }
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = { Text("New Terminal Window", fontWeight = FontWeight.SemiBold) },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            onClick = {
                onDismiss()
                onOpenNewTab()
            }
        )
        if (activeTabs.size > 1) {
            DropdownMenuItem(
                text = { Text("Close All (${activeTabs.size})", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = {
                    onDismiss()
                    activeTabs.forEach { onCloseTab(it.id) }
                }
            )
        }
    }
}

@Composable
private fun HostContextMenu(
    expanded: Boolean,
    protocol: ConnectionProtocol,
    isFavorite: Boolean,
    isLive: Boolean,
    onDismiss: () -> Unit,
    onConnect: () -> Unit,
    onConnectNewTab: () -> Unit,
    onSftp: () -> Unit,
    onMonitor: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        DropdownMenuItem(
            text = { Text(if (isLive) "Resume Session" else "Connect Terminal") },
            leadingIcon = { Icon(Icons.Filled.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            onClick = { onDismiss(); onConnect() }
        )
        if (isLive) {
            DropdownMenuItem(
                text = { Text("Open New Tab") },
                leadingIcon = { Icon(Icons.Filled.Tab, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                onClick = { onDismiss(); onConnectNewTab() }
            )
        }
        if (protocol == ConnectionProtocol.SSH || protocol == ConnectionProtocol.RESILIENT_SSH) {
            DropdownMenuItem(
                text = { Text("Open SFTP") },
                leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = extras.statusSftp) },
                onClick = { onDismiss(); onSftp() }
            )
            DropdownMenuItem(
                text = { Text("Live Monitor") },
                leadingIcon = { Icon(Icons.Filled.MonitorHeart, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                onClick = { onDismiss(); onMonitor() }
            )
        }
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Unpin Favorite" else "Pin to Favorites") },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = null,
                    tint = if (isFavorite) extras.statusLocal else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            onClick = { onDismiss(); onToggleFavorite() }
        )
        DropdownMenuItem(
            text = { Text("Edit") },
            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
            onClick = { onDismiss(); onEdit() }
        )
        DropdownMenuItem(
            text = { Text("Duplicate") },
            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
            onClick = { onDismiss(); onDuplicate() }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
private fun GroupHeaderTile(
    group: HostGroupEntity,
    hostCount: Int,
    hasVisibleChildren: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        onClick = onToggle,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = if (hasVisibleChildren) {
            RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        } else {
            RoundedCornerShape(24.dp)
        },
        modifier = Modifier.semantics {
            contentDescription = "${group.name} group, $hostCount hosts, ${if (group.isExpanded) "expanded" else "collapsed"}"
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveIconMedallion(
                icon = if (group.isExpanded) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 42.dp,
                iconSize = 20.dp,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    group.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "$hostCount host${if (hostCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Edit ${group.name} group",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Icon(
                imageVector = if (group.isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
    }
}
