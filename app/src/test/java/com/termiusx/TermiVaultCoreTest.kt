package com.termiusx

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.local.ConnectionProtocol
import com.termiusx.data.local.HostEntity
import com.termiusx.data.local.HostGroupEntity
import com.termiusx.data.repository.VaultRepository
import com.termiusx.security.VaultCrypto
import com.termiusx.ssh.SshKeyAlgorithm
import com.termiusx.ssh.SshKeyGenerator
import com.termiusx.terminal.TerminalColor
import com.termiusx.terminal.TerminalEmulator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TermiVaultCoreTest {

    @Test
    fun `terminal emulator parses SGR colors and alternate screen buffer`() {
        val emu = TerminalEmulator(initialCols = 40, initialRows = 10)
        emu.feedLocalText("\u001B[32mHello\u001B[0m World\n")
        val snap = emu.snapshot.value
        assertEquals("Hello World", snap.screen[0].plainText())
        assertEquals(TerminalColor.Indexed(2), snap.screen[0].cells[0].style.fg)

        // Switch to alternate buffer (vim/htop), write, then restore main screen
        emu.feedLocalText("\u001B[?1049hALT SCREEN")
        assertTrue(emu.snapshot.value.isAlternateScreen)
        assertEquals("ALT SCREEN", emu.snapshot.value.screen[0].plainText())

        emu.feedLocalText("\u001B[?1049l")
        assertFalse(emu.snapshot.value.isAlternateScreen)
        assertEquals("Hello World", emu.snapshot.value.screen[0].plainText())
    }

    @Test
    fun `vault crypto round-trip with keystore and passphrase`() {
        val secret = "-----BEGIN OPENSSH PRIVATE KEY-----\ntest_secret_value\n-----END OPENSSH PRIVATE KEY-----"
        val enc = VaultCrypto.encrypt(secret)
        assertTrue(enc.startsWith("v1:"))
        assertEquals(secret, VaultCrypto.decrypt(enc))

        val backup = VaultCrypto.encryptWithPassphrase("{\"hosts\":[]}", "strong-pass-123")
        assertTrue(backup.startsWith("TVAULT1:"))
        assertEquals("{\"hosts\":[]}", VaultCrypto.decryptWithPassphrase(backup, "strong-pass-123"))
    }

    @Test
    fun `ssh key generator creates valid Ed25519 keypair and fingerprint`() {
        val generated = SshKeyGenerator.generate(
            algorithm = SshKeyAlgorithm.ED25519,
            comment = "test@termivault",
            passphrase = "secret"
        )
        assertTrue(generated.publicKeyOpenSsh.startsWith("ssh-ed25519 "))
        assertTrue(generated.fingerprintSha256.startsWith("SHA256:"))

        val inspected = SshKeyGenerator.inspectPrivateKey(generated.privateKeyPem, "secret")
        assertTrue(inspected.isSuccess)
        assertEquals(generated.fingerprintSha256, inspected.getOrThrow().fingerprintSha256)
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
