package com.termiusx.ssh

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpATTRS
import com.jcraft.jsch.SftpProgressMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

data class SftpFileItem(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val isSymlink: Boolean,
    val sizeBytes: Long,
    val modifiedEpochSec: Long,
    val permissionsString: String,
    val octalPermissions: Int,
    val uid: Int = 0,
    val gid: Int = 0,
    val symlinkTarget: String? = null
)

class SftpClientSession(
    val sessionsChain: List<Session>,
    val primarySession: Session,
    private val channelSftp: ChannelSftp
) {
    // JSch ChannelSftp is NOT thread-safe; guard browsing ops with a mutex and open dedicated channels for parallel transfers.
    private val browseMutex = Mutex()

    fun isConnected(): Boolean = primarySession.isConnected && channelSftp.isConnected

    private suspend fun <T> withDedicatedChannel(block: (ChannelSftp) -> T): T = withContext(Dispatchers.IO) {
        val ch = primarySession.openChannel("sftp") as ChannelSftp
        ch.connect(10_000)
        try {
            block(ch)
        } finally {
            runCatching { ch.disconnect() }
        }
    }

    suspend fun pwd(): String = withContext(Dispatchers.IO) {
        browseMutex.withLock { channelSftp.pwd() }
    }

    private fun normalizeDir(path: String): String {
        val trimmed = path.trim()
        if (trimmed.isEmpty() || trimmed == "/") return "/"
        return trimmed.trimEnd('/')
    }

    fun joinRemotePath(dir: String, name: String): String {
        val base = normalizeDir(dir)
        return if (base == "/") "/$name" else "$base/$name"
    }

    suspend fun exists(remotePath: String): Boolean = withContext(Dispatchers.IO) {
        browseMutex.withLock {
            runCatching { channelSftp.lstat(remotePath) }.isSuccess
        }
    }

    suspend fun resolveUniquePath(remoteDir: String, fileName: String): String {
        var candidate = joinRemotePath(remoteDir, fileName)
        if (!exists(candidate)) return candidate
        val dotIdx = fileName.lastIndexOf('.')
        val stem = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        var counter = 1
        while (counter < 999) {
            candidate = joinRemotePath(remoteDir, "${stem}_$counter$ext")
            if (!exists(candidate)) return candidate
            counter++
        }
        return joinRemotePath(remoteDir, "${stem}_${System.currentTimeMillis()}$ext")
    }

    suspend fun listDirectory(path: String): List<SftpFileItem> = withContext(Dispatchers.IO) {
        browseMutex.withLock {
            val normalized = normalizeDir(path)
            @Suppress("UNCHECKED_CAST")
            val entries = channelSftp.ls(normalized) as java.util.Vector<ChannelSftp.LsEntry>
            entries
                .filter { it.filename != "." && it.filename != ".." }
                .map { entry ->
                    val attrs: SftpATTRS = entry.attrs
                    val perms = attrs.permissionsString ?: "----------"
                    val childPath = joinRemotePath(normalized, entry.filename)
                    val isLink = attrs.isLink
                    val linkTarget = if (isLink) runCatching { channelSftp.readlink(childPath) }.getOrNull() else null
                    val targetIsDir = if (isLink) runCatching { channelSftp.stat(childPath).isDir }.getOrDefault(false) else attrs.isDir
                    SftpFileItem(
                        name = entry.filename,
                        fullPath = childPath,
                        isDirectory = targetIsDir,
                        isSymlink = isLink,
                        sizeBytes = attrs.size,
                        modifiedEpochSec = attrs.mTime.toLong(),
                        permissionsString = perms,
                        octalPermissions = attrs.permissions and 0xFFF,
                        uid = attrs.uId,
                        gid = attrs.gId,
                        symlinkTarget = linkTarget
                    )
                }
                .sortedWith(compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    suspend fun mkdir(path: String) = withContext(Dispatchers.IO) {
        browseMutex.withLock { channelSftp.mkdir(path) }
    }

    suspend fun rename(oldPath: String, newPath: String) = withContext(Dispatchers.IO) {
        browseMutex.withLock { channelSftp.rename(oldPath, newPath) }
    }

    suspend fun chmod(octalMask: Int, path: String) = withContext(Dispatchers.IO) {
        browseMutex.withLock { channelSftp.chmod(octalMask, path) }
    }

    suspend fun delete(path: String, isDirectory: Boolean) = withContext(Dispatchers.IO) {
        browseMutex.withLock {
            if (isDirectory) {
                deleteRecursive(channelSftp, path)
            } else {
                channelSftp.rm(path)
            }
        }
    }

    private fun deleteRecursive(ch: ChannelSftp, dirPath: String) {
        @Suppress("UNCHECKED_CAST")
        val entries = ch.ls(dirPath) as java.util.Vector<ChannelSftp.LsEntry>
        for (entry in entries) {
            if (entry.filename == "." || entry.filename == "..") continue
            val child = if (dirPath.endsWith("/")) "$dirPath${entry.filename}" else "$dirPath/${entry.filename}"
            if (entry.attrs.isDir && !entry.attrs.isLink) {
                deleteRecursive(ch, child)
            } else {
                ch.rm(child)
            }
        }
        ch.rmdir(dirPath)
    }

    suspend fun readTextFile(path: String, maxBytes: Int = 1024 * 1024): String = withDedicatedChannel { ch ->
        val attrs = runCatching { ch.lstat(path) }.getOrNull()
        if (attrs != null && attrs.size > maxBytes) {
            error("File is too large for inline editor (> 1 MB). Download it instead.")
        }
        val out = ByteArrayOutputStream()
        ch.get(path).use { input ->
            val buf = ByteArray(8192)
            var total = 0
            while (total <= maxBytes) {
                val read = input.read(buf, 0, minOf(buf.size, maxBytes + 1 - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
            if (total > maxBytes) {
                error("File is too large for inline editor (> 1 MB). Download it instead.")
            }
        }
        val bytes = out.toByteArray()
        if (bytes.any { it == 0.toByte() }) {
            error("Binary file cannot be opened in the text editor.")
        }
        String(bytes, Charsets.UTF_8)
    }

    suspend fun writeTextFile(path: String, content: String) = withDedicatedChannel { ch ->
        val bytes = content.toByteArray(Charsets.UTF_8)
        ch.put(bytes.inputStream(), path, ChannelSftp.OVERWRITE)
    }

    suspend fun downloadToFile(
        remotePath: String,
        targetFile: File,
        totalBytesHint: Long,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ) = withDedicatedChannel { ch ->
        targetFile.parentFile?.mkdirs()
        var transferred = 0L
        val monitor = object : SftpProgressMonitor {
            private var max = totalBytesHint.coerceAtLeast(1L)
            override fun init(op: Int, src: String?, dest: String?, max: Long) {
                if (max > 0) this.max = max
                onProgress(0L, this.max)
            }

            override fun count(count: Long): Boolean {
                transferred += count
                onProgress(transferred, max)
                return !cancelled.get()
            }

            override fun end() {
                onProgress(transferred, max)
            }
        }
        targetFile.outputStream().use { out ->
            ch.get(remotePath, out, monitor)
        }
    }

    suspend fun downloadToUri(
        contentResolver: ContentResolver,
        remotePath: String,
        targetUri: Uri,
        totalBytesHint: Long,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ) = withDedicatedChannel { ch ->
        val out = contentResolver.openOutputStream(targetUri)
            ?: error("Unable to open destination file for writing.")
        out.use { outStream ->
            var transferred = 0L
            val monitor = object : SftpProgressMonitor {
                private var max = totalBytesHint.coerceAtLeast(1L)
                override fun init(op: Int, src: String?, dest: String?, max: Long) {
                    if (max > 0) this.max = max
                    onProgress(0L, this.max)
                }

                override fun count(count: Long): Boolean {
                    transferred += count
                    onProgress(transferred, max)
                    return !cancelled.get()
                }

                override fun end() {
                    onProgress(transferred, max)
                }
            }
            ch.get(remotePath, outStream, monitor)
        }
    }

    suspend fun uploadFromUri(
        contentResolver: ContentResolver,
        sourceUri: Uri,
        remoteDir: String,
        overrideFileName: String? = null,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ): String = withDedicatedChannel { ch ->
        val fileName = overrideFileName ?: resolveDisplayName(contentResolver, sourceUri)
            ?: "upload_${System.currentTimeMillis()}"
        val remotePath = joinRemotePath(remoteDir, fileName)
        val sizeHint = resolveFileSize(contentResolver, sourceUri)
        val input = contentResolver.openInputStream(sourceUri)
            ?: error("Unable to open selected file for reading.")
        input.use { inStream ->
            var transferred = 0L
            val monitor = object : SftpProgressMonitor {
                private var max = sizeHint.coerceAtLeast(1L)
                override fun init(op: Int, src: String?, dest: String?, max: Long) {
                    if (max > 0) this.max = max
                    onProgress(0L, this.max)
                }

                override fun count(count: Long): Boolean {
                    transferred += count
                    onProgress(transferred, max)
                    return !cancelled.get()
                }

                override fun end() {
                    onProgress(transferred, max)
                }
            }
            ch.put(inStream, remotePath, monitor, ChannelSftp.OVERWRITE)
        }
        remotePath
    }

    /**
     * Streams a file directly from this SFTP session to another SFTP session (Host-to-Host Dual-Pane copy).
     */
    suspend fun copyFileToSession(
        sourceRemotePath: String,
        destSession: SftpClientSession,
        destRemotePath: String,
        totalBytesHint: Long,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val srcCh = primarySession.openChannel("sftp") as ChannelSftp
        val dstCh = destSession.primarySession.openChannel("sftp") as ChannelSftp
        srcCh.connect(10_000)
        dstCh.connect(10_000)
        try {
            val total = totalBytesHint.coerceAtLeast(1L)
            var transferred = 0L
            onProgress(0L, total)
            srcCh.get(sourceRemotePath).use { input ->
                dstCh.put(destRemotePath, ChannelSftp.OVERWRITE).use { output ->
                    val buf = ByteArray(16384)
                    while (!cancelled.get()) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        transferred += read
                        onProgress(transferred, total)
                    }
                    output.flush()
                }
            }
        } finally {
            runCatching { srcCh.disconnect() }
            runCatching { dstCh.disconnect() }
        }
    }

    fun close() {
        runCatching { channelSftp.disconnect() }
        sessionsChain.asReversed().forEach { runCatching { it.disconnect() } }
    }

    companion object {
        fun resolveDisplayName(resolver: ContentResolver, uri: Uri): String? {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
            return uri.lastPathSegment?.substringAfterLast('/')
        }

        fun resolveFileSize(resolver: ContentResolver, uri: Uri): Long {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) return cursor.getLong(idx)
                }
            }
            return -1L
        }
    }
}
