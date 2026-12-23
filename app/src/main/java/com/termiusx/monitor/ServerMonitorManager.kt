package com.termiusx.monitor

import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.ssh.HostKeyVerificationPrompt
import com.termiusx.ssh.KeyboardInteractivePrompt
import com.termiusx.ssh.SshConnectionEngine
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Pooled live SSH server monitor manager.
 * Keeps persistent SSH sessions per host while Monitor is open so polling every 3s/5s/10s
 * runs in a single lightweight ChannelExec round-trip with zero re-handshake overhead.
 */
class ServerMonitorManager(
    private val repository: VaultRepository,
    private val defaultThemeIdProvider: () -> String,
    private val compressionProvider: () -> Boolean,
    private val keepAliveIntervalProvider: () -> Int,
    private val keepAliveMaxCountProvider: () -> Int,
    private val onVerifyHostKey: suspend (HostKeyVerificationPrompt) -> Boolean,
    private val onKeyboardInteractive: suspend (KeyboardInteractivePrompt) -> Array<String>?
) {
    private class ActiveMonitorSession(
        val chain: List<Session>,
        val primary: Session
    ) {
        fun isConnected(): Boolean = primary.isConnected
        fun close() {
            chain.asReversed().forEach { runCatching { it.disconnect() } }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessions = ConcurrentHashMap<Long, ActiveMonitorSession>()
    private val hostMutexes = ConcurrentHashMap<Long, Mutex>()
    private val previousCounters = ConcurrentHashMap<Long, RawTelemetryCounters>()

    private val _states = MutableStateFlow<Map<Long, MonitoredHostState>>(emptyMap())
    val states: StateFlow<Map<Long, MonitoredHostState>> = _states.asStateFlow()

    private val _refreshInterval = MutableStateFlow(MonitorRefreshInterval.SEC_3)
    val refreshInterval: StateFlow<MonitorRefreshInterval> = _refreshInterval.asStateFlow()

    private val _dockerStates = MutableStateFlow<Map<Long, DockerSnapshot>>(emptyMap())
    val dockerStates: StateFlow<Map<Long, DockerSnapshot>> = _dockerStates.asStateFlow()

    private val _processStates = MutableStateFlow<Map<Long, ProcessSnapshot>>(emptyMap())
    val processStates: StateFlow<Map<Long, ProcessSnapshot>> = _processStates.asStateFlow()

    private val _serviceStates = MutableStateFlow<Map<Long, ServicesSnapshot>>(emptyMap())
    val serviceStates: StateFlow<Map<Long, ServicesSnapshot>> = _serviceStates.asStateFlow()

    private val sessionConnectMutexes = ConcurrentHashMap<Long, Mutex>()

    private var pollingJob: Job? = null
    private var currentPolledHosts: List<HostEntity> = emptyList()

    fun setRefreshInterval(interval: MonitorRefreshInterval) {
        _refreshInterval.value = interval
        if (currentPolledHosts.isNotEmpty()) {
            restartPollingLoop(currentPolledHosts)
        }
    }

    private fun isMonitorableHost(host: HostEntity): Boolean =
        host.protocol == ConnectionProtocol.SSH.name || host.protocol == ConnectionProtocol.RESILIENT_SSH.name

    fun startMonitoring(hosts: List<HostEntity>) {
        val sshHosts = hosts.filter(::isMonitorableHost)
        currentPolledHosts = sshHosts
        val validIds = sshHosts.map { it.id }.toSet()

        // Ensure every SSH host has an entry and drop deleted hosts
        _states.update { current ->
            val next = LinkedHashMap<Long, MonitoredHostState>()
            for (host in sshHosts) {
                val existing = current[host.id]
                next[host.id] = existing?.copy(host = host) ?: MonitoredHostState(host = host)
            }
            next
        }

        // Clean up pooled sessions for hosts that were deleted
        sessions.keys.toList().filter { it !in validIds }.forEach { removedId ->
            sessions.remove(removedId)?.close()
            previousCounters.remove(removedId)
        }

        restartPollingLoop(sshHosts)
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun restartPollingLoop(hosts: List<HostEntity>) {
        pollingJob?.cancel()
        val intervalMs = _refreshInterval.value.millis ?: return
        if (hosts.isEmpty()) return

        pollingJob = scope.launch {
            while (isActive) {
                hosts.map { host ->
                    async { pollSingleHost(host) }
                }.awaitAll()
                delay(intervalMs)
            }
        }
    }

    fun refreshAll(hosts: List<HostEntity>) {
        val sshHosts = hosts.filter(::isMonitorableHost)
        currentPolledHosts = sshHosts
        scope.launch {
            sshHosts.map { host ->
                async { pollSingleHost(host) }
            }.awaitAll()
        }
    }

    fun refreshHost(host: HostEntity) {
        if (!isMonitorableHost(host)) return
        scope.launch {
            pollSingleHost(host)
        }
    }

    fun startMonitoringSingleHost(host: HostEntity) {
        if (!isMonitorableHost(host)) return
        currentPolledHosts = listOf(host)
        _states.update { current ->
            val next = current.toMutableMap()
            val existing = next[host.id]
            next[host.id] = existing?.copy(host = host) ?: MonitoredHostState(host = host)
            next
        }
        restartPollingLoop(listOf(host))
    }

    private suspend fun pollSingleHost(host: HostEntity) {
        val mutex = hostMutexes.getOrPut(host.id) { Mutex() }
        if (!mutex.tryLock()) return
        try {
            val prevState = _states.value[host.id]
            if (prevState?.snapshot == null) {
                updateState(host) {
                    it.copy(status = ServerConnStatus.CONNECTING, errorMessage = null)
                }
            }

            val session = getOrOpenSession(host)
            val rawOutput = execTelemetryScript(session.primary)
            val nowMs = System.currentTimeMillis()
            val parsed = ServerTelemetryParser.parseRawTelemetry(
                raw = rawOutput,
                timestampMs = nowMs,
                previousCounters = previousCounters[host.id],
                previousSnapshot = _states.value[host.id]?.snapshot
            )
            previousCounters[host.id] = parsed.counters

            updateState(host) {
                it.copy(
                    host = host,
                    status = ServerConnStatus.ONLINE,
                    snapshot = parsed.snapshot,
                    errorMessage = null,
                    lastUpdatedMs = nowMs
                )
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            // Drop stale pooled session so the next retry opens a fresh handshake
            sessions.remove(host.id)?.close()
            updateState(host) {
                it.copy(
                    host = host,
                    status = ServerConnStatus.ERROR,
                    errorMessage = SshConnectionEngine.formatConnectionError(t)
                )
            }
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun getOrOpenSession(host: HostEntity): ActiveMonitorSession {
        val mutex = sessionConnectMutexes.getOrPut(host.id) { Mutex() }
        return mutex.withLock {
            val existing = sessions[host.id]
            if (existing != null && existing.isConnected()) return@withLock existing
            existing?.close()
            sessions.remove(host.id)

            val fallbackTheme = defaultThemeIdProvider()
            val resolved = repository.resolveHostConfig(host, fallbackTheme)
            val (chain, primary) = SshConnectionEngine.openSshSessionChain(
                config = resolved,
                repository = repository,
                fallbackThemeId = fallbackTheme,
                defaultCompression = compressionProvider(),
                defaultKeepAliveIntervalSec = keepAliveIntervalProvider(),
                defaultKeepAliveMaxCount = keepAliveMaxCountProvider(),
                onVerifyHostKey = onVerifyHostKey,
                onKeyboardInteractive = onKeyboardInteractive
            )
            val fresh = ActiveMonitorSession(chain, primary)
            sessions.put(host.id, fresh)?.close()
            fresh
        }
    }

    private suspend fun execTelemetryScript(session: Session, timeoutMs: Long = 10_000L): String =
        execCommand(
            session = session,
            command = ServerTelemetryParser.TELEMETRY_COMMAND,
            timeoutMs = timeoutMs,
            allowEmpty = false,
            emptyErrorMessage = "No telemetry data returned by server."
        )

    private data class ExecResult(val stdout: String, val stderr: String, val exitCode: Int)

    private suspend fun execCommandRaw(
        session: Session,
        command: String,
        timeoutMs: Long = 18_000L
    ): ExecResult = withContext(Dispatchers.IO) {
        val channel = session.openChannel("exec") as ChannelExec
        channel.setCommand(command)
        channel.inputStream = null
        val stdoutBuf = ByteArrayOutputStream()
        val stderrBuf = ByteArrayOutputStream()
        channel.setErrStream(stderrBuf)
        val input = channel.inputStream
        try {
            channel.connect(8_000)
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(4096)
            val maxBytes = 2 * 1024 * 1024
            while (System.currentTimeMillis() < deadline) {
                if (input.available() > 0) {
                    val n = input.read(buf)
                    if (n > 0) {
                        val remaining = maxBytes - stdoutBuf.size()
                        if (remaining > 0) stdoutBuf.write(buf, 0, minOf(n, remaining))
                    } else if (n < 0) {
                        break
                    }
                } else if (channel.isClosed) {
                    while (input.available() > 0) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        val remaining = maxBytes - stdoutBuf.size()
                        if (remaining > 0) stdoutBuf.write(buf, 0, minOf(n, remaining))
                    }
                    break
                } else {
                    Thread.sleep(20)
                }
            }
            ExecResult(
                stdout = stdoutBuf.toString(Charsets.UTF_8.name()),
                stderr = stderrBuf.toString(Charsets.UTF_8.name()),
                exitCode = channel.exitStatus
            )
        } finally {
            runCatching { channel.disconnect() }
        }
    }

    private suspend fun execCommand(
        session: Session,
        command: String,
        timeoutMs: Long = 18_000L,
        allowEmpty: Boolean = true,
        emptyErrorMessage: String = "Command returned no output."
    ): String {
        val res = execCommandRaw(session, command, timeoutMs)
        if (!allowEmpty && res.stdout.isBlank()) {
            error(res.stderr.trim().ifBlank { emptyErrorMessage })
        }
        return res.stdout
    }

    fun refreshDocker(host: HostEntity) {
        if (!isMonitorableHost(host)) return
        scope.launch {
            _dockerStates.update { cur ->
                val base = cur[host.id] ?: DockerSnapshot()
                cur + (host.id to base.copy(isLoading = true, errorMessage = null))
            }
            try {
                val session = getOrOpenSession(host)
                val out = execCommand(session.primary, ServerOpsParsers.DOCKER_LIST_COMMAND, timeoutMs = 20_000L)
                val parsed = ServerOpsParsers.parseDockerOutput(out)
                _dockerStates.update { cur ->
                    cur + (host.id to DockerSnapshot(
                        runtime = parsed.runtime,
                        containers = parsed.containers,
                        isLoading = false,
                        isUnavailable = parsed.isUnavailable,
                        errorMessage = parsed.errorMessage,
                        lastUpdatedMs = System.currentTimeMillis()
                    ))
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                _dockerStates.update { cur ->
                    val base = cur[host.id] ?: DockerSnapshot()
                    cur + (host.id to base.copy(
                        isLoading = false,
                        errorMessage = SshConnectionEngine.formatConnectionError(t)
                    ))
                }
            }
        }
    }

    suspend fun runDockerAction(
        host: HostEntity,
        runtime: String,
        containerId: String,
        action: DockerAction
    ): Result<String> = runCatching {
        val cmd = ServerOpsParsers.buildDockerActionCommand(runtime, containerId, action)
        val session = getOrOpenSession(host)
        val res = execCommandRaw(session.primary, cmd, timeoutMs = 25_000L)
        val msg = (res.stdout + "\n" + res.stderr).trim()
        if (res.exitCode != 0 && res.exitCode != -1) {
            error(msg.ifBlank { "Docker ${action.label} failed (exit ${res.exitCode})." })
        }
        refreshDocker(host)
        msg.ifBlank { "${action.label} completed." }
    }

    suspend fun fetchDockerLogs(
        host: HostEntity,
        runtime: String,
        containerId: String,
        tailLines: Int = 200
    ): Result<String> = runCatching {
        val cmd = ServerOpsParsers.buildDockerLogsCommand(runtime, containerId, tailLines)
        val session = getOrOpenSession(host)
        val res = execCommandRaw(session.primary, cmd, timeoutMs = 20_000L)
        (res.stdout + if (res.stderr.isNotBlank()) "\n${res.stderr}" else "").trim()
            .ifBlank { "No log output available." }
    }

    fun refreshProcesses(host: HostEntity) {
        if (!isMonitorableHost(host)) return
        scope.launch {
            _processStates.update { cur ->
                val base = cur[host.id] ?: ProcessSnapshot()
                cur + (host.id to base.copy(isLoading = true, errorMessage = null))
            }
            try {
                val session = getOrOpenSession(host)
                val out = execCommand(session.primary, ServerOpsParsers.PROCESSES_COMMAND, timeoutMs = 15_000L)
                val parsed = ServerOpsParsers.parseProcessOutput(out)
                _processStates.update { cur ->
                    cur + (host.id to ProcessSnapshot(
                        processes = parsed,
                        isLoading = false,
                        errorMessage = null,
                        lastUpdatedMs = System.currentTimeMillis()
                    ))
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                _processStates.update { cur ->
                    val base = cur[host.id] ?: ProcessSnapshot()
                    cur + (host.id to base.copy(
                        isLoading = false,
                        errorMessage = SshConnectionEngine.formatConnectionError(t)
                    ))
                }
            }
        }
    }

    suspend fun killProcess(host: HostEntity, pid: Int, force: Boolean): Result<String> = runCatching {
        val cmd = ServerOpsParsers.buildKillCommand(pid, force)
        val session = getOrOpenSession(host)
        val res = execCommandRaw(session.primary, cmd, timeoutMs = 12_000L)
        val msg = (res.stdout + "\n" + res.stderr).trim()
        if (res.exitCode != 0 && res.exitCode != -1) {
            error(msg.ifBlank { "Could not kill PID $pid (permission denied or exited)." })
        }
        refreshProcesses(host)
        if (force) "Sent SIGKILL to PID $pid." else "Sent SIGTERM to PID $pid."
    }

    fun refreshServices(host: HostEntity) {
        if (!isMonitorableHost(host)) return
        scope.launch {
            _serviceStates.update { cur ->
                val base = cur[host.id] ?: ServicesSnapshot()
                cur + (host.id to base.copy(isLoading = true, errorMessage = null))
            }
            try {
                val session = getOrOpenSession(host)
                val out = execCommand(session.primary, ServerOpsParsers.SYSTEMD_LIST_COMMAND, timeoutMs = 18_000L)
                val parsed = ServerOpsParsers.parseSystemdOutput(out)
                _serviceStates.update { cur ->
                    cur + (host.id to ServicesSnapshot(
                        services = parsed.services,
                        isLoading = false,
                        isUnavailable = parsed.isUnavailable,
                        errorMessage = null,
                        lastUpdatedMs = System.currentTimeMillis()
                    ))
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                _serviceStates.update { cur ->
                    val base = cur[host.id] ?: ServicesSnapshot()
                    cur + (host.id to base.copy(
                        isLoading = false,
                        errorMessage = SshConnectionEngine.formatConnectionError(t)
                    ))
                }
            }
        }
    }

    suspend fun runServiceAction(host: HostEntity, unit: String, action: ServiceAction): Result<String> = runCatching {
        val cmd = ServerOpsParsers.buildServiceActionCommand(unit, action)
        val session = getOrOpenSession(host)
        val res = execCommandRaw(session.primary, cmd, timeoutMs = 20_000L)
        val msg = (res.stdout + "\n" + res.stderr).trim()
        if (res.exitCode != 0 && res.exitCode != -1) {
            error(msg.ifBlank { "systemctl ${action.subcommand} failed (exit ${res.exitCode})." })
        }
        refreshServices(host)
        "$unit: ${action.label} completed."
    }

    suspend fun fetchServiceLogs(host: HostEntity, unit: String, lines: Int = 150): Result<String> = runCatching {
        val cmd = ServerOpsParsers.buildServiceLogsCommand(unit, lines)
        val session = getOrOpenSession(host)
        val res = execCommandRaw(session.primary, cmd, timeoutMs = 18_000L)
        (res.stdout + if (res.stderr.isNotBlank()) "\n${res.stderr}" else "").trim()
            .ifBlank { "No journal entries found for $unit." }
    }

    suspend fun runPowerAction(host: HostEntity, action: ServerPowerAction): Result<String> = runCatching {
        val session = getOrOpenSession(host)
        val res = execCommandRaw(session.primary, action.command, timeoutMs = 12_000L)
        val msg = (res.stdout + "\n" + res.stderr).trim()
        if (!action.isDestructive && res.exitCode != 0 && res.exitCode != -1) {
            error(msg.ifBlank { "${action.label} failed (requires root or passwordless sudo)." })
        }
        when (action) {
            ServerPowerAction.REBOOT -> "Reboot command sent to ${host.label.ifBlank { host.address }}."
            ServerPowerAction.SHUTDOWN -> "Shutdown command sent to ${host.label.ifBlank { host.address }}."
            ServerPowerAction.DROP_CACHES -> "RAM page caches flushed."
            ServerPowerAction.SYNC_DISKS -> "Filesystems synced."
        }
    }

    private fun updateState(host: HostEntity, transform: (MonitoredHostState) -> MonitoredHostState) {
        _states.update { current ->
            val next = current.toMutableMap()
            val base = next[host.id] ?: MonitoredHostState(host = host)
            next[host.id] = transform(base)
            next
        }
    }

    fun releaseAll() {
        stopPolling()
        sessions.values.toList().forEach { it.close() }
        sessions.clear()
        previousCounters.clear()
    }

    fun shutdown() {
        releaseAll()
        scope.cancel()
    }
}
