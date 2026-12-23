package com.termiusx.monitor

import androidx.compose.runtime.Immutable
import com.termiusx.data.local.HostEntity

enum class ServerConnStatus {
    IDLE,
    CONNECTING,
    ONLINE,
    ERROR
}

enum class MonitorRefreshInterval(val label: String, val millis: Long?) {
    SEC_3("3s", 3_000L),
    SEC_5("5s", 5_000L),
    SEC_10("10s", 10_000L),
    PAUSED("Paused", null)
}

@Immutable
data class CpuMetrics(
    val modelName: String = "",
    val totalPercent: Float = 0f,
    val userPercent: Float = 0f,
    val systemPercent: Float = 0f,
    val iowaitPercent: Float = 0f,
    val corePercents: List<Float> = emptyList(),
    val coreCount: Int = 0
) {
    val idlePercent: Float
        get() = (100f - totalPercent).coerceIn(0f, 100f)
}

@Immutable
data class MemoryMetrics(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val buffersBytes: Long = 0L,
    val cachedBytes: Long = 0L,
    val swapTotalBytes: Long = 0L,
    val swapUsedBytes: Long = 0L
) {
    val usedPercent: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat() * 100f).coerceIn(0f, 100f) else 0f

    val freePercent: Float
        get() = if (totalBytes > 0L) (freeBytes.toFloat() / totalBytes.toFloat() * 100f).coerceIn(0f, 100f) else 0f

    val availPercent: Float
        get() = if (totalBytes > 0L) (availableBytes.toFloat() / totalBytes.toFloat() * 100f).coerceIn(0f, 100f) else 0f

    val cachedPercent: Float
        get() = if (totalBytes > 0L) (cachedBytes.toFloat() / totalBytes.toFloat() * 100f).coerceIn(0f, 100f) else 0f

    val swapPercent: Float
        get() = if (swapTotalBytes > 0L) (swapUsedBytes.toFloat() / swapTotalBytes.toFloat() * 100f).coerceIn(0f, 100f) else 0f
}

@Immutable
data class DiskMount(
    val filesystem: String,
    val mount: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val availBytes: Long,
    val usedPercent: Float
)

@Immutable
data class DiskIoSpeed(
    val readBytesPerSec: Long = 0L,
    val writeBytesPerSec: Long = 0L
)

@Immutable
data class NetInterfaceStat(
    val name: String,
    val rxBytes: Long,
    val txBytes: Long,
    val rxSpeedBytesPerSec: Long = 0L,
    val txSpeedBytesPerSec: Long = 0L
)

@Immutable
data class TempSensor(
    val label: String,
    val celsius: Float
)

@Immutable
data class ServerSnapshot(
    val hostname: String = "",
    val osName: String = "",
    val kernel: String = "",
    val arch: String = "",
    val uptimeSeconds: Long = 0L,
    val load1: Float = 0f,
    val load5: Float = 0f,
    val load15: Float = 0f,
    val cpu: CpuMetrics = CpuMetrics(),
    val memory: MemoryMetrics = MemoryMetrics(),
    val disks: List<DiskMount> = emptyList(),
    val diskIo: DiskIoSpeed = DiskIoSpeed(),
    val netInterfaces: List<NetInterfaceStat> = emptyList(),
    val totalRxBytesPerSec: Long = 0L,
    val totalTxBytesPerSec: Long = 0L,
    val temps: List<TempSensor> = emptyList(),
    val cpuHistory: List<Float> = emptyList(),
    val netRxHistory: List<Float> = emptyList(),
    val netTxHistory: List<Float> = emptyList(),
    val sampledAtMs: Long = 0L
) {
    val primaryDiskPercent: Float
        get() {
            val root = disks.firstOrNull { it.mount == "/" }
            if (root != null) return root.usedPercent
            val total = disks.sumOf { it.totalBytes }
            val used = disks.sumOf { it.usedBytes }
            return if (total > 0L) (used.toFloat() / total.toFloat() * 100f).coerceIn(0f, 100f) else 0f
        }

    val totalDiskUsedBytes: Long
        get() = disks.sumOf { it.usedBytes }

    val totalDiskBytes: Long
        get() = disks.sumOf { it.totalBytes }

    val maxTempCelsius: Float?
        get() = temps.maxOfOrNull { it.celsius }
}

@Immutable
data class MonitoredHostState(
    val host: HostEntity,
    val status: ServerConnStatus = ServerConnStatus.IDLE,
    val snapshot: ServerSnapshot? = null,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
)

data class CpuTickSample(
    val user: Long,
    val nice: Long,
    val system: Long,
    val idle: Long,
    val iowait: Long,
    val irq: Long,
    val softirq: Long,
    val steal: Long
) {
    val total: Long get() = user + nice + system + idle + iowait + irq + softirq + steal
    val idleAll: Long get() = idle + iowait
}

data class DiskTickSample(
    val dev: String,
    val sectorsRead: Long,
    val sectorsWritten: Long
)

data class NetTickSample(
    val iface: String,
    val rxBytes: Long,
    val txBytes: Long
)

data class RawTelemetryCounters(
    val timestampMs: Long,
    val cpuTotal: CpuTickSample?,
    val cpuCores: Map<String, CpuTickSample>,
    val disks: List<DiskTickSample>,
    val net: List<NetTickSample>
)
