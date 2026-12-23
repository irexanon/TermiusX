package com.termiusx.monitor

import java.util.Locale

object ServerTelemetryParser {

    const val SEPARATOR = "---TERMIUSX_MON_SEP---"
    private const val MAX_HISTORY_SAMPLES = 28

    /**
     * Single lightweight POSIX shell script executed over SSH ChannelExec.
     * Collects host info, uptime, loadavg, /proc/stat, /proc/meminfo, df -kP, /proc/diskstats,
     * /proc/net/dev, thermal zones, and CPU model without requiring any extra server package.
     */
    val TELEMETRY_COMMAND: String = listOf(
        "hostname 2>/dev/null || cat /etc/hostname 2>/dev/null || echo ''",
        "uname -rm 2>/dev/null || echo ''",
        "cat /etc/os-release 2>/dev/null | head -n 12 || echo ''",
        "cat /proc/uptime 2>/dev/null || echo ''",
        "cat /proc/loadavg 2>/dev/null || echo ''",
        "grep '^cpu' /proc/stat 2>/dev/null || echo ''",
        "cat /proc/meminfo 2>/dev/null || echo ''",
        "df -kP 2>/dev/null || df -k 2>/dev/null || echo ''",
        "cat /proc/diskstats 2>/dev/null || echo ''",
        "cat /proc/net/dev 2>/dev/null || echo ''",
        "for z in /sys/class/thermal/thermal_zone*; do [ -r \"\$z/temp\" ] && echo \"\$(cat \$z/type 2>/dev/null || basename \$z):\$(cat \$z/temp 2>/dev/null)\"; done 2>/dev/null || echo ''",
        "grep -m1 'model name' /proc/cpuinfo 2>/dev/null || grep -m1 'Model' /proc/cpuinfo 2>/dev/null || echo ''"
    ).joinToString("; echo '$SEPARATOR'; ")

    data class ParseResult(
        val snapshot: ServerSnapshot,
        val counters: RawTelemetryCounters
    )

    fun parseRawTelemetry(
        raw: String,
        timestampMs: Long,
        previousCounters: RawTelemetryCounters? = null,
        previousSnapshot: ServerSnapshot? = null
    ): ParseResult {
        val parts = raw.split(SEPARATOR).map { it.trim() }
        fun part(index: Int): String = parts.getOrNull(index).orEmpty()

        val hostname = part(0).lineSequence().firstOrNull()?.trim().orEmpty()
        val unameParts = part(1).split(Regex("\\s+")).filter { it.isNotBlank() }
        val kernel = unameParts.getOrNull(0).orEmpty()
        val arch = unameParts.getOrNull(1).orEmpty()

        val osName = parseOsPrettyName(part(2))
        val uptimeSec = parseUptimeSeconds(part(3))
        val (load1, load5, load15) = parseLoadAvg(part(4))

        val (cpuTotalTick, coreTicks) = parseProcStat(part(5))
        val modelName = parseCpuModel(part(11))
        val cpuMetrics = computeCpuMetrics(
            modelName = modelName,
            curTotal = cpuTotalTick,
            curCores = coreTicks,
            prevTotal = previousCounters?.cpuTotal,
            prevCores = previousCounters?.cpuCores
        )

        val memMetrics = parseMemInfo(part(6))
        val disks = parseDfOutput(part(7))

        val elapsedSec = if (previousCounters != null && timestampMs > previousCounters.timestampMs) {
            ((timestampMs - previousCounters.timestampMs) / 1000.0).coerceAtLeast(0.25)
        } else 0.0

        val curDiskTicks = parseDiskStats(part(8))
        val diskIo = computeDiskIo(curDiskTicks, previousCounters?.disks, elapsedSec)

        val curNetTicks = parseNetDev(part(9))
        val netStats = computeNetStats(curNetTicks, previousCounters?.net, elapsedSec)
        val totalRxBps = netStats.sumOf { it.rxSpeedBytesPerSec }
        val totalTxBps = netStats.sumOf { it.txSpeedBytesPerSec }

        val temps = parseThermalZones(part(10))

        val nextCpuHistory = appendHistory(previousSnapshot?.cpuHistory, cpuMetrics.totalPercent)
        val nextRxHistory = appendHistory(previousSnapshot?.netRxHistory, totalRxBps.toFloat())
        val nextTxHistory = appendHistory(previousSnapshot?.netTxHistory, totalTxBps.toFloat())

        val snapshot = ServerSnapshot(
            hostname = hostname,
            osName = osName,
            kernel = kernel,
            arch = arch,
            uptimeSeconds = uptimeSec,
            load1 = load1,
            load5 = load5,
            load15 = load15,
            cpu = cpuMetrics,
            memory = memMetrics,
            disks = disks,
            diskIo = diskIo,
            netInterfaces = netStats,
            totalRxBytesPerSec = totalRxBps,
            totalTxBytesPerSec = totalTxBps,
            temps = temps,
            cpuHistory = nextCpuHistory,
            netRxHistory = nextRxHistory,
            netTxHistory = nextTxHistory,
            sampledAtMs = timestampMs
        )

        val counters = RawTelemetryCounters(
            timestampMs = timestampMs,
            cpuTotal = cpuTotalTick,
            cpuCores = coreTicks,
            disks = curDiskTicks,
            net = curNetTicks
        )

        return ParseResult(snapshot, counters)
    }

