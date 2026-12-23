package com.termiusx.terminal

import com.termiusx.data.local.HostEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ssh.SshConnectionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class MultiHostExecDelegate(
    private val scope: CoroutineScope,
    private val repository: VaultRepository,
    private val compressionProvider: () -> Boolean,
    private val keepAliveIntervalProvider: () -> Int,
    private val keepAliveMaxCountProvider: () -> Int,
    private val onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
    private val onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>?
) {
    private val _multiHostResults = MutableStateFlow<List<MultiHostExecResult>>(emptyList())
    val multiHostResults: StateFlow<List<MultiHostExecResult>> = _multiHostResults.asStateFlow()

    private val _isRunningMultiHost = MutableStateFlow(false)
    val isRunningMultiHost: StateFlow<Boolean> = _isRunningMultiHost.asStateFlow()

    fun clearResults() {
        _multiHostResults.value = emptyList()
    }

    fun runSnippetOnHosts(hosts: List<HostEntity>, command: String, defaultThemeId: String) {
        if (hosts.isEmpty() || command.isBlank()) return
        _isRunningMultiHost.value = true
        _multiHostResults.value = hosts.map { h ->
            MultiHostExecResult(
                hostId = h.id,
                hostLabel = h.label.ifBlank { h.address },
                hostAddress = h.address,
                status = MultiHostExecStatus.RUNNING
            )
        }
        scope.launch {
            try {
                hosts.map { host ->
                    async(Dispatchers.IO) {
                        try {
                            val resolved = repository.resolveHostConfig(host, defaultThemeId)
                            val exec = SshConnectionEngine.execCommandOnHost(
                                config = resolved,
                                repository = repository,
                                fallbackThemeId = defaultThemeId,
                                command = command,
                                defaultCompression = compressionProvider(),
                                defaultKeepAliveIntervalSec = keepAliveIntervalProvider(),
                                defaultKeepAliveMaxCount = keepAliveMaxCountProvider(),
                                onVerifyHostKey = onVerifyHostKey,
                                onKeyboardInteractive = onKeyboardInteractive
                            )
                            updateResult(host.id) {
                                it.copy(
                                    status = if (exec.exitCode == 0) MultiHostExecStatus.SUCCESS else MultiHostExecStatus.FAILED,
                                    exitCode = exec.exitCode,
                                    stdout = exec.stdout,
                                    stderr = exec.stderr
                                )
                            }
                        } catch (t: Throwable) {
                            updateResult(host.id) {
                                it.copy(
                                    status = MultiHostExecStatus.FAILED,
                                    errorMessage = SshConnectionEngine.formatConnectionError(t)
                                )
                            }
                        }
                    }
                }.awaitAll()
            } finally {
                _isRunningMultiHost.value = false
            }
        }
    }

    private fun updateResult(hostId: Long, transform: (MultiHostExecResult) -> MultiHostExecResult) {
        _multiHostResults.update { list -> list.map { if (it.hostId == hostId) transform(it) else it } }
    }
}
