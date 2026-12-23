package com.termiusx.ssh

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.jcraft.jsch.ChannelExec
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
        if (!primarySession.isConnected) {
            error("SFTP session is disconnected.")
        }
        val ch = primarySession.openChannel("sftp") as ChannelSftp
        try {
            ch.connect(10_000)
            block(ch)
        } finally {
            runCatching { ch.disconnect() }
        }
    }

    suspend fun pwd(): String = withContext(Dispatchers.IO) {
        browseMutex.withLock { channelSftp.pwd() }
    }

    fun normalizeDir(path: String): String = SftpArchiveHelper.normalizeRemotePath(path)

    fun joinRemotePath(dir: String, name: String): String = SftpArchiveHelper.joinRemotePath(dir, name)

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

    private fun escapeSftpGlob(path: String): String =
        path.replace("\\", "\\\\").replace("*", "\\*").replace("?", "\\?")

    suspend fun listDirectory(path: String): List<SftpFileItem> = withContext(Dispatchers.IO) {
        browseMutex.withLock {
            val normalized = normalizeDir(path)
            @Suppress("UNCHECKED_CAST")
            val entries = channelSftp.ls(escapeSftpGlob(normalized)) as java.util.Vector<ChannelSftp.LsEntry>
            val filtered = entries.filter { it.filename != "." && it.filename != ".." }
            // Cap synchronous per-symlink stat/readlink round-trips so huge dirs like /usr/bin load fast
            val resolveSymlinks = filtered.count { it.attrs.isLink } <= 48

            filtered.map { entry ->
                val attrs: SftpATTRS = entry.attrs
                val perms = attrs.permissionsString ?: "----------"
                val childPath = joinRemotePath(normalized, entry.filename)
                val isLink = attrs.isLink
                val linkTarget = if (isLink && resolveSymlinks) {
                    runCatching { channelSftp.readlink(childPath) }.getOrNull()
                } else null
                val targetIsDir = if (isLink && resolveSymlinks) {
                    runCatching { channelSftp.stat(childPath).isDir }.getOrDefault(false)
                } else attrs.isDir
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
            }.sortedWith(compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    suspend fun mkdir(path: String) = withContext(Dispatchers.IO) {
        browseMutex.withLock { channelSftp.mkdir(path) }
    }

    suspend fun createEmptyFile(path: String) = withContext(Dispatchers.IO) {
        withDedicatedChannel { ch ->
            ch.put(ByteArray(0).inputStream(), path, ChannelSftp.OVERWRITE)
        }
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
        val entries = ch.ls(escapeSftpGlob(dirPath)) as java.util.Vector<ChannelSftp.LsEntry>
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

    /**
     * Executes a remote shell command on the active SSH session (for archive extraction, sudo fallback, chmod -R, cp -r).
     */
    suspend fun execShellCommand(
        command: String,
        timeoutMs: Long = 180_000L,
        stdinPayload: ByteArray? = null
    ): RemoteExecResult = withContext(Dispatchers.IO) {
        if (!primarySession.isConnected) error("SSH session is disconnected.")
        val ch = primarySession.openChannel("exec") as ChannelExec
        try {
            ch.setCommand(command)
            val stdoutBuf = ByteArrayOutputStream()
            val stderrBuf = ByteArrayOutputStream()
            ch.setErrStream(stderrBuf)
            val inp = ch.inputStream
            val out = if (stdinPayload != null) ch.outputStream else null
            if (stdinPayload == null) {
                ch.inputStream = null
            }
            ch.connect(10_000)

            if (stdinPayload != null && out != null) {
                try {
                    out.write(stdinPayload)
                    out.flush()
                } finally {
                    runCatching { out.close() }
                    stdinPayload.fill(0)
                }
            }

            val deadline = System.currentTimeMillis() + timeoutMs
            val readBuf = ByteArray(4096)
            val maxOutputBytes = 4 * 1024 * 1024
            while (System.currentTimeMillis() < deadline) {
                if (inp.available() > 0) {
                    val n = inp.read(readBuf)
                    if (n > 0) {
                        val remaining = maxOutputBytes - stdoutBuf.size()
                        if (remaining > 0) {
                            stdoutBuf.write(readBuf, 0, minOf(n, remaining))
                        }
                    } else if (n < 0) {
                        break
                    }
                } else if (ch.isClosed) {
                    // Drain any final buffered bytes
                    while (inp.available() > 0) {
                        val n = inp.read(readBuf)
                        if (n <= 0) break
                        val remaining = maxOutputBytes - stdoutBuf.size()
                        if (remaining > 0) stdoutBuf.write(readBuf, 0, minOf(n, remaining))
                    }
                    break
                } else {
                    Thread.sleep(20)
                }
            }
            RemoteExecResult(
                exitCode = ch.exitStatus,
                stdout = stdoutBuf.toString(Charsets.UTF_8.name()),
                stderr = stderrBuf.toString(Charsets.UTF_8.name())
            )
        } finally {
            runCatching { ch.disconnect() }
        }
    }

    suspend fun checkWritable(remoteDir: String): Boolean {
        val q = SftpArchiveHelper.shellSingleQuote(remoteDir)
        val res = runCatching { execShellCommand("test -w $q", 10_000L) }.getOrNull() ?: return true
        return res.exitCode == 0
    }

    suspend fun duplicateRemote(sourcePath: String, destPath: String) {
        val srcQ = SftpArchiveHelper.shellSingleQuote(sourcePath)
        val dstQ = SftpArchiveHelper.shellSingleQuote(destPath)
        val res = execShellCommand("cp -a $srcQ $dstQ")
        if (res.exitCode != 0) {
            error(res.stderr.ifBlank { res.stdout.ifBlank { "Duplicate failed (exit ${res.exitCode})" } })
        }
    }

    // --- Sudo-Assisted SFTP Fallbacks (password piped securely via stdin, never in argv) ---

    suspend fun runSudo(innerCmd: String, sudoPassword: String, timeoutMs: Long = 180_000L): String {
        val cmd = buildSudoCommandWithoutSecret(innerCmd)
        val stdinBytes = (sudoPassword + "\n").toByteArray(Charsets.UTF_8)
        val res = execShellCommand(cmd, timeoutMs, stdinPayload = stdinBytes)
        if (res.exitCode != 0) {
            val detail = (res.stdout + "\n" + res.stderr).trim()
            if ("incorrect password" in detail.lowercase() || "sorry, try again" in detail.lowercase()) {
                error("Incorrect sudo password")
            }
            error(detail.ifBlank { "Sudo command failed (exit ${res.exitCode})" })
        }
        return res.stdout
    }

    suspend fun sudoListDirectory(path: String, sudoPassword: String): List<SftpFileItem> {
        val normalized = normalizeDir(path)
        val qPath = SftpArchiveHelper.shellSingleQuote(normalized)
        val script = "for p do name=\${p##*/}; [ \"\$name\" = \".\" ] || [ \"\$name\" = \"..\" ] && continue; " +
            "perm=\$(stat -c %a \"\$p\" 2>/dev/null || echo 644); " +
            "mode=\$(stat -c %A \"\$p\" 2>/dev/null || echo -rw-r--r--); " +
            "size=\$(stat -c %s \"\$p\" 2>/dev/null || echo 0); " +
            "mtime=\$(stat -c %Y \"\$p\" 2>/dev/null || echo 0); " +
            "uid=\$(stat -c %u \"\$p\" 2>/dev/null || echo 0); " +
            "gid=\$(stat -c %g \"\$p\" 2>/dev/null || echo 0); " +
            "type=f; [ -d \"\$p\" ] && type=d; [ -L \"\$p\" ] && type=l; " +
            "target=\"\"; if [ -L \"\$p\" ]; then target=\$(readlink \"\$p\" 2>/dev/null || true); fi; " +
            "printf '%s\\t%s\\t%s\\t%s\\t%s\\t%s\\t%s\\t%s\\t%s\\n' \"\$name\" \"\$perm\" \"\$mode\" \"\$size\" \"\$mtime\" \"\$uid\" \"\$gid\" \"\$type\" \"\$target\"; " +
            "done"
        val out = runSudo(
            "find $qPath -mindepth 1 -maxdepth 1 -exec sh -c ${SftpArchiveHelper.shellSingleQuote(script)} sh {} +",
            sudoPassword
        )
        return out.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val cols = line.split('\t')
                if (cols.size < 8) return@mapNotNull null
                val name = cols[0]
                val oct = cols[1].toIntOrNull(8) ?: 0x1A4
                val permStr = cols[2]
                val size = cols[3].toLongOrNull() ?: 0L
                val mtime = cols[4].toLongOrNull() ?: 0L
                val uid = cols[5].toIntOrNull() ?: 0
                val gid = cols[6].toIntOrNull() ?: 0
                val typeChar = cols[7]
                val linkTarget = cols.getOrNull(8)?.takeIf { it.isNotBlank() }
                SftpFileItem(
                    name = name,
                    fullPath = joinRemotePath(normalized, name),
                    isDirectory = typeChar == "d",
                    isSymlink = typeChar == "l",
                    sizeBytes = size,
                    modifiedEpochSec = mtime,
                    permissionsString = permStr,
                    octalPermissions = oct,
                    uid = uid,
                    gid = gid,
                    symlinkTarget = linkTarget
                )
            }
            .sortedWith(compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
            .toList()
    }

    suspend fun sudoReadTextFile(remotePath: String, sudoPassword: String, maxBytes: Int = 1024 * 1024): String {
        val qPath = SftpArchiveHelper.shellSingleQuote(remotePath)
        val sizeStr = runSudo("wc -c < $qPath", sudoPassword).trim()
        val size = sizeStr.toLongOrNull() ?: 0L
        if (size > maxBytes) error("File is too large for inline editor (> 1 MB).")
        val b64 = runSudo("base64 < $qPath | tr -d '\\n'", sudoPassword).trim()
        val bytes = if (b64.isEmpty()) ByteArray(0) else Base64.decode(b64, Base64.DEFAULT)
        if (bytes.any { it == 0.toByte() }) error("Binary file cannot be opened in the text editor.")
        return String(bytes, Charsets.UTF_8)
    }

    suspend fun sudoWriteTextFile(remotePath: String, content: String, sudoPassword: String) {
        val qPath = SftpArchiveHelper.shellSingleQuote(remotePath)
        val b64 = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        runSudo("printf '%s' '$b64' | base64 -d | tee $qPath > /dev/null", sudoPassword)
    }

    suspend fun readTextFile(path: String, maxBytes: Int = 1024 * 1024): String = withDedicatedChannel { ch ->
        val attrs = runCatching { ch.stat(path) }.getOrNull()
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

    private fun createThrottledMonitor(
        totalBytesHint: Long,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ): SftpProgressMonitor = object : SftpProgressMonitor {
        private var max = totalBytesHint.coerceAtLeast(1L)
        private var transferred = 0L
        private var lastEmitMs = 0L

        override fun init(op: Int, src: String?, dest: String?, max: Long) {
            if (max > 0) this.max = max
            lastEmitMs = System.currentTimeMillis()
            onProgress(0L, this.max)
        }

        override fun count(count: Long): Boolean {
            transferred += count
            val now = System.currentTimeMillis()
            if (now - lastEmitMs >= 120L || transferred >= max) {
                lastEmitMs = now
                onProgress(transferred, max)
            }
            return !cancelled.get()
        }

        override fun end() {
            onProgress(transferred, max)
        }
    }

    suspend fun downloadToFile(
        remotePath: String,
        targetFile: File,
        totalBytesHint: Long,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ) = withDedicatedChannel { ch ->
        targetFile.parentFile?.mkdirs()
        val monitor = createThrottledMonitor(totalBytesHint, cancelled, onProgress)
        try {
            targetFile.outputStream().use { out ->
                ch.get(remotePath, out, monitor)
            }
            if (cancelled.get()) {
                runCatching { targetFile.delete() }
            }
        } catch (t: Throwable) {
            if (cancelled.get()) {
                runCatching { targetFile.delete() }
            }
            throw t
        }
    }

    suspend fun downloadDirectoryRecursive(
        remoteDir: String,
        targetLocalDir: File,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ) = withDedicatedChannel { ch ->
        var doneTotal = 0L
        val estimatedTotal = computeRemoteDirSize(ch, remoteDir).coerceAtLeast(1L)
        onProgress(0L, estimatedTotal)

        val rootCanonical = targetLocalDir.canonicalFile

        fun recurse(rDir: String, lDir: File, depth: Int) {
            if (cancelled.get() || depth > 32) return
            lDir.mkdirs()
            @Suppress("UNCHECKED_CAST")
            val entries = ch.ls(escapeSftpGlob(rDir)) as java.util.Vector<ChannelSftp.LsEntry>
            for (entry in entries) {
                if (cancelled.get()) break
                val rawName = entry.filename
                if (rawName == "." || rawName == "..") continue
                val childLocal = resolveSafeLocalChild(rootCanonical, lDir, rawName) ?: continue
                val childRemote = joinRemotePath(rDir, rawName)
                val isDir = if (entry.attrs.isLink) {
                    runCatching { ch.stat(childRemote).isDir }.getOrDefault(false)
                } else entry.attrs.isDir
                if (isDir) {
                    recurse(childRemote, childLocal, depth + 1)
                } else {
                    var fileBytes = 0L
                    val monitor = createThrottledMonitor(entry.attrs.size, cancelled) { cur, _ ->
                        fileBytes = cur
                        onProgress(doneTotal + cur, estimatedTotal)
                    }
                    childLocal.outputStream().use { out ->
                        ch.get(childRemote, out, monitor)
                    }
                    doneTotal += fileBytes
                }
            }
        }

        recurse(remoteDir, targetLocalDir, 0)
        onProgress(doneTotal, estimatedTotal)
    }

    private fun computeRemoteDirSize(ch: ChannelSftp, rDir: String, depth: Int = 0): Long {
        if (depth > 8) return 0L
        var sum = 0L
        @Suppress("UNCHECKED_CAST")
        val entries = runCatching {
            ch.ls(escapeSftpGlob(rDir)) as java.util.Vector<ChannelSftp.LsEntry>
        }.getOrNull() ?: return 0L
        for (entry in entries) {
            if (entry.filename == "." || entry.filename == "..") continue
            if (entry.attrs.isDir && !entry.attrs.isLink) {
                sum += computeRemoteDirSize(ch, joinRemotePath(rDir, entry.filename), depth + 1)
            } else {
                sum += entry.attrs.size.coerceAtLeast(0L)
            }
        }
        return sum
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
        val monitor = createThrottledMonitor(totalBytesHint, cancelled, onProgress)
        out.use { outStream ->
            ch.get(remotePath, outStream, monitor)
        }
    }

    suspend fun uploadFromFile(
        sourceFile: File,
        remoteDir: String,
        overrideFileName: String? = null,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ): String = withDedicatedChannel { ch ->
        val fileName = overrideFileName ?: sourceFile.name
        val remotePath = joinRemotePath(remoteDir, fileName)
        val total = sourceFile.length().coerceAtLeast(1L)
        val monitor = createThrottledMonitor(total, cancelled, onProgress)
        sourceFile.inputStream().use { inp ->
            ch.put(inp, remotePath, monitor, ChannelSftp.OVERWRITE)
        }
        remotePath
    }

    suspend fun uploadDirectoryRecursive(
        localDir: File,
        remoteTargetDir: String,
        cancelled: AtomicBoolean,
        onProgress: (transferred: Long, total: Long) -> Unit
    ) = withDedicatedChannel { ch ->
        val totalBytes = localDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }.coerceAtLeast(1L)
        var doneTotal = 0L
        onProgress(0L, totalBytes)

        fun ensureRemoteDir(path: String) {
            if (runCatching { ch.lstat(path) }.isFailure) {
                ch.mkdir(path)
            }
        }

        fun recurse(lDir: File, rDir: String) {
            if (cancelled.get()) return
            ensureRemoteDir(rDir)
            lDir.listFiles()?.forEach { child ->
                if (cancelled.get()) return@forEach
                val childRemote = joinRemotePath(rDir, child.name)
                if (child.isDirectory) {
                    recurse(child, childRemote)
                } else {
                    var curFileBytes = 0L
                    val monitor = createThrottledMonitor(child.length(), cancelled) { cur, _ ->
                        curFileBytes = cur
                        onProgress(doneTotal + cur, totalBytes)
                    }
                    child.inputStream().use { inp ->
                        ch.put(inp, childRemote, monitor, ChannelSftp.OVERWRITE)
                    }
                    doneTotal += curFileBytes
                }
            }
        }

        recurse(localDir, joinRemotePath(remoteTargetDir, localDir.name))
        onProgress(doneTotal, totalBytes)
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
        val monitor = createThrottledMonitor(sizeHint, cancelled, onProgress)
        input.use { inStream ->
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
        var srcCh: ChannelSftp? = null
        var dstCh: ChannelSftp? = null
        try {
            srcCh = (primarySession.openChannel("sftp") as ChannelSftp).apply { connect(10_000) }
            dstCh = (destSession.primarySession.openChannel("sftp") as ChannelSftp).apply { connect(10_000) }

            val total = totalBytesHint.coerceAtLeast(1L)
            var transferred = 0L
            var lastEmitMs = System.currentTimeMillis()
            onProgress(0L, total)
            srcCh.get(sourceRemotePath).use { input ->
                dstCh.put(destRemotePath, ChannelSftp.OVERWRITE).use { output ->
                    val buf = ByteArray(16384)
                    while (!cancelled.get()) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        transferred += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 120L || transferred >= total) {
                            lastEmitMs = now
                            onProgress(transferred, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(transferred, total)
        } finally {
            runCatching { srcCh?.disconnect() }
            runCatching { dstCh?.disconnect() }
        }
    }

    fun close() {
        runCatching { channelSftp.disconnect() }
        sessionsChain.asReversed().forEach { runCatching { it.disconnect() } }
    }

    companion object {
        internal fun buildSudoCommandWithoutSecret(innerCmd: String): String {
            val wrapped = "($innerCmd) 2>&1"
            val escapedWrapped = SftpArchiveHelper.shellSingleQuote(wrapped)
            return "sudo -S -p '' -- sh -c $escapedWrapped"
        }

        internal fun resolveSafeLocalChild(rootDir: File, parentDir: File, untrustedEntryName: String): File? {
            if (untrustedEntryName.isBlank() ||
                untrustedEntryName == "." ||
                untrustedEntryName == ".." ||
                untrustedEntryName.contains('/') ||
                untrustedEntryName.contains('\\') ||
                untrustedEntryName.contains('\u0000')
            ) {
                return null
            }
            val rootCanon = runCatching { rootDir.canonicalPath }.getOrNull() ?: return null
            val candidate = File(parentDir, untrustedEntryName)
            val candCanon = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
            val prefix = if (rootCanon.endsWith(File.separator)) rootCanon else "$rootCanon${File.separator}"
            return if (candCanon.startsWith(prefix)) candidate else null
        }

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