    private fun appendHistory(prev: List<Float>?, value: Float): List<Float> {
        val base = prev.orEmpty() + value
        return if (base.size > MAX_HISTORY_SAMPLES) base.takeLast(MAX_HISTORY_SAMPLES) else base
    }

    private fun parseOsPrettyName(raw: String): String {
        val lines = raw.lineSequence().map { it.trim() }.toList()
        val pretty = lines.firstOrNull { it.startsWith("PRETTY_NAME=") }
            ?.substringAfter('=')
            ?.trim('"', '\'')
        if (!pretty.isNullOrBlank()) return pretty
        val name = lines.firstOrNull { it.startsWith("NAME=") }
            ?.substringAfter('=')
            ?.trim('"', '\'')
        val ver = lines.firstOrNull { it.startsWith("VERSION_ID=") }
            ?.substringAfter('=')
            ?.trim('"', '\'')
        return listOfNotNull(name, ver).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun parseUptimeSeconds(raw: String): Long {
        val firstToken = raw.trim().split(Regex("\\s+")).firstOrNull() ?: return 0L
        return firstToken.toDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: 0L
    }

    private fun parseLoadAvg(raw: String): Triple<Float, Float, Float> {
        val toks = raw.trim().split(Regex("\\s+"))
        return Triple(
            toks.getOrNull(0)?.toFloatOrNull() ?: 0f,
            toks.getOrNull(1)?.toFloatOrNull() ?: 0f,
            toks.getOrNull(2)?.toFloatOrNull() ?: 0f
        )
    }

    private fun parseCpuModel(raw: String): String {
        return raw.lineSequence()
            .firstOrNull { it.contains(':') }
            ?.substringAfter(':')
            ?.trim()
            .orEmpty()
    }

    private fun parseProcStat(raw: String): Pair<CpuTickSample?, Map<String, CpuTickSample>> {
        var totalSample: CpuTickSample? = null
        val cores = linkedMapOf<String, CpuTickSample>()
        for (line in raw.lineSequence()) {
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size < 5) continue
            val name = parts[0]
            if (!name.startsWith("cpu")) continue
            val sample = CpuTickSample(
                user = parts.getOrNull(1)?.toLongOrNull() ?: 0L,
                nice = parts.getOrNull(2)?.toLongOrNull() ?: 0L,
                system = parts.getOrNull(3)?.toLongOrNull() ?: 0L,
                idle = parts.getOrNull(4)?.toLongOrNull() ?: 0L,
                iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L,
                irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L,
                softirq = parts.getOrNull(7)?.toLongOrNull() ?: 0L,
                steal = parts.getOrNull(8)?.toLongOrNull() ?: 0L
            )
            if (name == "cpu") {
                totalSample = sample
            } else {
                cores[name] = sample
            }
        }
        return totalSample to cores
    }

