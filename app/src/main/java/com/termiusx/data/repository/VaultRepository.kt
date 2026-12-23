package com.termiusx.data.repository

import androidx.room.withTransaction
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.CommandHistoryEntity
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.KnownHostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.ProxyType
import com.termiusx.data.local.RecentConnectionEntity
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.security.VaultCrypto
import com.termiusx.ssh.SshConfigParser
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

data class ResolvedHostConfig(
    val host: HostEntity,
    val protocol: ConnectionProtocol,
    val effectivePort: Int,
    val effectiveUsername: String,
    val effectivePassword: String,
    val effectiveKeychain: KeychainEntity?,
    val decryptedPrivateKey: String,
    val decryptedPassphrase: String,
    val effectiveJumpHostId: Long?,
    val effectiveEnvVars: Map<String, String>,
    val effectiveStartupSnippet: SnippetEntity?,
    val effectiveThemeId: String,
    val proxyType: ProxyType,
    val proxyPassword: String
)

@JsonClass(generateAdapter = true)
data class KeychainBackupItem(
    val id: Long,
    val label: String,
    val entryType: String,
    val username: String,
    val algorithm: String,
    val publicKey: String,
    val fingerprintSha256: String,
    val plaintextSecret: String,
    val plaintextPassphrase: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class VaultBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val groups: List<HostGroupEntity>,
    val hosts: List<HostEntity>,
    val keychain: List<KeychainBackupItem>,
    val snippets: List<SnippetEntity>,
    val portForwards: List<PortForwardEntity>,
    val knownHosts: List<KnownHostEntity>
)

class VaultRepository(private val db: AppDatabase) {
    private val groupDao = db.hostGroupDao()
    private val hostDao = db.hostDao()
    private val keychainDao = db.keychainDao()
    private val snippetDao = db.snippetDao()
    private val portForwardDao = db.portForwardDao()
    private val knownHostDao = db.knownHostDao()
    private val sessionLogDao = db.sessionLogDao()
    private val commandHistoryDao = db.commandHistoryDao()
    private val recentConnectionDao = db.recentConnectionDao()

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    val groups: Flow<List<HostGroupEntity>> = groupDao.observeAll()
    val hosts: Flow<List<HostEntity>> = hostDao.observeAll()
    val keychain: Flow<List<KeychainEntity>> = keychainDao.observeAll()
    val snippets: Flow<List<SnippetEntity>> = snippetDao.observeAll()
    val portForwards: Flow<List<PortForwardEntity>> = portForwardDao.observeAll()
    val knownHosts: Flow<List<KnownHostEntity>> = knownHostDao.observeAll()
    val sessionLogs: Flow<List<SessionLogEntity>> = sessionLogDao.observeAll()
    val commandHistory: Flow<List<CommandHistoryEntity>> = commandHistoryDao.observeRecent()
    val recentConnections: Flow<List<RecentConnectionEntity>> = recentConnectionDao.observeRecent()

    suspend fun saveGroup(group: HostGroupEntity): Long = groupDao.upsert(group)
    suspend fun setGroupExpanded(id: Long, expanded: Boolean) = groupDao.setExpanded(id, expanded)
    suspend fun deleteGroup(group: HostGroupEntity) = groupDao.delete(group)

    suspend fun saveHost(
        host: HostEntity,
        rawPassword: String? = null,
        rawProxyPassword: String? = null
    ): Long {
        val encPass = when {
            rawPassword == null -> host.encryptedPassword
            rawPassword.isEmpty() -> ""
            else -> VaultCrypto.encrypt(rawPassword)
        }
        val encProxy = when {
            rawProxyPassword == null -> host.encryptedProxyPassword
            rawProxyPassword.isEmpty() -> ""
            else -> VaultCrypto.encrypt(rawProxyPassword)
        }
        return hostDao.upsert(
            host.copy(
                encryptedPassword = encPass,
                encryptedProxyPassword = encProxy
            )
        )
    }

