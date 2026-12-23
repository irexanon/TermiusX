package com.termiusx.ssh

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class SftpSortMode(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    MODIFIED("Modified")
}

data class LocalFileItem(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedEpochMs: Long
)

object SftpArchiveHelper {

    /**
     * Compound and single archive extension commands ported from ServerBox / oh-my-zsh extract.
     * Ordered with compound extensions (e.g. .tar.gz, .tar.zst) first so they match before .gz / .zst.
     */
    private val extCmdList: List<Pair<String, String>> = listOf(
        "tar.gz" to "tar zxvf FILE",
        "tar.bz2" to "tar jxvf FILE",
        "tar.xz" to "tar --xz -xvf FILE",
        "tar.lzma" to "tar --lzma -xvf FILE",
        "tar.zst" to "tar --zstd -xvf FILE",
        "tar.lz4" to "lz4 -c -d FILE | tar xvf -",
        "tar.lz" to "tar xvf FILE",
        "tgz" to "tar zxvf FILE",
        "tbz2" to "tar jxvf FILE",
        "txz" to "tar --xz -xvf FILE",
        "tlz" to "tar --lzma -xvf FILE",
        "tzst" to "tar --zstd -xvf FILE",
        "tar" to "tar xvf FILE",
        "gz" to "gunzip FILE",
        "bz2" to "bunzip2 FILE",
        "xz" to "unxz FILE",
        "lzma" to "unlzma FILE",
        "z" to "uncompress FILE",
        "zip" to "unzip -o FILE",
        "war" to "unzip -o FILE",
        "jar" to "unzip -o FILE",
        "ear" to "unzip -o FILE",
        "sublime-package" to "unzip -o FILE",
        "ipa" to "unzip -o FILE",
        "ipsw" to "unzip -o FILE",
        "apk" to "unzip -o FILE",
        "xpi" to "unzip -o FILE",
        "aar" to "unzip -o FILE",
        "whl" to "unzip -o FILE",
        "rar" to "unrar x -ad FILE",
        "rpm" to "rpm2cpio FILE | cpio --quiet -id",
        "7z" to "7za x FILE",
        "zst" to "unzstd FILE",
        "cab" to "cabextract FILE",
        "exe" to "cabextract FILE",
        "cpio" to "cpio -idmvF FILE",
        "obscpio" to "cpio -idmvF FILE",
        "zpaq" to "zpaq x FILE"
    )

    fun shellSingleQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    fun normalizeRemotePath(path: String): String {
        val raw = path.trim().ifEmpty { "/" }.replace(Regex("/+"), "/")
        val stack = ArrayDeque<String>()
        for (part in raw.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(part)
            }
        }
        return if (stack.isEmpty()) "/" else "/" + stack.joinToString("/")
    }

    fun joinRemotePath(dir: String, name: String): String {
        val cleanName = name.trim().trim('/')
        val base = normalizeRemotePath(dir)
        if (cleanName.isEmpty()) return base
        return if (base == "/") "/$cleanName" else "$base/$cleanName"
    }

    fun getDecompressCommand(filePathOrName: String): String? {
        val nameLower = filePathOrName.substringAfterLast('/').lowercase(Locale.US)
        val matched = extCmdList.firstOrNull { (ext, _) -> nameLower.endsWith(".$ext") } ?: return null
        val fileNameOnly = filePathOrName.substringAfterLast('/')
        val parentDir = filePathOrName.substringBeforeLast('/', "")
        val quotedFile = shellSingleQuote(fileNameOnly)
        val extractCmd = matched.second.replace("FILE", quotedFile)
        return if (parentDir.isNotEmpty() && filePathOrName.contains('/')) {
            "cd ${shellSingleQuote(normalizeRemotePath(parentDir))} && $extractCmd"
        } else {
            extractCmd
        }
    }

    fun canDecompress(filePathOrName: String): Boolean {
        val nameLower = filePathOrName.substringAfterLast('/').lowercase(Locale.US)
        return extCmdList.any { (ext, _) -> nameLower.endsWith(".$ext") }
    }

    fun isPermissionDeniedError(err: Throwable?): Boolean {
        if (err == null) return false
        if (err is com.jcraft.jsch.SftpException && err.id == com.jcraft.jsch.ChannelSftp.SSH_FX_PERMISSION_DENIED) {
            return true
        }
        val msg = "${err.message.orEmpty()} ${err.cause?.message.orEmpty()}".lowercase(Locale.US)
        return "permission denied" in msg ||
            "operation not permitted" in msg ||
            "access denied" in msg ||
            "eacces" in msg ||
            "eperm" in msg
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        if (bytesPerSec < 1024L) return "$bytesPerSec B/s"
        val kb = bytesPerSec / 1024.0
        if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB/s", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB/s", mb)
        return String.format(Locale.getDefault(), "%.2f GB/s", mb / 1024.0)
    }

    fun formatElapsedMs(elapsedMs: Long): String {
        val safeMs = elapsedMs.coerceAtLeast(0L)
        if (safeMs < 1000L) return "${safeMs}ms"
        val totalSec = safeMs / 1000L
        if (totalSec < 60L) {
            val tenths = (safeMs % 1000L) / 100L
            return "${totalSec}.${tenths}s"
        }
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return if (mins < 60L) "${mins}m ${secs}s" else "${mins / 60L}h ${mins % 60L}m"
    }
}

