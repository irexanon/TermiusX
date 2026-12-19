package com.termiusx.ui.terminal

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.SnippetEntity
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.terminal.SessionStatus
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.EmptyOrFilteredState
import com.termiusx.ui.components.TerminalThemePreviewCard
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalThemes
import com.termiusx.ui.vaults.BroadcastSnippetDialog
import com.termiusx.ui.vaults.QuickConnectDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalWorkspaceScreen(
    viewModel: TermiVaultViewModel,
    onOpenSftpWorkspace: () -> Unit,
    onNavigateToVaults: () -> Unit
) {
    val tabs by viewModel.sessionManager.terminalTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.sessionManager.activeTerminalTabId.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val hosts by viewModel.hosts.collectAsStateWithLifecycle()
    val keychain by viewModel.keychain.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val commandHistory by viewModel.sessionManager.commandHistory.collectAsStateWithLifecycle()

    val extras = TermiVaultThemeExtras
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    var ctrlLatched by remember { mutableStateOf(false) }
    var altLatched by remember { mutableStateOf(false) }
    var showSnippetsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showQuickConnect by remember { mutableStateOf(false) }
    var broadcastSnippet by remember { mutableStateOf<SnippetEntity?>(null) }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.lastOrNull()
    val activeEmulator = activeTab?.let { viewModel.sessionManager.getEmulator(it.id) }
    val activeScheme = TerminalThemes.byId(activeTab?.themeId ?: prefs.defaultThemeId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Multi-Tab Expressive Pill Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateToVaults,
                    modifier = Modifier.testTag("btn_term_back_vaults")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Hosts",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab.id == activeTab?.id
                        val dotColor = when (tab.status) {
                            SessionStatus.CONNECTED -> extras.statusConnected
                            SessionStatus.CONNECTING, SessionStatus.RECONNECTING -> extras.statusConnecting
                            SessionStatus.ERROR -> MaterialTheme.colorScheme.error
                            SessionStatus.DISCONNECTED -> MaterialTheme.colorScheme.outline
                        }
                        Surface(
                            onClick = { viewModel.sessionManager.selectTerminalTab(tab.id) },
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 0.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { viewModel.sessionManager.closeTerminalTab(tab.id) },
                                    modifier = Modifier.testTag("btn_close_tab_${tab.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close ${tab.title}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { showQuickConnect = true },
                    modifier = Modifier.testTag("btn_new_tab_quick_connect")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New session tab",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (activeTab != null) {
                    if (activeTab.hostId != null && (activeTab.protocol == ConnectionProtocol.SSH || activeTab.protocol == ConnectionProtocol.RESILIENT_SSH)) {
                        IconButton(
                            onClick = {
                                val host = hosts.firstOrNull { it.id == activeTab.hostId }
                                if (host != null) {
                                    viewModel.openSftpForHost(host)
                                    onOpenSftpWorkspace()
                                }
                            },
                            modifier = Modifier.testTag("btn_switch_to_sftp")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = "Switch to SFTP",
                                tint = extras.statusSftp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(onClick = {
                        viewModel.sessionManager.toggleTabRecording(activeTab.id)
                    }) {
                        Icon(
                            imageVector = Icons.Filled.FiberManualRecord,
                            contentDescription = if (activeTab.isRecordingLog) "Stop recording log" else "Record session log",
                            tint = if (activeTab.isRecordingLog) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(onClick = {
                        val txt = activeEmulator?.fullTranscriptText().orEmpty()
                        if (txt.isNotBlank()) {
                            clipboard.setText(AnnotatedString(txt))
                            viewModel.postMessage("Terminal transcript copied")
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy output",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (activeTab.status == SessionStatus.DISCONNECTED || activeTab.status == SessionStatus.ERROR) {
                        IconButton(onClick = {
                            viewModel.sessionManager.reconnectTerminalTab(activeTab.id, prefs.defaultThemeId)
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reconnect",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (activeTab != null && (activeTab.status == SessionStatus.CONNECTING || activeTab.status == SessionStatus.RECONNECTING)) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            }
        }

        // Terminal Body or Empty State
        if (activeTab == null || activeEmulator == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    EmptyOrFilteredState(
                        icon = Icons.Filled.Terminal,
                        title = "No Active Terminal Sessions",
                        subtitle = "Connect to a saved SSH host from Hosts, run Quick Connect, or launch a Local Android Shell.",
                        actionLabel = "Start Local Shell",
                        onAction = { viewModel.launchLocalShell() },
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showQuickConnect = true },
                            shape = CircleShape,
                            modifier = Modifier.testTag("term_empty_quick_btn")
                        ) {
                            Text("Quick Connect")
                        }
                        OutlinedButton(
                            onClick = onNavigateToVaults,
                            shape = CircleShape,
                            modifier = Modifier.testTag("term_empty_vaults_btn")
                        ) {
                            Text("Open Hosts")
                        }
                    }
                    Spacer(Modifier.height(84.dp))
                }
            }
        } else {
            // Inline disconnected / error banner with one-tap reconnect
            AnimatedVisibility(
                visible = activeTab.status == SessionStatus.ERROR || activeTab.status == SessionStatus.DISCONNECTED
            ) {
                Surface(
                    color = if (activeTab.status == SessionStatus.ERROR) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (activeTab.status == SessionStatus.ERROR) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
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
                                text = activeTab.errorMessage ?: "Tap Reconnect to re-establish this session.",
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
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("btn_banner_reconnect")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reconnect")
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                TerminalCanvasView(
                    emulator = activeEmulator,
                    colorScheme = activeScheme,
                    fontSizeSp = activeTab.fontSizeSp ?: prefs.terminalFontSizeSp,
                    cursorStyle = prefs.cursorStyle,
                    cursorBlink = prefs.cursorBlink,
                    doubleTapTabEnabled = prefs.doubleTapTabEnabled,
                    pinchZoomEnabled = prefs.pinchZoomEnabled,
                    gestureTrackpadEnabled = prefs.gestureTrackpadEnabled,
                    ctrlLatched = ctrlLatched,
                    altLatched = altLatched,
                    onConsumeModifiers = {
                        ctrlLatched = false
                        altLatched = false
                    },
                    onSendInput = { input ->
                        val record = input == "\r"
                        viewModel.sessionManager.sendToTerminal(activeTab.id, input, recordHistory = record)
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

            ExtraKeyboardBar(
                ctrlLatched = ctrlLatched,
                altLatched = altLatched,
                hapticEnabled = prefs.hapticFeedback,
                onToggleCtrl = { ctrlLatched = !ctrlLatched },
                onToggleAlt = { altLatched = !altLatched },
                onSendSequence = { seq ->
                    viewModel.sessionManager.sendToTerminal(activeTab.id, seq)
                },
                onOpenSnippets = { showSnippetsSheet = true },
                onOpenHistory = { showHistorySheet = true },
                onOpenThemePicker = { showThemeSheet = true },
                onPasteClipboard = {
                    val clip = clipboard.getText()?.text
                    if (!clip.isNullOrEmpty()) {
                        viewModel.sessionManager.sendToTerminal(activeTab.id, clip)
                    } else {
                        viewModel.postMessage("Clipboard is empty")
                    }
                },
                onToggleKeyboard = {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }
            )
        }
    }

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
                        text = "No snippets saved yet. Create reusable commands under Snippets in the menu.",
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
                                    val payload = if (snip.runImmediately) "${snip.command.trimEnd()}\r" else snip.command
                                    viewModel.sessionManager.sendToTerminal(activeTab.id, payload, recordHistory = true)
                                    showSnippetsSheet = false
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
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (commandHistory.isEmpty()) {
                    Text(
                        text = "No commands recorded yet. Commands you run in any terminal tab appear here for quick replay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(300.dp)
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
                                        .padding(14.dp),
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
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showThemeSheet && activeTab != null) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Terminal Appearance",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Font Size: ${prefs.terminalFontSizeSp.toInt()}sp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = prefs.terminalFontSizeSp,
                    onValueChange = { viewModel.setFontSize(it) },
                    valueRange = 8f..24f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                Text(
                    text = "Cursor Shape",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CursorStyle.entries.forEach { style ->
                        FilterChip(
                            selected = prefs.cursorStyle == style,
                            onClick = { viewModel.setCursorStyle(style) },
                            label = { Text(style.label) }
                        )
                    }
                }

                Text(
                    text = "Color Scheme (${TerminalThemes.allThemes.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(TerminalThemes.allThemes, key = { it.id }) { scheme ->
                        TerminalThemePreviewCard(
                            scheme = scheme,
                            selected = activeScheme.id == scheme.id,
                            onClick = {
                                viewModel.sessionManager.setTabTheme(activeTab.id, scheme.id)
                                viewModel.setDefaultTheme(scheme.id)
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showQuickConnect) {
        QuickConnectDialog(
            keychain = keychain,
            onDismiss = { showQuickConnect = false },
            onConnect = { target, protocol, pass, keyId, save, lbl ->
                viewModel.quickConnect(target, protocol, pass, keyId, save, lbl)
            }
        )
    }

    broadcastSnippet?.let { snip ->
        BroadcastSnippetDialog(
            snippet = snip,
            tabs = tabs,
            onDismiss = { broadcastSnippet = null },
            onExecute = { ids ->
                val payload = if (snip.runImmediately) "${snip.command.trimEnd()}\r" else snip.command
                viewModel.sessionManager.broadcastToTerminals(ids, payload)
                broadcastSnippet = null
            }
        )
    }
}
