package com.termiusx.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.KnownHostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.data.preferences.AppThemeMode
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.data.preferences.UserPreferences
import com.termiusx.data.preferences.UserPreferencesRepository
import com.termiusx.data.repository.VaultRepository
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

enum class VaultCategory(val label: String) {
    HOSTS("Hosts"),
    KEYCHAIN("Keychain"),
    PORT_FORWARDING("Port Forwarding"),
    SNIPPETS("Snippets"),
    KNOWN_HOSTS("Known Hosts"),
    LOGS("Logs")
}

enum class MainDestination(val route: String, val label: String) {
    VAULTS("hosts", "Hosts"),
    TERMINAL("terminal", "Terminal"),
    SFTP("sftp", "SFTP"),
    SETTINGS("settings", "Settings")
}

class TermiVaultViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val repository = VaultRepository(db)
    val prefsRepository = UserPreferencesRepository(application)
    val sessionManager = TerminalSessionManager(application, repository)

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

    private var lastBackgroundTimestamp: Long = 0L
    private var initialLockEvaluated = false

    fun evaluateInitialLock(biometricEnabled: Boolean, deviceSupportsAuth: Boolean) {
        if (!initialLockEvaluated) {
            initialLockEvaluated = true
            _isLocked.value = biometricEnabled && deviceSupportsAuth
        }
    }

    fun onAppBackgrounded() {
        lastBackgroundTimestamp = System.currentTimeMillis()
    }

    fun onAppForegrounded(deviceSupportsAuth: Boolean) {
        val prefs = preferences.value
        if (!prefs.biometricLockEnabled || !deviceSupportsAuth) {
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
        _isLocked.value = false
        lastBackgroundTimestamp = 0L
    }

    fun lockVaultNow() {
        _isLocked.value = true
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

    // --- Connection Launchers ---

    fun connectHost(host: HostEntity): String {
        val prefs = preferences.value
        return sessionManager.openHostSession(host, prefs.defaultThemeId, prefs.autoRecordLogs)
    }

    fun openSftpForHost(host: HostEntity): String {
        return sessionManager.openSftpSession(host, preferences.value.defaultThemeId)
    }

    fun quickConnect(
        targetSpec: String,
        protocol: ConnectionProtocol,
        rawPassword: String,
        keychainId: Long?,
        saveToVault: Boolean,
        label: String
    ): String {
        val cleaned = targetSpec.trim()
        val userPart = if (cleaned.contains("@")) cleaned.substringBefore("@") else "root"
        val hostAndPort = if (cleaned.contains("@")) cleaned.substringAfter("@") else cleaned
        val (hostAddr, portNum) = when {
            hostAndPort.startsWith("[") -> {
                val closeIdx = hostAndPort.indexOf(']')
                if (closeIdx > 1) {
                    val addr = hostAndPort.substring(1, closeIdx)
                    val rest = hostAndPort.substring(closeIdx + 1)
                    val parsedPort = if (rest.startsWith(":")) {
                        rest.drop(1).toIntOrNull() ?: protocol.defaultPort
                    } else {
                        protocol.defaultPort
                    }
                    addr to parsedPort
                } else {
                    hostAndPort.trim('[', ']') to protocol.defaultPort
                }
            }
            hostAndPort.count { it == ':' } > 1 -> {
                // Bare IPv6 address without port
                hostAndPort to protocol.defaultPort
            }
            hostAndPort.contains(":") -> {
                val addr = hostAndPort.substringBefore(":")
                val parsedPort = hostAndPort.substringAfter(":").toIntOrNull() ?: protocol.defaultPort
                addr to parsedPort
            }
            else -> hostAndPort to protocol.defaultPort
        }

        val entity = HostEntity(
            label = label.ifBlank { hostAddr },
            address = hostAddr,
            port = portNum,
            protocol = protocol.name,
            username = userPart,
            keychainId = keychainId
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
                    com.termiusx.security.VaultCrypto.encrypt(rawPassword)
                } else ""
            )
            return connectHost(tempHost)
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
            _statusMessage.value = "Host '${host.label.ifBlank { host.address }}' saved"
        }
    }

    fun deleteHost(host: HostEntity) {
        viewModelScope.launch {
            repository.deleteHost(host)
            _statusMessage.value = "Host removed"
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
                repository.saveKeychain(
                    entry = KeychainEntity(
                        label = label.ifBlank { "${algorithm.name} Key" },
                        entryType = KeychainEntryType.SSH_KEY.name,
                        username = username,
                        algorithm = generated.algorithmLabel,
                        publicKey = generated.publicKeyOpenSsh,
                        fingerprintSha256 = generated.fingerprintSha256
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

    // --- Encrypted Local Vault Export / Import ---

    fun exportVaultToUri(uri: Uri, passphrase: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val payload = repository.exportEncryptedBackup(passphrase)
                val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: error("Cannot write to selected file")
                out.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                _statusMessage.value = "Encrypted .tvault backup exported"
            } catch (t: Throwable) {
                _statusMessage.value = "Export failed: ${t.message}"
            }
        }
    }

    fun importVaultFromUri(uri: Uri, passphrase: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inp = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: error("Cannot read selected file")
                val content = inp.bufferedReader().use { it.readText() }
                val count = repository.importEncryptedBackup(content, passphrase)
                _statusMessage.value = "Imported $count items"
            } catch (t: Throwable) {
                _statusMessage.value = "Import failed: ${t.message}"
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

    // --- Preferences Updates ---
    fun setAppThemeMode(mode: AppThemeMode) = viewModelScope.launch { prefsRepository.updateAppThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateDynamicColor(enabled) }
    fun setDefaultTheme(themeId: String) = viewModelScope.launch { prefsRepository.updateTheme(themeId) }
    fun setTerminalFont(fontId: String) = viewModelScope.launch { prefsRepository.updateTerminalFont(fontId) }
    fun setFontSize(sizeSp: Float) = viewModelScope.launch { prefsRepository.updateFontSize(sizeSp) }
    fun setCursorStyle(style: CursorStyle) = viewModelScope.launch { prefsRepository.updateCursorStyle(style) }
    fun setCursorBlink(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateCursorBlink(enabled) }
    fun setHapticFeedback(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateHapticFeedback(enabled) }
    fun setAudibleBell(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateAudibleBell(enabled) }
    fun setBiometricLock(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateBiometricLock(enabled) }
    fun setAutoLockSeconds(sec: Int) = viewModelScope.launch { prefsRepository.updateAutoLockSeconds(sec) }
    fun setScreenPrivacy(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateScreenPrivacy(enabled) }
    fun setAutoRecordLogs(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateAutoRecordLogs(enabled) }
    fun setDoubleTapTab(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateDoubleTapTab(enabled) }
    fun setPinchZoom(enabled: Boolean) = viewModelScope.launch { prefsRepository.updatePinchZoom(enabled) }
    fun setGestureTrackpad(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateGestureTrackpad(enabled) }
    fun setHostsGridView(enabled: Boolean) = viewModelScope.launch { prefsRepository.updateHostsGridView(enabled) }
    fun resetPreferences() = viewModelScope.launch {
        prefsRepository.resetAllPreferences()
        _statusMessage.value = "Preferences reset to defaults"
    }
    fun clearCommandHistory() {
        sessionManager.clearCommandHistory()
        _statusMessage.value = "Command history cleared"
    }
}