/**
 * Local device filesystem manager matching ServerBox (`local.dart`):
 * - Uses `/storage/emulated/0` when All Files Access (`MANAGE_EXTERNAL_STORAGE` on API 30+, or legacy read/write on API <= 29) is granted.
 * - Falls back gracefully to app-private `sftp_workspace` / App Downloads until storage permission is granted, and auto-switches when granted.
 */
class LocalWorkspaceManager(private val appContext: Context) {

    companion object {
        const val ANDROID_STORAGE_ROOT = "/storage/emulated/0"
    }

    fun appWorkspaceDir(): File = File(appContext.filesDir, "sftp_workspace").apply { mkdirs() }

    fun externalDownloadsDir(): File? =
        appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.apply { mkdirs() }

    fun androidStorageRootDir(): File {
        val ext = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
        return if (ext != null && ext.exists()) ext else File(ANDROID_STORAGE_ROOT)
    }

    fun hasFullStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            val readOk = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val writeOk = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            readOk && writeOk
        }
    }

    fun createManageAllFilesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createManageAllFilesFallbackIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun defaultRootDir(): File {
        if (hasFullStorageAccess()) {
            val root = androidStorageRootDir()
            if (root.exists() && root.isDirectory) return root
        }
        return appWorkspaceDir()
    }

    fun availableRoots(): List<Pair<String, File>> = buildList {
        if (hasFullStorageAccess()) {
            val root = androidStorageRootDir()
            add("Storage" to root)
            val dl = File(root, "Download")
            if (dl.exists() && dl.isDirectory) add("Download" to dl)
            val docs = File(root, "Documents")
            if (docs.exists() && docs.isDirectory) add("Documents" to docs)
            add("Workspace" to appWorkspaceDir())
        } else {
            add("Workspace" to appWorkspaceDir())
            externalDownloadsDir()?.let { add("App Downloads" to it) }
        }
    }

    fun isWithinAllowedRoots(dir: File): Boolean {
        val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: return false
        if (hasFullStorageAccess()) {
            val extRoot = runCatching { androidStorageRootDir().canonicalPath }.getOrNull()
            if (extRoot != null && (canonical == extRoot || canonical.startsWith("$extRoot${File.separator}"))) {
                return true
            }
            if (canonical == ANDROID_STORAGE_ROOT || canonical.startsWith("$ANDROID_STORAGE_ROOT/")) {
                return true
            }
        }
        val appRoots = listOfNotNull(appWorkspaceDir(), externalDownloadsDir())
        return appRoots.any { root ->
            val rootCanon = runCatching { root.canonicalPath }.getOrNull() ?: return@any false
            canonical == rootCanon || canonical.startsWith("$rootCanon${File.separator}")
        }
    }

    fun canNavigateUp(dir: File): Boolean {
        val parent = dir.parentFile ?: return false
        return isWithinAllowedRoots(parent)
    }

    suspend fun listDirectory(dir: File): List<LocalFileItem> = withContext(Dispatchers.IO) {
        if (!dir.exists() && isWithinAllowedRoots(dir)) {
            runCatching { dir.mkdirs() }
        }
        val children = dir.listFiles()?.toList().orEmpty()
        children.map { f ->
            LocalFileItem(
                name = f.name,
                fullPath = f.absolutePath,
                isDirectory = f.isDirectory,
                sizeBytes = if (f.isDirectory) 0L else f.length(),
                modifiedEpochMs = f.lastModified()
            )
        }
    }

    suspend fun createDirectory(parent: File, name: String): File = withContext(Dispatchers.IO) {
        val clean = sanitizeFileName(name)
        val target = File(parent, clean)
        if (!target.exists() && !target.mkdirs()) {
            error("Could not create folder '$clean'")
        }
        target
    }

    suspend fun createEmptyFile(parent: File, name: String): File = withContext(Dispatchers.IO) {
        val clean = sanitizeFileName(name)
        val target = File(parent, clean)
        target.parentFile?.mkdirs()
        if (!target.exists() && !target.createNewFile()) {
            error("Could not create file '$clean'")
        }
        target
    }

    suspend fun rename(file: File, newName: String): File = withContext(Dispatchers.IO) {
        val clean = sanitizeFileName(newName)
        val dest = File(file.parentFile ?: defaultRootDir(), clean)
        if (dest.exists()) error("'$clean' already exists")
        if (!file.renameTo(dest)) error("Rename failed")
        dest
    }

    suspend fun duplicate(file: File): File = withContext(Dispatchers.IO) {
        val parent = file.parentFile ?: defaultRootDir()
        val dest = resolveUniqueLocalFile(parent, file.name)
        if (file.isDirectory) {
            file.copyRecursively(dest, overwrite = false)
        } else {
            file.copyTo(dest, overwrite = false)
        }
        dest
    }

    suspend fun deleteAll(files: List<File>) = withContext(Dispatchers.IO) {
        files.forEach { f ->
            if (f.isDirectory) {
                if (!f.deleteRecursively()) error("Failed to delete folder '${f.name}'")
            } else {
                if (f.exists() && !f.delete()) error("Failed to delete file '${f.name}'")
            }
        }
    }

    suspend fun readTextFile(file: File, maxBytes: Int = 1024 * 1024): String = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) error("File not found: ${file.name}")
        if (file.length() > maxBytes) error("File is too large for inline editor (> 1 MB).")
        val bytes = file.readBytes()
        if (bytes.any { it == 0.toByte() }) error("Binary file cannot be opened in the text editor.")
        String(bytes, Charsets.UTF_8)
    }

    suspend fun writeTextFile(file: File, content: String) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.writeText(content, Charsets.UTF_8)
    }

    fun openFileExternally(context: Context, file: File) {
        val sharedCacheCanon = runCatching { File(appContext.cacheDir, "shared").canonicalPath }.getOrNull()
        val fileCanon = runCatching { file.canonicalPath }.getOrNull()
        val inSharedCache = sharedCacheCanon != null && fileCanon != null &&
            fileCanon.startsWith("$sharedCacheCanon${File.separator}")
        require(isWithinAllowedRoots(file) || inSharedCache) {
            "File is outside shareable workspace roots."
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val ext = file.extension.lowercase(Locale.US)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (ext) {
                "txt", "log", "md", "markdown", "json", "json5", "jsonl",
                "xml", "yaml", "yml", "toml", "ini", "conf", "config",
                "sh", "bash", "zsh", "fish", "dart", "js", "jsx", "ts",
                "tsx", "html", "css", "py", "go", "rs", "java", "kt",
                "kts", "c", "cc", "cpp", "h", "hpp", "php", "rb", "swift" -> "text/plain"
                else -> "application/octet-stream"
            }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
        }
        context.startActivity(Intent.createChooser(viewIntent, "Open ${file.name}"))
    }

    fun resolveUniqueLocalFile(parentDir: File, fileName: String): File {
        val safeName = sanitizeFileName(fileName)
        var candidate = File(parentDir, safeName)
        if (!candidate.exists()) return candidate
        val dotIdx = safeName.lastIndexOf('.')
        val stem = if (dotIdx > 0) safeName.substring(0, dotIdx) else safeName
        val ext = if (dotIdx > 0) safeName.substring(dotIdx) else ""
        var counter = 1
        while (counter < 999) {
            candidate = File(parentDir, "${stem}_$counter$ext")
            if (!candidate.exists()) return candidate
            counter++
        }
        return File(parentDir, "${stem}_${System.currentTimeMillis()}$ext")
    }

    private fun sanitizeFileName(name: String): String {
        val clean = name.trim()
        require(clean.isNotEmpty() && !clean.contains('/') && !clean.contains('\\') && clean != "." && clean != "..") {
            "Invalid name: '$name'"
        }
        return clean
    }
}
