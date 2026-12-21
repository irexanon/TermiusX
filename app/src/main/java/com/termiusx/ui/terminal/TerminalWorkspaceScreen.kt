package com.termiusx.ui.terminal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material.icons.filled.Dns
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.ssh.SshConfigParser
import com.termiusx.terminal.SessionStatus
import com.termiusx.terminal.TerminalTabState
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.TerminalAppearanceSheet
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes
import com.termiusx.ui.vaults.BroadcastSnippetDialog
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
    val activeTabId by viewModel.sessionManager.activeTerminalTabId.collectAsStateWithLifecycle()
    val broadcastTabIds by viewModel.sessionManager.broadcastTabIds.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val keychain by viewModel.keychain.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val commandHistory by viewModel.sessionManager.commandHistory.collectAsStateWithLifecycle()

    val extras = TermiVaultThemeExtras
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    var ctrlState by remember { mutableStateOf(ModifierKeyState.OFF) }
    var altState by remember { mutableStateOf(ModifierKeyState.OFF) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showSnippetsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showQuickConnect by remember { mutableStateOf(false) }
    var showBroadcastPicker by remember { mutableStateOf(false) }
    var broadcastSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    var pendingVarSnippet by remember { mutableStateOf<Pair<SnippetEntity, List<String>?>?>(null) }

    // Scrollback search state
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchCursorIdx by remember { mutableIntStateOf(0) }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.lastOrNull()
    val activeEmulator = activeTab?.let { viewModel.sessionManager.getEmulator(it.id) }
    val activeScheme = TerminalThemes.byId(activeTab?.themeId ?: prefs.defaultThemeId)
    val selectedFontOption = TerminalFontOption.fromId(prefs.terminalFontId)

    val activeSnapshot = activeEmulator?.snapshot?.collectAsStateWithLifecycle()?.value
    val searchMatches = remember(searchQuery, activeSnapshot?.revision) {
        if (searchQuery.isBlank() || activeEmulator == null) emptyList()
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

    if (!isFullscreen || activeTab == null || activeEmulator == null) {
        // Terminal / Connections Overview — Active Session Preview Cards live here (with Bottom Nav visible)
        val quickHosts = remember(hosts) {
            hosts.sortedWith(
                compareByDescending<HostEntity> { it.lastConnectedAt ?: 0L }
                    .thenBy { it.label.lowercase() }
            ).take(8)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Terminal",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(
                    onClick = { showQuickConnect = true },
                    modifier = Modifier.testTag("term_header_new_connection")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New connection",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (tabs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(extras.statusConnected)
                    )
                    Text(
                        text = "Active Sessions (${tabs.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(tabs, key = { it.id }) { tab ->
                        ActiveSessionPreviewCard(
                            tab = tab,
                            isSelected = tab.id == activeTab?.id,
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
                }
            } else if (quickHosts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "No Active Connections",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Connect to any saved host or start a quick SSH session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = { showQuickConnect = true },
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
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "quick_start_hdr") {
                        Text(
                            text = "Quick Connect",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                        )
                    }
                    items(quickHosts, key = { it.id }) { host ->
                        Surface(
                            onClick = {
                                viewModel.connectHost(host, forceNewTab = false)
                                onEnterFullscreen()
                            },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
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
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Dns,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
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
                }
            }
        }
    } else {
        // Active Full-Screen Terminal — Restored clean full-bleed viewport + bottom session pill bar + cohesive keyboard ribbon
        val isLightScheme = activeScheme.background.luminance() > 0.5f
        val controlPillBg = lerp(
            activeScheme.background,
            activeScheme.foreground,
            if (isLightScheme) 0.08f else 0.10f
        )
        val activeTabBg = lerp(
            activeScheme.background,
            activeScheme.cursor,
            if (isLightScheme) 0.16f else 0.18f
        )
        val inactiveTabBg = lerp(
            activeScheme.background,
            activeScheme.foreground,
            if (isLightScheme) 0.06f else 0.08f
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
            if (activeTab.status == SessionStatus.CONNECTING || activeTab.status == SessionStatus.RECONNECTING) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = activeScheme.cursor,
                    trackColor = activeScheme.background
                )
            }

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

            // Inline Disconnected / Error Banner with 1-tap Reconnect
            AnimatedVisibility(
                visible = activeTab.status == SessionStatus.ERROR || activeTab.status == SessionStatus.DISCONNECTED
            ) {
                Surface(
                    color = if (activeTab.status == SessionStatus.ERROR) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        lerp(activeScheme.background, activeScheme.foreground, 0.14f)
                    },
                    contentColor = if (activeTab.status == SessionStatus.ERROR) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        activeScheme.foreground
                    },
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
                                text = if (activeTab.status == SessionStatus.ERROR) "Connection Error" else "Session Disconnected",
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

            // Full-bleed Pure-Compose Terminal Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                TerminalCanvasView(
                    emulator = activeEmulator,
                    colorScheme = activeScheme,
                    fontFamily = selectedFontOption.fontFamily,
                    fontSizeSp = activeTab.fontSizeSp ?: prefs.terminalFontSizeSp,
                    cursorStyle = prefs.cursorStyle,
                    cursorBlink = prefs.cursorBlink,
                    doubleTapTabEnabled = prefs.doubleTapTabEnabled,
                    pinchZoomEnabled = prefs.pinchZoomEnabled,
                    gestureTrackpadEnabled = prefs.gestureTrackpadEnabled,
                    ctrlActive = ctrlState.isActive,
                    altActive = altState.isActive,
                    searchQuery = if (showSearchBar) searchQuery else "",
                    focusedMatchLine = if (showSearchBar) focusedMatchLine?.absoluteLineIndex else null,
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
                    onResizePty = { cols, rows ->
                        viewModel.sessionManager.resizeTerminal(activeTab.id, cols, rows)
                    },
                    onScaleFontSize = { scaled ->
                        viewModel.setFontSize(scaled)
                    },
                    focusRequester = focusRequester,
                    onRequestSoftKeyboard = { keyboardController?.show() }
                )
            }

            // Bottom Floating Session Pill Bar: [<] [active session tabs...] [+] [grid tools]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(activeScheme.background)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SessionBarIconPill(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Active sessions",
                    containerColor = controlPillBg,
                    iconTint = activeScheme.cursor,
                    onClick = {
                        keyboardController?.hide()
                        onExitFullscreen()
                    },
                    modifier = Modifier.testTag("btn_term_back_sessions")
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab.id == activeTab.id
                        val inBroadcast = tab.id in broadcastTabIds
                        val dotColor = when (tab.status) {
                            SessionStatus.CONNECTED -> activeScheme.cursor
                            SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                            SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                            SessionStatus.DISCONNECTED -> controlFg.copy(alpha = 0.45f)
                        }
                        val pillBg = if (selected) activeTabBg else inactiveTabBg
                        val pillTextColor = if (selected) activeScheme.cursor else controlFg.copy(alpha = 0.78f)

                        Row(
                            modifier = Modifier
                                .focusProperties { canFocus = false }
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(pillBg)
                                .then(
                                    if (inBroadcast) {
                                        Modifier.border(1.dp, activeScheme.cursor, RoundedCornerShape(13.dp))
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
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (tab.status == SessionStatus.CONNECTED) {
                                    Box(
                                        Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(dotColor.copy(alpha = 0.28f))
                                    )
                                }
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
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
                                fontFamily = selectedFontOption.fontFamily,
                                color = pillTextColor,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 180.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .focusProperties { canFocus = false }
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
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
                                    tint = pillTextColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                SessionBarIconPill(
                    icon = Icons.Filled.Add,
                    contentDescription = "New session tab",
                    containerColor = controlPillBg,
                    iconTint = activeScheme.cursor,
                    onClick = { showQuickConnect = true },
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

            // Cohesive Rounded Extra Keyboard Ribbon (pure terminal keys)
            ExtraKeyboardBar(
                colorScheme = activeScheme,
                fontFamily = selectedFontOption.fontFamily,
                ctrlState = ctrlState,
                altState = altState,
                hapticEnabled = prefs.hapticFeedback,
                customExtraKeys = prefs.customExtraKeys,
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
                            icon = Icons.Filled.Keyboard,
                            label = "Keyboard",
                            tint = MaterialTheme.colorScheme.primary,
                            testTag = "btn_tools_keyboard"
                        ) {
                            showToolsSheet = false
                            focusRequester.requestFocus()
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
                            shape = MaterialTheme.shapes.medium,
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
                        text = "No snippets saved yet. Create reusable commands with {{variables}} under Snippets.",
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
                                shape = MaterialTheme.shapes.medium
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
                                shape = MaterialTheme.shapes.medium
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
            onDismiss = { showQuickConnect = false },
            onConnect = { target, protocol, pass, keyId, save, lbl ->
                showQuickConnect = false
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
}

@Composable
private fun ActiveSessionPreviewCard(
    tab: TerminalTabState,
    isSelected: Boolean,
    emulator: com.termiusx.terminal.TerminalEmulator?,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    val extras = TermiVaultThemeExtras
    val dotColor = when (tab.status) {
        SessionStatus.CONNECTED -> extras.statusConnected
        SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
        SessionStatus.ERROR -> MaterialTheme.colorScheme.error
        SessionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }
    val snap = emulator?.snapshot?.collectAsStateWithLifecycle()?.value
    val previewScheme = TerminalThemes.byId(tab.themeId)
    val previewLines = remember(snap?.revision) {
        if (snap == null) emptyList()
        else {
            val src = if (snap.isAlternateScreen) snap.screen else (snap.scrollback + snap.screen)
            src.map { it.plainText().trimEnd() }
                .filter { it.isNotBlank() }
                .takeLast(6)
        }
    }

    Surface(
        onClick = onOpen,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) dotColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_session_card_${tab.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .background(previewScheme.background)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (previewLines.isEmpty()) {
                    Text(
                        text = if (tab.status == SessionStatus.CONNECTING) "Connecting…" else "$ _",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = previewScheme.cursor.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        previewLines.forEach { line ->
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.5.sp,
                                lineHeight = 13.sp,
                                color = previewScheme.foreground.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tab.subtitle.ifBlank { tab.status.label },
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("btn_close_session_card_${tab.id}")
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
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(containerColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = iconTint),
                role = Role.Button,
                onClick = onClick
            ),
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
