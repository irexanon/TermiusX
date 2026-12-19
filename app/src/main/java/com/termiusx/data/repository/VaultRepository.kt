package com.termiusx.data.repository

import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.KnownHostEntity
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.ProxyType
import com.termiusx.data.local.SessionLogEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.security.VaultCrypto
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
data class VaultBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val groups: List<HostGroupEntity> = emptyList(),
    val hosts: List<HostEntity> = emptyList(),
    val keychain: List<KeychainBackupItem> = emptyList(),
    val snippets: List<SnippetEntity> = emptyList(),
    val portForwards: List<PortForwardEntity> = emptyList(),
    val knownHosts: List<KnownHostEntity> = emptyList()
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

class VaultRepository(private val db: AppDatabase) {
    private val groupDao = db.hostGroupDao()
    private val hostDao = db.hostDao()
    private val keychainDao = db.keychainDao()
    private val snippetDao = db.snippetDao()
    private val portForwardDao = db.portForwardDao()
    private val knownHostDao = db.knownHostDao()
    private val sessionLogDao = db.sessionLogDao()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    val groups: Flow<List<HostGroupEntity>> = groupDao.observeAll()
    val hosts: Flow<List<HostEntity>> = hostDao.observeAll()
    val keychain: Flow<List<KeychainEntity>> = keychainDao.observeAll()
    val snippets: Flow<List<SnippetEntity>> = snippetDao.observeAll()
    val portForwards: Flow<List<PortForwardEntity>> = portForwardDao.observeAll()
    val knownHosts: Flow<List<KnownHostEntity>> = knownHostDao.observeAll()
    val sessionLogs: Flow<List<SessionLogEntity>> = sessionLogDao.observeAll()

    suspend fun saveGroup(group: HostGroupEntity): Long = groupDao.upsert(group)
    suspend fun setGroupExpanded(id: Long, expanded: Boolean) = groupDao.setExpanded(id, expanded)
    suspend fun deleteGroup(group: HostGroupEntity) = groupDao.delete(group)

    suspend fun saveHost(host: HostEntity, rawPassword: String?, rawProxyPassword: String?): Long {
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

    suspend fun touchHostConnected(hostId: Long) =
        hostDao.touchLastConnected(hostId, System.currentTimeMillis())

    suspend fun deleteHost(host: HostEntity) = hostDao.delete(host)
    suspend fun getHostById(id: Long): HostEntity? = hostDao.getById(id)

    suspend fun saveKeychain(
        entry: KeychainEntity,
        rawSecret: String?,
        rawPassphrase: String?
    ): Long {
        val encSecret = when {
            rawSecret == null -> entry.encryptedSecret
            rawSecret.isEmpty() -> ""
            else -> VaultCrypto.encrypt(rawSecret)
        }
        val encPass = when {
            rawPassphrase == null -> entry.encryptedPassphrase
            rawPassphrase.isEmpty() -> ""
            else -> VaultCrypto.encrypt(rawPassphrase)
        }
        return keychainDao.upsert(
            entry.copy(
                encryptedSecret = encSecret,
                encryptedPassphrase = encPass
            )
        )
    }

    suspend fun deleteKeychain(entry: KeychainEntity) = keychainDao.delete(entry)

    fun decryptSecret(encrypted: String): String = VaultCrypto.decrypt(encrypted)

    suspend fun saveSnippet(snippet: SnippetEntity): Long = snippetDao.upsert(snippet)
    suspend fun deleteSnippet(snippet: SnippetEntity) = snippetDao.delete(snippet)

    suspend fun savePortForward(rule: PortForwardEntity): Long = portForwardDao.upsert(rule)
    suspend fun deletePortForward(rule: PortForwardEntity) = portForwardDao.delete(rule)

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

    suspend fun resolveHostConfig(host: HostEntity, fallbackThemeId: String): ResolvedHostConfig {
        val allGroups = groupDao.getAllOnce().associateBy { it.id }
        val groupChain = buildList {
            var cursor = host.groupId?.let { allGroups[it] }
            val visited = mutableSetOf<Long>()
            while (cursor != null && visited.add(cursor.id)) {
                add(cursor)
                cursor = cursor.parentGroupId?.let { allGroups[it] }
            }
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
        } else {
            ""
        }

        val effectivePassword = inlinePassword.ifEmpty { keychainPassword }

        val privateKey = if (keychainEntry?.entryType == KeychainEntryType.SSH_KEY.name) {
            VaultCrypto.decrypt(keychainEntry.encryptedSecret)
        } else {
            ""
        }
        val passphrase = if (keychainEntry?.entryType == KeychainEntryType.SSH_KEY.name) {
            VaultCrypto.decrypt(keychainEntry.encryptedPassphrase)
        } else {
            ""
        }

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
        val keysList = keychainDao.getAllOnce().map { k ->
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

    suspend fun importEncryptedBackup(encryptedContent: String, passphrase: String): Int {
        val json = VaultCrypto.decryptWithPassphrase(encryptedContent, passphrase)
        val payload = moshi.adapter(VaultBackupPayload::class.java).fromJson(json)
            ?: error("Empty vault backup")

        val groupIdMap = mutableMapOf<Long, Long>()
        payload.groups.forEach { g ->
            val newId = groupDao.upsert(g.copy(id = 0, parentGroupId = null))
            groupIdMap[g.id] = newId
        }
        payload.groups.forEach { g ->
            val mappedParent = g.parentGroupId?.let { groupIdMap[it] }
            if (mappedParent != null) {
                val mappedId = groupIdMap[g.id] ?: return@forEach
                groupDao.upsert(g.copy(id = mappedId, parentGroupId = mappedParent))
            }
        }

        val keychainIdMap = mutableMapOf<Long, Long>()
        payload.keychain.forEach { k ->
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
        }

        val snippetIdMap = mutableMapOf<Long, Long>()
        payload.snippets.forEach { s ->
            val newId = snippetDao.upsert(s.copy(id = 0))
            snippetIdMap[s.id] = newId
        }

        val hostIdMap = mutableMapOf<Long, Long>()
        payload.hosts.forEach { h ->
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
        }
        payload.hosts.forEach { h ->
            val mappedJump = h.jumpHostId?.let { hostIdMap[it] }
            if (mappedJump != null) {
                val mappedId = hostIdMap[h.id] ?: return@forEach
                hostDao.upsert(
                    h.copy(
                        id = mappedId,
                        groupId = h.groupId?.let { groupIdMap[it] },
                        keychainId = h.keychainId?.let { keychainIdMap[it] },
                        jumpHostId = mappedJump,
                        startupSnippetId = h.startupSnippetId?.let { snippetIdMap[it] },
                        encryptedPassword = VaultCrypto.encrypt(h.encryptedPassword),
                        encryptedProxyPassword = VaultCrypto.encrypt(h.encryptedProxyPassword)
                    )
                )
            }
        }

        payload.portForwards.forEach { pf ->
            val mappedHost = hostIdMap[pf.hostId] ?: return@forEach
            portForwardDao.upsert(pf.copy(id = 0, hostId = mappedHost))
        }

        payload.knownHosts.forEach { kh ->
            knownHostDao.upsert(kh.copy(id = 0))
        }

        return payload.hosts.size + payload.keychain.size + payload.snippets.size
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
