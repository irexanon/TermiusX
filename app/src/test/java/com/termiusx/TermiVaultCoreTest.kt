package com.termiusx

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.security.VaultCrypto
import com.termiusx.ssh.SshConfigParser
import com.termiusx.ssh.SshKeyAlgorithm
import com.termiusx.ssh.SshKeyGenerator
import com.termiusx.terminal.TerminalColor
import com.termiusx.terminal.TerminalEmulator
import kotlinx.coroutines.test.runTest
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
    fun `ssh config parser handles OpenSSH config round-trip, snippet variables, quick targets, and deep links`() {
        val rawConfig = """
            # Global wildcard should be skipped
            Host *
                ServerAliveInterval 60

            Host prod-api
                HostName 203.0.113.10
                User deploy
                Port 2222
                ForwardAgent yes
                Compression yes
                ServerAliveInterval 45
                ConnectTimeout 25
        """.trimIndent()

        val parsed = SshConfigParser.parseSshConfig(rawConfig)
        assertEquals(1, parsed.size)
        val host = parsed.first()
        assertEquals("prod-api", host.label)
        assertEquals("203.0.113.10", host.address)
        assertEquals("deploy", host.username)
        assertEquals(2222, host.port)
        assertTrue(host.agentForwarding)
        assertTrue(host.compressionEnabled)
        assertEquals(45, host.keepAliveSeconds)
        assertEquals(25, host.connectTimeoutSec)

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
}
