package com.termiusx.ui.terminal

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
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
import com.termiusx.data.local.SnippetEntity
import com.termiusx.ssh.SshConfigParser
import com.termiusx.terminal.SessionStatus
import com.termiusx.terminal.SftpTabState
import com.termiusx.terminal.TerminalTabState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.AnimatedHostIconBadge
import com.termiusx.ui.components.TerminalAppearanceSheet
import com.termiusx.ui.theme.HostIconStyle
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes
import com.termiusx.ui.vaults.BroadcastSnippetDialog
import com.termiusx.ui.vaults.HostEditorSheet
import com.termiusx.ui.vaults.QuickConnectDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalWorkspaceScreen(
    viewModel: TermiVaultViewModel,
    isFullscreen: Boolean,
    onEnterFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onOpenSftpWorkspace: () -> Unit
) {
    val tabs by viewModel.sessionManager.terminalTabs.collectAsStateWithLifecycle()
    val sftpTabs by viewModel.sessionManager.sftpTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.sessionManager.activeTerminalTabId.collectAsStateWithLifecycle()
    val broadcastTabIds by viewModel.sessionManager.broadcastTabIds.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val keychain by viewModel.keychain.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val commandHistory by viewModel.sessionManager.commandHistory.collectAsStateWithLifecycle()

    val extras = TermiVaultThemeExtras
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val surfaceController = rememberTerminalSurfaceController()

    var ctrlState by remember { mutableStateOf(ModifierKeyState.OFF) }
    var altState by remember { mutableStateOf(ModifierKeyState.OFF) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showSnippetsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showQuickConnect by remember { mutableStateOf(false) }
    var quickConnectInitialTarget by remember { mutableStateOf("") }
    var editingFailedHost by remember { mutableStateOf<HostEntity?>(null) }
    var showBroadcastPicker by remember { mutableStateOf(false) }
    var broadcastSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    var pendingVarSnippet by remember { mutableStateOf<Pair<SnippetEntity, List<String>?>?>(null) }

    // Connections search / quick-connect bar state
    var connectionsQuery by remember { mutableStateOf("") }

    // Scrollback search state
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchCursorIdx by remember { mutableIntStateOf(0) }

    val hostById = remember(hosts) { hosts.associateBy { it.id } }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.lastOrNull()
    val activeEmulator = activeTab?.let { viewModel.sessionManager.getEmulator(it.id) }
    val activeScheme = TerminalThemes.byId(activeTab?.themeId ?: prefs.defaultThemeId)
    val selectedFontOption = TerminalFontOption.fromId(prefs.terminalFontId)

    // Only observe emulator snapshot in Compose when search bar is open so 120fps native Canvas never recomposes Compose
    val searchSnapshot = if (showSearchBar && searchQuery.isNotBlank()) {
        activeEmulator?.snapshot?.collectAsStateWithLifecycle()?.value
    } else null
    val searchMatches = remember(searchQuery, searchSnapshot?.revision) {
        if (!showSearchBar || searchQuery.isBlank() || activeEmulator == null) emptyList()
        else activeEmulator.searchLines(searchQuery)
    }
    LaunchedEffect(searchMatches.size, searchQuery) {
        searchCursorIdx = if (searchMatches.isEmpty()) 0 else searchCursorIdx.coerceIn(0, searchMatches.lastIndex)
    }
    val focusedMatchLine = searchMatches.getOrNull(searchCursorIdx)

    fun consumeOneShotModifiers() {
        if (ctrlState == ModifierKeyState.ONE_SHOT) ctrlState = ModifierKeyState.OFF
        if (altState == ModifierKeyState.ONE_SHOT) altState = ModifierKeyState.OFF
    }

    fun triggerQuickBarConnect() {
        val raw = connectionsQuery.trim()
        if (raw.isBlank()) {
            quickConnectInitialTarget = ""
            showQuickConnect = true
            return
        }
        val normalized = raw.removePrefix("ssh ").trim()
        val exactHost = hosts.firstOrNull {
            it.label.equals(normalized, ignoreCase = true) ||
                it.address.equals(normalized, ignoreCase = true)
        }
        if (exactHost != null) {
            connectionsQuery = ""
            keyboardController?.hide()
            viewModel.connectHost(exactHost, forceNewTab = false)
            onEnterFullscreen()
        } else {
            quickConnectInitialTarget = normalized
            keyboardController?.hide()
            showQuickConnect = true
        }
    }

    if (!isFullscreen || activeTab == null || activeEmulator == null) {
        // Connections Overview: centered title, recessed search/quick-connect pill, full-width live session cards
        val trimmedQuery = connectionsQuery.trim()
        val matchingHosts = remember(hosts, trimmedQuery) {
            if (trimmedQuery.isBlank()) {
                emptyList()
            } else {
                val needle = trimmedQuery.removePrefix("ssh ").trim()
                hosts.filter { h ->
                    h.label.contains(needle, ignoreCase = true) ||
                        h.address.contains(needle, ignoreCase = true) ||
                        h.username.contains(needle, ignoreCase = true)
                }
            }
        }
        val quickStartHosts = remember(hosts) {
            hosts.sortedWith(
                compareByDescending<HostEntity> { it.lastConnectedAt ?: 0L }
                    .thenBy { it.label.lowercase() }
            ).take(6)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Centered "Connections" header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Connections",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Recessed full-width Search / Quick-Connect pill
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(52.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BasicTextField(
                        value = connectionsQuery,
                        onValueChange = { connectionsQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { triggerQuickBarConnect() }),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (connectionsQuery.isEmpty()) {
                                    Text(
                                        text = "Search or \"ssh user@hostname\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("connections_search_input")
                    )

                    if (connectionsQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { connectionsQuery = "" },
                            modifier = Modifier.testTag("btn_clear_connections_search")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    TextButton(
                        onClick = { triggerQuickBarConnect() },
                        modifier = Modifier.testTag("term_header_new_connection")
                    ) {
                        Text(
                            text = "Connect",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (connectionsQuery.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (trimmedQuery.isNotBlank()) {
                // Live search results + direct SSH quick connect
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "direct_quick_connect") {
                        Surface(
                            onClick = { triggerQuickBarConnect() },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_direct_quick_connect")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Quick Connect",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = trimmedQuery,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (matchingHosts.isNotEmpty()) {
                        items(matchingHosts, key = { it.id }) { host ->
                            QuickHostRowCard(
                                host = host,
                                onClick = {
                                    connectionsQuery = ""
                                    keyboardController?.hide()
                                    viewModel.connectHost(host, forceNewTab = false)
                                    onEnterFullscreen()
                                }
                            )
                        }
                    }
                }
            } else if (tabs.isNotEmpty() || sftpTabs.isNotEmpty()) {
                // Full-width live connection preview cards (2-column on wide screens)
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val columns = if (maxWidth >= 680.dp) 2 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(tabs, key = { it.id }) { tab ->
                            val host = tab.hostId?.let { hostById[it] }
                            ActiveConnectionPreviewCard(
                                tab = tab,
                                hostIcon = HostIconStyle.fromId(host?.osIcon),
                                emulator = viewModel.sessionManager.getEmulator(tab.id),
                                onOpen = {
                                    viewModel.sessionManager.selectTerminalTab(tab.id)
                                    onEnterFullscreen()
                                },
                                onClose = {
                                    viewModel.sessionManager.closeTerminalTab(tab.id)
                                }
                            )
                        }

                        items(sftpTabs, key = { "sftp_${it.id}" }) { sftp ->
                            val host = hostById[sftp.hostId]
                            ActiveSftpConnectionCard(
                                tab = sftp,
                                hostIcon = HostIconStyle.fromId(host?.osIcon),
                                onOpen = {
                                    viewModel.sessionManager.selectSftpTab(sftp.id)
                                    onOpenSftpWorkspace()
                                },
                                onClose = {
                                    viewModel.sessionManager.closeSftpTab(sftp.id)
                                }
                            )
                        }
                    }
                }
            } else {
                // Clean empty state + saved hosts for fast 1-tap connect
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "empty_connections_hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = if (quickStartHosts.isEmpty()) 72.dp else 20.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "No Active Connections",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tap a saved host or type ssh user@hostname above to launch a live terminal session.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (quickStartHosts.isEmpty()) {
                                Spacer(Modifier.height(20.dp))
                                Button(
                                    onClick = {
                                        quickConnectInitialTarget = ""
                                        showQuickConnect = true
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("term_empty_quick_connect")
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Quick Connect", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    if (quickStartHosts.isNotEmpty()) {
                        item(key = "quick_hosts_header") {
                            Text(
                                text = "Hosts",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                            )
                        }
                        items(quickStartHosts, key = { it.id }) { host ->
                            QuickHostRowCard(
                                host = host,
                                onClick = {
                                    viewModel.connectHost(host, forceNewTab = false)
                                    onEnterFullscreen()
                                }
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Active Full-Screen Terminal: pure edge-to-edge canvas + bottom floating session bar + flush ExtraKeyboardBar
        val isLightScheme = activeScheme.background.luminance() > 0.5f
        val controlPillBg = lerp(
            activeScheme.background,
            activeScheme.foreground,
            if (isLightScheme) 0.10f else 0.12f
        )
        val activeTabBg = lerp(
            activeScheme.background,
            activeScheme.cursor,
            if (isLightScheme) 0.18f else 0.22f
        )
        val inactiveTabBg = lerp(
            activeScheme.background,
            activeScheme.foreground,
            if (isLightScheme) 0.08f else 0.10f
        )
        val controlFg = activeScheme.foreground
        val isBroadcastActive = broadcastTabIds.isNotEmpty() && activeTab.id in broadcastTabIds

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(activeScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {

            // Live Broadcast Input Banner
            AnimatedVisibility(visible = isBroadcastActive) {
                Surface(
                    color = activeScheme.cursor.copy(alpha = 0.22f),
                    contentColor = activeScheme.cursor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Broadcast Active • Typing into ${broadcastTabIds.size} sessions",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showBroadcastPicker = true }) {
                            Text("Tabs", color = activeScheme.cursor)
                        }
                        TextButton(onClick = { viewModel.sessionManager.clearBroadcastMode() }) {
                            Text("Stop", color = activeScheme.cursor)
                        }
                    }
                }
            }

            // In-Terminal Scrollback Search Bar
            AnimatedVisibility(visible = showSearchBar) {
                Surface(
                    color = controlPillBg,
                    contentColor = controlFg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = activeScheme.cursor,
                            modifier = Modifier.size(18.dp)
                        )
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                searchCursorIdx = 0
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = controlFg,
                                fontFamily = selectedFontOption.fontFamily,
                                fontSize = 14.sp
                            ),
                            cursorBrush = SolidColor(activeScheme.cursor),
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxWidth()) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "Search scrollback…",
                                            color = controlFg.copy(alpha = 0.5f),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("term_search_input")
                        )
                        Text(
                            text = if (searchMatches.isEmpty()) "0/0" else "${searchCursorIdx + 1}/${searchMatches.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = controlFg.copy(alpha = 0.78f)
                        )
                        IconButton(
                            onClick = {
                                if (searchMatches.isNotEmpty()) {
                                    searchCursorIdx = (searchCursorIdx - 1 + searchMatches.size) % searchMatches.size
                                }
                            }
                        ) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match", tint = controlFg)
                        }
                        IconButton(
                            onClick = {
                                if (searchMatches.isNotEmpty()) {
                                    searchCursorIdx = (searchCursorIdx + 1) % searchMatches.size
                                }
                            }
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match", tint = controlFg)
                        }
                        IconButton(onClick = {
                            showSearchBar = false
                            searchQuery = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close search", tint = controlFg)
                        }
                    }
                }
            }

            // Inline Disconnected Banner when closed cleanly after session end
            AnimatedVisibility(
                visible = activeTab.status == SessionStatus.DISCONNECTED
            ) {
                Surface(
                    color = lerp(activeScheme.background, activeScheme.foreground, 0.14f),
                    contentColor = activeScheme.foreground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Session Disconnected",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = activeTab.errorMessage ?: "Tap Reconnect to resume this session.",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                viewModel.sessionManager.reconnectTerminalTab(activeTab.id, prefs.defaultThemeId)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = activeScheme.cursor,
                                contentColor = if (activeScheme.cursor.luminance() > 0.5f) Color(0xFF0A0F14) else Color.White
                            ),
                            shape = CircleShape,
                            modifier = Modifier.testTag("btn_banner_reconnect")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reconnect")
                        }
                    }
                }
            }

            // Full-bleed Hardware-Accelerated Native Terminal Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                TerminalCanvasView(
                    emulator = activeEmulator,
                    colorScheme = activeScheme,
                    fontOption = selectedFontOption,
                    fontSizeSp = activeTab.fontSizeSp ?: prefs.terminalFontSizeSp,
                    cursorStyle = prefs.cursorStyle,
                    cursorBlink = prefs.cursorBlink,
                    doubleTapTabEnabled = prefs.doubleTapTabEnabled,
                    pinchZoomEnabled = prefs.pinchZoomEnabled,
                    gestureTrackpadEnabled = prefs.gestureTrackpadEnabled,
                    cursorSpeed = prefs.cursorSpeed,
                    legacyBackspace = prefs.legacyBackspace,
                    ctrlActive = ctrlState.isActive,
                    altActive = altState.isActive,
                    searchQuery = if (showSearchBar) searchQuery else "",
                    focusedMatchLine = if (showSearchBar) focusedMatchLine?.absoluteLineIndex else null,
                    controller = surfaceController,
                    onConsumeOneShotModifiers = { consumeOneShotModifiers() },
                    onSendInput = { input ->
                        viewModel.sessionManager.sendToTerminal(activeTab.id, input)
                    },
                    onSendArrow = { dir ->
                        viewModel.sessionManager.sendArrowKey(
                            tabId = activeTab.id,
                            direction = dir,
                            ctrl = ctrlState.isActive,
                            alt = altState.isActive
                        )
                        if (ctrlState.isActive || altState.isActive) consumeOneShotModifiers()
                    },
                    onMouseEvent = { button, col, row, pressed ->
                        viewModel.sessionManager.sendMouseEvent(activeTab.id, button, col, row, pressed)
                    },
                    onMouseWheel = { up, col, row ->
                        viewModel.sessionManager.sendMouseWheel(activeTab.id, up, col, row)
                    },
                    onFocusReporting = { focused ->
                        viewModel.sessionManager.sendFocusEvent(activeTab.id, focused)
                    },
                    onResizePty = { cols, rows ->
                        viewModel.sessionManager.resizeTerminal(activeTab.id, cols, rows)
                    },
                    onScaleFontSize = { scaled ->
                        viewModel.setFontSize(scaled)
                    },
                    onCopySelection = { text ->
                        clipboard.setText(AnnotatedString(text))
                        viewModel.postMessage("Selection copied")
                    },
                    onPasteClipboard = {
                        val clip = clipboard.getText()?.text
                        if (!clip.isNullOrEmpty()) {
                            viewModel.sessionManager.pasteToTerminal(activeTab.id, clip)
                        } else {
                            viewModel.postMessage("Clipboard is empty")
                        }
                    },
                    onOpenUrl = { url ->
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }.onFailure {
                            viewModel.postMessage("Could not open link")
                        }
                    }
                )

                // Smart Termius-style Connection UX:
                // Full handshake sheet ONLY for first-time connections, errors, or when user expands details.
                // Known returning hosts use a sleek floating pill with an animated squircle perimeter ring.
                var expandConnectingDetails by remember(activeTab.id) { mutableStateOf(false) }
                LaunchedEffect(activeTab.id, activeTab.status) {
                    if (activeTab.status == SessionStatus.CONNECTED) {
                        expandConnectingDetails = false
                    }
                }
                val isRemoteConnecting = (
                    activeTab.status == SessionStatus.CONNECTING ||
                        activeTab.status == SessionStatus.RECONNECTING
                    ) && activeTab.protocol != ConnectionProtocol.LOCAL
                val showFullConnectionSheet = activeTab.status == SessionStatus.ERROR ||
                    (isRemoteConnecting && (activeTab.isFirstTimeConnection || expandConnectingDetails))
                val showCompactConnectingPill = isRemoteConnecting && !showFullConnectionSheet
                val linkedHost = activeTab.hostId?.let { hostById[it] }
                val activeTabHostIcon = HostIconStyle.fromId(linkedHost?.osIcon)

                androidx.compose.animation.AnimatedVisibility(
                    visible = showFullConnectionSheet,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    ConnectionStatusOverlayCard(
                        tab = activeTab,
                        hostIcon = activeTabHostIcon,
                        accentColor = activeScheme.cursor,
                        canEditHost = linkedHost != null,
                        canCollapse = isRemoteConnecting && !activeTab.isFirstTimeConnection,
                        onCollapse = { expandConnectingDetails = false },
                        onCancel = { viewModel.sessionManager.closeTerminalTab(activeTab.id) },
                        onStartOver = {
                            viewModel.sessionManager.reconnectTerminalTab(activeTab.id, prefs.defaultThemeId)
                        },
                        onEditHost = {
                            if (linkedHost != null) editingFailedHost = linkedHost
                        }
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showCompactConnectingPill,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    CompactConnectingPill(
                        tab = activeTab,
                        hostIcon = activeTabHostIcon,
                        onExpandDetails = { expandConnectingDetails = true },
                        onCancel = { viewModel.sessionManager.closeTerminalTab(activeTab.id) }
                    )
                }
            }

            // Bottom Floating Session Bar: [<] [OS icon + session title + ×] [+] [⊞]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(activeScheme.background)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SessionBarIconPill(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Back to Connections",
                    containerColor = controlPillBg,
                    iconTint = activeScheme.cursor,
                    onClick = {
                        surfaceController.hideKeyboard()
                        keyboardController?.hide()
                        onExitFullscreen()
                    },
                    modifier = Modifier.testTag("btn_term_back_sessions")
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val inactiveReserve = ((tabs.size - 1).coerceIn(0, 3) * 44).dp
                    val activeMaxWidth = (maxWidth - inactiveReserve).coerceAtLeast(132.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { tab ->
                            val selected = tab.id == activeTab.id
                            val inBroadcast = tab.id in broadcastTabIds
                            val hostIcon = HostIconStyle.fromId(tab.hostId?.let { hostById[it]?.osIcon })
                            val pillBg = if (selected) activeTabBg else inactiveTabBg
                            val pillTextColor = when {
                                tab.status == SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                                selected -> activeScheme.cursor
                                else -> controlFg.copy(alpha = 0.80f)
                            }

                            if (selected) {
                                Row(
                                    modifier = Modifier
                                        .focusProperties { canFocus = false }
                                        .widthIn(min = 110.dp, max = activeMaxWidth)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pillBg)
                                        .then(
                                            if (inBroadcast) {
                                                Modifier.border(1.dp, activeScheme.cursor, RoundedCornerShape(12.dp))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(color = activeScheme.cursor),
                                            role = Role.Tab,
                                            onClick = { viewModel.sessionManager.selectTerminalTab(tab.id) }
                                        )
                                        .padding(start = 10.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (tab.status == SessionStatus.CONNECTING || tab.status == SessionStatus.RECONNECTING) {
                                        AnimatedHostIconBadge(
                                            icon = hostIcon.icon,
                                            containerColor = hostIcon.containerFor(extras.isDark),
                                            contentColor = hostIcon.tintFor(extras.isDark),
                                            status = tab.status,
                                            size = 20.dp,
                                            iconSize = 12.dp,
                                            cornerRadius = 6.dp,
                                            ringStrokeWidth = 1.6.dp,
                                            ringGap = 1.2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = hostIcon.icon,
                                            contentDescription = null,
                                            tint = pillTextColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    if (tab.isRecordingLog) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                        )
                                    }
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = pillTextColor,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .focusProperties { canFocus = false }
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = false, color = pillTextColor),
                                                role = Role.Button,
                                                onClick = { viewModel.sessionManager.closeTerminalTab(tab.id) }
                                            )
                                            .testTag("btn_close_tab_${tab.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Close ${tab.title}",
                                            tint = pillTextColor.copy(alpha = 0.90f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                // Inactive tab collapses cleanly to compact OS badge just like Termius
                                Box(
                                    modifier = Modifier
                                        .focusProperties { canFocus = false }
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pillBg)
                                        .then(
                                            if (inBroadcast) {
                                                Modifier.border(1.dp, activeScheme.cursor, RoundedCornerShape(12.dp))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(color = activeScheme.cursor),
                                            role = Role.Tab,
                                            onClick = { viewModel.sessionManager.selectTerminalTab(tab.id) }
                                        )
                                        .testTag("tab_compact_${tab.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (tab.status == SessionStatus.CONNECTING || tab.status == SessionStatus.RECONNECTING) {
                                        AnimatedHostIconBadge(
                                            icon = hostIcon.icon,
                                            containerColor = hostIcon.containerFor(extras.isDark),
                                            contentColor = hostIcon.tintFor(extras.isDark),
                                            status = tab.status,
                                            size = 24.dp,
                                            iconSize = 14.dp,
                                            cornerRadius = 7.dp,
                                            ringStrokeWidth = 1.8.dp,
                                            ringGap = 1.4.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = hostIcon.icon,
                                            contentDescription = "Switch to ${tab.title}",
                                            tint = pillTextColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (tab.status == SessionStatus.ERROR) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SessionBarIconPill(
                    icon = Icons.Filled.Add,
                    contentDescription = "New connection",
                    containerColor = controlPillBg,
                    iconTint = activeScheme.cursor,
                    onClick = {
                        quickConnectInitialTarget = ""
                        showQuickConnect = true
                    },
                    modifier = Modifier.testTag("btn_new_tab_quick_connect")
                )

                SessionBarIconPill(
                    icon = Icons.Filled.GridView,
                    contentDescription = "Terminal tools",
                    containerColor = controlPillBg,
                    iconTint = activeScheme.cursor,
                    onClick = { showToolsSheet = true },
                    modifier = Modifier.testTag("btn_term_tools_grid")
                )
            }

            // Flush Extra Keyboard Bar directly on top of the Android keyboard
            ExtraKeyboardBar(
                colorScheme = activeScheme,
                fontFamily = selectedFontOption.fontFamily,
                ctrlState = ctrlState,
                altState = altState,
                hapticEnabled = prefs.hapticFeedback,
                customExtraKeys = prefs.customExtraKeys,
                keyboardGroupsOrder = prefs.keyboardGroupsOrder,
                onToggleCtrl = {
                    ctrlState = if (ctrlState == ModifierKeyState.OFF) ModifierKeyState.ONE_SHOT else ModifierKeyState.OFF
                },
                onLockCtrl = {
                    ctrlState = if (ctrlState == ModifierKeyState.LOCKED) ModifierKeyState.OFF else ModifierKeyState.LOCKED
                },
                onToggleAlt = {
                    altState = if (altState == ModifierKeyState.OFF) ModifierKeyState.ONE_SHOT else ModifierKeyState.OFF
                },
                onLockAlt = {
                    altState = if (altState == ModifierKeyState.LOCKED) ModifierKeyState.OFF else ModifierKeyState.LOCKED
                },
                onSendSequence = { seq ->
                    viewModel.sessionManager.sendToTerminal(activeTab.id, seq)
                },
                onSendArrow = { dir ->
                    viewModel.sessionManager.sendArrowKey(
                        tabId = activeTab.id,
                        direction = dir,
                        ctrl = ctrlState.isActive,
                        alt = altState.isActive
                    )
                    if (ctrlState.isActive || altState.isActive) consumeOneShotModifiers()
                }
            )
        }
    }

    // Terminal Tools Sheet
    if (showToolsSheet && activeTab != null) {
        ModalBottomSheet(
            onDismissRequest = { showToolsSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeTab.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val cwdSuffix = activeTab.currentWorkingDir.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                        Text(
                            text = "${activeTab.subtitle} • ${activeTab.status.label}$cwdSuffix",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (activeTab.status == SessionStatus.DISCONNECTED || activeTab.status == SessionStatus.ERROR) {
                        Button(
                            onClick = {
                                showToolsSheet = false
                                viewModel.sessionManager.reconnectTerminalTab(activeTab.id, prefs.defaultThemeId)
                            },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reconnect")
                        }
                    }
                }

                val canOpenSftp = activeTab.hostId != null &&
                    (activeTab.protocol == ConnectionProtocol.SSH || activeTab.protocol == ConnectionProtocol.RESILIENT_SSH)

                val toolActions = buildList {
                    if (canOpenSftp) {
                        add(
                            TerminalToolAction(
                                icon = Icons.Filled.FolderOpen,
                                label = if (activeTab.currentWorkingDir.isNotBlank()) "SFTP Here" else "Open SFTP",
                                tint = extras.statusSftp,
                                testTag = "btn_switch_to_sftp"
                            ) {
                                val host = hosts.firstOrNull { it.id == activeTab.hostId }
                                if (host != null) {
                                    viewModel.openSftpForHost(host, activeTab.currentWorkingDir.ifBlank { null })
                                    showToolsSheet = false
                                    onOpenSftpWorkspace()
                                }
                            }
                        )
                    }
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.Search,
                            label = "Search",
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "btn_term_search"
                        ) {
                            showToolsSheet = false
                            showSearchBar = true
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.ContentPaste,
                            label = "Paste",
                            tint = MaterialTheme.colorScheme.onSurface,
                            testTag = "btn_tools_paste"
                        ) {
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrEmpty()) {
                                viewModel.sessionManager.pasteToTerminal(activeTab.id, clip)
                            } else {
                                viewModel.postMessage("Clipboard is empty")
                            }
                            showToolsSheet = false
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copy All",
                            tint = MaterialTheme.colorScheme.onSurface,
                            testTag = "btn_tools_copy"
                        ) {
                            val txt = activeEmulator?.fullTranscriptText().orEmpty()
                            if (txt.isNotBlank()) {
                                clipboard.setText(AnnotatedString(txt))
                                viewModel.postMessage("Terminal transcript copied")
                            }
                            showToolsSheet = false
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.Tab,
                            label = "Clone Tab",
                            tint = MaterialTheme.colorScheme.tertiary,
                            testTag = "btn_tools_clone"
                        ) {
                            viewModel.sessionManager.cloneTerminalTab(
                                activeTab.id,
                                prefs.defaultThemeId,
                                prefs.autoRecordLogs
                            )
                            showToolsSheet = false
                        }
                    )
                    if (tabs.size > 1) {
                        add(
                            TerminalToolAction(
                                icon = Icons.Filled.Campaign,
                                label = if (broadcastTabIds.isNotEmpty()) "Broadcast On" else "Broadcast",
                                tint = if (broadcastTabIds.isNotEmpty()) activeScheme.cursor else MaterialTheme.colorScheme.primary,
                                testTag = "btn_tools_broadcast"
                            ) {
                                showToolsSheet = false
                                showBroadcastPicker = true
                            }
                        )
                    }
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.Palette,
                            label = "Theme & Font",
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "btn_term_theme"
                        ) {
                            showToolsSheet = false
                            showThemeSheet = true
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.Code,
                            label = "Snippets",
                            tint = MaterialTheme.colorScheme.secondary,
                            testTag = "btn_tools_snippets"
                        ) {
                            showToolsSheet = false
                            showSnippetsSheet = true
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.History,
                            label = "History",
                            tint = MaterialTheme.colorScheme.tertiary,
                            testTag = "btn_term_history"
                        ) {
                            showToolsSheet = false
                            showHistorySheet = true
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.FiberManualRecord,
                            label = if (activeTab.isRecordingLog) "Stop Log" else "Record Log",
                            tint = if (activeTab.isRecordingLog) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            testTag = "btn_tools_record"
                        ) {
                            viewModel.sessionManager.toggleTabRecording(activeTab.id)
                            showToolsSheet = false
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.SelectAll,
                            label = "Select Text",
                            tint = MaterialTheme.colorScheme.secondary,
                            testTag = "btn_tools_select"
                        ) {
                            showToolsSheet = false
                            surfaceController.startSelection()
                        }
                    )
                    add(
                        TerminalToolAction(
                            icon = Icons.Filled.Keyboard,
                            label = "Keyboard",
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "btn_tools_keyboard"
                        ) {
                            showToolsSheet = false
                            surfaceController.requestKeyboard()
                            keyboardController?.show()
                        }
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(toolActions) { action ->
                        Surface(
                            onClick = action.onClick,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag(action.testTag)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = action.tint,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Live Broadcast Tab Picker
    if (showBroadcastPicker) {
        AlertDialog(
            onDismissRequest = { showBroadcastPicker = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Live Broadcast Input") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Keystrokes typed into any checked tab will mirror live across all selected sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    tabs.forEach { tab ->
                        val checked = tab.id in broadcastTabIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.sessionManager.toggleBroadcastTab(tab.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { viewModel.sessionManager.toggleBroadcastTab(tab.id) }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(tab.title, style = MaterialTheme.typography.titleSmall)
                                Text(tab.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showBroadcastPicker = false }) { Text("Done") }
            },
            dismissButton = {
                if (broadcastTabIds.isNotEmpty()) {
                    TextButton(onClick = {
                        viewModel.sessionManager.clearBroadcastMode()
                        showBroadcastPicker = false
                    }) { Text("Turn Off") }
                }
            }
        )
    }

    // Snippets Sheet
    if (showSnippetsSheet && activeTab != null) {
        ModalBottomSheet(
            onDismissRequest = { showSnippetsSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Snippets",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
                if (snippets.isEmpty()) {
                    Text(
                        text = "No snippets saved yet. Create reusable commands with {{variables}} under Vaults → Snippets.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(300.dp)
                    ) {
                        items(snippets, key = { it.id }) { snip ->
                            Card(
                                onClick = {
                                    val vars = SshConfigParser.extractSnippetVariables(snip.command)
                                    showSnippetsSheet = false
                                    if (vars.isNotEmpty()) {
                                        pendingVarSnippet = snip to null
                                    } else {
                                        val payload = if (snip.runImmediately) "${snip.command.trimEnd()}\r" else snip.command
                                        viewModel.sessionManager.sendToTerminal(activeTab.id, payload, recordHistory = true)
                                    }
                                },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Code,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snip.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = snip.command,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (tabs.size > 1) {
                                        IconButton(onClick = {
                                            showSnippetsSheet = false
                                            broadcastSnippet = snip
                                        }) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Broadcast snippet",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "Run",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Snippet Variable Fill Dialog
    pendingVarSnippet?.let { (snip, targetTabIds) ->
        val vars = remember(snip) { SshConfigParser.extractSnippetVariables(snip.command) }
        val values = remember(snip) { mutableStateMapOf<String, String>() }
        AlertDialog(
            onDismissRequest = { pendingVarSnippet = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Fill Snippet Variables") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        snip.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    vars.forEach { v ->
                        OutlinedTextField(
                            value = values[v].orEmpty(),
                            onValueChange = { values[v] = it },
                            label = { Text(v) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val interpolated = SshConfigParser.interpolateSnippetVariables(snip.command, values)
                    val payload = if (snip.runImmediately) "${interpolated.trimEnd()}\r" else interpolated
                    if (targetTabIds != null) {
                        viewModel.sessionManager.broadcastToTerminals(targetTabIds, payload)
                    } else if (activeTab != null) {
                        viewModel.sessionManager.sendToTerminal(activeTab.id, payload, recordHistory = true)
                    }
                    pendingVarSnippet = null
                }) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVarSnippet = null }) { Text("Cancel") }
            }
        )
    }

    // Command History Sheet
    if (showHistorySheet && activeTab != null) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Command History",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (commandHistory.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.clearCommandHistory() },
                            modifier = Modifier.testTag("btn_clear_cmd_history")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (commandHistory.isEmpty()) {
                    Text(
                        text = "Commands you run in terminal sessions are saved here for quick replay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(commandHistory) { cmd ->
                            Surface(
                                onClick = {
                                    viewModel.sessionManager.sendToTerminal(activeTab.id, "$cmd\r")
                                    showHistorySheet = false
                                },
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = cmd,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        viewModel.saveSnippet(
                                            SnippetEntity(
                                                title = cmd.take(28),
                                                command = cmd,
                                                packageTag = "History",
                                                runImmediately = true
                                            )
                                        )
                                    }) {
                                        Icon(
                                            Icons.Filled.BookmarkAdd,
                                            contentDescription = "Save to snippets",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showThemeSheet && activeTab != null) {
        TerminalAppearanceSheet(
            selectedThemeId = activeScheme.id,
            selectedFontId = prefs.terminalFontId,
            fontSizeSp = activeTab.fontSizeSp ?: prefs.terminalFontSizeSp,
            cursorStyle = prefs.cursorStyle,
            cursorBlink = prefs.cursorBlink,
            initialTab = 0,
            onSelectTheme = { themeId ->
                viewModel.sessionManager.setTabTheme(activeTab.id, themeId)
                viewModel.setDefaultTheme(themeId)
            },
            onSelectFont = { viewModel.setTerminalFont(it) },
            onFontSizeChange = { viewModel.setFontSize(it) },
            onCursorStyleChange = { viewModel.setCursorStyle(it) },
            onCursorBlinkChange = { viewModel.setCursorBlink(it) },
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showQuickConnect) {
        QuickConnectDialog(
            keychain = keychain,
            initialTarget = quickConnectInitialTarget,
            onDismiss = { showQuickConnect = false },
            onConnect = { target, protocol, pass, keyId, save, lbl ->
                showQuickConnect = false
                connectionsQuery = ""
                viewModel.quickConnect(target, protocol, pass, keyId, save, lbl)
                onEnterFullscreen()
            }
        )
    }

    broadcastSnippet?.let { snip ->
        BroadcastSnippetDialog(
            snippet = snip,
            tabs = tabs,
            onDismiss = { broadcastSnippet = null },
            onExecute = { ids, renderedCommand ->
                broadcastSnippet = null
                val payload = if (snip.runImmediately) "${renderedCommand.trimEnd()}\r" else renderedCommand
                viewModel.sessionManager.broadcastToTerminals(ids, payload)
            }
        )
    }

    editingFailedHost?.let { host ->
        HostEditorSheet(
            initialHost = host,
            groups = groups,
            hosts = hosts,
            keychain = keychain,
            snippets = snippets,
            onDismiss = { editingFailedHost = null },
            onSave = { updated, rawPass, rawProxyPass ->
                viewModel.saveHost(updated, rawPass, rawProxyPass)
                editingFailedHost = null
            }
        )
    }
}

@Composable
private fun ConnectionStatusOverlayCard(
    tab: TerminalTabState,
    hostIcon: HostIconStyle,
    accentColor: Color,
    canEditHost: Boolean,
    canCollapse: Boolean,
    onCollapse: () -> Unit,
    onCancel: () -> Unit,
    onStartOver: () -> Unit,
    onEditHost: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val isError = tab.status == SessionStatus.ERROR
    val statusColor = if (isError) MaterialTheme.colorScheme.error else accentColor
    val title = when (tab.status) {
        SessionStatus.ERROR -> "Connection failed"
        SessionStatus.RECONNECTING -> "Reconnecting…"
        else -> if (tab.isFirstTimeConnection) "First-time connection…" else "Connecting…"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connection_status_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AnimatedHostIconBadge(
                        icon = hostIcon.icon,
                        containerColor = hostIcon.containerFor(extras.isDark),
                        contentColor = hostIcon.tintFor(extras.isDark),
                        status = tab.status,
                        size = 38.dp,
                        iconSize = 20.dp,
                        cornerRadius = 12.dp,
                        ringStrokeWidth = 2.4.dp,
                        ringGap = 2.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canCollapse) {
                        IconButton(
                            onClick = onCollapse,
                            modifier = Modifier.testTag("btn_connection_collapse")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Minimize connection log",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("btn_connection_cancel")
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Endpoint-to-Terminal timeline bar matching Termius
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (isError) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(statusColor)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp),
                        color = statusColor,
                        trackColor = statusColor.copy(alpha = 0.25f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (isError) {
                Text(
                    text = "Connection could not be established:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            val steps = tab.connectionSteps.ifEmpty {
                listOf("Starting a new connection to: ${tab.subtitle}")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEachIndexed { idx, step ->
                    val isFailureLine = isError && idx == steps.lastIndex
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isFailureLine -> Icons.Filled.Warning
                                idx == 0 -> Icons.Filled.Terminal
                                else -> Icons.Filled.Bolt
                            },
                            contentDescription = null,
                            tint = if (isFailureLine) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isFailureLine) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isError) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onStartOver,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_connection_start_over")
                    ) {
                        Text("Start over", fontWeight = FontWeight.SemiBold)
                    }
                    if (canEditHost) {
                        Button(
                            onClick = onEditHost,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_connection_edit_host")
                        ) {
                            Text("Edit host", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sleek Material 3 Expressive floating status capsule shown for routine reconnects
 * to known hosts so the full handshake sheet stays reserved for first-time setups & errors.
 */
@Composable
private fun CompactConnectingPill(
    tab: TerminalTabState,
    hostIcon: HostIconStyle,
    onExpandDetails: () -> Unit,
    onCancel: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val latestStep = tab.connectionSteps.lastOrNull() ?: tab.subtitle
    val heading = if (tab.status == SessionStatus.RECONNECTING) {
        "Reconnecting ${tab.title}…"
    } else {
        "Connecting ${tab.title}…"
    }

    Surface(
        onClick = onExpandDetails,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, extras.statusConnecting.copy(alpha = 0.35f)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("compact_connecting_pill")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedHostIconBadge(
                icon = hostIcon.icon,
                containerColor = hostIcon.containerFor(extras.isDark),
                contentColor = hostIcon.tintFor(extras.isDark),
                status = tab.status,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp,
                ringStrokeWidth = 2.2.dp,
                ringGap = 1.8.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = latestStep,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.statusConnecting,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("btn_compact_connect_cancel")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancel connection",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ActiveConnectionPreviewCard(
    tab: TerminalTabState,
    hostIcon: HostIconStyle,
    emulator: com.termiusx.terminal.TerminalEmulator?,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val snap = emulator?.snapshot?.collectAsStateWithLifecycle()?.value
    val previewScheme = TerminalThemes.byId(tab.themeId)

    val previewLines = remember(snap?.revision) {
        if (snap == null) {
            emptyList()
        } else {
            val src = if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)
            src.map { it.plainText().trimEnd() }
                .dropLastWhile { it.isBlank() }
                .takeLast(11)
        }
    }

    val titleAccent = when (tab.status) {
        SessionStatus.CONNECTED -> extras.statusConnected
        SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
        SessionStatus.ERROR -> MaterialTheme.colorScheme.error
        SessionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val protocolLabel = when (tab.protocol) {
        ConnectionProtocol.SSH, ConnectionProtocol.RESILIENT_SSH -> "ssh"
        ConnectionProtocol.LOCAL -> "local"
        ConnectionProtocol.TELNET -> "telnet"
    }

    val cardBg = previewScheme.background
    val footerBg = lerp(previewScheme.background, Color(0xFF1F2438), 0.78f)
    val iconBoxBg = lerp(footerBg, Color.White, 0.08f)
    val closeBoxBg = lerp(footerBg, Color.White, 0.10f)

    Surface(
        onClick = onOpen,
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_session_card_${tab.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Live miniature terminal output viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .background(previewScheme.background)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (previewLines.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (tab.status == SessionStatus.CONNECTING) "Connecting…" else "$ ",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = previewScheme.foreground.copy(alpha = 0.85f)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 7.dp, height = 13.dp)
                                .border(1.dp, previewScheme.cursor)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        previewLines.forEachIndexed { idx, line ->
                            val isLast = idx == previewLines.lastIndex
                            if (isLast) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = line,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        color = previewScheme.foreground.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(width = 6.dp, height = 12.dp)
                                            .border(1.dp, previewScheme.cursor)
                                    )
                                }
                            } else {
                                Text(
                                    text = line.ifEmpty { " " },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    color = previewScheme.foreground.copy(alpha = 0.86f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Bottom bar inside card: [OS icon box] [Green Title / protocol] [rounded-square ×]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(footerBg)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(iconBoxBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = hostIcon.icon,
                        contentDescription = null,
                        tint = hostIcon.darkTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = protocolLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(closeBoxBg)
                        .clickable(
                            role = Role.Button,
                            onClick = onClose
                        )
                        .testTag("btn_close_session_card_${tab.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close ${tab.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveSftpConnectionCard(
    tab: SftpTabState,
    hostIcon: HostIconStyle,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val cardBg = MaterialTheme.colorScheme.surfaceContainer
    val closeBoxBg = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        onClick = onOpen,
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_sftp_card_${tab.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(extras.statusSftp.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = extras.statusSftp,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tab.hostLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = extras.statusSftp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "sftp • ${tab.currentPath}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(closeBoxBg)
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close SFTP ${tab.hostLabel}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickHostRowCard(
    host: HostEntity,
    onClick: () -> Unit
) {
    val badge = HostIconStyle.fromId(host.osIcon)
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("term_quick_host_${host.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badge.icon,
                    contentDescription = null,
                    tint = badge.tintFor(isDark),
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = host.label.ifBlank { host.address },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (host.username.isNotBlank()) append("${host.username}@")
                        append(host.address)
                        val p = host.port
                        if (p != null && p != 22) append(":$p")
                    },
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Connect ${host.label.ifBlank { host.address }}",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private data class TerminalToolAction(
    val icon: ImageVector,
    val label: String,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun SessionBarIconPill(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .focusProperties { canFocus = false }
            .height(48.dp)
            .width(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = iconTint),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
