package com.termiusx.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.KnownHostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.RecentConnectionEntity
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.data.preferences.HardwareKeyAction
import com.termiusx.data.preferences.HostSortMode
import com.termiusx.data.preferences.ShakeAction
import com.termiusx.data.preferences.UserPreferences
import com.termiusx.data.preferences.UserPreferencesRepository
import com.termiusx.data.repository.VaultRepository
import com.termiusx.di.AppContainer
import com.termiusx.monitor.WolHostConfig
import com.termiusx.security.VaultCrypto
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ssh.SshKeyAlgorithm
import com.termiusx.ssh.SshKeyGenerator
import com.termiusx.terminal.TerminalSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class VaultCategory(val label: String, val topBarTitle: String = label) {
    HOSTS("Hosts", "Hosts"),
    KEYCHAIN("Keychain", "Keychain"),
    PORT_FORWARDING("Port forwarding", "Forwarding"),
    SNIPPETS("Snippets", "Snippets"),
    KNOWN_HOSTS("Known hosts", "Known hosts"),
    LOGS("Logs", "Logs")
}

enum class MainDestination(val route: String, val label: String) {
    HOSTS("hosts", "Hosts"),
    CONNECTIONS("connections", "Connections"),
    SETTINGS("settings", "Settings")
}

sealed class PinVerifyResult {
    data object Unlocked : PinVerifyResult()
    data class Incorrect(val remainingAttempts: Int) : PinVerifyResult()
    data class LockedOut(val retryAfterSeconds: Int) : PinVerifyResult()
}