    suspend fun deleteHost(host: HostEntity) = hostDao.delete(host)
    suspend fun deleteHostsByIds(ids: List<Long>) {
        if (ids.isNotEmpty()) hostDao.deleteByIds(ids)
    }

    suspend fun moveHostsToGroup(ids: List<Long>, groupId: Long?) {
        if (ids.isNotEmpty()) hostDao.moveHostsToGroup(ids, groupId)
    }

    suspend fun setHostFavorite(id: Long, favorite: Boolean) = hostDao.setFavorite(id, favorite)
    suspend fun getHostById(id: Long): HostEntity? = hostDao.getById(id)
    suspend fun touchHostConnected(id: Long) = hostDao.touchLastConnected(id, System.currentTimeMillis())

    suspend fun saveKeychain(
        entry: KeychainEntity,
        rawSecret: String? = null,
        rawPassphrase: String? = null
    ): Long {
        val encSecret = when {
            rawSecret == null -> entry.encryptedSecret
            rawSecret.isEmpty() -> ""
            else -> VaultCrypto.encrypt(rawSecret)
        }
        val encPassphrase = when {
            rawPassphrase == null -> entry.encryptedPassphrase
            rawPassphrase.isEmpty() -> ""
            else -> VaultCrypto.encrypt(rawPassphrase)
        }
        return keychainDao.upsert(
            entry.copy(
                encryptedSecret = encSecret,
                encryptedPassphrase = encPassphrase
            )
        )
    }

    suspend fun deleteKeychain(entry: KeychainEntity) {
        if (entry.keystoreAlias.isNotBlank()) {
            VaultCrypto.deleteHardwareKey(entry.keystoreAlias)
        }
        keychainDao.delete(entry)
    }

    suspend fun saveSnippet(snippet: SnippetEntity): Long = snippetDao.upsert(snippet)
    suspend fun deleteSnippet(snippet: SnippetEntity) = snippetDao.delete(snippet)

    suspend fun savePortForward(rule: PortForwardEntity): Long = portForwardDao.upsert(rule)
    suspend fun deletePortForward(rule: PortForwardEntity) = portForwardDao.delete(rule)
    suspend fun getAutoStartTunnelsForHost(hostId: Long): List<PortForwardEntity> =
        portForwardDao.getAutoStartForHost(hostId)

    suspend fun findKnownHost(address: String, port: Int): KnownHostEntity? =
        knownHostDao.findByHostAndPort(address, port)

