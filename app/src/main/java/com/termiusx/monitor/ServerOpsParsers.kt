package com.termiusx.monitor

import java.util.Locale

object ServerOpsParsers {

    const val DOCKER_SEP = "---TERMIUSX_DKR_SEP---"
    const val DOCKER_FIELD_SEP = "\t"

    private val CONTAINER_ID_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9_.-]{0,127}$")
    private val SERVICE_UNIT_REGEX = Regex("^[a-zA-Z0-9@_.:\\-]{1,200}$")
    private val MAC_CLEAN_REGEX = Regex("^[0-9A-Fa-f]{12}$")

    fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    fun isValidContainerId(id: String): Boolean = CONTAINER_ID_REGEX.matches(id.trim())

    fun isValidServiceUnit(unit: String): Boolean = SERVICE_UNIT_REGEX.matches(unit.trim())

    fun normalizeMacAddress(raw: String): String? {
        val hex = raw.trim().replace(":", "").replace("-", "").replace(".", "").replace(" ", "")
        if (!MAC_CLEAN_REGEX.matches(hex)) return null
        return hex.uppercase(Locale.US).chunked(2).joinToString(":")
    }

    fun parseMacBytes(raw: String): ByteArray? {
        val normalized = normalizeMacAddress(raw) ?: return null
        val parts = normalized.split(":")
        if (parts.size != 6) return null
        return ByteArray(6) { idx -> parts[idx].toInt(16).toByte() }
    }

    /**
     * Single POSIX command that prefers docker and falls back to podman.
     * Emits: runtime \n SEP \n ps_output \n SEP \n stats_output
     */
    val DOCKER_LIST_COMMAND: String =
        "RT=''; " +
            "if command -v docker >/dev/null 2>&1; then RT=docker; " +
            "elif command -v podman >/dev/null 2>&1; then RT=podman; " +
            "else echo 'UNAVAILABLE'; exit 0; fi; " +
            "echo \"\$RT\"; " +
            "echo '$DOCKER_SEP'; " +
            "\$RT ps -a --format '{{.ID}}\t{{.Names}}\t{{.Image}}\t{{.State}}\t{{.Status}}\t{{.Ports}}' 2>&1; " +
            "echo '$DOCKER_SEP'; " +
            "\$RT stats --no-stream --format '{{.ID}}\t{{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}\t{{.MemPerc}}\t{{.NetIO}}\t{{.BlockIO}}\t{{.PIDs}}' 2>/dev/null || true"

    fun buildDockerActionCommand(runtime: String, containerId: String, action: DockerAction): String {
        val safeRuntime = if (runtime == "podman") "podman" else "docker"
        require(isValidContainerId(containerId)) { "Invalid container ID." }
        return "$safeRuntime ${action.subcommand} ${shellQuote(containerId)} 2>&1"
    }

    fun buildDockerLogsCommand(runtime: String, containerId: String, tailLines: Int = 200): String {
        val safeRuntime = if (runtime == "podman") "podman" else "docker"
        require(isValidContainerId(containerId)) { "Invalid container ID." }
        val lines = tailLines.coerceIn(20, 1000)
        return "$safeRuntime logs --tail $lines ${shellQuote(containerId)} 2>&1"
    }

    val PROCESSES_COMMAND: String =
        "ps -eo pid=,ppid=,user=,pcpu=,pmem=,rss=,stat=,comm=,args= --sort=-pcpu 2>/dev/null | head -n 160 " +
            "|| ps -eo pid,ppid,user,pcpu,pmem,rss,stat,comm,args 2>/dev/null | tail -n +2 | head -n 160"

    fun buildKillCommand(pid: Int, force: Boolean): String {
        require(pid > 0) { "Invalid PID." }
        val sig = if (force) "-9" else "-15"
        return "(kill $sig $pid 2>&1 || (command -v sudo >/dev/null 2>&1 && sudo -n kill $sig $pid 2>&1))"
    }

    val SYSTEMD_LIST_COMMAND: String =
        "if ! command -v systemctl >/dev/null 2>&1; then echo 'UNAVAILABLE'; exit 0; fi; " +
            "systemctl list-units --type=service --all --no-pager --no-legend --plain 2>&1"

    fun buildServiceActionCommand(unit: String, action: ServiceAction): String {
        require(isValidServiceUnit(unit)) { "Invalid service unit name." }
        val quoted = shellQuote(unit)
        return "((command -v sudo >/dev/null 2>&1 && [ \"\$(id -u)\" != \"0\" ] && sudo -n systemctl ${action.subcommand} $quoted 2>&1) " +
            "|| systemctl ${action.subcommand} $quoted 2>&1)"
    }

    fun buildServiceLogsCommand(unit: String, lines: Int = 150): String {
        require(isValidServiceUnit(unit)) { "Invalid service unit name." }
        val quoted = shellQuote(unit)
        val count = lines.coerceIn(20, 500)
        return "journalctl -u $quoted -n $count --no-pager 2>&1 || " +
            "(command -v sudo >/dev/null 2>&1 && sudo -n journalctl -u $quoted -n $count --no-pager 2>&1)"
    }

    data class DockerParseResult(
        val runtime: String,
        val containers: List<DockerContainerItem>,
        val isUnavailable: Boolean = false,
        val errorMessage: String? = null
    )

    fun parseDockerOutput(raw: String): DockerParseResult {
        val trimmed = raw.trim()
        if (trimmed == "UNAVAILABLE") {
            return DockerParseResult(runtime = "docker", containers = emptyList(), isUnavailable = true)
        }
        val parts = raw.split(DOCKER_SEP).map { it.trim() }
        val runtime = parts.getOrNull(0)?.lineSequence()?.firstOrNull()?.trim().orEmpty().ifBlank { "docker" }
        val psRaw = parts.getOrNull(1).orEmpty()
        val statsRaw = parts.getOrNull(2).orEmpty()

        if (psRaw.contains("permission denied", ignoreCase = true) ||
            psRaw.contains("Cannot connect to the Docker daemon", ignoreCase = true) ||
            psRaw.contains("Is the docker daemon running", ignoreCase = true)
        ) {
            return DockerParseResult(
                runtime = runtime,
                containers = emptyList(),
                errorMessage = psRaw.lineSequence().firstOrNull()?.trim().orEmpty()
            )
        }

        val statsById = mutableMapOf<String, StatsRow>()
        val statsByName = mutableMapOf<String, StatsRow>()
        for (line in statsRaw.lineSequence()) {
            val cols = line.split(DOCKER_FIELD_SEP)
            if (cols.size < 5) continue
            val id = cols[0].trim()
            val name = cols[1].trim()
            val row = StatsRow(
                cpuPercent = parsePercentValue(cols[2]),
                memUsageText = cols[3].trim(),
                memPercent = parsePercentValue(cols[4]),
                netIoText = cols.getOrNull(5)?.trim().orEmpty(),
                blockIoText = cols.getOrNull(6)?.trim().orEmpty(),
                pids = cols.getOrNull(7)?.trim()?.toIntOrNull() ?: 0
            )
            if (id.isNotBlank()) {
                statsById[id] = row
                if (id.length >= 12) statsById[id.take(12)] = row
            }
            if (name.isNotBlank()) statsByName[name] = row
        }

        val containers = mutableListOf<DockerContainerItem>()
        for (line in psRaw.lineSequence()) {
            val cols = line.split(DOCKER_FIELD_SEP)
            if (cols.size < 5) continue
            val id = cols[0].trim()
            val name = cols[1].trim()
            val image = cols[2].trim()
            val state = cols[3].trim()
            val statusText = cols[4].trim()
            val ports = cols.getOrNull(5)?.trim().orEmpty()
            if (id.isBlank()) continue
            val stats = statsById[id] ?: statsById[id.take(12)] ?: statsByName[name]
            containers.add(
                DockerContainerItem(
                    id = id,
                    name = name.ifBlank { id.take(12) },
                    image = image,
                    state = state,
                    statusText = statusText,
                    ports = ports,
                    cpuPercent = stats?.cpuPercent ?: 0f,
                    memUsageText = stats?.memUsageText.orEmpty(),
                    memPercent = stats?.memPercent ?: 0f,
                    netIoText = stats?.netIoText.orEmpty(),
                    blockIoText = stats?.blockIoText.orEmpty(),
                    pids = stats?.pids ?: 0
                )
            )
        }

        return DockerParseResult(
            runtime = runtime,
            containers = containers.sortedWith(
                compareByDescending<DockerContainerItem> { it.isRunning }
                    .thenBy { it.name.lowercase(Locale.US) }
            )
        )
    }

    private data class StatsRow(
        val cpuPercent: Float,
        val memUsageText: String,
        val memPercent: Float,
        val netIoText: String,
        val blockIoText: String,
        val pids: Int
    )

    private fun parsePercentValue(raw: String): Float =
        raw.trim().removeSuffix("%").replace(",", ".").toFloatOrNull()?.coerceIn(0f, 10000f) ?: 0f

    fun parseProcessOutput(raw: String): List<ProcessItem> {
        val list = mutableListOf<ProcessItem>()
        val lineRegex = Regex("^\\s*(\\d+)\\s+(\\d+)\\s+(\\S+)\\s+([\\d.,]+)\\s+([\\d.,]+)\\s+(\\d+)\\s+(\\S+)\\s+(\\S+)\\s*(.*)$")
        for (line in raw.lineSequence()) {
            val match = lineRegex.matchEntire(line) ?: continue
            val pid = match.groupValues[1].toIntOrNull() ?: continue
            val ppid = match.groupValues[2].toIntOrNull() ?: 0
            val user = match.groupValues[3]
            val cpu = match.groupValues[4].replace(",", ".").toFloatOrNull() ?: 0f
            val mem = match.groupValues[5].replace(",", ".").toFloatOrNull() ?: 0f
            val rssKb = match.groupValues[6].toLongOrNull() ?: 0L
            val state = match.groupValues[7]
            val comm = match.groupValues[8]
            val args = match.groupValues[9].trim().ifBlank { comm }
            list.add(
                ProcessItem(
                    pid = pid,
                    ppid = ppid,
                    user = user,
                    cpuPercent = cpu,
                    memPercent = mem,
                    rssKb = rssKb,
                    state = state,
                    command = comm,
                    args = args
                )
            )
        }
        return list
    }

    data class ServicesParseResult(
        val services: List<SystemdServiceItem>,
        val isUnavailable: Boolean = false
    )

    fun parseSystemdOutput(raw: String): ServicesParseResult {
        val trimmed = raw.trim()
        if (trimmed == "UNAVAILABLE") {
            return ServicesParseResult(services = emptyList(), isUnavailable = true)
        }
        val list = mutableListOf<SystemdServiceItem>()
        val lineRegex = Regex("^\\s*([●*\\s]*)(\\S+\\.service)\\s+(\\S+)\\s+(\\S+)\\s+(\\S+)\\s*(.*)$")
        for (line in raw.lineSequence()) {
            val match = lineRegex.matchEntire(line) ?: continue
            val unit = match.groupValues[2].trim()
            val load = match.groupValues[3].trim()
            val active = match.groupValues[4].trim()
            val sub = match.groupValues[5].trim()
            val desc = match.groupValues[6].trim()
            list.add(
                SystemdServiceItem(
                    unit = unit,
                    loadState = load,
                    activeState = active,
                    subState = sub,
                    description = desc
                )
            )
        }
        return ServicesParseResult(
            services = list.sortedWith(
                compareByDescending<SystemdServiceItem> { it.isFailed }
                    .thenByDescending { it.isActive }
                    .thenBy { it.unit.lowercase(Locale.US) }
            )
        )
    }

    fun encodeWolConfigs(map: Map<Long, WolHostConfig>): String =
        map.entries
            .filter { it.value.macAddress.isNotBlank() }
            .joinToString("\n") { (hostId, cfg) ->
                "$hostId|${cfg.macAddress}|${cfg.broadcastIp}|${cfg.port}"
            }

    fun decodeWolConfigs(raw: String): Map<Long, WolHostConfig> {
        if (raw.isBlank()) return emptyMap()
        val result = linkedMapOf<Long, WolHostConfig>()
        for (line in raw.lineSequence()) {
            val parts = line.trim().split("|")
            if (parts.size < 2) continue
            val hostId = parts[0].toLongOrNull() ?: continue
            val mac = normalizeMacAddress(parts[1]) ?: continue
            val broadcast = parts.getOrNull(2)?.trim().orEmpty().ifBlank { "255.255.255.255" }
            val port = parts.getOrNull(3)?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 9
            result[hostId] = WolHostConfig(macAddress = mac, broadcastIp = broadcast, port = port)
        }
        return result
    }
}
