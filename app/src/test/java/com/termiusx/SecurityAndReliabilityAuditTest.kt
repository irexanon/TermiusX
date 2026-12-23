package com.termiusx

import android.app.Application
import android.os.Looper
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.CommandHistoryEntity
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.KeychainEntryType
import com.termiusx.data.local.PortForwardEntity
import com.termiusx.data.local.PortForwardType
import com.termiusx.data.local.RecentConnectionEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.monitor.DockerAction
import com.termiusx.monitor.ServerOpsParsers
import com.termiusx.monitor.ServiceAction
import com.termiusx.security.VaultCrypto
import com.termiusx.ssh.LocalWorkspaceManager
import com.termiusx.ssh.SftpClientSession
import com.termiusx.ssh.SshConnectionEngine
import com.termiusx.ssh.TelnetIacProcessor
import com.termiusx.ssh.TunnelEngine
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.ui.PinVerifyResult
import com.termiusx.ui.TermiVaultViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecurityAndReliabilityAuditTest {

    @Test
    fun sftpRecursiveDownloadBlocksPathTraversal() {
        val tempRoot = Files.createTempDirectory("sftp_audit_root").toFile()
        try {
            val subDir = File(tempRoot, "nested").apply { mkdirs() }
            val evilNames = listOf(
                "..",
                ".",
                "",
                "   ",
                "../escaped.txt",
                "../../datastore/termivault_prefs.preferences_pb",
                "/etc/passwd",
                "sub/dir/file.txt",
                "win\\path.txt",
                "null\u0000byte.txt"
            )
            evilNames.forEach { name ->
                assertNull(
                    "Expected traversal/unsafe name '$name' to be rejected",
                    SftpClientSession.resolveSafeLocalChild(tempRoot, subDir, name)
                )
            }
            val safe = SftpClientSession.resolveSafeLocalChild(tempRoot, subDir, "nginx.conf")
            assertNotNull(safe)
            assertTrue(safe!!.canonicalPath.startsWith(tempRoot.canonicalPath + File.separator))

            val dotFile = SftpClientSession.resolveSafeLocalChild(tempRoot, subDir, ".env")
            assertNotNull(dotFile)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun sudoCommandNeverEmbedsPasswordInRemoteArgv() {
        val cmd = SftpClientSession.buildSudoCommandWithoutSecret("ls -la '/etc/shadow'")
        assertTrue(cmd.startsWith("sudo -S -p '' -- sh -c "))
        assertFalse(cmd.contains("printf"))
        assertFalse(cmd.contains("| sudo"))
    }

    @Test
    fun terminalOsc8BlocksUnsafeUriSchemesAndAllowsHttps() {
        val emulator = TerminalEmulator(initialCols = 80, initialRows = 24)
        // Malicious OSC 8 links must be stripped
        val unsafeUrls = listOf(
            "file:///data/data/com.aistudio.termivault.kqrxmz/files/datastore/termivault_prefs.preferences_pb",
            "intent://scan/#Intent;scheme=zxing;end",
            "javascript:alert(1)",
            "tel:+15551234567",
            "https://evil.example/with space"
        )
        unsafeUrls.forEach { badUrl ->
            assertFalse("Expected unsafe URL '$badUrl' to be blocked", TerminalEmulator.isSafeHyperlinkUrl(badUrl))
            val bytes = "\u001B]8;;$badUrl\u0007CLICK\u001B]8;;\u0007\r\n".toByteArray(Charsets.UTF_8)
            emulator.feedBytes(bytes, bytes.size, flushImmediately = true)
        }
        val snapAfterBad = emulator.snapshot.value
        for (r in 0 until snapAfterBad.rows) {
            for (c in 0 until snapAfterBad.cols) {
                assertNull(
                    "Unsafe OSC 8 hyperlink leaked into terminal cell ($r,$c)",
                    snapAfterBad.screen[r].cells[c].style.hyperlink
                )
            }
        }

        // Valid HTTPS OSC 8 hyperlink must work
        val goodUrl = "https://docs.example.com/ssh/guide?v=1#top"
        assertTrue(TerminalEmulator.isSafeHyperlinkUrl(goodUrl))
        val goodBytes = "\u001B]8;;$goodUrl\u0007DOCS\u001B]8;;\u0007".toByteArray(Charsets.UTF_8)
        emulator.feedBytes(goodBytes, goodBytes.size, flushImmediately = true)
        val snapAfterGood = emulator.snapshot.value
        val found = snapAfterGood.screen.any { line ->
            line.cells.any { it.style.hyperlink == goodUrl }
        }
        assertTrue("Valid HTTPS OSC 8 hyperlink should be attached to terminal cells", found)
    }

    @Test
    fun localWorkspaceBlocksExternalSharingOfPrivateAppFiles() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val workspace = LocalWorkspaceManager(context)
        val privatePrefsFile = File(context.filesDir, "datastore/termivault_prefs.preferences_pb").apply {
            parentFile?.mkdirs()
            writeText("sensitive-pin-hash")
        }
        assertFalse(workspace.isWithinAllowedRoots(privatePrefsFile))

        var threw = false
        try {
            workspace.openFileExternally(context, privatePrefsFile)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("openFileExternally must reject files outside shareable workspace roots", threw)

        // Traversal filenames must be rejected by resolveUniqueLocalFile; safe names stay contained
        val root = workspace.appWorkspaceDir()
        var traversalRejected = false
        try {
            workspace.resolveUniqueLocalFile(root, "../../evil.txt")
        } catch (_: IllegalArgumentException) {
            traversalRejected = true
        }
        assertTrue("resolveUniqueLocalFile must reject traversal names", traversalRejected)

        val resolved = workspace.resolveUniqueLocalFile(root, "report.txt")
        assertTrue(resolved.canonicalPath.startsWith(root.canonicalPath + File.separator))
    }

    @Test
    fun liveLocalLoopbackTelnetServerHandshakeAndEcho() = runBlocking {
        val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        val port = server.localPort
        val receivedFromClient = ByteArrayOutputStream()
        val serverDone = CountDownLatch(1)

        val serverThread = thread(start = true) {
            try {
                server.soTimeout = 5_000
                server.accept().use { client ->
                    client.soTimeout = 3_000
                    val out = client.getOutputStream()
                    val inp = client.getInputStream()
                    // Send IAC DO NAWS (255, 253, 31) + banner
                    out.write(byteArrayOf(255.toByte(), 253.toByte(), 31.toByte()))
                    out.write("WELCOME_AUDIT_SERVER\r\n".toByteArray(Charsets.US_ASCII))
                    out.flush()

                    val buf = ByteArray(1024)
                    val deadline = System.currentTimeMillis() + 2_000L
                    while (System.currentTimeMillis() < deadline) {
                        val n = runCatching { inp.read(buf) }.getOrDefault(-1)
                        if (n <= 0) break
                        receivedFromClient.write(buf, 0, n)
                        if (receivedFromClient.toString(Charsets.US_ASCII.name()).contains("PING_AUDIT")) {
                            out.write("PONG_AUDIT\r\n".toByteArray(Charsets.US_ASCII))
                            out.flush()
                            break
                        }
                    }
                }
            } finally {
                serverDone.countDown()
                runCatching { server.close() }
            }
        }

        val transport = SshConnectionEngine.openTelnet("127.0.0.1", port)
        try {
            assertTrue(transport.isConnected())
            val iac = TelnetIacProcessor(
                terminalType = "xterm-256color",
                onRequestNaws = { transport.sendCurrentNaws() }
            )
            val buf = ByteArray(1024)
            val n1 = transport.inputStream.read(buf)
            assertTrue(n1 > 0)
            val clean1 = String(iac.process(buf, n1, transport.outputStream), Charsets.US_ASCII)
            assertTrue("Expected server banner, got: $clean1", clean1.contains("WELCOME_AUDIT_SERVER"))

            transport.outputStream.write("PING_AUDIT\r\n".toByteArray(Charsets.US_ASCII))
            transport.outputStream.flush()

            val n2 = transport.inputStream.read(buf)
            assertTrue(n2 > 0)
            val clean2 = String(iac.process(buf, n2, transport.outputStream), Charsets.US_ASCII)
            assertTrue("Expected PONG_AUDIT echo, got: $clean2", clean2.contains("PONG_AUDIT"))

            assertTrue(serverDone.await(3, TimeUnit.SECONDS))
            val clientBytes = receivedFromClient.toByteArray()
            // Verify client replied with IAC WILL NAWS (255, 251, 31)
            val hasWillNaws = (0 until clientBytes.size - 2).any { i ->
                (clientBytes[i].toInt() and 0xFF) == 255 &&
                    (clientBytes[i + 1].toInt() and 0xFF) == 251 &&
                    (clientBytes[i + 2].toInt() and 0xFF) == 31
            }
            assertTrue("Telnet client should reply IAC WILL NAWS to server DO NAWS", hasWillNaws)
        } finally {
            transport.close()
            assertFalse(transport.isConnected())
            serverThread.join(2_000)
        }
    }

    @Test
    fun atomicEncryptedBackupExportAndRestoreRoundTrip() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db1 = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val db2 = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo1 = VaultRepository(db1)
            val repo2 = VaultRepository(db2)

            val groupId = repo1.saveGroup(HostGroupEntity(name = "Production"))
            val keyId = repo1.saveKeychain(
                entry = KeychainEntity(
                    label = "Deploy Key",
                    entryType = KeychainEntryType.SSH_KEY.name,
                    username = "ubuntu",
                    algorithm = "Ed25519",
                    publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIAuditTest",
                    fingerprintSha256 = "SHA256:auditfingerprint123"
                ),
                rawSecret = "-----BEGIN OPENSSH PRIVATE KEY-----\nTEST\n-----END OPENSSH PRIVATE KEY-----",
                rawPassphrase = "key-passphrase-123"
            )
            val snippetId = repo1.saveSnippet(SnippetEntity(title = "Disk", command = "df -h"))
            val hostId = repo1.saveHost(
                HostEntity(
                    label = "Edge-01",
                    address = "10.0.1.50",
                    port = 2222,
                    protocol = ConnectionProtocol.SSH.name,
                    username = "deploy",
                    groupId = groupId,
                    keychainId = keyId,
                    startupSnippetId = snippetId
                ),
                rawPassword = "super-secret-password",
                rawProxyPassword = null
            )
            repo1.savePortForward(
                PortForwardEntity(
                    label = "Postgres Tunnel",
                    hostId = hostId,
                    type = PortForwardType.LOCAL.name,
                    bindHost = "127.0.0.1",
                    bindPort = 5432,
                    targetHost = "127.0.0.1",
                    targetPort = 5432
                )
            )
            repo1.trustKnownHost("10.0.1.50", 2222, "ssh-ed25519", "SHA256:hostfp", "AAAAB3...")

            val encrypted = repo1.exportBackup("StrongPassphrase!2026")
            assertTrue(encrypted.startsWith("TVAULT1:"))
            assertFalse(encrypted.contains("super-secret-password"))

            // Wrong passphrase must fail cleanly
            var wrongPassFailed = false
            try {
                repo2.importBackup(encrypted, "WrongPass123")
            } catch (_: Throwable) {
                wrongPassFailed = true
            }
            assertTrue(wrongPassFailed)
            assertEquals(0, repo2.hosts.first().size)

            // Correct passphrase restores everything atomically with remapped foreign keys
            val count = repo2.importBackup(encrypted, "StrongPassphrase!2026")
            assertTrue("Expected restored items >= 4, got $count", count >= 4)
            val restoredHost = repo2.hosts.first().single()
            assertEquals("Edge-01", restoredHost.label)
            assertNotNull(restoredHost.groupId)
            assertNotNull(restoredHost.keychainId)
            val resolved = repo2.resolveHostConfig(restoredHost, "termius_dark")
            assertEquals("super-secret-password", resolved.effectivePassword)
            assertEquals("key-passphrase-123", resolved.decryptedPassphrase)
            assertEquals("Disk", resolved.effectiveStartupSnippet?.title)
            assertEquals(1, repo2.portForwards.first().size)
            assertEquals(1, repo2.knownHosts.first().size)
        } finally {
            db1.close()
            db2.close()
        }
    }

    @Test
    fun viewModelPinRateLimitingAndColdStartLockGate() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TermiVaultViewModel(app)
        try {
            // Wait for DataStore first emission (pumping Main Looper for viewModelScope)
            var waited = 0
            while (!vm.preferencesLoaded.value && waited < 80) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(25)
                waited++
            }
            assertTrue("Preferences should load from DataStore", vm.preferencesLoaded.value)

            // Save a real PIN hash directly and wait for StateFlow sync
            val pinHash = VaultCrypto.hashPin("2580")
            vm.prefsRepository.updateAppPinHash(pinHash)
            waited = 0
            while (vm.preferences.value.appPinHash != pinHash && waited < 80) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(25)
                waited++
            }
            assertEquals(pinHash, vm.preferences.value.appPinHash)

            vm.lockVaultNow()
            assertTrue(vm.isLocked.value)

            // 4 wrong attempts return Incorrect with decreasing attempts, 5th triggers 30s lockout
            for (attempt in 1..4) {
                val res = vm.verifyPinAsync("0000")
                assertTrue(res is PinVerifyResult.Incorrect)
                assertEquals(5 - attempt, (res as PinVerifyResult.Incorrect).remainingAttempts)
            }
            val fifth = vm.verifyPinAsync("0000")
            assertTrue("5th failed PIN attempt must lock out", fifth is PinVerifyResult.LockedOut)
            assertTrue(vm.isLocked.value)

            // Even the right PIN is blocked during cooldown
            val duringLockout = vm.verifyPinAsync("2580")
            assertTrue(duringLockout is PinVerifyResult.LockedOut)

            // Biometric unlock resets lockout counter cleanly
            vm.unlockVault()
            assertFalse(vm.isLocked.value)
            vm.lockVaultNow()
            val afterReset = vm.verifyPinAsync("2580")
            assertEquals(PinVerifyResult.Unlocked, afterReset)
            assertFalse(vm.isLocked.value)
        } finally {
            vm.prefsRepository.updateAppPinHash("")
            vm.sessionManager.shutdown()
        }
    }

    @Test
    fun localShellTransportLifecycleAndMonitorParsersHandleEdgeCases() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        // Real local shell process executes cleanly and closes without API-26 crash
        val shell = SshConnectionEngine.openLocalShell(context)
        try {
            assertTrue(shell.isConnected())
            shell.outputStream.write("echo AUDIT_SHELL_OK\nexit\n".toByteArray(Charsets.UTF_8))
            shell.outputStream.flush()
            val output = shell.inputStream.bufferedReader().readText()
            assertTrue("Expected shell output, got: $output", output.contains("AUDIT_SHELL_OK"))
        } finally {
            shell.close()
        }

        // Edge-case malformed telemetry must never throw & command builders must reject shell injection
        val dockerRaw = buildString {
            appendLine("docker")
            appendLine(ServerOpsParsers.DOCKER_SEP)
            appendLine("bad_line_without_delimiters")
            appendLine("abc123\tweb\tnginx:1.27\trunning\tUp 2 hours\t0.0.0.0:80->80/tcp")
            appendLine(ServerOpsParsers.DOCKER_SEP)
        }
        val parsed = ServerOpsParsers.parseDockerOutput(dockerRaw)
        assertEquals(1, parsed.containers.size)
        assertEquals("web", parsed.containers.first().name)
        assertTrue(parsed.containers.first().isRunning)

        var rejectedDocker = false
        try {
            ServerOpsParsers.buildDockerActionCommand("docker", "abc; rm -rf /", DockerAction.RESTART)
        } catch (_: IllegalArgumentException) {
            rejectedDocker = true
        }
        assertTrue("Docker command builder must reject shell metacharacters", rejectedDocker)

        var rejectedService = false
        try {
            ServerOpsParsers.buildServiceActionCommand("nginx; id", ServiceAction.RESTART)
        } catch (_: IllegalArgumentException) {
            rejectedService = true
        }
        assertTrue("Service command builder must reject shell metacharacters", rejectedService)
    }

    @Test
    fun roomMigration2To3PreservesExistingDataAndMatchesV3Schema() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "migration_audit_${System.nanoTime()}.db"
        try {
            // Seed a realistic Room v2 SQLite database before running MIGRATION_2_3
            val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `host_groups` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `name` TEXT NOT NULL,
                                `iconName` TEXT NOT NULL,
                                `parentGroupId` INTEGER,
                                `defaultUsername` TEXT NOT NULL,
                                `defaultPort` INTEGER,
                                `defaultKeychainId` INTEGER,
                                `defaultJumpHostId` INTEGER,
                                `defaultEnvVars` TEXT NOT NULL,
                                `defaultStartupSnippetId` INTEGER,
                                `defaultThemeId` TEXT NOT NULL,
                                `isExpanded` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `hosts` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `label` TEXT NOT NULL,
                                `address` TEXT NOT NULL,
                                `port` INTEGER,
                                `protocol` TEXT NOT NULL,
                                `username` TEXT NOT NULL,
                                `encryptedPassword` TEXT NOT NULL,
                                `keychainId` INTEGER,
                                `groupId` INTEGER,
                                `jumpHostId` INTEGER,
                                `proxyType` TEXT NOT NULL,
                                `proxyHost` TEXT NOT NULL,
                                `proxyPort` INTEGER NOT NULL,
                                `proxyUsername` TEXT NOT NULL,
                                `encryptedProxyPassword` TEXT NOT NULL,
                                `envVars` TEXT NOT NULL,
                                `startupSnippetId` INTEGER,
                                `themeId` TEXT NOT NULL,
                                `fontSizeSp` REAL,
                                `keepAliveSeconds` INTEGER NOT NULL,
                                `agentForwarding` INTEGER NOT NULL,
                                `tags` TEXT NOT NULL,
                                `notes` TEXT NOT NULL,
                                `osIcon` TEXT NOT NULL,
                                `lastConnectedAt` INTEGER,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `keychain_entries` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `label` TEXT NOT NULL,
                                `entryType` TEXT NOT NULL,
                                `username` TEXT NOT NULL,
                                `algorithm` TEXT NOT NULL,
                                `publicKey` TEXT NOT NULL,
                                `fingerprintSha256` TEXT NOT NULL,
                                `encryptedSecret` TEXT NOT NULL,
                                `encryptedPassphrase` TEXT NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `snippets` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `title` TEXT NOT NULL,
                                `command` TEXT NOT NULL,
                                `packageTag` TEXT NOT NULL,
                                `runImmediately` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `port_forwards` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `label` TEXT NOT NULL,
                                `type` TEXT NOT NULL,
                                `bindHost` TEXT NOT NULL,
                                `bindPort` INTEGER NOT NULL,
                                `targetHost` TEXT NOT NULL,
                                `targetPort` INTEGER NOT NULL,
                                `hostId` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `known_hosts` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `hostAddress` TEXT NOT NULL,
                                `port` INTEGER NOT NULL,
                                `keyType` TEXT NOT NULL,
                                `fingerprintSha256` TEXT NOT NULL,
                                `publicKeyBase64` TEXT NOT NULL,
                                `trustedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `session_logs` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `hostLabel` TEXT NOT NULL,
                                `hostAddress` TEXT NOT NULL,
                                `protocol` TEXT NOT NULL,
                                `startedAt` INTEGER NOT NULL,
                                `endedAt` INTEGER NOT NULL,
                                `transcript` TEXT NOT NULL,
                                `note` TEXT NOT NULL,
                                `isBookmarked` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO hosts (
                                id, label, address, port, protocol, username, encryptedPassword,
                                proxyType, proxyHost, proxyPort, proxyUsername, encryptedProxyPassword,
                                envVars, themeId, keepAliveSeconds, agentForwarding, tags, notes, osIcon, createdAt
                            ) VALUES (
                                1, 'Prod Bastion', '10.0.0.10', 22, 'SSH', 'ubuntu', '',
                                'NONE', '', 1080, '', '',
                                '', '', 30, 0, 'prod', 'legacy v2 host', 'ubuntu', 1700000000000
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO keychain_entries (
                                id, label, entryType, username, algorithm, publicKey,
                                fingerprintSha256, encryptedSecret, encryptedPassphrase, createdAt
                            ) VALUES (
                                1, 'Deploy Key', 'SSH_KEY', 'ubuntu', 'Ed25519', 'ssh-ed25519 AAAA',
                                'SHA256:test', '', '', 1700000000000
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO port_forwards (
                                id, label, type, bindHost, bindPort, targetHost, targetPort, hostId, createdAt
                            ) VALUES (
                                1, 'Local SOCKS', 'DYNAMIC', '127.0.0.1', 1080, '127.0.0.1', 80, 1, 1700000000000
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val v2Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
            v2Helper.writableDatabase.close()
            v2Helper.close()

            // Open with Room v3 + real migrations — Room validates every column/type/table automatically
            val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
                .allowMainThreadQueries()
                .build()
            try {
                val hosts = db.hostDao().getAllOnce()
                assertEquals(1, hosts.size)
                val migratedHost = hosts.first()
                assertEquals("Prod Bastion", migratedHost.label)
                assertEquals("", migratedHost.customColorHex)
                assertFalse(migratedHost.compressionEnabled)
                assertFalse(migratedHost.legacyAlgorithms)
                assertEquals(15, migratedHost.connectTimeoutSec)
                assertFalse(migratedHost.isFavorite)

                val keys = db.keychainDao().getAllOnce()
                assertEquals(1, keys.size)
                assertEquals("", keys.first().keystoreAlias)

                val forwards = db.portForwardDao().getAllOnce()
                assertEquals(1, forwards.size)
                assertFalse(forwards.first().autoStart)

                // Newly created v3 tables accept reads & writes cleanly
                db.commandHistoryDao().upsert(CommandHistoryEntity(command = "uptime", hostId = 1L))
                assertEquals(1, db.commandHistoryDao().observeRecent().first().size)

                db.recentConnectionDao().upsert(
                    RecentConnectionEntity(
                        label = "Prod Bastion",
                        targetSpec = "ubuntu@10.0.0.10:22",
                        hostId = 1L
                    )
                )
                assertEquals(1, db.recentConnectionDao().observeRecent().first().size)
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun socks5LoopbackBindHostCheckFlagsNetworkExposure() {
        assertTrue(TunnelEngine.isLoopbackBindHost(""))
        assertTrue(TunnelEngine.isLoopbackBindHost("127.0.0.1"))
        assertTrue(TunnelEngine.isLoopbackBindHost("  localhost  "))
        assertTrue(TunnelEngine.isLoopbackBindHost("LOCALHOST"))
        assertTrue(TunnelEngine.isLoopbackBindHost("::1"))
        assertTrue(TunnelEngine.isLoopbackBindHost("[::1]"))
        assertTrue(TunnelEngine.isLoopbackBindHost("0:0:0:0:0:0:0:1"))

        assertFalse(TunnelEngine.isLoopbackBindHost("0.0.0.0"))
        assertFalse(TunnelEngine.isLoopbackBindHost("::"))
        assertFalse(TunnelEngine.isLoopbackBindHost("192.168.1.50"))
        assertFalse(TunnelEngine.isLoopbackBindHost("10.0.0.12"))
        assertFalse(TunnelEngine.isLoopbackBindHost("my-phone.local"))
    }
}
