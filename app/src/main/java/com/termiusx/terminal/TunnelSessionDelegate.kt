package com.termiusx.terminal

import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.ssh.ActiveTunnelHandle
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ssh.SshConnectionEngine
import com.termiusx.ssh.TunnelEngine
import com.jcraft.jsch.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

internal class TunnelSessionDelegate(
    private val scope: CoroutineScope,
    private val repository: VaultRepository,
    private val compressionProvider: () -> Boolean,
    private val keepAliveIntervalProvider: () -> Int,
    private val keepAliveMaxCountProvider: () -> Int,
    private val onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
    private val onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>?,
    private val onStateChanged: () -> Unit
) {
    private val _activeTunnels = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val activeTunnels: StateFlow<Map<Long, Boolean>> = _activeTunnels.asStateFlow()

    private val tunnelHandles = ConcurrentHashMap<Long, ActiveTunnelHandle>()
    private val startingTunnels = ConcurrentHashMap.newKeySet<Long>()

    fun activeCount(): Int = _activeTunnels.value.count { it.value }

    fun launchAutoStartTunnels(hostId: Long, defaultThemeId: String) {
        scope.launch {
            val rules = repository.getAutoStartTunnelsForHost(hostId)
            rules.forEach { rule ->
                if (!tunnelHandles.containsKey(rule.id) && rule.id !in startingTunnels) {
                    toggleTunnel(rule, defaultThemeId) {}
                }
            }
        }
    }

    fun toggleTunnel(rule: PortForwardEntity, defaultThemeId: String, onError: (String) -> Unit) {
        val existing = tunnelHandles[rule.id]
        if (existing != null) {
            tunnelHandles.remove(rule.id)
            _activeTunnels.update { it - rule.id }
            onStateChanged()
            scope.launch { existing.stop() }
            return
        }

        // Prevent duplicate concurrent starts if user taps switch twice rapidly
        if (!startingTunnels.add(rule.id)) return

        scope.launch {
            var openedChain: List<Session>? = null
            try {
                val host = repository.getHostById(rule.hostId)
                    ?: error("Parent SSH host not found")
                val resolved = repository.resolveHostConfig(host, defaultThemeId)
                val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                    config = resolved,
                    repository = repository,
                    fallbackThemeId = defaultThemeId,
                    defaultCompression = compressionProvider(),
                    defaultKeepAliveIntervalSec = keepAliveIntervalProvider(),
                    defaultKeepAliveMaxCount = keepAliveMaxCountProvider(),
                    onVerifyHostKey = onVerifyHostKey,
                    onKeyboardInteractive = onKeyboardInteractive
                )
                openedChain = chain
                val handle = TunnelEngine.startTunnel(
                    rule = rule,
                    sessionsChain = chain,
                    primarySession = primary,
                    onSessionDropped = {
                        val removed = tunnelHandles.remove(rule.id)
                        if (removed != null) {
                            runCatching { removed.stop() }
                            _activeTunnels.update { it - rule.id }
                            onStateChanged()
                        }
                    }
                )
                tunnelHandles[rule.id] = handle
                _activeTunnels.update { it + (rule.id to true) }
                onStateChanged()
            } catch (t: Throwable) {
                // Clean up SSH session chain if bind/forwarding failed after SSH connect
                openedChain?.asReversed()?.forEach { runCatching { it.disconnect() } }
                withContext(Dispatchers.Main) {
                    onError(SshConnectionEngine.formatConnectionError(t))
                }
            } finally {
                startingTunnels.remove(rule.id)
            }
        }
    }

    fun drainAllHandles(): List<ActiveTunnelHandle> {
        val activeHandles = tunnelHandles.values.toList()
        tunnelHandles.clear()
        startingTunnels.clear()
        _activeTunnels.value = emptyMap()
        return activeHandles
    }
}
