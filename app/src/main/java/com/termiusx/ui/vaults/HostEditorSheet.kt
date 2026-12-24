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


internal fun ProxyType.displayLabel(): String = when (this) {
    ProxyType.NONE -> "None"
    ProxyType.HTTP -> "HTTP"
    ProxyType.SOCKS5 -> "SOCKS5"
}

internal fun ConnectionProtocol.shortSegmentLabel(): String = when (this) {
    ConnectionProtocol.SSH -> "SSH"
    ConnectionProtocol.RESILIENT_SSH -> "Resilient"
    ConnectionProtocol.TELNET -> "Telnet"
    ConnectionProtocol.LOCAL -> "Local"
}

internal val hostAccentSwatches = listOf(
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