    private fun computeCpuMetrics(
        modelName: String,
        curTotal: CpuTickSample?,
        curCores: Map<String, CpuTickSample>,
        prevTotal: CpuTickSample?,
        prevCores: Map<String, CpuTickSample>?
    ): CpuMetrics {
        fun calcUsage(cur: CpuTickSample, prev: CpuTickSample?): Float {
            if (prev == null) return 0f
            val dt = cur.total - prev.total
            if (dt <= 0L) return 0f
            val di = (cur.idleAll - prev.idleAll).coerceAtLeast(0L)
            return ((dt - di).toFloat() / dt.toFloat() * 100f).coerceIn(0f, 100f)
        }

        var totalPct = 0f
        var userPct = 0f
        var sysPct = 0f
        var iowaitPct = 0f
        if (curTotal != null && prevTotal != null) {
            val dt = curTotal.total - prevTotal.total
            if (dt > 0L) {
                totalPct = calcUsage(curTotal, prevTotal)
                userPct = ((curTotal.user + curTotal.nice - prevTotal.user - prevTotal.nice).coerceAtLeast(0L).toFloat() / dt.toFloat() * 100f).coerceIn(0f, 100f)
                sysPct = ((curTotal.system + curTotal.irq + curTotal.softirq - prevTotal.system - prevTotal.irq - prevTotal.softirq).coerceAtLeast(0L).toFloat() / dt.toFloat() * 100f).coerceIn(0f, 100f)
                iowaitPct = ((curTotal.iowait - prevTotal.iowait).coerceAtLeast(0L).toFloat() / dt.toFloat() * 100f).coerceIn(0f, 100f)
            }
        }

        val corePercents = curCores.entries
            .sortedBy { it.key.removePrefix("cpu").toIntOrNull() ?: Int.MAX_VALUE }
            .map { (name, sample) -> calcUsage(sample, prevCores?.get(name)) }

        return CpuMetrics(
            modelName = modelName,
            totalPercent = totalPct,
            userPercent = userPct,
            systemPercent = sysPct,
            iowaitPercent = iowaitPct,
            corePercents = corePercents,
            coreCount = curCores.size
        )
    }

    private fun parseMemInfo(raw: String): MemoryMetrics {
        val valuesKb = mutableMapOf<String, Long>()
        for (line in raw.lineSequence()) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim()
            val num = line.substring(colonIdx + 1).trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: continue
            valuesKb[key] = num
        }
        val totalKb = valuesKb["MemTotal"] ?: 0L
        val freeKb = valuesKb["MemFree"] ?: 0L
        val buffersKb = valuesKb["Buffers"] ?: 0L
        val cachedKb = ((valuesKb["Cached"] ?: 0L) + (valuesKb["SReclaimable"] ?: 0L) - (valuesKb["Shmem"] ?: 0L)).coerceAtLeast(0L)
        val availKb = valuesKb["MemAvailable"] ?: (freeKb + buffersKb + cachedKb)
        val usedKb = (totalKb - availKb).coerceAtLeast(0L)
        val swapTotalKb = valuesKb["SwapTotal"] ?: 0L
        val swapFreeKb = valuesKb["SwapFree"] ?: 0L
        val swapUsedKb = (swapTotalKb - swapFreeKb).coerceAtLeast(0L)

