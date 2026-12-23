package com.termiusx.ui.vaults

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.ProxyType
import com.termiusx.data.local.SnippetEntity
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ui.theme.HostIconStyle
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import com.termiusx.ui.theme.TerminalThemes

private fun ProxyType.displayLabel(): String = when (this) {
    ProxyType.NONE -> "None"
    ProxyType.HTTP -> "HTTP"
    ProxyType.SOCKS5 -> "SOCKS5"
}

private fun ConnectionProtocol.shortSegmentLabel(): String = when (this) {
    ConnectionProtocol.SSH -> "SSH"
    ConnectionProtocol.RESILIENT_SSH -> "Resilient"
    ConnectionProtocol.TELNET -> "Telnet"
    ConnectionProtocol.LOCAL -> "Local"
}

private val hostAccentSwatches = listOf(
    "" to "Auto",
    "#00E5B8" to "Mint",
    "#3B82F6" to "Cobalt",
    "#8B5CF6" to "Violet",
    "#EC4899" to "Rose",
    "#F97316" to "Amber",
    "#22C55E" to "Emerald",
    "#EF4444" to "Crimson"
)

private data class ParsedHostAddressEntry(
    val address: String,
    val extractedPort: Int? = null,
    val extractedUser: String? = null,
    val extractedProtocol: ConnectionProtocol? = null
)

