package com.termiusx.ssh

import android.util.Base64
import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Security

enum class SshKeyAlgorithm(val label: String, val jschType: Int, val keySize: Int) {
    ED25519("Ed25519 (Recommended)", KeyPair.ED25519, 256),
    ECDSA_256("ECDSA (256-bit)", KeyPair.ECDSA, 256),
    RSA_4096("RSA (4096-bit)", KeyPair.RSA, 4096),
    RSA_2048("RSA (2048-bit)", KeyPair.RSA, 2048)
}

data class GeneratedSshKey(
    val algorithmLabel: String,
    val privateKeyPem: String,
    val publicKeyOpenSsh: String,
    val fingerprintSha256: String
)

object SshSecurityInit {
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            runCatching {
                Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
                Security.insertProviderAt(BouncyCastleProvider(), 1)
            }
            JSch.setConfig("StrictHostKeyChecking", "ask")
            initialized = true
        }
    }
}

object SshKeyGenerator {
    fun generate(
        algorithm: SshKeyAlgorithm,
        comment: String,
        passphrase: String
    ): GeneratedSshKey {
        SshSecurityInit.ensureInitialized()
        val safeComment = comment.ifBlank { "termivault@android" }
        if (algorithm == SshKeyAlgorithm.ED25519) {
            return generateEd25519OpenSsh(safeComment)
        }

        val jsch = JSch()
        val keyPair = KeyPair.genKeyPair(jsch, algorithm.jschType, algorithm.keySize)
        return try {
            val privOut = ByteArrayOutputStream()
            val pubOut = ByteArrayOutputStream()
            if (passphrase.isNotEmpty()) {
                keyPair.writePrivateKey(privOut, passphrase.toByteArray(Charsets.UTF_8))
            } else {
                keyPair.writePrivateKey(privOut)
            }
            keyPair.writePublicKey(pubOut, safeComment)
            val pubText = pubOut.toString(Charsets.UTF_8.name()).trim()
            val fp = computeSha256Fingerprint(keyPair.publicKeyBlob)
            GeneratedSshKey(
                algorithmLabel = algorithm.name,
                privateKeyPem = privOut.toString(Charsets.UTF_8.name()),
                publicKeyOpenSsh = pubText,
                fingerprintSha256 = fp
            )
        } finally {
            keyPair.dispose()
        }
    }

    private fun generateEd25519OpenSsh(comment: String): GeneratedSshKey {
        val gen = Ed25519KeyPairGenerator()
        gen.init(Ed25519KeyGenerationParameters(SecureRandom()))
        val pair = gen.generateKeyPair()
        val privParams = pair.private as Ed25519PrivateKeyParameters
        val pubParams = pair.public as Ed25519PublicKeyParameters
        val priv32 = privParams.encoded
        val pub32 = pubParams.encoded

        val pubBlobOut = ByteArrayOutputStream()
        DataOutputStream(pubBlobOut).use { dos ->
            writeSshString(dos, "ssh-ed25519".toByteArray(Charsets.US_ASCII))
            writeSshString(dos, pub32)
        }
        val pubBlob = pubBlobOut.toByteArray()
        val pubOpenSsh = "ssh-ed25519 ${Base64.encodeToString(pubBlob, Base64.NO_WRAP)} $comment"
        val fingerprint = computeSha256Fingerprint(pubBlob)

        val privSectionOut = ByteArrayOutputStream()
        val checkInt = SecureRandom().nextInt()
        DataOutputStream(privSectionOut).use { dos ->
            dos.writeInt(checkInt)
            dos.writeInt(checkInt)
            writeSshString(dos, "ssh-ed25519".toByteArray(Charsets.US_ASCII))
            writeSshString(dos, pub32)
            val priv64 = ByteArray(64)
            System.arraycopy(priv32, 0, priv64, 0, 32)
            System.arraycopy(pub32, 0, priv64, 32, 32)
            writeSshString(dos, priv64)
            writeSshString(dos, comment.toByteArray(Charsets.UTF_8))
            var pad = 1
            while (dos.size() % 8 != 0) {
                dos.writeByte(pad++)
            }
        }
        val privSection = privSectionOut.toByteArray()

        val keyFileOut = ByteArrayOutputStream()
        DataOutputStream(keyFileOut).use { dos ->
            dos.write("openssh-key-v1\u0000".toByteArray(Charsets.US_ASCII))
            writeSshString(dos, "none".toByteArray(Charsets.US_ASCII))
            writeSshString(dos, "none".toByteArray(Charsets.US_ASCII))
            writeSshString(dos, ByteArray(0))
            dos.writeInt(1)
            writeSshString(dos, pubBlob)
            writeSshString(dos, privSection)
        }
        val b64 = Base64.encodeToString(keyFileOut.toByteArray(), Base64.NO_WRAP)
            .chunked(70)
            .joinToString("\n")
        val pem = "-----BEGIN OPENSSH PRIVATE KEY-----\n$b64\n-----END OPENSSH PRIVATE KEY-----\n"

        return GeneratedSshKey(
            algorithmLabel = "Ed25519",
            privateKeyPem = pem,
            publicKeyOpenSsh = pubOpenSsh,
            fingerprintSha256 = fingerprint
        )
    }

    private fun writeSshString(dos: DataOutputStream, bytes: ByteArray) {
        dos.writeInt(bytes.size)
        dos.write(bytes)
    }

    fun inspectPrivateKey(
        privateKeyText: String,
        passphrase: String
    ): Result<GeneratedSshKey> = runCatching {
        SshSecurityInit.ensureInitialized()
        val jsch = JSch()
        val keyPair = KeyPair.load(jsch, privateKeyText.toByteArray(Charsets.UTF_8), null)
        try {
            if (keyPair.isEncrypted) {
                require(passphrase.isNotEmpty()) { "Private key is encrypted; passphrase required." }
                require(keyPair.decrypt(passphrase.toByteArray(Charsets.UTF_8))) {
                    "Incorrect passphrase for private key."
                }
            }
            val pubOut = ByteArrayOutputStream()
            keyPair.writePublicKey(pubOut, "imported@termivault")
            val pubText = pubOut.toString(Charsets.UTF_8.name()).trim()
            val typeLabel = when (keyPair.keyType) {
                KeyPair.ED25519 -> "Ed25519"
                KeyPair.ECDSA -> "ECDSA"
                KeyPair.RSA -> "RSA"
                else -> "SSH Key"
            }
            GeneratedSshKey(
                algorithmLabel = typeLabel,
                privateKeyPem = privateKeyText.trim(),
                publicKeyOpenSsh = pubText,
                fingerprintSha256 = computeSha256Fingerprint(keyPair.publicKeyBlob)
            )
        } finally {
            keyPair.dispose()
        }
    }

    fun computeSha256Fingerprint(publicKeyBlob: ByteArray?): String {
        if (publicKeyBlob == null || publicKeyBlob.isEmpty()) return "SHA256:unknown"
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBlob)
        val b64 = Base64.encodeToString(
            digest,
            Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "SHA256:$b64"
    }
}