        return MemoryMetrics(
            totalBytes = totalKb * 1024L,
            usedBytes = usedKb * 1024L,
            freeBytes = freeKb.coerceAtLeast(0L) * 1024L,
            availableBytes = availKb.coerceAtLeast(0L) * 1024L,
            buffersBytes = buffersKb * 1024L,
            cachedBytes = cachedKb.coerceAtLeast(0L) * 1024L,
            swapTotalBytes = swapTotalKb * 1024L,
            swapUsedBytes = swapUsedKb * 1024L
        )
    }

    private fun parseDfOutput(raw: String): List<DiskMount> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size <= 1) return emptyList()
        val result = mutableListOf<DiskMount>()
        val seenMounts = mutableSetOf<String>()
        var wrappedFs: String? = null

        for (line in lines.drop(1)) {
            val cols = line.split(Regex("\\s+"))
            if (cols.size == 1) {
                wrappedFs = cols[0]
                continue
            }
            val effective = if (wrappedFs != null && cols.size >= 5) {
                val combined = listOf(wrappedFs) + cols
                wrappedFs = null
                combined
            } else {
                wrappedFs = null
                cols
            }
            if (effective.size < 6) continue
            val fs = effective[0]
            val totalKb = effective[1].toLongOrNull() ?: continue
            val usedKb = effective[2].toLongOrNull() ?: continue
            val availKb = effective[3].toLongOrNull() ?: continue
            val pctStr = effective[4].removeSuffix("%")
            val pct = pctStr.toFloatOrNull() ?: if (totalKb > 0L) (usedKb.toFloat() / totalKb * 100f) else 0f
            val mount = effective[5]

            if (totalKb <= 0L) continue
            if (!shouldIncludeFilesystem(fs, mount)) continue
            if (!seenMounts.add(mount)) continue

            result.add(
                DiskMount(
                    filesystem = fs,
                    mount = mount,
                    totalBytes = totalKb * 1024L,
                    usedBytes = usedKb * 1024L,
                    availBytes = availKb * 1024L,
                    usedPercent = pct.coerceIn(0f, 100f)
                )
            )
        }
        return result.sortedWith(compareBy<DiskMount> { if (it.mount == "/") 0 else 1 }.thenBy { it.mount })
    }

    private fun shouldIncludeFilesystem(fs: String, mount: String): Boolean {
        val fsLower = fs.lowercase(Locale.US)
        if (fsLower == "tmpfs" || fsLower == "devtmpfs" || fsLower == "overlay" || fsLower == "shm" || fsLower == "squashfs") {
            return false
        }
        if (mount.startsWith("/snap/") || mount.startsWith("/proc") || mount.startsWith("/sys") || mount.startsWith("/dev")) {
            return false
        }
        return fs.startsWith("/dev") || fs.startsWith("//") || mount == "/" || mount.startsWith("/mnt") || mount.startsWith("/home") || mount.startsWith("/data")
    }

    private fun parseDiskStats(raw: String): List<DiskTickSample> {
        val list = mutableListOf<DiskTickSample>()
        for (line in raw.lineSequence()) {
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size < 10) continue
            val dev = cols[2]
            if (!isPhysicalBlockDevice(dev)) continue
            val readSectors = cols[5].toLongOrNull() ?: continue
            val writeSectors = cols[9].toLongOrNull() ?: continue
            list.add(DiskTickSample(dev = dev, sectorsRead = readSectors, sectorsWritten = writeSectors))
        }
        return list
    }

    private fun isPhysicalBlockDevice(dev: String): Boolean {
        // Match root disks (sda, vda, nvme0n1, mmcblk0) while avoiding loop/ram/partition double counting
        if (dev.startsWith("loop") || dev.startsWith("ram") || dev.startsWith("dm-")) return false
        return dev.matches(Regex("^(sd[a-z]+|vd[a-z]+|hd[a-z]+|xvd[a-z]+|nvme\\d+n\\d+|mmcblk\\d+)$"))
    }

    private fun computeDiskIo(
        cur: List<DiskTickSample>,
        prev: List<DiskTickSample>?,
        elapsedSec: Double
    ): DiskIoSpeed {
        if (prev.isNullOrEmpty() || elapsedSec <= 0.0) return DiskIoSpeed()
        val prevMap = prev.associateBy { it.dev }
        var readBytes = 0.0
        var writeBytes = 0.0
        for (item in cur) {
            val old = prevMap[item.dev] ?: continue
            val dr = (item.sectorsRead - old.sectorsRead).coerceAtLeast(0L)
            val dw = (item.sectorsWritten - old.sectorsWritten).coerceAtLeast(0L)
            readBytes += dr * 512.0
            writeBytes += dw * 512.0
        }
        return DiskIoSpeed(
            readBytesPerSec = (readBytes / elapsedSec).toLong().coerceAtLeast(0L),
            writeBytesPerSec = (writeBytes / elapsedSec).toLong().coerceAtLeast(0L)
        )
    }

    private fun parseNetDev(raw: String): List<NetTickSample> {
        val list = mutableListOf<NetTickSample>()
        for (line in raw.lineSequence()) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val iface = line.substring(0, colonIdx).trim()
            if (iface == "lo" || iface.isBlank()) continue
            val stats = line.substring(colonIdx + 1).trim().split(Regex("\\s+"))
            if (stats.size < 9) continue
            val rx = stats[0].toLongOrNull() ?: continue
            val tx = stats[8].toLongOrNull() ?: continue
            list.add(NetTickSample(iface = iface, rxBytes = rx, txBytes = tx))
        }
        return list
    }

    private fun computeNetStats(
        cur: List<NetTickSample>,
        prev: List<NetTickSample>?,
        elapsedSec: Double
    ): List<NetInterfaceStat> {
        val prevMap = prev?.associateBy { it.iface }.orEmpty()
        return cur.map { item ->
            val old = prevMap[item.iface]
            val rxSpeed = if (old != null && elapsedSec > 0.0) {
                ((item.rxBytes - old.rxBytes).coerceAtLeast(0L) / elapsedSec).toLong()
            } else 0L
            val txSpeed = if (old != null && elapsedSec > 0.0) {
                ((item.txBytes - old.txBytes).coerceAtLeast(0L) / elapsedSec).toLong()
            } else 0L
            NetInterfaceStat(
                name = item.iface,
                rxBytes = item.rxBytes,
                txBytes = item.txBytes,
                rxSpeedBytesPerSec = rxSpeed,
                txSpeedBytesPerSec = txSpeed
            )
        }.sortedWith(
            compareByDescending<NetInterfaceStat> { it.rxSpeedBytesPerSec + it.txSpeedBytesPerSec }
                .thenByDescending { it.rxBytes + it.txBytes }
        )
    }

    private fun parseThermalZones(raw: String): List<TempSensor> {
        val list = mutableListOf<TempSensor>()
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || !trimmed.contains(':')) continue
            val label = trimmed.substringBefore(':').trim().ifBlank { "sensor" }
            val rawVal = trimmed.substringAfter(':').trim().toFloatOrNull() ?: continue
            val celsius = if (rawVal > 1000f) rawVal / 1000f else rawVal
            if (celsius in 0f..140f) {
                list.add(TempSensor(label = label, celsius = celsius))
            }
        }
        return list.sortedByDescending { it.celsius }
    }

    fun formatUptime(uptimeSeconds: Long): String {
        if (uptimeSeconds <= 0L) return "-"
        val days = uptimeSeconds / 86_400L
        val hours = (uptimeSeconds % 86_400L) / 3_600L
        val mins = (uptimeSeconds % 3_600L) / 60L
        return when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    }

    fun formatSpeedBps(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        if (bytesPerSec < 1024L) return "$bytesPerSec B/s"
        val kb = bytesPerSec / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB/s", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB/s", mb)
        return String.format(Locale.US, "%.2f GB/s", mb / 1024.0)
    }

    fun formatPercent(value: Float): String =
        String.format(Locale.US, "%.0f%%", value.coerceIn(0f, 100f))

    fun formatCelsius(celsius: Float): String =
        String.format(Locale.US, "%.0f°C", celsius)
}
