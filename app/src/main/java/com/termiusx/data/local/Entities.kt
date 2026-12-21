package com.termiusx.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

enum class ConnectionProtocol(val label: String, val defaultPort: Int) {
    SSH("SSH", 22),
    RESILIENT_SSH("Resilient SSH", 22),
    TELNET("Telnet", 23),
    LOCAL("Local Shell", 0)
}

enum class KeychainEntryType {
    SSH_KEY,
    PASSWORD,
    HARDWARE_KEY
}

enum class ProxyType {
    NONE,
    HTTP,
    SOCKS5
}

enum class PortForwardType(val label: String, val flag: String) {
    LOCAL("Local", "-L"),
    REMOTE("Remote", "-R"),
    DYNAMIC("Dynamic SOCKS5", "-D")
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "host_groups")
data class HostGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String = "folder",
    val parentGroupId: Long? = null,
    val defaultUsername: String = "",
    val defaultPort: Int? = null,
    val defaultKeychainId: Long? = null,
    val defaultJumpHostId: Long? = null,
    val defaultEnvVars: String = "",
    val defaultStartupSnippetId: Long? = null,
    val defaultThemeId: String = "",
    val isExpanded: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val address: String,
    val port: Int? = null,
    val protocol: String = ConnectionProtocol.SSH.name,
    val username: String = "",
    val encryptedPassword: String = "",
    val keychainId: Long? = null,
    val groupId: Long? = null,
    val jumpHostId: Long? = null,
    val proxyType: String = ProxyType.NONE.name,
    val proxyHost: String = "",
    val proxyPort: Int = 1080,
    val proxyUsername: String = "",
    val encryptedProxyPassword: String = "",
    val envVars: String = "",
    val startupSnippetId: Long? = null,
    val themeId: String = "",
    val fontSizeSp: Float? = null,
    val keepAliveSeconds: Int = 30,
    val agentForwarding: Boolean = false,
    val tags: String = "",
    val notes: String = "",
    val osIcon: String = "linux",
    val lastConnectedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val customColorHex: String = "",
    val compressionEnabled: Boolean = false,
    val legacyAlgorithms: Boolean = false,
    val connectTimeoutSec: Int = 15,
    val isFavorite: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "keychain_entries")
data class KeychainEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val entryType: String = KeychainEntryType.SSH_KEY.name,
    val username: String = "",
    val algorithm: String = "Ed25519",
    val publicKey: String = "",
    val fingerprintSha256: String = "",
    val encryptedSecret: String = "",
    val encryptedPassphrase: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val keystoreAlias: String = ""
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val command: String,
    val packageTag: String = "General",
    val runImmediately: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "port_forwards")
data class PortForwardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val type: String = PortForwardType.LOCAL.name,
    val bindHost: String = "127.0.0.1",
    val bindPort: Int,
    val targetHost: String = "127.0.0.1",
    val targetPort: Int = 80,
    val hostId: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val autoStart: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "known_hosts")
data class KnownHostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hostAddress: String,
    val port: Int,
    val keyType: String,
    val fingerprintSha256: String,
    val publicKeyBase64: String,
    val trustedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "session_logs")
data class SessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hostLabel: String,
    val hostAddress: String,
    val protocol: String,
    val startedAt: Long,
    val endedAt: Long,
    val transcript: String,
    val note: String = "",
    val isBookmarked: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val command: String,
    val hostId: Long? = null,
    val usedAt: Long = System.currentTimeMillis(),
    val useCount: Int = 1
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "recent_connections")
data class RecentConnectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val targetSpec: String,
    val protocol: String = ConnectionProtocol.SSH.name,
    val hostId: Long? = null,
    val connectedAt: Long = System.currentTimeMillis()
)
