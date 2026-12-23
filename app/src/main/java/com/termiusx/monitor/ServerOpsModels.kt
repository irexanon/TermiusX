package com.termiusx.monitor

import androidx.compose.runtime.Immutable

enum class ServerDetailTab(val label: String) {
    OVERVIEW("Overview"),
    DOCKER("Docker"),
    PROCESSES("Processes"),
    SERVICES("Services")
}

enum class DockerAction(val label: String, val subcommand: String, val isDestructive: Boolean = false) {
    START("Start", "start"),
    STOP("Stop", "stop"),
    RESTART("Restart", "restart"),
    PAUSE("Pause", "pause"),
    UNPAUSE("Unpause", "unpause"),
    REMOVE("Remove", "rm -f", isDestructive = true)
}

enum class DockerFilterMode(val label: String) {
    ALL("All"),
    RUNNING("Running"),
    STOPPED("Stopped")
}

@Immutable
data class DockerContainerItem(
    val id: String,
    val name: String,
    val image: String,
    val state: String,
    val statusText: String,
    val ports: String = "",
    val cpuPercent: Float = 0f,
    val memUsageText: String = "",
    val memPercent: Float = 0f,
    val netIoText: String = "",
    val blockIoText: String = "",
    val pids: Int = 0
) {
    val isRunning: Boolean get() = state.equals("running", ignoreCase = true)
    val isPaused: Boolean get() = state.equals("paused", ignoreCase = true)
}

@Immutable
data class DockerSnapshot(
    val runtime: String = "docker",
    val containers: List<DockerContainerItem> = emptyList(),
    val isLoading: Boolean = false,
    val isUnavailable: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
)

enum class ProcessSortMode(val label: String) {
    CPU("CPU %"),
    MEM("RAM %"),
    PID("PID")
}

@Immutable
data class ProcessItem(
    val pid: Int,
    val ppid: Int,
    val user: String,
    val cpuPercent: Float,
    val memPercent: Float,
    val rssKb: Long,
    val state: String,
    val command: String,
    val args: String
)

@Immutable
data class ProcessSnapshot(
    val processes: List<ProcessItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
)

enum class ServiceAction(val label: String, val subcommand: String, val isDestructive: Boolean = false) {
    START("Start", "start"),
    STOP("Stop", "stop", isDestructive = true),
    RESTART("Restart", "restart"),
    RELOAD("Reload", "reload"),
    ENABLE("Enable", "enable"),
    DISABLE("Disable", "disable")
}

enum class ServiceFilterMode(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    FAILED("Failed"),
    INACTIVE("Inactive")
}

@Immutable
data class SystemdServiceItem(
    val unit: String,
    val loadState: String,
    val activeState: String,
    val subState: String,
    val description: String
) {
    val isActive: Boolean get() = activeState.equals("active", ignoreCase = true)
    val isFailed: Boolean get() = activeState.equals("failed", ignoreCase = true)
    val shortName: String get() = unit.removeSuffix(".service")
}

@Immutable
data class ServicesSnapshot(
    val services: List<SystemdServiceItem> = emptyList(),
    val isLoading: Boolean = false,
    val isUnavailable: Boolean = false,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
)

enum class ServerPowerAction(
    val label: String,
    val description: String,
    val command: String,
    val isDestructive: Boolean
) {
    REBOOT(
        label = "Reboot Server",
        description = "Safely restart the operating system. Active SSH sessions will disconnect.",
        command = "(command -v sudo >/dev/null 2>&1 && [ \"\$(id -u)\" != \"0\" ] && sudo -n reboot) || reboot || systemctl reboot",
        isDestructive = true
    ),
    SHUTDOWN(
        label = "Power Off",
        description = "Shut down the machine completely. You will need physical access or Wake-on-LAN to start it again.",
        command = "(command -v sudo >/dev/null 2>&1 && [ \"\$(id -u)\" != \"0\" ] && sudo -n poweroff) || poweroff || shutdown -h now",
        isDestructive = true
    ),
    DROP_CACHES(
        label = "Flush RAM Cache",
        description = "Run sync and drop Linux page/dentry/inode caches to reclaim free memory safely.",
        command = "sync && (([ \"\$(id -u)\" = \"0\" ] && echo 3 > /proc/sys/vm/drop_caches) || (command -v sudo >/dev/null 2>&1 && echo 3 | sudo -n tee /proc/sys/vm/drop_caches >/dev/null)) && echo 'OK'",
        isDestructive = false
    ),
    SYNC_DISKS(
        label = "Sync Filesystems",
        description = "Flush all pending disk writes immediately.",
        command = "sync && echo 'OK'",
        isDestructive = false
    )
}

@Immutable
data class WolHostConfig(
    val macAddress: String = "",
    val broadcastIp: String = "255.255.255.255",
    val port: Int = 9
) {
    val isConfigured: Boolean get() = macAddress.isNotBlank()
}
