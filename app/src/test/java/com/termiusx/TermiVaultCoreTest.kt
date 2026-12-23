package com.termiusx

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.local.KeychainEntity
import com.termiusx.data.local.SnippetEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.monitor.ServerOpsParsers
import com.termiusx.monitor.ServerTelemetryParser
import com.termiusx.monitor.WakeOnLanSender
import com.termiusx.monitor.WolHostConfig
import com.termiusx.security.VaultCrypto
import com.termiusx.ssh.LocalWorkspaceManager
import com.termiusx.ssh.SftpArchiveHelper
import com.termiusx.ssh.SftpFileItem
import com.termiusx.ssh.SftpSortMode
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ssh.SshKeyAlgorithm
import com.termiusx.ssh.SshKeyGenerator
import com.termiusx.ssh.TelnetIacProcessor
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.graphics.Color
import com.termiusx.terminal.TerminalColor
import com.termiusx.terminal.TerminalCursorShape
import com.termiusx.terminal.TerminalEmulator
import com.termiusx.terminal.TerminalPoint
import com.termiusx.terminal.TerminalSelection
import com.termiusx.terminal.UnderlineStyle
import com.termiusx.ui.sftp.sortRemoteFiles
import com.termiusx.ui.terminal.TerminalSurfaceView
import com.termiusx.ui.theme.TerminalThemes
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TermiVaultCoreTest {

    @Test
    fun `terminal emulator parses SGR colors, truecolor, and alternate screen buffer`() {
        val emu = TerminalEmulator(initialCols = 40, initialRows = 10)
        emu.feedLocalText("\u001B[32mHello\u001B[0m \u001B[38;2;255;128;64mRGB\u001B[0m\n")
        val snap = emu.snapshot.value
        assertEquals("Hello RGB", snap.screen[0].plainText())
        assertEquals(TerminalColor.Indexed(2), snap.screen[0].cells[0].style.fg)
        assertEquals(TerminalColor.Rgb(255, 128, 64), snap.screen[0].cells[6].style.fg)

        // Switch to alternate buffer (vim/htop), write, then restore main screen
        emu.feedLocalText("\u001B[?1049hALT SCREEN")
        assertTrue(emu.snapshot.value.isAlternateScreen)
        assertEquals("ALT SCREEN", emu.snapshot.value.screen[0].plainText())

        emu.feedLocalText("\u001B[?1049l")
        assertFalse(emu.snapshot.value.isAlternateScreen)
        assertEquals("Hello RGB", emu.snapshot.value.screen[0].plainText())
    }

    @Test
    fun `terminal emulator handles wide unicode, bracketed paste, mouse, DECCKM, OSC 7, and search`() {
        var detectedCwd: String? = null
        val emu = TerminalEmulator(
            initialCols = 40,
            initialRows = 6,
            onCwdChange = { detectedCwd = it }
        )

        // Wide CJK + Emoji cell widths (width = 2 followed by continuation width = 0)
        emu.feedLocalText("A中🚀B\n")
        val row0 = emu.snapshot.value.screen[0]
        assertEquals("A中🚀B", row0.plainText())
        assertEquals(1, row0.cells[0].width)
        assertEquals(2, row0.cells[1].width)
        assertEquals(0, row0.cells[2].width)
        assertEquals(2, row0.cells[3].width)
        assertEquals(0, row0.cells[4].width)
        assertEquals(1, row0.cells[5].width)

        // DEC Private Modes: Bracketed paste, DECCKM, SGR Mouse
        emu.feedLocalText("\u001B[?2004h\u001B[?1h\u001B[?1000h\u001B[?1006h")
        assertTrue(emu.snapshot.value.bracketedPasteMode)
        assertTrue(emu.snapshot.value.applicationCursorKeys)
        assertTrue(emu.snapshot.value.mouseReportingEnabled)
        assertTrue(emu.snapshot.value.sgrMouseMode)

        emu.feedLocalText("\u001B[?2004l\u001B[?1l")
        assertFalse(emu.snapshot.value.bracketedPasteMode)
        assertFalse(emu.snapshot.value.applicationCursorKeys)

        // OSC 7 Current Working Directory detection
        emu.feedLocalText("\u001B]7;file://prod-box/var/log/nginx\u0007")
        assertEquals("/var/log/nginx", detectedCwd)
        assertEquals("/var/log/nginx", emu.snapshot.value.currentWorkingDir)

        // Scrollback & searchLines
        for (i in 1..12) {
            emu.feedLocalText("log-line-$i status=${if (i % 4 == 0) "ERROR" else "OK"}\n")
        }
        val matches = emu.searchLines("ERROR")
        assertEquals(3, matches.size)
    }

    @Test
    fun `terminal emulator handles colon SGR, DCS consumption, DEC box drawing, REP, IRM, OSC 11 and 52, DA2, XTWINOPS, and resize pull-down`() {
        val responses = mutableListOf<String>()
        var copiedText: String? = null
        val emu = TerminalEmulator(
            initialCols = 40,
            initialRows = 8,
            onDeviceResponse = { responses += String(it, Charsets.UTF_8) },
            onClipboardCopy = { copiedText = it }
        )

        // 1. ITU T.416 colon-separated SGR truecolor, 256-color, and styled underline
        emu.feedLocalText("\u001B[38:2::10:20:30;4:3mA\u001B[38:5:196mB\u001B[0m")
        val row0 = emu.snapshot.value.screen[0]
        assertEquals(TerminalColor.Rgb(10, 20, 30), row0.cells[0].style.fg)
        assertTrue(row0.cells[0].style.underline)
        assertEquals(TerminalColor.Indexed(196), row0.cells[1].style.fg)

        // 2. DCS string (tmux/neovim XTGETTCAP) must be silently consumed without polluting screen
        emu.feedLocalText("\u001BP+q544e\u001B\\OK")
        assertEquals("ABOK", emu.snapshot.value.screen[0].plainText())

        // 3. DEC Special Graphics box-drawing charset (ESC ( 0 ... ESC ( B)
        emu.feedLocalText("\n\u001B(0lqqk\u001B(B")
        assertEquals("┌──┐", emu.snapshot.value.screen[1].plainText())

        // 4. CSI b (REP repeat preceding graphic char)
        emu.feedLocalText("\nX\u001B[4b")
        assertEquals("XXXXX", emu.snapshot.value.screen[2].plainText())

        // 5. CSI 4 h (IRM insert mode)
        emu.feedLocalText("\nAC\r\u001B[1C\u001B[4hB\u001B[4l")
        assertEquals("ABC", emu.snapshot.value.screen[3].plainText())

        // 6. OSC 11 query, CSI > c (DA2), CSI 18 t (XTWINOPS), and OSC 52 clipboard copy
        emu.feedLocalText("\u001B]11;?\u0007\u001B[>c\u001B[18t")
        assertTrue(responses.any { it.startsWith("\u001B]11;rgb:") })
        assertTrue(responses.any { it.startsWith("\u001B[>") && it.endsWith("c") })
        assertTrue(responses.contains("\u001B[8;8;40t"))

        // Base64("hello termius") = "aGVsbG8gdGVybWl1cw=="
        emu.feedLocalText("\u001B]52;c;aGVsbG8gdGVybWl1cw==\u0007")
        assertEquals("hello termius", copiedText)

        // 7. Resize pull-down restores scrolled-off lines when viewport grows taller
        emu.feedLocalText("\nL1\nL2\nL3\nL4\nL5\nL6\nL7\nL8\nL9\nL10")
        val scrollbackBefore = emu.snapshot.value.scrollback.size
        assertTrue(scrollbackBefore > 0)
        emu.resize(40, 12)
        assertTrue(emu.snapshot.value.scrollback.size < scrollbackBefore)
        assertTrue(emu.activeScreenPlainText().contains("L10"))
    }

    @Test
    fun `telnet IAC processor handles split chunks, escaped 0xFF, NAWS callback, and TTYPE subnegotiation`() {
        var nawsRequested = 0
        val processor = TelnetIacProcessor(
            terminalType = "xterm-256color",
            onRequestNaws = { nawsRequested++ }
        )
        val out = ByteArrayOutputStream()

        // Split IAC DO NAWS (255, 253, 31) across two packets + escaped 0xFF + plain text
        val chunk1 = byteArrayOf('H'.code.toByte(), 'i'.code.toByte(), 255.toByte(), 253.toByte())
        val chunk2 = byteArrayOf(
            31.toByte(), // completes DO NAWS
            255.toByte(), 255.toByte(), // literal 0xFF
            255.toByte(), 250.toByte(), 24.toByte(), 1.toByte(), 255.toByte(), 240.toByte(), // SB TTYPE SEND SE
            '!'.code.toByte()
        )
        val clean1 = processor.process(chunk1, chunk1.size, out)
        val clean2 = processor.process(chunk2, chunk2.size, out)

        assertArrayEquals(byteArrayOf('H'.code.toByte(), 'i'.code.toByte()), clean1)
        assertArrayEquals(byteArrayOf(255.toByte(), '!'.code.toByte()), clean2)
        assertEquals(1, nawsRequested)

        val replies = out.toByteArray()
        // Should start with WILL NAWS (255, 251, 31) followed by SB TTYPE IS xterm-256color SE
        assertEquals(255, replies[0].toInt() and 0xFF)
        assertEquals(251, replies[1].toInt() and 0xFF)
        assertEquals(31, replies[2].toInt() and 0xFF)
        val replyStr = String(replies, Charsets.ISO_8859_1)
        assertTrue(replyStr.contains("xterm-256color"))
    }

    @Test
    fun `vault crypto round-trip with keystore, passphrase backup, and PIN hashing`() {
        val secret = "-----BEGIN OPENSSH PRIVATE KEY-----\ntest_secret_value\n-----END OPENSSH PRIVATE KEY-----"
        val enc = VaultCrypto.encrypt(secret)
        assertTrue(enc.startsWith("v1:"))
        assertEquals(secret, VaultCrypto.decrypt(enc))

        val backup = VaultCrypto.encryptWithPassphrase("{\"hosts\":[]}", "strong-pass-123")
        assertTrue(backup.startsWith("TVAULT1:"))
        assertEquals("{\"hosts\":[]}", VaultCrypto.decryptWithPassphrase(backup, "strong-pass-123"))

        val wrongDecrypt = runCatching {
            VaultCrypto.decryptWithPassphrase(backup, "wrong-pass-999")
        }
        assertTrue(wrongDecrypt.isFailure)

        val pinHash = VaultCrypto.hashPin("4829")
        assertTrue(VaultCrypto.verifyPin("4829", pinHash))
        assertFalse(VaultCrypto.verifyPin("0000", pinHash))
        assertFalse(VaultCrypto.verifyPin("4829", "malformed-hash"))
    }

    @Test
    fun `ssh key generator creates encrypted Ed25519, ECDSA-256, and RSA keys and enforces passphrase`() {
        val ed25519 = SshKeyGenerator.generate(
            algorithm = SshKeyAlgorithm.ED25519,
            comment = "test@termiusx",
            passphrase = "secret-pass"
        )
        assertTrue(ed25519.publicKeyOpenSsh.startsWith("ssh-ed25519 "))
        assertTrue(ed25519.fingerprintSha256.startsWith("SHA256:"))

        // Valid passphrase succeeds
        val inspectedOk = SshKeyGenerator.inspectPrivateKey(ed25519.privateKeyPem, "secret-pass")
        assertTrue(inspectedOk.isSuccess)
        assertEquals(ed25519.fingerprintSha256, inspectedOk.getOrThrow().fingerprintSha256)

        // Wrong or blank passphrase MUST fail for encrypted Ed25519 key
        val inspectedWrong = SshKeyGenerator.inspectPrivateKey(ed25519.privateKeyPem, "wrong-pass")
        assertTrue(inspectedWrong.isFailure)
        val inspectedEmpty = SshKeyGenerator.inspectPrivateKey(ed25519.privateKeyPem, "")
        assertTrue(inspectedEmpty.isFailure)

        val ecdsa = SshKeyGenerator.generate(
            algorithm = SshKeyAlgorithm.ECDSA_256,
            comment = "ecdsa@termiusx",
            passphrase = ""
        )
        assertTrue(ecdsa.publicKeyOpenSsh.startsWith("ecdsa-sha2-nistp256 "))
        assertTrue(SshKeyGenerator.inspectPrivateKey(ecdsa.privateKeyPem, "").isSuccess)

        val rsa = SshKeyGenerator.generate(
            algorithm = SshKeyAlgorithm.RSA_2048,
            comment = "rsa@termiusx",
            passphrase = ""
        )
        assertTrue(rsa.publicKeyOpenSsh.startsWith("ssh-rsa "))
        assertTrue(SshKeyGenerator.inspectPrivateKey(rsa.privateKeyPem, "").isSuccess)
    }

    @Test
    fun `ssh config parser handles OpenSSH config round-trip, Host wildcard defaults, snippet variables, quick targets, and deep links`() {
        val rawConfig = """
            # Global wildcard defaults apply to subsequent concrete hosts
            Host *
                User ubuntu
                Compression yes
                ServerAliveInterval 60

            Host prod-api
                HostName 203.0.113.10
                User deploy
                Port 2222
                ForwardAgent yes
                ServerAliveInterval 45
                ConnectTimeout 25

            Host staging-box
                HostName 198.51.100.22
        """.trimIndent()

        val parsed = SshConfigParser.parseSshConfig(rawConfig)
        assertEquals(2, parsed.size)
        val host = parsed[0]
        assertEquals("prod-api", host.label)
        assertEquals("203.0.113.10", host.address)
        assertEquals("deploy", host.username)
        assertEquals(2222, host.port)
        assertTrue(host.agentForwarding)
        assertTrue(host.compressionEnabled)
        assertEquals(45, host.keepAliveSeconds)
        assertEquals(25, host.connectTimeoutSec)

        // staging-box inherits Host * defaults
        val staging = parsed[1]
        assertEquals("ubuntu", staging.username)
        assertTrue(staging.compressionEnabled)
        assertEquals(60, staging.keepAliveSeconds)

        val exported = SshConfigParser.exportSshConfig(parsed)
        assertTrue(exported.contains("Host prod-api"))
        assertTrue(exported.contains("HostName 203.0.113.10"))
        assertTrue(exported.contains("Port 2222"))
        assertTrue(exported.contains("ForwardAgent yes"))
        assertTrue(exported.contains("Compression yes"))

        val cmd = "docker logs --tail {{lines}} {{service}} && echo {{service}}"
        val vars = SshConfigParser.extractSnippetVariables(cmd)
        assertEquals(listOf("lines", "service"), vars)
        val rendered = SshConfigParser.interpolateSnippetVariables(
            cmd,
            mapOf("lines" to "200", "service" to "api-gateway")
        )
        assertEquals("docker logs --tail 200 api-gateway && echo api-gateway", rendered)

        val cliSpec = SshConfigParser.parseQuickTarget("ssh ops@10.0.1.5 -p 2200", ConnectionProtocol.SSH)
        assertEquals("ops", cliSpec.username)
        assertEquals("10.0.1.5", cliSpec.address)
        assertEquals(2200, cliSpec.port)
        assertEquals(ConnectionProtocol.SSH, cliSpec.protocol)

        val cliLoginFlag = SshConfigParser.parseQuickTarget("ssh -l deploy 10.0.0.5 -p 2222", ConnectionProtocol.SSH)
        assertEquals("deploy", cliLoginFlag.username)
        assertEquals("10.0.0.5", cliLoginFlag.address)
        assertEquals(2222, cliLoginFlag.port)

        val uriQuickTarget = SshConfigParser.parseQuickTarget("ssh://ops@10.0.0.9:2202", ConnectionProtocol.SSH)
        assertEquals("ops", uriQuickTarget.username)
        assertEquals("10.0.0.9", uriQuickTarget.address)
        assertEquals(2202, uriQuickTarget.port)

        val ipv6Spec = SshConfigParser.parseQuickTarget("admin@[2001:db8::1]:2222", ConnectionProtocol.SSH)
        assertEquals("admin", ipv6Spec.username)
        assertEquals("2001:db8::1", ipv6Spec.address)
        assertEquals(2222, ipv6Spec.port)

        val telnetSpec = SshConfigParser.parseQuickTarget("telnet 192.168.1.50 2323", ConnectionProtocol.SSH)
        assertEquals("192.168.1.50", telnetSpec.address)
        assertEquals(2323, telnetSpec.port)
        assertEquals(ConnectionProtocol.TELNET, telnetSpec.protocol)

        val uriSpec = SshConfigParser.parseDeepLinkUri(Uri.parse("ssh://devops@edge.example.com:2244"))
        assertNotNull(uriSpec)
        assertEquals("devops", uriSpec!!.username)
        assertEquals("edge.example.com", uriSpec.address)
        assertEquals(2244, uriSpec.port)
    }

    @Test
    fun `group inheritance cascades username port and env vars to child host`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = VaultRepository(db)
            val groupId = repo.saveGroup(
                HostGroupEntity(
                    name = "Prod Cluster",
                    defaultUsername = "deploy",
                    defaultPort = 2222,
                    defaultEnvVars = "ENV=production\nREGION=eu-west",
                    defaultThemeId = "dracula"
                )
            )
            val hostId = repo.saveHost(
                HostEntity(
                    label = "API-1",
                    address = "10.0.0.10",
                    port = null,
                    protocol = ConnectionProtocol.SSH.name,
                    username = "",
                    groupId = groupId,
                    envVars = "REGION=us-east"
                ),
                rawPassword = null,
                rawProxyPassword = null
            )
            val savedHost = repo.getHostById(hostId)!!
            val resolved = repo.resolveHostConfig(savedHost, "termius_dark")
            assertEquals("deploy", resolved.effectiveUsername)
            assertEquals(2222, resolved.effectivePort)
            assertEquals("dracula", resolved.effectiveThemeId)
            assertEquals("production", resolved.effectiveEnvVars["ENV"])
            assertEquals("us-east", resolved.effectiveEnvVars["REGION"])
        } finally {
            db.close()
        }
    }

    @Test
    fun `encrypted backup export and import remaps group foreign keys cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val srcDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dstDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val srcRepo = VaultRepository(srcDb)
            val keyId = srcRepo.saveKeychain(
                KeychainEntity(label = "Prod Key", username = "root", algorithm = "ED25519"),
                rawSecret = "pw",
                rawPassphrase = null
            )
            val snippetId = srcRepo.saveSnippet(
                SnippetEntity(title = "Init", command = "uptime")
            )
            val bastionId = srcRepo.saveHost(
                HostEntity(label = "Bastion", address = "10.0.0.1", username = "jump"),
                rawPassword = null,
                rawProxyPassword = null
            )
            srcRepo.saveGroup(
                HostGroupEntity(
                    name = "Prod",
                    defaultUsername = "ops",
                    defaultKeychainId = keyId,
                    defaultJumpHostId = bastionId,
                    defaultStartupSnippetId = snippetId
                )
            )

            val payload = srcRepo.exportEncryptedBackup("backup-pass-123")

            val dstRepo = VaultRepository(dstDb)
            // Seed dummy records so imported IDs differ from original IDs
            dstRepo.saveKeychain(KeychainEntity(label = "Existing Key"), null, null)
            dstRepo.saveSnippet(SnippetEntity(title = "Existing Snippet", command = "ls"))
            dstRepo.saveHost(HostEntity(label = "Existing Host", address = "127.0.0.1"), null, null)

            val importedCount = dstRepo.importEncryptedBackup(payload, "backup-pass-123")
            assertTrue(importedCount >= 3)

            val importedGroup = dstDb.hostGroupDao().getAllOnce().first { it.name == "Prod" }
            val importedKey = dstDb.keychainDao().getAllOnce().first { it.label == "Prod Key" }
            val importedSnippet = dstDb.snippetDao().getAllOnce().first { it.title == "Init" }
            val importedBastion = dstDb.hostDao().getAllOnce().first { it.label == "Bastion" }

            assertEquals(importedKey.id, importedGroup.defaultKeychainId)
            assertEquals(importedSnippet.id, importedGroup.defaultStartupSnippetId)
            assertEquals(importedBastion.id, importedGroup.defaultJumpHostId)
        } finally {
            srcDb.close()
            dstDb.close()
        }
    }

    @Test
    fun `official Termius dark color palette and OSC 133 plus encoded OSC 7 work accurately`() {
        assertEquals(Color(0xFF141729), TerminalThemes.TermiusDark.background)
        assertEquals(Color(0xFF21B568), TerminalThemes.TermiusDark.foreground)
        assertEquals(64, TerminalThemes.allThemes.size)

        var lastCwd: String? = null
        val emu = TerminalEmulator(initialCols = 40, initialRows = 8, onCwdChange = { lastCwd = it })
        // OSC 133 shell-integration markers + OSC 7 path with space (%20) and literal '+'
        emu.feedLocalText("\u001B]133;A\u0007prompt$ \u001B]133;B\u0007ls\u001B]7;file://prod/srv/c++/my%20dir\u0007")
        assertEquals("prompt$ ls", emu.snapshot.value.screen[0].plainText())
        assertEquals("/srv/c++/my dir", lastCwd)
    }

    @Test
    fun `terminal emulator supports soft-wrap reflow, DECSCUSR, sync output 2026, DECRQM, OSC 4 and 8, undercurl, and ZWJ emoji`() {
        val responses = mutableListOf<String>()
        val emu = TerminalEmulator(
            initialCols = 20,
            initialRows = 8,
            onDeviceResponse = { responses += String(it, Charsets.UTF_8) }
        )
        emu.updateDisplayMetrics(TerminalThemes.TermiusDark)

        // 1. Soft-wrap reflow on resize (20 cols -> 40 cols unwraps seamlessly)
        emu.feedLocalText("https://termius.com/docs/terminal")
        assertTrue(emu.snapshot.value.screen[0].isWrapped)
        // Selection across wrapped rows joins into unbroken URL
        val wrappedSelection = TerminalSelection(TerminalPoint(0, 0), TerminalPoint(1, 12))
        assertEquals("https://termius.com/docs/terminal", emu.extractSelectedText(wrappedSelection))
        assertEquals("https://termius.com/docs/terminal", emu.findUrlAt(0, 5))

        emu.resize(40, 8)
        assertFalse(emu.snapshot.value.screen[0].isWrapped)
        assertEquals("https://termius.com/docs/terminal", emu.snapshot.value.screen[0].plainText())

        // 2. DECSCUSR dynamic cursor shape & blink
        emu.feedLocalText("\u001B[6 q")
        assertEquals(TerminalCursorShape.BAR, emu.snapshot.value.cursorShapeOverride)
        assertEquals(false, emu.snapshot.value.cursorBlinkOverride)
        emu.feedLocalText("\u001B[0 q")
        assertEquals(null, emu.snapshot.value.cursorShapeOverride)

        // 3. Synchronized Output (?2026) defers snapshot emission until ?2026l
        val revBefore = emu.snapshot.value.revision
        emu.feedBytes("\u001B[?2026h\r\nFRAME".toByteArray(), flushImmediately = true)
        assertEquals(revBefore, emu.snapshot.value.revision)
        emu.feedBytes("\u001B[?2026l".toByteArray(), flushImmediately = true)
        assertTrue(emu.snapshot.value.revision > revBefore)

        // 4. DECRQM, Kitty keyboard query, DA3, and live TermiusDark OSC 11 background query
        emu.feedLocalText("\u001B[?2004h\u001B[?2004\$p\u001B[?u\u001B[=c\u001B]11;?\u0007")
        assertTrue(responses.contains("\u001B[?2004;1\$y"))
        assertTrue(responses.contains("\u001B[?0u"))
        assertTrue(responses.any { it.startsWith("\u001BP!|") })
        assertTrue(responses.contains("\u001B]11;rgb:1414/1717/2929\u001B\\"))

        // 5. OSC 4 palette override, OSC 8 hyperlink, SGR undercurl + underline color, and ZWJ emoji cluster
        emu.feedLocalText(
            "\r\n\u001B]4;1;rgb:ff/00/88\u0007" +
                "\u001B]8;;https://example.org\u0007\u001B[4:3;58:2::255:80:0;53mLink\u001B[0m\u001B]8;;\u0007 " +
                "\uD83D\uDC68\u200D\uD83D\uDCBB"
        )
        val snap = emu.snapshot.value
        assertEquals(Color(255, 0, 136), snap.paletteOverrides[1])
        val linkRowIdx = snap.screen.indexOfFirst { it.plainText().contains("Link") }
        assertTrue(linkRowIdx >= 0)
        val linkCell = snap.screen[linkRowIdx].cells[0]
        assertEquals("https://example.org", linkCell.style.hyperlink)
        assertEquals(UnderlineStyle.CURLY, linkCell.style.underlineStyle)
        assertEquals(TerminalColor.Rgb(255, 80, 0), linkCell.style.underlineColor)
        assertTrue(linkCell.style.overline)
        assertEquals("https://example.org", emu.findUrlAt(snap.scrollback.size + linkRowIdx, 1))
        // ZWJ emoji cluster stays intact in a single width-2 cell
        val emojiCell = snap.screen[linkRowIdx].cells[5]
        assertEquals("\uD83D\uDC68\u200D\uD83D\uDCBB", emojiCell.text)
        assertEquals(2, emojiCell.width)
    }

    @Test
    fun `native TerminalSurfaceView InputConnection delivers text, legacy backspace, and DECCKM arrows cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val emu = TerminalEmulator(initialCols = 80, initialRows = 24)
        val surface = TerminalSurfaceView(context)
        val sent = mutableListOf<String>()
        surface.bindEmulator(emu)
        surface.onSendInput = { sent += it }

        val ic = surface.onCreateInputConnection(EditorInfo())
        ic.commitText("ls -la\n", 1)
        ic.deleteSurroundingText(1, 0)

        surface.legacyBackspace = true
        ic.deleteSurroundingText(1, 0)

        // Application cursor keys (DECCKM) hardware Up arrow
        emu.feedLocalText("\u001B[?1h")
        surface.bindEmulator(emu)
        // Re-sync snapshot immediately for test without attaching window
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP))

        assertEquals("ls -la\r", sent[0])
        assertEquals("\u007F", sent[1])
        assertEquals("\u0008", sent[2])
        assertEquals("\u001BOA", sent[3])
    }

    @Test
    fun `sftp archive commands, posix path normalization, speed formatting, and sorting work properly`() {
        // Compound extension priority: .tar.gz must match tar before .gz
        val tarGzCmd = SftpArchiveHelper.getDecompressCommand("/var/backups/app's.tar.gz")
        assertEquals("cd '/var/backups' && tar zxvf 'app'\\''s.tar.gz'", tarGzCmd)

        val tarZstCmd = SftpArchiveHelper.getDecompressCommand("/tmp/build.tar.zst")
        assertEquals("cd '/tmp' && tar --zstd -xvf 'build.tar.zst'", tarZstCmd)

        val zipCmd = SftpArchiveHelper.getDecompressCommand("bundle.zip")
        assertEquals("unzip -o 'bundle.zip'", zipCmd)

        assertTrue(SftpArchiveHelper.canDecompress("archive.7z"))
        assertFalse(SftpArchiveHelper.canDecompress("README.md"))
        assertEquals(null, SftpArchiveHelper.getDecompressCommand("/tmp/notes.txt"))

        assertEquals("/var/log", SftpArchiveHelper.normalizeRemotePath("//var/tmp/../log/./"))
        assertEquals("/", SftpArchiveHelper.normalizeRemotePath("/../../"))
        assertEquals("/etc/nginx/nginx.conf", SftpArchiveHelper.joinRemotePath("/etc/nginx/", "nginx.conf"))

        assertTrue(SftpArchiveHelper.formatSpeed(2048L).contains("KB/s"))
        assertEquals("2.5s", SftpArchiveHelper.formatElapsedMs(2540L))

        val items = listOf(
            SftpFileItem("zeta.txt", "/zeta.txt", isDirectory = false, isSymlink = false, sizeBytes = 100, modifiedEpochSec = 10, permissionsString = "-rw-r--r--", octalPermissions = 0x1A4),
            SftpFileItem(".env", "/.env", isDirectory = false, isSymlink = false, sizeBytes = 50, modifiedEpochSec = 20, permissionsString = "-rw-------", octalPermissions = 0x180),
            SftpFileItem("beta", "/beta", isDirectory = true, isSymlink = false, sizeBytes = 0, modifiedEpochSec = 5, permissionsString = "drwxr-xr-x", octalPermissions = 0x1ED),
            SftpFileItem("alpha.log", "/alpha.log", isDirectory = false, isSymlink = false, sizeBytes = 500, modifiedEpochSec = 30, permissionsString = "-rw-r--r--", octalPermissions = 0x1A4)
        )

        val foldersFirstVisible = sortRemoteFiles(
            files = items,
            showHidden = false,
            query = "",
            sortMode = SftpSortMode.NAME,
            ascending = true,
            foldersFirst = true
        )
        assertEquals(listOf("beta", "alpha.log", "zeta.txt"), foldersFirstVisible.map { it.name })

        val bySizeDescWithHidden = sortRemoteFiles(
            files = items,
            showHidden = true,
            query = "",
            sortMode = SftpSortMode.SIZE,
            ascending = false,
            foldersFirst = false
        )
        assertEquals(listOf("alpha.log", "zeta.txt", ".env", "beta"), bySizeDescWithHidden.map { it.name })
    }

    @Test
    fun `local workspace manager supports CRUD, duplicate, text read write, and root containment`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val workspace = LocalWorkspaceManager(context)
        val root = workspace.defaultRootDir()
        assertTrue(workspace.isWithinAllowedRoots(root))
        assertFalse(workspace.isWithinAllowedRoots(java.io.File("/data/local/tmp/outside")))

        val folder = workspace.createDirectory(root, "deploy_configs")
        val file = workspace.createEmptyFile(folder, "nginx.conf")
        workspace.writeTextFile(file, "server { listen 80; }\n")
        assertEquals("server { listen 80; }\n", workspace.readTextFile(file))

        val copy = workspace.duplicate(file)
        assertEquals("nginx_1.conf", copy.name)

        val renamed = workspace.rename(copy, "nginx_backup.conf")
        assertEquals("nginx_backup.conf", renamed.name)

        val listed = workspace.listDirectory(folder)
        assertEquals(setOf("nginx.conf", "nginx_backup.conf"), listed.map { it.name }.toSet())

        workspace.deleteAll(listOf(folder))
        assertFalse(folder.exists())
    }

    @Test
    fun `server telemetry parser computes delta CPU, per-core usage, RAM, disk IO, net speeds, and temps`() {
        val sep = ServerTelemetryParser.SEPARATOR
        val sample1 = listOf(
            "prod-web-01",
            "6.8.0-45-generic x86_64",
            "PRETTY_NAME=\"Ubuntu 24.04.1 LTS\"\nNAME=\"Ubuntu\"",
            "270060.45 980123.12",
            "0.64 0.58 0.42 1/412 12345",
            """
                cpu  1000 100 300 8000 200 50 50 0
                cpu0 500 50 150 4000 100 25 25 0
                cpu1 500 50 150 4000 100 25 25 0
            """.trimIndent(),
            """
                MemTotal:       16384000 kB
                MemFree:         2048000 kB
                MemAvailable:    8192000 kB
                Buffers:          512000 kB
                Cached:          4096000 kB
                SReclaimable:     512000 kB
                Shmem:            256000 kB
                SwapTotal:       4096000 kB
                SwapFree:        3072000 kB
            """.trimIndent(),
            """
                Filesystem     1024-blocks     Used Available Capacity Mounted on
                /dev/sda1        104857600 41943040  62914560      40% /
                tmpfs              8192000        0   8192000       0% /dev/shm
                overlay           10000000  5000000   5000000      50% /var/lib/docker/overlay2
                /dev/sdb1        209715200 52428800 157286400      25% /data
            """.trimIndent(),
            """
                   8       0 sda 100 0 2000 0 100 0 4000 0 0 0 0
                   8       1 sda1 100 0 2000 0 100 0 4000 0 0 0 0
                   7       0 loop0 50 0 500 0 0 0 0 0 0 0 0
            """.trimIndent(),
            """
                Inter-|   Receive                                                |  Transmit
                 face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
                    lo: 9999999 100 0 0 0 0 0 0 9999999 100 0 0 0 0 0 0
                  eth0: 1000000 500 0 0 0 0 0 0 2000000 400 0 0 0 0 0 0
            """.trimIndent(),
            """
                x86_pkg_temp:54000
                acpitz:41500
            """.trimIndent(),
            "model name\t: AMD EPYC 7543 32-Core Processor"
        ).joinToString("\n$sep\n")

        val res1 = ServerTelemetryParser.parseRawTelemetry(sample1, timestampMs = 10_000L)
        val snap1 = res1.snapshot
        assertEquals("prod-web-01", snap1.hostname)
        assertEquals("Ubuntu 24.04.1 LTS", snap1.osName)
        assertEquals("6.8.0-45-generic", snap1.kernel)
        assertEquals("x86_64", snap1.arch)
        assertEquals("AMD EPYC 7543 32-Core Processor", snap1.cpu.modelName)
        assertEquals(2, snap1.cpu.coreCount)
        assertEquals(0f, snap1.cpu.totalPercent, 0.01f)
        assertEquals(270060L, snap1.uptimeSeconds)
        assertEquals(0.64f, snap1.load1, 0.001f)

        // RAM & Swap
        assertEquals(16384000L * 1024L, snap1.memory.totalBytes)
        assertEquals(8192000L * 1024L, snap1.memory.usedBytes)
        assertEquals(1024000L * 1024L, snap1.memory.swapUsedBytes)
        assertEquals(50f, snap1.memory.usedPercent, 0.1f)

        // Disks filtered (no tmpfs / overlay)
        assertEquals(listOf("/", "/data"), snap1.disks.map { it.mount })
        assertEquals(40f, snap1.primaryDiskPercent, 0.1f)

        // Net excludes lo
        assertEquals(listOf("eth0"), snap1.netInterfaces.map { it.name })

        // Temps converted from millidegrees and sorted hottest first
        assertEquals(2, snap1.temps.size)
        assertEquals("x86_pkg_temp", snap1.temps[0].label)
        assertEquals(54f, snap1.temps[0].celsius, 0.01f)
        assertEquals(41.5f, snap1.temps[1].celsius, 0.01f)

        // Second sample 2.0 seconds later -> verifies delta CPU, per-core, Disk I/O, Network B/s & history
        val sample2 = listOf(
            "prod-web-01",
            "6.8.0-45-generic x86_64",
            "PRETTY_NAME=\"Ubuntu 24.04.1 LTS\"",
            "270062.45 980125.12",
            "0.72 0.60 0.44 2/415 12350",
            """
                cpu  1060 100 320 8100 220 50 50 0
                cpu0 550 50 160 4030 110 25 25 0
                cpu1 510 50 160 4070 110 25 25 0
            """.trimIndent(),
            "MemTotal: 16384000 kB\nMemAvailable: 8192000 kB",
            "Filesystem 1024-blocks Used Available Capacity Mounted on\n/dev/sda1 104857600 41943040 62914560 40% /",
            "   8       0 sda 110 0 2020 0 110 0 4040 0 0 0 0",
            "lo: 9999999 100 0 0 0 0 0 0 9999999 100 0 0 0 0 0 0\neth0: 1004096 510 0 0 0 0 0 0 2002048 405 0 0 0 0 0 0",
            "x86_pkg_temp:56000",
            "model name : AMD EPYC 7543 32-Core Processor"
        ).joinToString("\n$sep\n")

        val res2 = ServerTelemetryParser.parseRawTelemetry(
            raw = sample2,
            timestampMs = 12_000L,
            previousCounters = res1.counters,
            previousSnapshot = res1.snapshot
        )
        val snap2 = res2.snapshot
        // dt = 60(user) + 20(sys) + 100(idle) + 20(iowait) = 200; idleAll delta = 120 -> busy = 80 / 200 = 40%
        assertEquals(40f, snap2.cpu.totalPercent, 0.1f)
        assertEquals(30f, snap2.cpu.userPercent, 0.1f)
        assertEquals(10f, snap2.cpu.systemPercent, 0.1f)
        assertEquals(10f, snap2.cpu.iowaitPercent, 0.1f)
        // cpu0: dt = 50 + 10 + 30 + 10 = 100, busy = 60 -> 60%; cpu1: dt = 10 + 10 + 70 + 10 = 100, busy = 20 -> 20%
        assertEquals(60f, snap2.cpu.corePercents[0], 0.1f)
        assertEquals(20f, snap2.cpu.corePercents[1], 0.1f)

        // Disk I/O: read 20 sectors * 512 / 2s = 5120 B/s; write 40 sectors * 512 / 2s = 10240 B/s
        assertEquals(5120L, snap2.diskIo.readBytesPerSec)
        assertEquals(10240L, snap2.diskIo.writeBytesPerSec)

        // Network: RX 4096 / 2s = 2048 B/s; TX 2048 / 2s = 1024 B/s
        assertEquals(2048L, snap2.totalRxBytesPerSec)
        assertEquals(1024L, snap2.totalTxBytesPerSec)

        // History appended
        assertEquals(2, snap2.cpuHistory.size)
        assertEquals(40f, snap2.cpuHistory.last(), 0.1f)

        // Formatters
        assertEquals("3d 3h", ServerTelemetryParser.formatUptime(270_060L))
        assertEquals("2h 5m", ServerTelemetryParser.formatUptime(7_500L))
        assertEquals("14m", ServerTelemetryParser.formatUptime(840L))
        assertEquals("-", ServerTelemetryParser.formatUptime(0L))
        assertEquals("2.0 KB/s", ServerTelemetryParser.formatSpeedBps(2048L))
        assertEquals("54°C", ServerTelemetryParser.formatCelsius(54.2f))
    }

    @Test
    fun `server ops parsers handle docker merge, ps output, systemd units, shell guards, and WoL packets`() {
        // 1. Docker ps + stats merge (with podman runtime fallback test)
        val dockerRaw = listOf(
            "podman",
            "abc123def456789\tnginx-edge\tnginx:alpine\trunning\tUp 3 days\t0.0.0.0:80->80/tcp\n" +
                "fed987cba654321\tredis-cache\tredis:7\texited\tExited (0) 2h ago\t",
            "abc123def456\tnginx-edge\t12.50%\t48.2MiB / 16GiB\t0.30%\t1.2MB / 800KB\t0B / 0B\t5"
        ).joinToString("\n${ServerOpsParsers.DOCKER_SEP}\n")

        val dkr = ServerOpsParsers.parseDockerOutput(dockerRaw)
        assertEquals("podman", dkr.runtime)
        assertFalse(dkr.isUnavailable)
        assertEquals(2, dkr.containers.size)
        assertEquals("nginx-edge", dkr.containers[0].name)
        assertTrue(dkr.containers[0].isRunning)
        assertEquals(12.5f, dkr.containers[0].cpuPercent, 0.01f)
        assertEquals(5, dkr.containers[0].pids)
        assertFalse(dkr.containers[1].isRunning)

        assertTrue(ServerOpsParsers.parseDockerOutput("UNAVAILABLE").isUnavailable)

        // 2. Process table parser
        val psRaw = """
              1421     1 www-data 14.2  2.8 456780 Ssl  nginx   nginx: worker process
                 1     0 root      0.1  0.1  12040 Ss   systemd /sbin/init
        """.trimIndent()
        val procs = ServerOpsParsers.parseProcessOutput(psRaw)
        assertEquals(2, procs.size)
        assertEquals(1421, procs[0].pid)
        assertEquals("www-data", procs[0].user)
        assertEquals(14.2f, procs[0].cpuPercent, 0.01f)
        assertEquals(456780L, procs[0].rssKb)
        assertEquals("nginx: worker process", procs[0].args)

        // 3. Systemd units parser (failed first, then active, then inactive)
        val svcRaw = """
            ssh.service       loaded active   running OpenBSD Secure Shell server
            backup.service    loaded failed   failed  Nightly Backup Job
            cron.service      loaded inactive dead    Regular background program
        """.trimIndent()
        val svcRes = ServerOpsParsers.parseSystemdOutput(svcRaw)
        assertFalse(svcRes.isUnavailable)
        assertEquals(listOf("backup.service", "ssh.service", "cron.service"), svcRes.services.map { it.unit })
        assertTrue(svcRes.services[0].isFailed)
        assertTrue(svcRes.services[1].isActive)
        assertEquals("ssh", svcRes.services[1].shortName)

        // 4. Security guards (shell injection rejection)
        assertTrue(ServerOpsParsers.isValidContainerId("abc123_web-1"))
        assertFalse(ServerOpsParsers.isValidContainerId("abc; rm -rf /"))
        assertTrue(ServerOpsParsers.isValidServiceUnit("nginx@prod.service"))
        assertFalse(ServerOpsParsers.isValidServiceUnit("nginx.service && id"))
        assertEquals("'it'\\''s safe'", ServerOpsParsers.shellQuote("it's safe"))

        // 5. Wake-on-LAN MAC normalization, persistence codec & 102-byte magic packet
        assertEquals("AA:BB:CC:DD:EE:FF", ServerOpsParsers.normalizeMacAddress("aa-bb-cc-dd-ee-ff"))
        assertEquals(null, ServerOpsParsers.normalizeMacAddress("not-a-mac"))
        val packet = WakeOnLanSender.buildMagicPacket("aa-bb-cc-dd-ee-ff")
        assertEquals(102, packet.size)
        for (i in 0 until 6) assertEquals(0xFF.toByte(), packet[i])
        assertEquals(0xAA.toByte(), packet[6])
        assertEquals(0xFF.toByte(), packet[11])
        assertEquals(0xAA.toByte(), packet[96])

        val cfgMap = mapOf(7L to WolHostConfig("AA:BB:CC:DD:EE:FF", "192.168.1.255", 9))
        val decoded = ServerOpsParsers.decodeWolConfigs(ServerOpsParsers.encodeWolConfigs(cfgMap))
        assertEquals(cfgMap, decoded)
    }
}