class TermiVaultViewModel(
    application: Application,
    val container: AppContainer
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, AppContainer(application))

    val repository: VaultRepository = container.vaultRepository
    val prefsRepository: UserPreferencesRepository = container.preferencesRepository
    val sessionManager: TerminalSessionManager = container.sessionManager

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val groups: StateFlow<List<HostGroupEntity>> = repository.groups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hosts: StateFlow<List<HostEntity>> = repository.hosts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val keychain: StateFlow<List<KeychainEntity>> = repository.keychain
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snippets: StateFlow<List<SnippetEntity>> = repository.snippets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val portForwards: StateFlow<List<PortForwardEntity>> = repository.portForwards
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val knownHosts: StateFlow<List<KnownHostEntity>> = repository.knownHosts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessionLogs: StateFlow<List<SessionLogEntity>> = repository.sessionLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentConnections: StateFlow<List<RecentConnectionEntity>> = repository.recentConnections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedCategory = MutableStateFlow(VaultCategory.HOSTS)
    val selectedCategory: StateFlow<VaultCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedTagFilter: StateFlow<String?> = _selectedTagFilter.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _pendingQuickConnectSpec = MutableStateFlow<String?>(null)
    val pendingQuickConnectSpec: StateFlow<String?> = _pendingQuickConnectSpec.asStateFlow()

    private val _pendingShareUri = MutableStateFlow<Uri?>(null)
    val pendingShareUri: StateFlow<Uri?> = _pendingShareUri.asStateFlow()

    private var lastBackgroundTimestamp: Long = 0L
    private var initialLockEvaluated = false
    private var failedPinAttempts = 0
    private var pinLockoutUntilMs = 0L

    init {
        sessionManager.defaultThemeIdProvider = { preferences.value.defaultThemeId }
        sessionManager.onClipboardCopyCallback = { copiedText ->
            runCatching {
                val cm = getApplication<Application>().getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("Terminal", copiedText))
            }
        }
        viewModelScope.launch {
            prefsRepository.preferences.collect { prefs ->
                _preferencesLoaded.value = true
                sessionManager.defaultCompressionEnabled = prefs.defaultCompression
                sessionManager.defaultTerminalType = prefs.terminalType
                sessionManager.defaultKeepAliveIntervalSec = prefs.keepAliveIntervalSec
                sessionManager.defaultKeepAliveMaxCount = prefs.keepAliveMaxCount
                sessionManager.autoReconnectOnNetworkChange = prefs.autoReconnectOnNetworkChange
                sessionManager.defaultScrollbackLines = prefs.scrollbackLines
            }
        }
    }

    override fun onCleared() {
        sessionManager.shutdown()
        super.onCleared()
    }

    fun evaluateInitialLock(biometricEnabled: Boolean, hasPin: Boolean, deviceSupportsAuth: Boolean) {
        if (!_preferencesLoaded.value) return
        if (!initialLockEvaluated) {
            initialLockEvaluated = true
            _isLocked.value = (biometricEnabled && deviceSupportsAuth) || hasPin
        }
    }

    fun onAppBackgrounded() {
        lastBackgroundTimestamp = System.currentTimeMillis()
    }

    fun onAppForegrounded(deviceSupportsAuth: Boolean) {
        if (!_preferencesLoaded.value) return
        val prefs = preferences.value
        val lockConfigured = (prefs.biometricLockEnabled && deviceSupportsAuth) || prefs.appPinHash.isNotBlank()
        if (!lockConfigured) {
            _isLocked.value = false
            return
        }
        val timeoutSec = prefs.autoLockSeconds
        if (timeoutSec >= 0 && lastBackgroundTimestamp > 0L) {
            val elapsedMs = System.currentTimeMillis() - lastBackgroundTimestamp
            if (elapsedMs >= timeoutSec * 1000L) {
                _isLocked.value = true
            }
        }
    }

    fun unlockVault() {
        failedPinAttempts = 0
        pinLockoutUntilMs = 0L
        _isLocked.value = false
        lastBackgroundTimestamp = 0L
    }

    fun lockVaultNow() {
        _isLocked.value = true
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val hash = preferences.value.appPinHash
        if (hash.isBlank()) return false
        val ok = VaultCrypto.verifyPin(pin, hash)
        if (ok) unlockVault()
        return ok
    }

    suspend fun verifyPinAsync(pin: String): PinVerifyResult {
        val now = System.currentTimeMillis()
        if (now < pinLockoutUntilMs) {
            val remainingSec = ((pinLockoutUntilMs - now + 999L) / 1000L).toInt().coerceAtLeast(1)
            return PinVerifyResult.LockedOut(remainingSec)
        }
        val hash = preferences.value.appPinHash
        if (hash.isBlank()) return PinVerifyResult.Incorrect(0)
        val ok = withContext(Dispatchers.Default) {
            VaultCrypto.verifyPin(pin, hash)
        }
        return if (ok) {
            unlockVault()
            PinVerifyResult.Unlocked
        } else {
            failedPinAttempts++
            val maxAttempts = 5
            if (failedPinAttempts >= maxAttempts) {
                failedPinAttempts = 0
                pinLockoutUntilMs = System.currentTimeMillis() + 30_000L
                PinVerifyResult.LockedOut(30)
            } else {
                PinVerifyResult.Incorrect(maxAttempts - failedPinAttempts)
            }
        }
    }

    fun setAppPin(pin: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val hash = VaultCrypto.hashPin(pin)
            prefsRepository.updateAppPinHash(hash)
            _statusMessage.value = "App passcode enabled"
        }
    }

    fun clearAppPin() {
        viewModelScope.launch {
            prefsRepository.updateAppPinHash("")
            _statusMessage.value = "App passcode removed"
        }
    }

    fun selectCategory(category: VaultCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTagFilter(tag: String?) {
        _selectedTagFilter.value = if (_selectedTagFilter.value == tag) null else tag
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setPendingQuickConnect(spec: String?) {
        _pendingQuickConnectSpec.value = spec
    }

    fun setPendingShareUri(uri: Uri?) {
        _pendingShareUri.value = uri
    }

    // --- Connection Launchers ---

    fun connectHost(host: HostEntity, forceNewTab: Boolean = false): String {
        if (!forceNewTab && host.id > 0) {
            val activeExisting = sessionManager.terminalTabs.value.firstOrNull { tab ->
                tab.hostId == host.id && (
                    tab.status == com.termiusx.terminal.SessionStatus.CONNECTED ||
                        tab.status == com.termiusx.terminal.SessionStatus.CONNECTING ||
                        tab.status == com.termiusx.terminal.SessionStatus.RECONNECTING
                    )
            }
            if (activeExisting != null) {
                sessionManager.selectTerminalTab(activeExisting.id)
                return activeExisting.id
            }
        }
        val prefs = preferences.value
        val proto = runCatching { ConnectionProtocol.valueOf(host.protocol) }.getOrDefault(ConnectionProtocol.SSH)
        val user = host.username.ifBlank { "root" }
        val port = host.port ?: proto.defaultPort
        val spec = if (proto == ConnectionProtocol.LOCAL) "local" else "$user@${host.address}:$port"
        viewModelScope.launch {
            repository.recordRecentConnection(
                label = host.label.ifBlank { host.address },
                targetSpec = spec,
                protocol = proto,
                hostId = host.id.takeIf { it > 0 }
            )
        }
        return sessionManager.openHostSession(host, prefs.defaultThemeId, prefs.autoRecordLogs)
    }

    fun openSftpForHost(
        host: HostEntity,
        initialPath: String? = null,
        pendingUploadUri: Uri? = null
    ): String {
        return sessionManager.openSftpSession(
            host = host,
            defaultThemeId = preferences.value.defaultThemeId,
            initialPath = initialPath,
            pendingUploadUri = pendingUploadUri
        )
    }

    fun setSftpShowFoldersFirst(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.updateSftpShowFoldersFirst(enabled) }
    }

    fun setSftpOpenLastPath(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.updateSftpOpenLastPath(enabled) }
    }

    fun quickConnect(
        targetSpec: String,
        protocol: ConnectionProtocol,
        rawPassword: String,
        keychainId: Long?,
        saveToVault: Boolean,
        label: String
    ): String {
        val parsed = SshConfigParser.parseQuickTarget(targetSpec, protocol)
        val entity = HostEntity(
            label = label.ifBlank { parsed.address },
            address = parsed.address,
            port = parsed.port,
            protocol = parsed.protocol.name,
            username = parsed.username,
            keychainId = keychainId,
            keepAliveSeconds = if (saveToVault) preferences.value.keepAliveIntervalSec else 0
        )

        if (saveToVault) {
            viewModelScope.launch {
                val id = repository.saveHost(entity, rawPassword, null)
                val saved = repository.getHostById(id) ?: entity
                connectHost(saved)
            }
            return ""
        } else {
            val tempHost = entity.copy(
                encryptedPassword = if (rawPassword.isNotEmpty()) {
                    VaultCrypto.encrypt(rawPassword)
                } else ""
            )
            return connectHost(tempHost)
        }
    }

    fun reconnectFromRecent(recent: RecentConnectionEntity, onOpenTerminal: () -> Unit) {
        viewModelScope.launch {
            val existing = recent.hostId?.let { repository.getHostById(it) }
            if (existing != null) {
                connectHost(existing)
                onOpenTerminal()
            } else {
                val proto = runCatching { ConnectionProtocol.valueOf(recent.protocol) }.getOrDefault(ConnectionProtocol.SSH)
                if (proto == ConnectionProtocol.LOCAL) {
                    sessionManager.openLocalShell(preferences.value.defaultThemeId, preferences.value.autoRecordLogs)
                    onOpenTerminal()
                } else {
                    _pendingQuickConnectSpec.value = recent.targetSpec
                }
            }
        }
    }

    fun clearRecentConnections() {
        viewModelScope.launch {
            repository.clearRecentConnections()
            _statusMessage.value = "Recent connections cleared"
        }
    }

    // --- Vault CRUD ---

    fun saveGroup(group: HostGroupEntity) {
        viewModelScope.launch {
            repository.saveGroup(group)
            _statusMessage.value = "Group '${group.name}' saved"
        }
    }

    fun toggleGroupExpanded(group: HostGroupEntity) {
        viewModelScope.launch {
            repository.setGroupExpanded(group.id, !group.isExpanded)
        }
    }

    fun deleteGroup(group: HostGroupEntity) {
        viewModelScope.launch {
            repository.deleteGroup(group)
            _statusMessage.value = "Group '${group.name}' deleted"
        }
    }

    fun saveHost(host: HostEntity, rawPassword: String?, rawProxyPassword: String?) {
        viewModelScope.launch {
            repository.saveHost(host, rawPassword, rawProxyPassword)
            sessionManager.refreshHostForTabs(host)
            _statusMessage.value = "Host '${host.label.ifBlank { host.address }}' saved"
        }
    }

    fun deleteHost(host: HostEntity) {
        viewModelScope.launch {
            repository.deleteHost(host)
            _statusMessage.value = "Host removed"
        }
    }

    fun bulkDeleteHosts(ids: List<Long>) {
        viewModelScope.launch {
            repository.deleteHostsByIds(ids)
            _statusMessage.value = "Deleted ${ids.size} host${if (ids.size == 1) "" else "s"}"
        }
    }

    fun bulkMoveHostsToGroup(ids: List<Long>, groupId: Long?) {
        viewModelScope.launch {
            repository.moveHostsToGroup(ids, groupId)
            _statusMessage.value = "Moved ${ids.size} host${if (ids.size == 1) "" else "s"}"
        }
    }

    fun toggleHostFavorite(host: HostEntity) {
        viewModelScope.launch {
            repository.setHostFavorite(host.id, !host.isFavorite)
        }
    }

    fun duplicateHost(host: HostEntity) {
        viewModelScope.launch {
            val copy = host.copy(
                id = 0,
                label = "${host.label} (Copy)",
                lastConnectedAt = null,
                createdAt = System.currentTimeMillis()
            )
            repository.saveHost(copy, null, null)
            _statusMessage.value = "Duplicated '${host.label}'"
        }
    }

    fun generateAndSaveKey(
        label: String,
        username: String,
        algorithm: SshKeyAlgorithm,
        passphrase: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val generated = SshKeyGenerator.generate(
                    algorithm = algorithm,
                    comment = label.ifBlank { "vault" },
                    passphrase = passphrase
                )
                val entryType = if (algorithm == SshKeyAlgorithm.HARDWARE_ECDSA_256) {
                    KeychainEntryType.HARDWARE_KEY.name
                } else {
                    KeychainEntryType.SSH_KEY.name
                }
                repository.saveKeychain(
                    entry = KeychainEntity(
                        label = label.ifBlank { "${algorithm.name} Key" },
                        entryType = entryType,
                        username = username,
                        algorithm = generated.algorithmLabel,
                        publicKey = generated.publicKeyOpenSsh,
                        fingerprintSha256 = generated.fingerprintSha256,
                        keystoreAlias = generated.keystoreAlias
                    ),
                    rawSecret = generated.privateKeyPem,
                    rawPassphrase = passphrase
                )
                _statusMessage.value = "Generated ${generated.algorithmLabel} key"
            } catch (t: Throwable) {
                _statusMessage.value = "Key generation error: ${t.message}"
            }
        }
    }

    fun importPrivateKey(
        label: String,
        username: String,
        privateKeyText: String,
        passphrase: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val inspected = SshKeyGenerator.inspectPrivateKey(privateKeyText, passphrase)
            inspected.fold(
                onSuccess = { key ->
                    repository.saveKeychain(
                        entry = KeychainEntity(
                            label = label.ifBlank { "Imported Key" },
                            entryType = KeychainEntryType.SSH_KEY.name,
                            username = username,
                            algorithm = key.algorithmLabel,
                            publicKey = key.publicKeyOpenSsh,
                            fingerprintSha256 = key.fingerprintSha256
                        ),
                        rawSecret = key.privateKeyPem,
                        rawPassphrase = passphrase
                    )
                    _statusMessage.value = "Imported ${key.algorithmLabel} key"
                },
                onFailure = { err ->
                    _statusMessage.value = "Import failed: ${err.message}"
                }
            )
        }
    }

    fun updateKeychainMeta(entry: KeychainEntity, newLabel: String, newUsername: String) {
        viewModelScope.launch {
            repository.saveKeychain(
                entry = entry.copy(label = newLabel.ifBlank { entry.label }, username = newUsername),
                rawSecret = null,
                rawPassphrase = null
            )
            _statusMessage.value = "Updated '${newLabel.ifBlank { entry.label }}'"
        }
    }

    fun exportPublicKeyToHost(entry: KeychainEntity, host: HostEntity) {
        viewModelScope.launch {
            _statusMessage.value = "Exporting public key to ${host.label.ifBlank { host.address }}..."
            val result = sessionManager.exportPublicKeyToHost(
                publicKeyOpenSsh = entry.publicKey,
                host = host,
                defaultThemeId = preferences.value.defaultThemeId
            )
            result.fold(
                onSuccess = { msg -> _statusMessage.value = msg },
                onFailure = { err -> _statusMessage.value = "Key export failed: ${err.message}" }
            )
        }
    }

    fun exportPublicKeyToUri(uri: Uri, publicKeyText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: error("Cannot write to selected file")
                out.use { it.write((publicKeyText.trim() + "\n").toByteArray(Charsets.UTF_8)) }
                _statusMessage.value = "Public key exported"
            } catch (t: Throwable) {
                _statusMessage.value = "Export failed: ${t.message}"
            }
        }
    }

    fun savePasswordCredential(label: String, username: String, password: String, existingId: Long = 0) {
        viewModelScope.launch {
            repository.saveKeychain(
                entry = KeychainEntity(
                    id = existingId,
                    label = label,
                    entryType = KeychainEntryType.PASSWORD.name,
                    username = username,
                    algorithm = "PASSWORD"
                ),
                rawSecret = password,
                rawPassphrase = ""
            )
            _statusMessage.value = "Credential '$label' saved"
        }
    }

    fun deleteKeychain(entry: KeychainEntity) {
        viewModelScope.launch {
            repository.deleteKeychain(entry)
            _statusMessage.value = "Credential removed"
        }
    }

    fun saveSnippet(snippet: SnippetEntity) {
        viewModelScope.launch {
            repository.saveSnippet(snippet)
            _statusMessage.value = "Snippet '${snippet.title}' saved"
        }
    }

    fun deleteSnippet(snippet: SnippetEntity) {
        viewModelScope.launch {
            repository.deleteSnippet(snippet)
            _statusMessage.value = "Snippet deleted"
        }
    }

    fun runSnippetOnHosts(targetHosts: List<HostEntity>, command: String) {
        sessionManager.runSnippetOnHosts(targetHosts, command, preferences.value.defaultThemeId)
    }

    fun savePortForward(rule: PortForwardEntity) {
        viewModelScope.launch {
            repository.savePortForward(rule)
            _statusMessage.value = "Port forward '${rule.label}' saved"
        }
    }

    fun deletePortForward(rule: PortForwardEntity) {
        viewModelScope.launch {
            if (sessionManager.activeTunnels.value[rule.id] == true) {
                sessionManager.toggleTunnel(rule, preferences.value.defaultThemeId) {}
            }
            repository.deletePortForward(rule)
            _statusMessage.value = "Port forward deleted"
        }
    }

    fun toggleTunnel(rule: PortForwardEntity) {
        sessionManager.toggleTunnel(rule, preferences.value.defaultThemeId) { err ->
            _statusMessage.value = "Tunnel error: $err"
        }
    }

    fun deleteKnownHost(entry: KnownHostEntity) {
        viewModelScope.launch {
            repository.deleteKnownHost(entry)
            _statusMessage.value = "Known host removed"
        }
    }

    fun clearKnownHosts() {
        viewModelScope.launch {
            repository.clearKnownHosts()
            _statusMessage.value = "All known hosts cleared"
        }
    }

    fun updateSessionLog(log: SessionLogEntity) {
        viewModelScope.launch { repository.updateSessionLog(log) }
    }

    fun deleteSessionLog(log: SessionLogEntity) {
        viewModelScope.launch { repository.deleteSessionLog(log) }
    }

    fun clearSessionLogs() {
        viewModelScope.launch {
            repository.clearSessionLogs()
            _statusMessage.value = "Session logs cleared"
        }
    }

    // --- OpenSSH ~/.ssh/config Import & Export ---

    fun importSshConfigFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inp = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: error("Cannot read selected file")
                val raw = inp.bufferedReader().use { it.readText() }
                val count = repository.importSshConfig(raw)
                _statusMessage.value = if (count > 0) {
                    "Imported $count host${if (count == 1) "" else "s"} from SSH config"
                } else {
                    "No new hosts found in SSH config"
                }
            } catch (t: Throwable) {
                _statusMessage.value = "SSH config import failed: ${t.message}"
            }
        }
    }

    fun exportSshConfigToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val content = repository.exportSshConfig()
                val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: error("Cannot write to selected file")
                out.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                _statusMessage.value = "Exported OpenSSH config"
            } catch (t: Throwable) {
                _statusMessage.value = "SSH config export failed: ${t.message}"
            }
        }
    }

    // --- Encrypted Local Vault Export / Import ---

    fun exportVaultToUri(uri: Uri, passphrase: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val payload = repository.exportBackup(passphrase)
                val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: error("Couldn't save to the chosen location")
                out.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                _statusMessage.value = if (passphrase.isNullOrBlank()) {
                    "Backup saved successfully"
                } else {
                    "Password-locked backup saved"
                }
            } catch (t: Throwable) {
                _statusMessage.value = "Couldn't save backup: ${t.message ?: "unknown error"}"
            }
        }
    }

    suspend fun inspectBackupUri(uri: Uri): com.termiusx.data.repository.VaultRepository.BackupFileInspection =
        withContext(Dispatchers.IO) {
            runCatching {
                val inp = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: return@runCatching com.termiusx.data.repository.VaultRepository.BackupFileInspection.Invalid("Couldn't open the selected file.")
                val content = inp.bufferedReader().use { it.readText() }
                repository.inspectBackupContent(content)
            }.getOrElse {
                com.termiusx.data.repository.VaultRepository.BackupFileInspection.Invalid("Couldn't read this file.")
            }
        }

    fun importVaultFromUri(uri: Uri, passphrase: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inp = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: error("Couldn't open the selected file")
                val content = inp.bufferedReader().use { it.readText() }
                val count = repository.importBackup(content, passphrase)
                _statusMessage.value = if (count > 0) {
                    "Restored $count item${if (count == 1) "" else "s"} safely"
                } else {
                    "Everything in this backup is already in your app"
                }
            } catch (t: Throwable) {
                _statusMessage.value = t.message ?: "Couldn't restore backup"
            }
        }
    }

    suspend fun readUriAsText(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val inp = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: error("Cannot open selected file")
            inp.bufferedReader().use { it.readText() }
        }
    }

    fun disconnectAllSessions() {
        sessionManager.disconnectAll()
        _statusMessage.value = "All active sessions disconnected"
    }

    // --- Preferences Updates ---
    fun completeOnboarding() = viewModelScope.launch { prefsRepository.setOnboardingCompleted(true) }
    fun replayOnboarding() = viewModelScope.launch { prefsRepository.setOnboardingCompleted(false) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateDynamicColor(enabled) }
    fun setDefaultTheme(themeId: String) = viewModelScope.launch { prefsRepository.updateTheme(themeId) }
    fun setTerminalFont(fontId: String) = viewModelScope.launch { prefsRepository.updateTerminalFont(fontId) }
    fun setFontSize(sizeSp: Float) = viewModelScope.launch { prefsRepository.updateFontSize(sizeSp) }
    fun setCursorStyle(style: CursorStyle) = viewModelScope.launch { prefsRepository.updateCursorStyle(style) }
    fun setCursorBlink(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateCursorBlink(enabled) }
    fun setHapticFeedback(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateHapticFeedback(enabled) }
    fun setAudibleBell(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateAudibleBell(enabled) }
    fun setBellVibration(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateBellVibration(enabled) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateKeepScreenOn(enabled) }
    fun setScrollbackLines(lines: Int) = viewModelScope.launch { prefsRepository.updateScrollbackLines(lines) }
    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateBiometricLock(enabled) }
    fun setAutoLockSeconds(sec: Int) = viewModelScope.launch { prefsRepository.updateAutoLockSeconds(sec) }
    fun setScreenPrivacy(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateScreenPrivacy(enabled) }
    fun allowScreenshotsForMinutes(minutes: Int) = viewModelScope.launch {
        val until = System.currentTimeMillis() + minutes * 60_000L
        prefsRepository.allowScreenshotsTemporarily(until)
        _statusMessage.value = "Screenshots allowed for $minutes min"
    }
    fun setAutoRecordLogs(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateAutoRecordLogs(enabled) }
    fun setDoubleTapTab(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateDoubleTapTab(enabled) }
    fun setPinchZoom(enabled: Boolean) = viewModelScope.launch { prefsRepository.updatePinchZoom(enabled) }
    fun setGestureTrackpad(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateGestureTrackpad(enabled) }
    fun setHostsGridView(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateHostsGridView(enabled) }
    fun setHostSortMode(mode: HostSortMode) = viewModelScope.launch { prefsRepository.updateHostSortMode(mode) }
    fun setVolumeUpAction(action: HardwareKeyAction) = viewModelScope.launch { prefsRepository.updateVolumeUpAction(action) }
    fun setVolumeDownAction(action: HardwareKeyAction) = viewModelScope.launch { prefsRepository.updateVolumeDownAction(action) }
    fun setShakeAction(action: ShakeAction) = viewModelScope.launch { prefsRepository.updateShakeAction(action) }
    fun setCustomExtraKeys(raw: String) = viewModelScope.launch { prefsRepository.updateCustomExtraKeys(raw) }
    fun setKeyboardGroupsOrder(order: String) = viewModelScope.launch { prefsRepository.updateKeyboardGroupsOrder(order) }
    fun setTerminalType(type: String) = viewModelScope.launch { prefsRepository.updateTerminalType(type) }
    fun setHotkeysMode(mode: String) = viewModelScope.launch { prefsRepository.updateHotkeysMode(mode) }
    fun setCursorSpeed(speed: String) = viewModelScope.launch { prefsRepository.updateCursorSpeed(speed) }
    fun setKeepAliveIntervalSec(sec: Int) = viewModelScope.launch { prefsRepository.updateKeepAliveIntervalSec(sec) }
    fun setKeepAliveMaxCount(count: Int) = viewModelScope.launch { prefsRepository.updateKeepAliveMaxCount(count) }
    fun setDefaultCompression(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateDefaultCompression(enabled) }
    fun setAutoReconnectOnNetworkChange(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateAutoReconnectOnNetworkChange(enabled) }
    fun setLegacyBackspace(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateLegacyBackspace(enabled) }
    fun saveWolConfig(hostId: Long, config: WolHostConfig?) = viewModelScope.launch {
        prefsRepository.saveWolConfig(hostId, config)
    }
    fun resetPreferences() = viewModelScope.launch {
        prefsRepository.resetAllPreferences()
        _statusMessage.value = "Preferences reset to defaults"
    }
    fun clearCommandHistory() {
        sessionManager.clearCommandHistory()
        _statusMessage.value = "Command history cleared"
    }
}
