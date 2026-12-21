package com.termiusx.ssh

import android.net.Uri
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity

data class ParsedTargetSpec(
    val username: String,
    val address: String,
    val port: Int,
    val protocol: ConnectionProtocol
)

object SshConfigParser {
    private val variableRegex = Regex("""\{\{\s*([A-Za-z0-9_.\-]+)\s*\}\}""")

    /**
     * Parses OpenSSH ~/.ssh/config text into HostEntity entries (skips wildcard-only patterns like `*`).
     */
    fun parseSshConfig(rawConfig: String): List<HostEntity> {
        val result = mutableListOf<HostEntity>()
        var aliases = emptyList<String>()
        var hostName = ""
        var user = ""
        var port: Int? = null
        var forwardAgent = false
        var compression = false
        var keepAlive = 30
        var timeout = 15

        fun flushCurrent() {
            val concreteAliases = aliases.filter { !it.contains('*') && !it.contains('?') && it.isNotBlank() }
            if (concreteAliases.isEmpty()) return
            concreteAliases.forEach { alias ->
                val resolvedAddr = hostName.ifBlank { alias }
                result.add(
                    HostEntity(
                        label = alias,
                        address = resolvedAddr,
                        port = port,
                        protocol = ConnectionProtocol.SSH.name,
                        username = user,
                        keepAliveSeconds = keepAlive,
                        agentForwarding = forwardAgent,
                        compressionEnabled = compression,
                        connectTimeoutSec = timeout,
                        tags = "ssh-config"
                    )
                )
            }
        }

        rawConfig.lines().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            val sepIdx = line.indexOfFirst { it.isWhitespace() || it == '=' }
            if (sepIdx <= 0) return@forEach
            val key = line.substring(0, sepIdx).trim().lowercase()
            val value = line.substring(sepIdx + 1).trim().trimStart('=').trim()
            when (key) {
                "host" -> {
                    flushCurrent()
                    aliases = value.split(Regex("\\s+")).filter { it.isNotBlank() }
                    hostName = ""
                    user = ""
                    port = null
                    forwardAgent = false
                    compression = false
                    keepAlive = 30
                    timeout = 15
                }
                "hostname" -> hostName = value
                "user" -> user = value
                "port" -> port = value.toIntOrNull()?.takeIf { it in 1..65535 }
                "forwardagent" -> forwardAgent = value.equals("yes", true)
                "compression" -> compression = value.equals("yes", true)
                "serveraliveinterval" -> keepAlive = value.toIntOrNull()?.coerceIn(10, 600) ?: 30
                "connecttimeout" -> timeout = value.toIntOrNull()?.coerceIn(5, 120) ?: 15
            }
        }
        flushCurrent()
        return result
    }

    /**
     * Exports saved SSH hosts into a clean OpenSSH ~/.ssh/config file.
     */
    fun exportSshConfig(hosts: List<HostEntity>): String = buildString {
        appendLine("# Exported from TermiusX")
        appendLine()
        hosts.filter {
            it.protocol == ConnectionProtocol.SSH.name || it.protocol == ConnectionProtocol.RESILIENT_SSH.name
        }.forEach { host ->
            val alias = host.label.ifBlank { host.address }.replace(Regex("\\s+"), "-")
            appendLine("Host $alias")
            appendLine("    HostName ${host.address}")
            if (host.username.isNotBlank()) appendLine("    User ${host.username}")
            host.port?.let { appendLine("    Port $it") }
            if (host.agentForwarding) appendLine("    ForwardAgent yes")
            if (host.compressionEnabled) appendLine("    Compression yes")
            if (host.keepAliveSeconds > 0) appendLine("    ServerAliveInterval ${host.keepAliveSeconds}")
            if (host.connectTimeoutSec != 15) appendLine("    ConnectTimeout ${host.connectTimeoutSec}")
            appendLine()
        }
    }

    /**
     * Extracts unique {{variable}} names from a snippet command.
     */
    fun extractSnippetVariables(command: String): List<String> =
        variableRegex.findAll(command).map { it.groupValues[1] }.distinct().toList()

    /**
     * Replaces {{variable}} placeholders with user-provided values.
     */
    fun interpolateSnippetVariables(command: String, values: Map<String, String>): String =
        variableRegex.replace(command) { match ->
            val key = match.groupValues[1]
            values[key] ?: match.value
        }

    /**
     * Parses CLI-style (`ssh user@host -p 2222`, `telnet host 23`) or standard `user@host:port` / `[ipv6]:port`.
     */
    fun parseQuickTarget(rawSpec: String, fallbackProtocol: ConnectionProtocol): ParsedTargetSpec {
        var cleaned = rawSpec.trim()
        var protocol = fallbackProtocol
        when {
            cleaned.startsWith("ssh ", ignoreCase = true) -> {
                protocol = ConnectionProtocol.SSH
                cleaned = cleaned.drop(4).trim()
            }
            cleaned.startsWith("telnet ", ignoreCase = true) -> {
                protocol = ConnectionProtocol.TELNET
                cleaned = cleaned.drop(7).trim()
            }
        }

        // Extract optional `-p 2222` flag
        var flagPort: Int? = null
        val portFlagRegex = Regex("""(?:\s|^)-p\s*(\d{1,5})(?:\s|$)""")
        portFlagRegex.find(cleaned)?.let { match ->
            flagPort = match.groupValues[1].toIntOrNull()?.takeIf { it in 1..65535 }
            cleaned = cleaned.removeRange(match.range).trim()
        }

        // Telnet `host port` space form
        if (protocol == ConnectionProtocol.TELNET && flagPort == null && cleaned.contains(' ')) {
            val parts = cleaned.split(Regex("\\s+"))
            if (parts.size == 2 && parts[1].toIntOrNull() != null) {
                cleaned = parts[0]
                flagPort = parts[1].toIntOrNull()
            }
        }

        val userPart = if (cleaned.contains("@")) cleaned.substringBefore("@") else "root"
        val hostAndPort = if (cleaned.contains("@")) cleaned.substringAfter("@") else cleaned
        val (hostAddr, parsedPort) = when {
            hostAndPort.startsWith("[") -> {
                val closeIdx = hostAndPort.indexOf(']')
                if (closeIdx > 1) {
                    val addr = hostAndPort.substring(1, closeIdx)
                    val rest = hostAndPort.substring(closeIdx + 1)
                    val p = if (rest.startsWith(":")) rest.drop(1).toIntOrNull() else null
                    addr to p
                } else {
                    hostAndPort.trim('[', ']') to null
                }
            }
            hostAndPort.count { it == ':' } > 1 -> hostAndPort to null
            hostAndPort.contains(":") -> {
                hostAndPort.substringBefore(":") to hostAndPort.substringAfter(":").toIntOrNull()
            }
            else -> hostAndPort to null
        }

        val effectivePort = flagPort ?: parsedPort ?: protocol.defaultPort
        return ParsedTargetSpec(
            username = userPart.ifBlank { "root" },
            address = hostAddr.trim(),
            port = effectivePort,
            protocol = protocol
        )
    }

    /**
     * Parses `ssh://user@host:port` or `telnet://host:port` deep link URIs.
     */
    fun parseDeepLinkUri(uri: Uri): ParsedTargetSpec? {
        val scheme = uri.scheme?.lowercase() ?: return null
        val protocol = when (scheme) {
            "ssh" -> ConnectionProtocol.SSH
            "telnet" -> ConnectionProtocol.TELNET
            else -> return null
        }
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val user = uri.userInfo?.substringBefore(':')?.takeIf { it.isNotBlank() } ?: "root"
        val port = uri.port.takeIf { it in 1..65535 } ?: protocol.defaultPort
        return ParsedTargetSpec(
            username = user,
            address = host,
            port = port,
            protocol = protocol
        )
    }
}