    suspend fun trustKnownHost(
        address: String,
        port: Int,
        keyType: String,
        fingerprintSha256: String,
        publicKeyBase64: String
    ) {
        val existing = knownHostDao.findByHostAndPort(address, port)
        knownHostDao.upsert(
            KnownHostEntity(
                id = existing?.id ?: 0,
                hostAddress = address,
                port = port,
                keyType = keyType,
                fingerprintSha256 = fingerprintSha256,
                publicKeyBase64 = publicKeyBase64,
                trustedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteKnownHost(entry: KnownHostEntity) = knownHostDao.delete(entry)
    suspend fun clearKnownHosts() = knownHostDao.clearAll()

    suspend fun saveSessionLog(log: SessionLogEntity): Long = sessionLogDao.upsert(log)
    suspend fun updateSessionLog(log: SessionLogEntity) = sessionLogDao.update(log)
    suspend fun deleteSessionLog(log: SessionLogEntity) = sessionLogDao.delete(log)
    suspend fun clearSessionLogs() = sessionLogDao.clearAll()

    suspend fun recordCommandHistory(command: String, hostId: Long?) {
        val cleaned = command.trim()
        if (cleaned.length < 2 || cleaned.length > 512) return
        val existing = commandHistoryDao.findByCommand(cleaned)
        commandHistoryDao.upsert(
            CommandHistoryEntity(
                id = existing?.id ?: 0,
                command = cleaned,
                hostId = hostId ?: existing?.hostId,
                usedAt = System.currentTimeMillis(),
                useCount = (existing?.useCount ?: 0) + 1
            )
        )
    }

    suspend fun clearCommandHistory() = commandHistoryDao.clearAll()

    suspend fun recordRecentConnection(
        label: String,
        targetSpec: String,
        protocol: ConnectionProtocol,
        hostId: Long?
    ) {
        val existing = recentConnectionDao.findExisting(targetSpec, protocol.name)
        recentConnectionDao.upsert(
            RecentConnectionEntity(
                id = existing?.id ?: 0,
                label = label.ifBlank { targetSpec },
                targetSpec = targetSpec,
                protocol = protocol.name,
                hostId = hostId,
                connectedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearRecentConnections() = recentConnectionDao.clearAll()

    suspend fun importSshConfig(rawConfig: String): Int {
        val parsed = SshConfigParser.parseSshConfig(rawConfig)
        if (parsed.isEmpty()) return 0
        val existing = hostDao.getAllOnce()
        var imported = 0
        parsed.forEach { candidate ->
            val duplicate = existing.any {
                it.address.equals(candidate.address, ignoreCase = true) &&
                    it.label.equals(candidate.label, ignoreCase = true) &&
                    (it.port ?: 22) == (candidate.port ?: 22)
            }
            if (!duplicate) {
                hostDao.upsert(candidate)
                imported++
            }
        }
        return imported
    }

    suspend fun exportSshConfig(): String {
        return SshConfigParser.exportSshConfig(hostDao.getAllOnce())
    }

    suspend fun resolveHostConfig(host: HostEntity, fallbackThemeId: String): ResolvedHostConfig {
        val allGroups = groupDao.getAllOnce().associateBy { it.id }
        val groupChain = mutableListOf<HostGroupEntity>()
        var cursorId = host.groupId
        val visited = mutableSetOf<Long>()
        while (cursorId != null && visited.add(cursorId)) {
            val g = allGroups[cursorId] ?: break
            groupChain.add(g)
            cursorId = g.parentGroupId
        }

        val protocol = runCatching { ConnectionProtocol.valueOf(host.protocol) }
            .getOrDefault(ConnectionProtocol.SSH)

        val effectivePort = host.port
            ?: groupChain.firstNotNullOfOrNull { it.defaultPort }
            ?: protocol.defaultPort

        val effectiveUsername = host.username.ifBlank {
            groupChain.firstNotNullOfOrNull { g -> g.defaultUsername.takeIf { it.isNotBlank() } } ?: ""
        }

        val effectiveKeychainId = host.keychainId
            ?: groupChain.firstNotNullOfOrNull { it.defaultKeychainId }
        val keychainEntry = effectiveKeychainId?.let { keychainDao.getById(it) }

        val inlinePassword = VaultCrypto.decrypt(host.encryptedPassword)
        val keychainPassword = if (keychainEntry?.entryType == KeychainEntryType.PASSWORD.name) {
            VaultCrypto.decrypt(keychainEntry.encryptedSecret)
        } else ""
        val effectivePassword = inlinePassword.ifEmpty { keychainPassword }

        val privateKey = if (keychainEntry?.entryType == KeychainEntryType.SSH_KEY.name) {
            VaultCrypto.decrypt(keychainEntry.encryptedSecret)
        } else ""
        val passphrase = if (keychainEntry?.entryType == KeychainEntryType.SSH_KEY.name) {
            VaultCrypto.decrypt(keychainEntry.encryptedPassphrase)
        } else ""

        val effectiveJumpHostId = host.jumpHostId
            ?: groupChain.firstNotNullOfOrNull { it.defaultJumpHostId }

        val mergedEnv = linkedMapOf<String, String>()
        groupChain.asReversed().forEach { group ->
            parseEnvVars(group.defaultEnvVars).forEach { (k, v) -> mergedEnv[k] = v }
        }
        parseEnvVars(host.envVars).forEach { (k, v) -> mergedEnv[k] = v }

        val effectiveSnippetId = host.startupSnippetId
            ?: groupChain.firstNotNullOfOrNull { it.defaultStartupSnippetId }
        val effectiveSnippet = effectiveSnippetId?.let { snippetDao.getById(it) }

        val effectiveThemeId = host.themeId.ifBlank {
            groupChain.firstNotNullOfOrNull { g -> g.defaultThemeId.takeIf { it.isNotBlank() } }
                ?: fallbackThemeId
        }

        val proxyType = runCatching { ProxyType.valueOf(host.proxyType) }.getOrDefault(ProxyType.NONE)
        val proxyPassword = VaultCrypto.decrypt(host.encryptedProxyPassword)
        val finalUsername = effectiveUsername.ifBlank {
            keychainEntry?.username?.takeIf { it.isNotBlank() } ?: "root"
        }

        return ResolvedHostConfig(
            host = host,
            protocol = protocol,
            effectivePort = effectivePort,
            effectiveUsername = finalUsername,
            effectivePassword = effectivePassword,
            effectiveKeychain = keychainEntry,
            decryptedPrivateKey = privateKey,
            decryptedPassphrase = passphrase,
            effectiveJumpHostId = effectiveJumpHostId,
            effectiveEnvVars = mergedEnv,
            effectiveStartupSnippet = effectiveSnippet,
            effectiveThemeId = effectiveThemeId,
            proxyType = proxyType,
            proxyPassword = proxyPassword
        )
    }

    suspend fun exportEncryptedBackup(passphrase: String): String {
        val groupsList = groupDao.getAllOnce()
        val hostsList = hostDao.getAllOnce().map { h ->
            h.copy(
                encryptedPassword = VaultCrypto.decrypt(h.encryptedPassword),
                encryptedProxyPassword = VaultCrypto.decrypt(h.encryptedProxyPassword)
            )
        }
        // Hardware-backed AndroidKeyStore keys cannot be extracted, so skip private material for them.
        val keysList = keychainDao.getAllOnce()
            .filter { it.entryType != KeychainEntryType.HARDWARE_KEY.name }
            .map { k ->
                KeychainBackupItem(
                    id = k.id,
                    label = k.label,
                    entryType = k.entryType,
                    username = k.username,
                    algorithm = k.algorithm,
                    publicKey = k.publicKey,
                    fingerprintSha256 = k.fingerprintSha256,
                    plaintextSecret = VaultCrypto.decrypt(k.encryptedSecret),
                    plaintextPassphrase = VaultCrypto.decrypt(k.encryptedPassphrase),
                    createdAt = k.createdAt
                )
            }
        val payload = VaultBackupPayload(
            groups = groupsList,
            hosts = hostsList,
            keychain = keysList,
            snippets = snippetDao.getAllOnce(),
            portForwards = portForwardDao.getAllOnce(),
            knownHosts = knownHostDao.getAllOnce()
        )
        val json = moshi.adapter(VaultBackupPayload::class.java).toJson(payload)
        return VaultCrypto.encryptWithPassphrase(json, passphrase)
    }

    sealed class BackupFileInspection {
        data class PlainBackup(
            val hostsCount: Int,
            val keysCount: Int,
            val snippetsCount: Int,
            val groupsCount: Int
        ) : BackupFileInspection()

        data object PasswordProtected : BackupFileInspection()
        data class Invalid(val reason: String) : BackupFileInspection()
    }

    suspend fun exportBackup(passphrase: String?): String {
        val groupsList = groupDao.getAllOnce()
        val hostsList = hostDao.getAllOnce().map { h ->
            h.copy(
                encryptedPassword = VaultCrypto.decrypt(h.encryptedPassword),
                encryptedProxyPassword = VaultCrypto.decrypt(h.encryptedProxyPassword)
            )
        }
        val keysList = keychainDao.getAllOnce()
            .filter { it.entryType != KeychainEntryType.HARDWARE_KEY.name }
            .map { k ->
                KeychainBackupItem(
                    id = k.id,
                    label = k.label,
                    entryType = k.entryType,
                    username = k.username,
                    algorithm = k.algorithm,
                    publicKey = k.publicKey,
                    fingerprintSha256 = k.fingerprintSha256,
                    plaintextSecret = VaultCrypto.decrypt(k.encryptedSecret),
                    plaintextPassphrase = VaultCrypto.decrypt(k.encryptedPassphrase),
                    createdAt = k.createdAt
                )
            }
        val payload = VaultBackupPayload(
            groups = groupsList,
            hosts = hostsList,
            keychain = keysList,
            snippets = snippetDao.getAllOnce(),
            portForwards = portForwardDao.getAllOnce(),
            knownHosts = knownHostDao.getAllOnce()
        )
        val json = moshi.adapter(VaultBackupPayload::class.java).toJson(payload)
        return if (passphrase.isNullOrBlank()) {
            json
        } else {
            VaultCrypto.encryptWithPassphrase(json, passphrase)
        }
    }

    fun inspectBackupContent(content: String): BackupFileInspection {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            return BackupFileInspection.Invalid("This file is empty.")
        }
        if (trimmed.startsWith("TVAULT1:")) {
            return BackupFileInspection.PasswordProtected
        }
        if (trimmed.startsWith("{")) {
            val payload = runCatching {
                moshi.adapter(VaultBackupPayload::class.java).fromJson(trimmed)
            }.getOrNull()
            if (payload != null) {
                return BackupFileInspection.PlainBackup(
                    hostsCount = payload.hosts.size,
                    keysCount = payload.keychain.size,
                    snippetsCount = payload.snippets.size,
                    groupsCount = payload.groups.size
                )
            }
        }
        return BackupFileInspection.Invalid("This file doesn't look like a valid backup.")
    }

    suspend fun importBackup(content: String, passphrase: String?): Int {
        val trimmed = content.trim()
        val json = if (trimmed.startsWith("TVAULT1:")) {
            val pass = passphrase?.takeIf { it.isNotEmpty() }
                ?: error("Password required to unlock this backup")
            runCatching { VaultCrypto.decryptWithPassphrase(trimmed, pass) }
                .getOrElse { error("Wrong password or damaged backup file") }
        } else {
            trimmed
        }
        return importBackupJson(json)
    }

    suspend fun importEncryptedBackup(encryptedContent: String, passphrase: String): Int {
        val json = VaultCrypto.decryptWithPassphrase(encryptedContent, passphrase)
        return importBackupJson(json)
    }

    private suspend fun importBackupJson(json: String): Int = db.withTransaction {
        val payload = moshi.adapter(VaultBackupPayload::class.java).fromJson(json)
            ?: error("Backup file is empty or unreadable")

        val existingGroups = groupDao.getAllOnce()
        val existingHosts = hostDao.getAllOnce()
        val existingKeys = keychainDao.getAllOnce()
        val existingSnippets = snippetDao.getAllOnce()

        val groupIdMap = mutableMapOf<Long, Long>()
        payload.groups.forEach { g ->
            val match = existingGroups.firstOrNull { it.name.equals(g.name, ignoreCase = true) }
            val id = match?.id ?: groupDao.upsert(
                g.copy(
                    id = 0,
                    parentGroupId = null,
                    defaultKeychainId = null,
                    defaultJumpHostId = null,
                    defaultStartupSnippetId = null
                )
            )
            groupIdMap[g.id] = id
        }

        val keychainIdMap = mutableMapOf<Long, Long>()
        var importedCount = 0
        payload.keychain.forEach { k ->
            val match = existingKeys.firstOrNull {
                it.label == k.label && it.fingerprintSha256 == k.fingerprintSha256 && it.fingerprintSha256.isNotBlank()
            }
            if (match != null) {
                keychainIdMap[k.id] = match.id
            } else {
                val newId = keychainDao.upsert(
                    KeychainEntity(
                        id = 0,
                        label = k.label,
                        entryType = k.entryType,
                        username = k.username,
                        algorithm = k.algorithm,
                        publicKey = k.publicKey,
                        fingerprintSha256 = k.fingerprintSha256,
                        encryptedSecret = VaultCrypto.encrypt(k.plaintextSecret),
                        encryptedPassphrase = VaultCrypto.encrypt(k.plaintextPassphrase),
                        createdAt = k.createdAt
                    )
                )
                keychainIdMap[k.id] = newId
                importedCount++
            }
        }

        val snippetIdMap = mutableMapOf<Long, Long>()
        payload.snippets.forEach { s ->
            val match = existingSnippets.firstOrNull { it.title == s.title && it.command == s.command }
            if (match != null) {
                snippetIdMap[s.id] = match.id
            } else {
                val newId = snippetDao.upsert(s.copy(id = 0))
                snippetIdMap[s.id] = newId
                importedCount++
            }
        }

        val hostIdMap = mutableMapOf<Long, Long>()
        payload.hosts.forEach { h ->
            val match = existingHosts.firstOrNull {
                it.label == h.label && it.address == h.address && it.port == h.port && it.username == h.username
            }
            if (match != null) {
                hostIdMap[h.id] = match.id
            } else {
                val newId = hostDao.upsert(
                    h.copy(
                        id = 0,
                        groupId = h.groupId?.let { groupIdMap[it] },
                        keychainId = h.keychainId?.let { keychainIdMap[it] },
                        jumpHostId = null,
                        startupSnippetId = h.startupSnippetId?.let { snippetIdMap[it] },
                        encryptedPassword = VaultCrypto.encrypt(h.encryptedPassword),
                        encryptedProxyPassword = VaultCrypto.encrypt(h.encryptedProxyPassword)
                    )
                )
                hostIdMap[h.id] = newId
                importedCount++
            }
        }
        payload.hosts.forEach { h ->
            val mappedJump = h.jumpHostId?.let { hostIdMap[it] }
            val mappedId = hostIdMap[h.id]
            if (mappedJump != null && mappedId != null) {
                hostDao.getById(mappedId)?.let { stored ->
                    hostDao.upsert(stored.copy(jumpHostId = mappedJump))
                }
            }
        }
        // Second pass for groups: remap parentGroupId and default keychain/jump/snippet references
        payload.groups.forEach { g ->
            val mappedId = groupIdMap[g.id] ?: return@forEach
            val mappedParent = g.parentGroupId?.let { groupIdMap[it] }
            val mappedKeychain = g.defaultKeychainId?.let { keychainIdMap[it] }
            val mappedJump = g.defaultJumpHostId?.let { hostIdMap[it] }
            val mappedSnippet = g.defaultStartupSnippetId?.let { snippetIdMap[it] }
            if (mappedParent != null || mappedKeychain != null || mappedJump != null || mappedSnippet != null) {
                groupDao.upsert(
                    g.copy(
                        id = mappedId,
                        parentGroupId = mappedParent,
                        defaultKeychainId = mappedKeychain,
                        defaultJumpHostId = mappedJump,
                        defaultStartupSnippetId = mappedSnippet
                    )
                )
            }
        }

        val existingPfs = portForwardDao.getAllOnce()
        payload.portForwards.forEach { pf ->
            val mappedHost = hostIdMap[pf.hostId] ?: return@forEach
            val dup = existingPfs.any { it.hostId == mappedHost && it.bindPort == pf.bindPort && it.type == pf.type }
            if (!dup) {
                portForwardDao.upsert(pf.copy(id = 0, hostId = mappedHost))
                importedCount++
            }
        }
        payload.knownHosts.forEach { kh ->
            val existingKh = knownHostDao.findByHostAndPort(kh.hostAddress, kh.port)
            if (existingKh == null) {
                knownHostDao.upsert(kh.copy(id = 0))
            }
        }
        importedCount
    }

    companion object {
        fun parseEnvVars(raw: String): Map<String, String> {
            if (raw.isBlank()) return emptyMap()
            return raw.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
                .associate { line ->
                    val idx = line.indexOf('=')
                    line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                }
        }
    }
}
