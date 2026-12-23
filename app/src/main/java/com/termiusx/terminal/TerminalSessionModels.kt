package com.termiusx.terminal

import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.repository.ResolvedHostConfig
import com.termiusx.ssh.ConnectionTransport
import com.termiusx.ssh.SftpFileItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class SessionStatus(val label: String) {
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    RECONNECTING("Reconnecting"),
    DISCONNECTED("Disconnected"),
    ERROR("Error")
}

enum class ArrowDirection { UP, DOWN, LEFT, RIGHT }

enum class MultiHostExecStatus { RUNNING, SUCCESS, FAILED }

data class MultiHostExecResult(
    val hostId: Long,
    val hostLabel: String,
    val hostAddress: String,
    val status: MultiHostExecStatus,
    val exitCode: Int? = null,
    val stdout: String = "",
    val stderr: String = "",
    val errorMessage: String? = null
)

data class TerminalTabState(
    val id: String,
    val hostId: Long?,
    val title: String,
    val subtitle: String,
    val protocol: ConnectionProtocol,
    val status: SessionStatus,
    val themeId: String,
    val fontSizeSp: Float?,
    val isRecordingLog: Boolean,
    val currentWorkingDir: String = "",
    val errorMessage: String? = null,
    val connectionSteps: List<String> = emptyList(),
    val connectedAt: Long = System.currentTimeMillis(),
    val isFirstTimeConnection: Boolean = false
)

data class SftpTabState(
    val id: String,
    val hostId: Long,
    val hostLabel: String,
    val hostAddress: String,
    val currentPath: String,
    val homePath: String = "/",
    val pathHistory: List<String> = emptyList(),
    val backStack: List<String> = emptyList(),
    val files: List<SftpFileItem> = emptyList(),
    val isLoading: Boolean = true,
    val showHidden: Boolean = false,
    val sudoEnabled: Boolean = false,
    val canUseSudo: Boolean = true,
    val needsSudoPassword: Boolean = false,
    val errorMessage: String? = null
)

enum class TransferDirection { UPLOAD, DOWNLOAD, COPY }

enum class TransferState { IN_PROGRESS, COMPLETED, FAILED, CANCELLED }

enum class TransferStage(val label: String) {
    PREPARING("Preparing"),
    CONNECTING("Connected"),
    TRANSFERRING("Transferring"),
    FINISHED("Completed"),
    CANCELLED("Cancelled"),
    ERROR("Error")
}

data class SftpTransferItem(
    val id: String,
    val hostLabel: String,
    val fileName: String,
    val remotePath: String,
    val localFilePath: String? = null,
    val localUriString: String? = null,
    val direction: TransferDirection,
    val stage: TransferStage = TransferStage.PREPARING,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long = 0L,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null,
    val state: TransferState,
    val errorMessage: String? = null,
    val isDirectory: Boolean = false,
    val retryTabId: String? = null,
    val cancelFlag: AtomicBoolean = AtomicBoolean(false)
)

class LiveTerminalRuntime(
    val tabId: String,
    val hostId: Long?,
    val emulator: TerminalEmulator,
    val transcriptBuffer: StringBuilder = StringBuilder(),
    val inputLineBuffer: StringBuilder = StringBuilder(),
    @Volatile var transport: ConnectionTransport? = null,
    var connectJob: Job? = null,
    var readerJob: Job? = null,
    var writerJob: Job? = null,
    var flushJob: Job? = null,
    var resolvedConfig: ResolvedHostConfig? = null,
    var sourceHost: HostEntity? = null,
    @Volatile var allowAutoReconnect: Boolean = true,
    val startedAt: Long = System.currentTimeMillis()
) {
    // Strictly ordered FIFO byte queue prevents out-of-order keystrokes on Dispatchers.IO
    private var writeChannel: Channel<ByteArray> = Channel(Channel.UNLIMITED)

    fun startWriter(scope: CoroutineScope, onWriteFailure: (Throwable) -> Unit) {
        writerJob?.cancel()
        writeChannel.close()
        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        writeChannel = channel
        writerJob = scope.launch(Dispatchers.IO) {
            for (bytes in channel) {
                val activeTransport = transport ?: continue
                try {
                    val out = activeTransport.outputStream
                    synchronized(out) {
                        out.write(bytes)
                        out.flush()
                    }
                } catch (t: Throwable) {
                    onWriteFailure(t)
                    break
                }
            }
        }
    }

    fun sendBytes(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        writeChannel.trySend(bytes)
    }

    fun sendText(text: String) {
        if (text.isEmpty()) return
        sendBytes(text.toByteArray(Charsets.UTF_8))
    }

    fun resize(cols: Int, rows: Int) {
        emulator.resize(cols, rows)
        transport?.resizePty(cols, rows)
    }

    fun cancelJobsAndTransport() {
        connectJob?.cancel()
        connectJob = null
        readerJob?.cancel()
        readerJob = null
        writerJob?.cancel()
        writerJob = null
        flushJob?.cancel()
        flushJob = null
        transport?.close()
        transport = null
    }

    fun close() {
        cancelJobsAndTransport()
        writeChannel.close()
    }
}