private fun parseSmartAddressInput(
    raw: String,
    currentProtocol: ConnectionProtocol
): ParsedHostAddressEntry {
    val trimmed = raw.trim()
    if (trimmed.startsWith("ssh://", ignoreCase = true) ||
        trimmed.startsWith("telnet://", ignoreCase = true)
    ) {
        val parsed = SshConfigParser.parseQuickTarget(trimmed, currentProtocol)
        if (parsed.address.isNotBlank()) {
            return ParsedHostAddressEntry(
                address = parsed.address,
                extractedPort = parsed.port,
                extractedUser = parsed.username.takeIf { it.isNotBlank() && it != "root" }
                    ?: if (trimmed.contains("@")) parsed.username else null,
                extractedProtocol = parsed.protocol
            )
        }
    }

    if (trimmed.contains('@') && !trimmed.endsWith('@')) {
        val parsed = SshConfigParser.parseQuickTarget(trimmed, currentProtocol)
        val hasExplicitPort = trimmed.substringAfter('@').contains(':')
        return ParsedHostAddressEntry(
            address = parsed.address,
            extractedPort = if (hasExplicitPort) parsed.port else null,
            extractedUser = parsed.username.takeIf { it.isNotBlank() }
        )
    }

    // [ipv6]:port
    if (trimmed.startsWith("[")) {
        val closeIdx = trimmed.indexOf(']')
        if (closeIdx > 1) {
            val rest = trimmed.substring(closeIdx + 1)
            if (rest.startsWith(":") && rest.length > 1) {
                val p = rest.drop(1).toIntOrNull()?.takeIf { it in 1..65535 }
                if (p != null) {
                    return ParsedHostAddressEntry(
                        address = trimmed.substring(1, closeIdx),
                        extractedPort = p
                    )
                }
            }
        }
    }

    // host.tld:port or ipv4:port or localhost:port (avoid interfering with unbracketed IPv6 typing)
    if (trimmed.count { it == ':' } == 1) {
        val hostPart = trimmed.substringBefore(':')
        val portPart = trimmed.substringAfter(':')
        val portVal = portPart.toIntOrNull()?.takeIf { it in 1..65535 }
        val looksLikeDomainOrIpv4 = hostPart.contains('.') || hostPart.equals("localhost", ignoreCase = true)
        if (looksLikeDomainOrIpv4 && portVal != null) {
            return ParsedHostAddressEntry(address = hostPart, extractedPort = portVal)
        }
    }

    return ParsedHostAddressEntry(address = raw)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostEditorSheet(
    initialHost: HostEntity?,
    groups: List<HostGroupEntity>,
    hosts: List<HostEntity>,
    keychain: List<KeychainEntity>,
    snippets: List<SnippetEntity>,
    onDismiss: () -> Unit,
    onSave: (HostEntity, rawPassword: String?, rawProxyPassword: String?) -> Unit,
    onDelete: ((HostEntity) -> Unit)? = null
) {
    val extras = TermiVaultThemeExtras

    var label by remember { mutableStateOf(initialHost?.label ?: "") }
    var address by remember { mutableStateOf(initialHost?.address ?: "") }
    var portText by remember { mutableStateOf(initialHost?.port?.toString() ?: "") }
    var protocol by remember {
        mutableStateOf(
            runCatching { ConnectionProtocol.valueOf(initialHost?.protocol ?: "SSH") }
                .getOrDefault(ConnectionProtocol.SSH)
        )
    }
    var username by remember { mutableStateOf(initialHost?.username ?: "") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var clearPassword by remember { mutableStateOf(false) }
    var selectedKeychainId by remember { mutableStateOf(initialHost?.keychainId) }
    var selectedGroupId by remember { mutableStateOf(initialHost?.groupId) }
    var selectedJumpHostId by remember { mutableStateOf(initialHost?.jumpHostId) }
    var proxyType by remember {
        mutableStateOf(
            runCatching { ProxyType.valueOf(initialHost?.proxyType ?: "NONE") }
                .getOrDefault(ProxyType.NONE)
        )
    }
    var proxyHost by remember { mutableStateOf(initialHost?.proxyHost ?: "") }
    var proxyPortText by remember { mutableStateOf((initialHost?.proxyPort ?: 1080).toString()) }
    var proxyUsername by remember { mutableStateOf(initialHost?.proxyUsername ?: "") }
    var proxyPassword by remember { mutableStateOf("") }
    var showProxyPassword by remember { mutableStateOf(false) }
    var envVars by remember { mutableStateOf(initialHost?.envVars ?: "") }
    var startupSnippetId by remember { mutableStateOf(initialHost?.startupSnippetId) }
    var themeId by remember { mutableStateOf(initialHost?.themeId ?: "") }
    var useCustomFontSize by remember { mutableStateOf(initialHost?.fontSizeSp != null) }
    var customFontSizeSp by remember { mutableStateOf(initialHost?.fontSizeSp ?: 13f) }
    var customColorHex by remember { mutableStateOf(initialHost?.customColorHex ?: "") }
    var keepAliveText by remember { mutableStateOf((initialHost?.keepAliveSeconds ?: 30).toString()) }
    var connectTimeoutText by remember { mutableStateOf((initialHost?.connectTimeoutSec ?: 15).toString()) }
    var agentForwarding by remember { mutableStateOf(initialHost?.agentForwarding ?: false) }
    var compressionEnabled by remember { mutableStateOf(initialHost?.compressionEnabled ?: false) }
    var legacyAlgorithms by remember { mutableStateOf(initialHost?.legacyAlgorithms ?: false) }
    var tags by remember { mutableStateOf(initialHost?.tags ?: "") }
    var notes by remember { mutableStateOf(initialHost?.notes ?: "") }
    var osIcon by remember { mutableStateOf(initialHost?.osIcon ?: "linux") }
    var showBadgePicker by remember { mutableStateOf(false) }

    var showEnvVarsEditor by remember { mutableStateOf(initialHost?.envVars?.isNotBlank() == true) }
    var showMoreOptions by remember {
        mutableStateOf(
            initialHost != null && (
                initialHost.compressionEnabled ||
                    initialHost.legacyAlgorithms ||
                    initialHost.fontSizeSp != null ||
                    initialHost.notes.isNotBlank()
                )
        )
    }

    var showGroupPicker by remember { mutableStateOf(false) }
    var showKeychainPicker by remember { mutableStateOf(false) }
    var showSnippetPicker by remember { mutableStateOf(false) }
    var showJumpHostPicker by remember { mutableStateOf(false) }
    var showProxyPicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val parsedPort = portText.toIntOrNull()
    val portInvalid = protocol != ConnectionProtocol.LOCAL &&
        portText.isNotEmpty() &&
        (parsedPort == null || parsedPort !in 1..65535)
    val parsedProxyPort = proxyPortText.toIntOrNull()
    val proxyPortInvalid = proxyType != ProxyType.NONE &&
        proxyPortText.isNotEmpty() &&
        (parsedProxyPort == null || parsedProxyPort !in 1..65535)
    val canSave = (protocol == ConnectionProtocol.LOCAL || address.isNotBlank()) &&
        !portInvalid &&
        !proxyPortInvalid

    val selectedBadge = remember(osIcon) { HostIconStyle.fromId(osIcon) }
    val customAccentColor = remember(customColorHex) {
        if (customColorHex.isNotBlank()) {
            runCatching { Color(android.graphics.Color.parseColor(customColorHex)) }.getOrNull()
        } else {
            null
        }
    }
    val badgeTint = customAccentColor ?: selectedBadge.tintFor(extras.isDark)
    val badgeContainer = customAccentColor?.copy(alpha = if (extras.isDark) 0.18f else 0.14f)
        ?: selectedBadge.containerFor(extras.isDark)

    fun saveHostAction() {
        var finalAddr = address.trim()
        var finalPort = parsedPort
        val finalUser = username.trim()

        if (protocol != ConnectionProtocol.LOCAL &&
            finalAddr.count { it == ':' } == 1 &&
            finalPort == null
        ) {
            val maybeHost = finalAddr.substringBefore(':').trim()
            val maybePort = finalAddr.substringAfter(':').trim().toIntOrNull()
            if (maybeHost.isNotEmpty() && maybePort != null && maybePort in 1..65535) {
                finalAddr = maybeHost
                finalPort = maybePort
            }
        }
        if (protocol == ConnectionProtocol.LOCAL && finalAddr.isBlank()) {
            finalAddr = "localhost"
        }

        val entity = (initialHost ?: HostEntity(label = "", address = "")).copy(
            label = label.trim().ifBlank { finalAddr },
            address = finalAddr,
            port = if (protocol == ConnectionProtocol.LOCAL) null else finalPort,
            protocol = protocol.name,
            username = finalUser,
            keychainId = selectedKeychainId,
            groupId = selectedGroupId,
            jumpHostId = selectedJumpHostId,
            proxyType = proxyType.name,
            proxyHost = proxyHost.trim(),
            proxyPort = parsedProxyPort ?: 1080,
            proxyUsername = proxyUsername.trim(),
            envVars = envVars.trim(),
            startupSnippetId = startupSnippetId,
            themeId = themeId,
            fontSizeSp = if (useCustomFontSize) customFontSizeSp else null,
            customColorHex = customColorHex,
            keepAliveSeconds = keepAliveText.toIntOrNull() ?: 30,
            connectTimeoutSec = (connectTimeoutText.toIntOrNull() ?: 15).coerceIn(5, 120),
            agentForwarding = agentForwarding,
            compressionEnabled = compressionEnabled,
            legacyAlgorithms = legacyAlgorithms,
            tags = tags.trim(),
            notes = notes.trim(),
            osIcon = osIcon
        )
        val passArg = when {
            clearPassword -> ""
            password.isNotEmpty() -> password
            else -> null
        }
        val proxyPassArg = proxyPassword.takeIf { it.isNotEmpty() }
        onSave(entity, passArg, proxyPassArg)
        onDismiss()
    }

    val isSshProtocol = protocol == ConnectionProtocol.SSH || protocol == ConnectionProtocol.RESILIENT_SSH
    val inheritedPort = selectedGroup?.defaultPort ?: protocol.defaultPort
    val selectedKeyLabel = remember(selectedKeychainId, selectedGroup, keychain) {
        keychain.firstOrNull { it.id == selectedKeychainId }?.let { "${it.label} (${it.algorithm})" }
            ?: selectedGroup?.defaultKeychainId?.let { gKid ->
                keychain.firstOrNull { it.id == gKid }?.let { "Inherited: ${it.label}" }
            }
            ?: ""
    }
    val selectedSnippetLabel = remember(startupSnippetId, snippets) {
        snippets.firstOrNull { it.id == startupSnippetId }?.title ?: ""
    }
    val selectedJumpHostLabel = remember(selectedJumpHostId, hosts) {
        hosts.firstOrNull { it.id == selectedJumpHostId }?.let { "${it.label} (${it.address})" } ?: ""
    }
    val selectedThemeLabel = remember(themeId) {
        TerminalThemes.allThemes.firstOrNull { it.id == themeId }?.name ?: "Global Default"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    title = {
                        Text(
                            text = if (initialHost == null) "New host" else "Edit host",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        if (initialHost != null && onDelete != null) {
                            IconButton(onClick = { onDelete(initialHost); onDismiss() }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete host",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(
                            onClick = ::saveHostAction,
                            enabled = canSave,
                            modifier = Modifier.testTag("save_host_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Save host",
                                tint = if (canSave) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Alias, Hostname or IP, Group, Tags
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Alias + compact OS Icon picker badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TermiusUnderlineField(
                                    value = label,
                                    onValueChange = { label = it },
                                    placeholder = "Alias",
                                    imeAction = ImeAction.Next,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("host_label_input")
                                )
                                Surface(
                                    onClick = { showBadgePicker = true },
                                    color = badgeContainer,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = selectedBadge.icon,
                                            contentDescription = "Change icon (${selectedBadge.label})",
                                            tint = badgeTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            if (protocol != ConnectionProtocol.LOCAL) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    TermiusUnderlineField(
                                        value = address,
                                        onValueChange = { incoming ->
                                            val parsed = parseSmartAddressInput(incoming, protocol)
                                            address = parsed.address
                                            parsed.extractedPort?.let { portText = it.toString() }
                                            parsed.extractedUser?.let {
                                                if (username.isBlank() || incoming.contains("@")) {
                                                    username = it
                                                }
                                            }
                                            parsed.extractedProtocol?.let { protocol = it }
                                        },
                                        placeholder = "Hostname or IP Address",
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Next,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("host_address_input")
                                    )
                                    TermiusCircleBadge(icon = Icons.Filled.WifiTethering)
                                }
                            }

                            // Group selector row
                            TermiusUnderlinePickerRow(
                                label = "Group",
                                value = selectedGroup?.name ?: "",
                                badgeIcon = Icons.Filled.GridView,
                                onClick = { showGroupPicker = true }
                            )

                            // Tags field
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TermiusUnderlineField(
                                    value = tags,
                                    onValueChange = { tags = it },
                                    placeholder = "Tags",
                                    imeAction = ImeAction.Next,
                                    modifier = Modifier.weight(1f)
                                )
                                TermiusCircleBadge(icon = Icons.Filled.Sell)
                            }
                        }
                    }

                    // Card 2: SSH + Port (clean Termius layout)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TermiusCheckboxRow(
                                label = "SSH",
                                checked = isSshProtocol,
                                onCheckedChange = { checked ->
                                    if (checked && !isSshProtocol) {
                                        protocol = ConnectionProtocol.SSH
                                    }
                                }
                            )
                            if (protocol != ConnectionProtocol.LOCAL) {
                                Spacer(Modifier.height(4.dp))
                                TermiusUnderlineField(
                                    value = portText,
                                    onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                                    placeholder = inheritedPort.toString(),
                                    topLabel = "Port",
                                    isError = portInvalid,
                                    errorText = if (portInvalid) "1–65535" else null,
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Next,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .testTag("host_port_input")
                                )
                            }
                        }
                    }

                    // Card 3: Credentials (SSH / Resilient SSH)
                    if (isSshProtocol) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Credentials",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                // Username
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val defaultUserHint = selectedGroup?.defaultUsername?.takeIf { it.isNotBlank() } ?: "root"
                                    TermiusUnderlineField(
                                        value = username,
                                        onValueChange = { username = it },
                                        placeholder = "Username",
                                        topLabel = if (username.isNotEmpty()) "Username (default: $defaultUserHint)" else null,
                                        imeAction = ImeAction.Next,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("host_username_input")
                                    )
                                    TermiusCircleBadge(icon = Icons.Filled.Person)
                                }

                                // Password
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TermiusUnderlineField(
                                            value = password,
                                            onValueChange = { password = it; clearPassword = false },
                                            placeholder = when {
                                                clearPassword -> "Password will be cleared"
                                                initialHost?.encryptedPassword?.isNotEmpty() == true -> "Password (saved)"
                                                else -> "Password"
                                            },
                                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingAction = {
                                                IconButton(
                                                    onClick = { showPassword = !showPassword }
                                                ) {
                                                    Icon(
                                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                        contentDescription = if (showPassword) "Hide password" else "Show password",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                            },
                                            imeAction = ImeAction.Next,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("host_password_input")
                                        )
                                        TermiusCircleBadge(icon = Icons.Filled.Lock)
                                    }
                                    if (initialHost?.encryptedPassword?.isNotEmpty() == true && !clearPassword && password.isEmpty()) {
                                        TextButton(
                                            onClick = { clearPassword = true },
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text("Clear saved password", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                // SSH Key / Identity
                                TermiusUnderlinePickerRow(
                                    label = "SSH Key, Identity",
                                    value = selectedKeyLabel,
                                    badgeIcon = Icons.Filled.VpnKey,
                                    onClick = { showKeychainPicker = true }
                                )
                            }
                        }
                    }

                    // Card 4: Snippet, Agent Forwarding, Host Chaining, Proxy, Env Vars, Color Scheme, More Options
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Startup Snippet
                            TermiusUnderlinePickerRow(
                                label = "Snippet",
                                value = selectedSnippetLabel,
                                leadingIcon = Icons.Filled.ArrowCircleUp,
                                badgeIcon = Icons.Filled.Code,
                                badgeContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                badgeContentColor = MaterialTheme.colorScheme.onSurface,
                                onClick = { showSnippetPicker = true }
                            )

                            if (isSshProtocol) {
                                TermiusCheckboxRow(
                                    label = "Agent Forwarding",
                                    checked = agentForwarding,
                                    onCheckedChange = { agentForwarding = it }
                                )

                                // Host Chaining (Jump Host)
                                TermiusUnderlinePickerRow(
                                    label = "Host Chaining",
                                    value = selectedJumpHostLabel,
                                    badgeIcon = Icons.Filled.AltRoute,
                                    onClick = { showJumpHostPicker = true }
                                )

                                // Proxy selector + inline fields when enabled
                                TermiusUnderlinePickerRow(
                                    label = "Proxy",
                                    value = if (proxyType == ProxyType.NONE) "" else proxyType.displayLabel(),
                                    badgeIcon = Icons.Filled.SwapHoriz,
                                    onClick = { showProxyPicker = true }
                                )

                                AnimatedVisibility(visible = proxyType != ProxyType.NONE) {
                                    Column(
                                        modifier = Modifier.padding(top = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TermiusUnderlineField(
                                                value = proxyHost,
                                                onValueChange = { proxyHost = it },
                                                placeholder = "Proxy Host",
                                                modifier = Modifier.weight(2f)
                                            )
                                            TermiusUnderlineField(
                                                value = proxyPortText,
                                                onValueChange = { proxyPortText = it.filter(Char::isDigit).take(5) },
                                                placeholder = "1080",
                                                topLabel = "Port",
                                                isError = proxyPortInvalid,
                                                keyboardType = KeyboardType.Number,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TermiusUnderlineField(
                                                value = proxyUsername,
                                                onValueChange = { proxyUsername = it },
                                                placeholder = "Proxy User",
                                                modifier = Modifier.weight(1f)
                                            )
                                            TermiusUnderlineField(
                                                value = proxyPassword,
                                                onValueChange = { proxyPassword = it },
                                                placeholder = "Proxy Pass",
                                                visualTransformation = if (showProxyPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                                trailingAction = {
                                                    IconButton(
                                                        onClick = { showProxyPassword = !showProxyPassword }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (showProxyPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                            contentDescription = if (showProxyPassword) "Hide proxy password" else "Show proxy password",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            // + Add Env Variable
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { showEnvVarsEditor = !showEnvVarsEditor },
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (showEnvVarsEditor) "Environment Variables" else "+ Add Env Variable",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    thickness = 0.8.dp
                                )
                                AnimatedVisibility(visible = showEnvVarsEditor) {
                                    OutlinedTextField(
                                        value = envVars,
                                        onValueChange = { envVars = it },
                                        placeholder = { Text("KEY=VALUE (one per line)") },
                                        textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                    )
                                }
                            }

                            // Color Scheme inline value row
                            Surface(
                                onClick = { showThemePicker = true },
                                color = Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Color Scheme",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = selectedThemeLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Expandable More Options (Compression, Legacy Algos, Keep-Alive, Font Size, Notes)
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                thickness = 0.8.dp
                            )
                            Surface(
                                onClick = { showMoreOptions = !showMoreOptions },
                                color = Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "More Options",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (showMoreOptions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (showMoreOptions) "Collapse options" else "Expand options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedVisibility(visible = showMoreOptions) {
                                Column(
                                    modifier = Modifier.padding(top = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    EditorSwitchRow(
                                        title = "Per-Host Font Size",
                                        subtitle = if (useCustomFontSize) "${customFontSizeSp.toInt()} sp override" else "Use global terminal font size",
                                        checked = useCustomFontSize,
                                        onCheckedChange = { useCustomFontSize = it }
                                    )
                                    AnimatedVisibility(visible = useCustomFontSize) {
                                        Column {
                                            Text(
                                                text = "Terminal Font Size: ${customFontSizeSp.toInt()} sp",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Slider(
                                                value = customFontSizeSp,
                                                onValueChange = { customFontSizeSp = it },
                                                valueRange = 8f..26f
                                            )
                                        }
                                    }
                                    if (isSshProtocol) {
                                        EditorSwitchRow(
                                            title = "Auto-Reconnect on Drop",
                                            subtitle = "Automatically restore dropped SSH sessions",
                                            checked = protocol == ConnectionProtocol.RESILIENT_SSH,
                                            onCheckedChange = { enabled ->
                                                protocol = if (enabled) ConnectionProtocol.RESILIENT_SSH else ConnectionProtocol.SSH
                                            }
                                        )
                                    }
                                    EditorSwitchRow(
                                        title = "SSH Compression",
                                        subtitle = "Compress data on slower links",
                                        checked = compressionEnabled,
                                        onCheckedChange = { compressionEnabled = it }
                                    )
                                    EditorSwitchRow(
                                        title = "Legacy Algorithms",
                                        subtitle = "Enable ssh-rsa / SHA-1 for older devices",
                                        checked = legacyAlgorithms,
                                        onCheckedChange = { legacyAlgorithms = it }
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TermiusUnderlineField(
                                            value = keepAliveText,
                                            onValueChange = { keepAliveText = it.filter(Char::isDigit).take(4) },
                                            placeholder = "30",
                                            topLabel = "Keep-Alive (s)",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TermiusUnderlineField(
                                            value = connectTimeoutText,
                                            onValueChange = { connectTimeoutText = it.filter(Char::isDigit).take(3) },
                                            placeholder = "15",
                                            topLabel = "Timeout (s)",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    TermiusUnderlineField(
                                        value = notes,
                                        onValueChange = { notes = it },
                                        placeholder = "Notes",
                                        singleLine = false,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    // Card 5: Telnet & Local Shell (matches Termius bottom card)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TermiusCheckboxRow(
                                label = "Telnet",
                                checked = protocol == ConnectionProtocol.TELNET,
                                onCheckedChange = { checked ->
                                    protocol = if (checked) ConnectionProtocol.TELNET else ConnectionProtocol.SSH
                                }
                            )
                            TermiusCheckboxRow(
                                label = "Local Shell",
                                accentHint = "On-device",
                                checked = protocol == ConnectionProtocol.LOCAL,
                                onCheckedChange = { checked ->
                                    protocol = if (checked) ConnectionProtocol.LOCAL else ConnectionProtocol.SSH
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showBadgePicker) {
        HostBadgeAndColorSheet(
            selectedIconId = osIcon,
            selectedColorHex = customColorHex,
            onSelectIcon = { osIcon = it },
            onSelectColor = { customColorHex = it },
            onDismiss = { showBadgePicker = false }
        )
    }

    if (showGroupPicker) {
        HostOptionPickerDialog(
            title = "Select Group",
            options = listOf<Pair<Long?, String>>(null to "No Group") + groups.map { it.id to it.name },
            selected = selectedGroupId,
            onSelect = { selectedGroupId = it; showGroupPicker = false },
            onDismiss = { showGroupPicker = false }
        )
    }

    if (showKeychainPicker) {
        HostOptionPickerDialog(
            title = "SSH Key / Identity",
            options = listOf<Pair<Long?, String>>(null to "None (use password)") + keychain.map { it.id to "${it.label} (${it.algorithm})" },
            selected = selectedKeychainId,
            onSelect = { selectedKeychainId = it; showKeychainPicker = false },
            onDismiss = { showKeychainPicker = false }
        )
    }

    if (showSnippetPicker) {
        HostOptionPickerDialog(
            title = "Startup Snippet",
            options = listOf<Pair<Long?, String>>(null to "None") + snippets.map { it.id to it.title },
            selected = startupSnippetId,
            onSelect = { startupSnippetId = it; showSnippetPicker = false },
            onDismiss = { showSnippetPicker = false }
        )
    }

    if (showJumpHostPicker) {
        val jumpCandidates = hosts.filter { it.id != initialHost?.id }
        HostOptionPickerDialog(
            title = "Host Chaining (Jump Host)",
            options = listOf<Pair<Long?, String>>(null to "Direct Connection") + jumpCandidates.map { it.id to "${it.label} (${it.address})" },
            selected = selectedJumpHostId,
            onSelect = { selectedJumpHostId = it; showJumpHostPicker = false },
            onDismiss = { showJumpHostPicker = false }
        )
    }

    if (showProxyPicker) {
        HostOptionPickerDialog(
            title = "Proxy Type",
            options = ProxyType.entries.map { it to it.displayLabel() },
            selected = proxyType,
            onSelect = { proxyType = it; showProxyPicker = false },
            onDismiss = { showProxyPicker = false }
        )
    }

    if (showThemePicker) {
        HostOptionPickerDialog(
            title = "Color Scheme",
            options = listOf("" to "Global Default") + TerminalThemes.allThemes.map { it.id to it.name },
            selected = themeId,
            onSelect = { themeId = it; showThemePicker = false },
            onDismiss = { showThemePicker = false }
        )
    }
}

@Composable
private fun TermiusCircleBadge(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun TermiusUnderlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    topLabel: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingAction: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val showFloatingLabel = topLabel != null || value.isNotEmpty()
    val underlineColor = when {
        isError -> MaterialTheme.colorScheme.error
        focused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }

    Column(modifier = modifier) {
        if (showFloatingLabel) {
            Text(
                text = topLabel ?: placeholder,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isError -> MaterialTheme.colorScheme.error
                    focused -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = imeAction
                    ),
                    visualTransformation = visualTransformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            if (trailingAction != null) {
                trailingAction()
            }
        }
        HorizontalDivider(
            color = underlineColor,
            thickness = if (focused || isError) 1.5.dp else 0.9.dp
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun TermiusUnderlinePickerRow(
    label: String,
    value: String,
    badgeIcon: ImageVector,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primary,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (value.isNotEmpty()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = value.ifEmpty { label },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (value.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    thickness = 0.9.dp
                )
            }
            TermiusCircleBadge(
                icon = badgeIcon,
                containerColor = badgeContainerColor,
                contentColor = badgeContentColor
            )
        }
    }
}

@Composable
private fun TermiusCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentHint: String? = null
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!accentHint.isNullOrBlank()) {
                    Text(
                        text = accentHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
private fun <T> HostOptionPickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    Surface(
                        onClick = { onSelect(value) },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { onSelect(value) })
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun EditorSectionTitle(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun EditorSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = if (checked) {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            } else null
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostBadgeAndColorSheet(
    selectedIconId: String,
    selectedColorHex: String,
    onSelectIcon: (String) -> Unit,
    onSelectColor: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = TermiVaultThemeExtras

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Badge & accent",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }

            Text(
                text = "Server Badge",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HostIconStyle.entries.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { badge ->
                            val selected = selectedIconId == badge.id
                            val tint = badge.tintFor(extras.isDark)
                            Surface(
                                onClick = { onSelectIcon(badge.id) },
                                color = if (selected) badge.containerFor(extras.isDark)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp),
                                border = if (selected) BorderStroke(1.5.dp, tint) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = badge.icon,
                                        contentDescription = "${badge.label} badge${if (selected) ", selected" else ""}",
                                        tint = tint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = badge.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) tint else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Text(
                text = "Accent Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                hostAccentSwatches.forEach { (hex, name) ->
                    val selected = selectedColorHex.equals(hex, ignoreCase = true)
                    val swatchColor = if (hex.isEmpty()) MaterialTheme.colorScheme.surfaceContainerHighest
                    else Color(android.graphics.Color.parseColor(hex))
                    Surface(
                        onClick = { onSelectColor(hex) },
                        color = swatchColor,
                        shape = CircleShape,
                        border = if (selected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (hex.isEmpty()) {
                                Text(
                                    text = "Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "$name selected",
                                    tint = Color(0xFF0A0F14),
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

@Composable
private fun CollapsibleFormSection(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditorDialog(
    initialGroup: HostGroupEntity?,
    keychain: List<KeychainEntity>,
    hosts: List<HostEntity>,
    snippets: List<SnippetEntity>,
    onDismiss: () -> Unit,
    onSave: (HostGroupEntity) -> Unit,
    onDelete: ((HostGroupEntity) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialGroup?.name ?: "") }
    var defaultUsername by remember { mutableStateOf(initialGroup?.defaultUsername ?: "") }
    var defaultPortText by remember { mutableStateOf(initialGroup?.defaultPort?.toString() ?: "") }
    var defaultKeychainId by remember { mutableStateOf(initialGroup?.defaultKeychainId) }
    var defaultJumpHostId by remember { mutableStateOf(initialGroup?.defaultJumpHostId) }
    var defaultSnippetId by remember { mutableStateOf(initialGroup?.defaultStartupSnippetId) }
    var defaultEnvVars by remember { mutableStateOf(initialGroup?.defaultEnvVars ?: "") }
    var defaultThemeId by remember { mutableStateOf(initialGroup?.defaultThemeId ?: "") }

    val parsedPort = defaultPortText.toIntOrNull()
    val portInvalid = defaultPortText.isNotEmpty() && (parsedPort == null || parsedPort !in 1..65535)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (initialGroup == null) "New Group" else "Edit Group",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row {
                    if (initialGroup != null && onDelete != null) {
                        IconButton(onClick = { onDelete(initialGroup); onDismiss() }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete group",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close group editor",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                "Hosts in this group inherit any fields left blank.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Group Name *") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = defaultUsername,
                    onValueChange = { defaultUsername = it },
                    label = { Text("Default User") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = defaultPortText,
                    onValueChange = { defaultPortText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    isError = portInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            NullableDropdownPicker(
                label = "Default Keychain Identity",
                selectedLabel = keychain.firstOrNull { it.id == defaultKeychainId }?.label ?: "None",
                items = keychain.map { it.id to it.label },
                noneLabel = "None",
                onSelect = { defaultKeychainId = it }
            )
            NullableDropdownPicker(
                label = "Default Jump Host",
                selectedLabel = hosts.firstOrNull { it.id == defaultJumpHostId }?.label ?: "Direct",
                items = hosts.map { it.id to it.label },
                noneLabel = "Direct",
                onSelect = { defaultJumpHostId = it }
            )
            NullableDropdownPicker(
                label = "Default Startup Snippet",
                selectedLabel = snippets.firstOrNull { it.id == defaultSnippetId }?.title ?: "None",
                items = snippets.map { it.id to it.title },
                noneLabel = "None",
                onSelect = { defaultSnippetId = it }
            )
            OutlinedTextField(
                value = defaultEnvVars,
                onValueChange = { defaultEnvVars = it },
                label = { Text("Inherited Env Vars (KEY=VAL)") },
                textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            StringDropdownPicker(
                label = "Default Terminal Theme",
                selectedLabel = TerminalThemes.allThemes.firstOrNull { it.id == defaultThemeId }?.name ?: "Global Default",
                items = listOf("" to "Global Default") + TerminalThemes.allThemes.map { it.id to it.name },
                onSelect = { defaultThemeId = it }
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        (initialGroup ?: HostGroupEntity(name = "")).copy(
                            name = name.trim(),
                            defaultUsername = defaultUsername.trim(),
                            defaultPort = parsedPort,
                            defaultKeychainId = defaultKeychainId,
                            defaultJumpHostId = defaultJumpHostId,
                            defaultStartupSnippetId = defaultSnippetId,
                            defaultEnvVars = defaultEnvVars.trim(),
                            defaultThemeId = defaultThemeId
                        )
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank() && !portInvalid,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Save Group", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickConnectDialog(
    keychain: List<KeychainEntity>,
    initialTarget: String = "",
    onDismiss: () -> Unit,
    onConnect: (target: String, protocol: ConnectionProtocol, password: String, keychainId: Long?, saveToVault: Boolean, label: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var target by remember(initialTarget) { mutableStateOf(initialTarget) }
    var label by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(ConnectionProtocol.SSH) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var keychainId by remember { mutableStateOf<Long?>(null) }
    var saveToVault by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Quick Connect",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close quick connect",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = target,
                onValueChange = { target = it },
                label = { Text("user@host:port or ssh user@host -p 2222") },
                placeholder = { Text("ubuntu@192.168.1.50:22") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("quick_connect_target")
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConnectionProtocol.entries.forEach { p ->
                    FilterChip(
                        selected = protocol == p,
                        onClick = { protocol = p },
                        shape = CircleShape,
                        border = null,
                        label = { Text(if (p == ConnectionProtocol.RESILIENT_SSH) "Resilient" else p.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
            if (protocol != ConnectionProtocol.TELNET) {
                NullableDropdownPicker(
                    label = "SSH Key (Optional)",
                    selectedLabel = keychain.firstOrNull { it.id == keychainId }?.label ?: "Password / None",
                    items = keychain.map { it.id to it.label },
                    noneLabel = "Password / None",
                    onSelect = { keychainId = it }
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (optional)") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { saveToVault = !saveToVault }
                    .padding(vertical = 2.dp)
            ) {
                Checkbox(checked = saveToVault, onCheckedChange = { saveToVault = it })
                Text(
                    "Save host",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            AnimatedVisibility(visible = saveToVault) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Host Label (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onConnect(target.trim(), protocol, password, keychainId, saveToVault, label.trim())
                    onDismiss()
                },
                enabled = target.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("quick_connect_submit")
            ) {
                Text("Connect", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NullableDropdownPicker(
    label: String,
    selectedLabel: String,
    items: List<Pair<Long, String>>,
    noneLabel: String,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DropdownMenuItem(
                text = { Text(noneLabel, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                onClick = { onSelect(null); expanded = false }
            )
            items.forEach { (id, itemLabel) ->
                DropdownMenuItem(
                    text = { Text(itemLabel) },
                    onClick = { onSelect(id); expanded = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StringDropdownPicker(
    label: String,
    selectedLabel: String,
    items: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            items.forEach { (id, itemLabel) ->
                DropdownMenuItem(
                    text = { Text(itemLabel) },
                    onClick = { onSelect(id); expanded = false }
                )
            }
        }
    }
}
