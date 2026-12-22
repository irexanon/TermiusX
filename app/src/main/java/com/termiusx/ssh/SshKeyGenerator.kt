package com.termiusx.ssh

import android.util.Base64
import com.termiusx.security.VaultCrypto
import com.jcraft.jsch.Identity
import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import com.jcraft.jsch.jbcrypt.JBCrypt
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
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class SshKeyAlgorithm(val label: String, val jschType: Int, val keySize: Int) {
    ED25519("Ed25519 (Recommended)", KeyPair.ED25519, 256),
    ECDSA_256("ECDSA (256-bit)", KeyPair.ECDSA, 256),
    RSA_4096("RSA (4096-bit)", KeyPair.RSA, 4096),
    RSA_2048("RSA (2048-bit)", KeyPair.RSA, 2048),
    HARDWARE_ECDSA_256("Hardware Biometric ECDSA", KeyPair.ECDSA, 256)
}

data class GeneratedSshKey(
    val algorithmLabel: String,
    val privateKeyPem: String,
    val publicKeyOpenSsh: String,
    val fingerprintSha256: String,
    val keystoreAlias: String = ""
)

object SshSecurityInit {
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            runCatching {
                // Remove Android's stripped system BC provider and append full BouncyCastle
                // AFTER AndroidKeyStore & Conscrypt so keystore AES-GCM/ECDSA and TLS never break.
                Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
                Security.addProvider(BouncyCastleProvider())
            }
            JSch.setConfig("StrictHostKeyChecking", "ask")
            initialized = true
        }
    }
}

/**
 * JSch Identity backed by a non-extractable AndroidKeyStore ECDSA-256 keypair.
 */
class HardwareKeyIdentity(
    private val alias: String,
    private val label: String
) : Identity {
    override fun setPassphrase(passphrase: ByteArray?): Boolean = true

    override fun getPublicKeyBlob(): ByteArray? = VaultCrypto.getHardwareKeyPublicBlob(alias)

    @Deprecated("JSch legacy signature hook", ReplaceWith("getSignature(data, alg)"))
    override fun getSignature(data: ByteArray): ByteArray =
        VaultCrypto.signWithHardwareEcdsaKey(alias, data)

    override fun getSignature(data: ByteArray, alg: String?): ByteArray =
        VaultCrypto.signWithHardwareEcdsaKey(alias, data)

    override fun getAlgName(): String = "ecdsa-sha2-nistp256"

    override fun getName(): String = label.ifBlank { alias }

    override fun isEncrypted(): Boolean = false

    override fun clear() = Unit
}

object SshKeyGenerator {
    fun generate(
        algorithm: SshKeyAlgorithm,
        comment: String,
        passphrase: String
    ): GeneratedSshKey {
        SshSecurityInit.ensureInitialized()
        val safeComment = comment.ifBlank { "termiusx@android" }

        if (algorithm == SshKeyAlgorithm.HARDWARE_ECDSA_256) {
            val alias = "termiusx_hw_${System.currentTimeMillis()}"
            val hw = VaultCrypto.generateHardwareEcdsaKey(
                alias = alias,
                comment = safeComment,
                requireBiometric = true
            )
            return GeneratedSshKey(
                algorithmLabel = "Hardware ECDSA-256",
                privateKeyPem = "",
                publicKeyOpenSsh = hw.publicKeyOpenSsh,
                fingerprintSha256 = hw.fingerprintSha256,
                keystoreAlias = hw.alias
            )
        }

        if (algorithm == SshKeyAlgorithm.ED25519) {
            return generateEd25519OpenSsh(safeComment, passphrase)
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
            val algLabel = when (algorithm) {
                SshKeyAlgorithm.ED25519 -> "Ed25519"
                SshKeyAlgorithm.ECDSA_256 -> "ECDSA-256"
                SshKeyAlgorithm.RSA_4096 -> "RSA-4096"
                SshKeyAlgorithm.RSA_2048 -> "RSA-2048"
                SshKeyAlgorithm.HARDWARE_ECDSA_256 -> "Hardware ECDSA-256"
            }
            GeneratedSshKey(
                algorithmLabel = algLabel,
                privateKeyPem = privOut.toString(Charsets.UTF_8.name()),
                publicKeyOpenSsh = pubText,
                fingerprintSha256 = fp
            )
        } finally {
            keyPair.dispose()
        }
    }

    /**
     * Generates a standards-compliant OpenSSH v1 Ed25519 keypair.
     * When [passphrase] is non-empty, encrypts the private key section using OpenSSH bcrypt KDF + aes256-ctr.
     */
    private fun generateEd25519OpenSsh(comment: String, passphrase: String): GeneratedSshKey {
        val random = SecureRandom()
        val gen = Ed25519KeyPairGenerator()
        gen.init(Ed25519KeyGenerationParameters(random))
        val pair = gen.generateKeyPair()
        val privBytes = (pair.private as Ed25519PrivateKeyParameters).encoded // 32 bytes
        val pubBytes = (pair.public as Ed25519PublicKeyParameters).encoded // 32 bytes

        val keyTypeBytes = "ssh-ed25519".toByteArray(Charsets.US_ASCII)
        val pubBlob = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { dos ->
                writeSshBytes(dos, keyTypeBytes)
                writeSshBytes(dos, pubBytes)
            }
        }.toByteArray()

        val privCombined = ByteArray(64).apply {
            System.arraycopy(privBytes, 0, this, 0, 32)
            System.arraycopy(pubBytes, 0, this, 32, 32)
        }

        val encrypted = passphrase.isNotEmpty()
        val cipherName = if (encrypted) "aes256-ctr" else "none"
        val kdfName = if (encrypted) "bcrypt" else "none"
        val blockSize = if (encrypted) 16 else 8

        val checkInt = random.nextInt()
        val rawPrivateSection = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { dos ->
                dos.writeInt(checkInt)
                dos.writeInt(checkInt)
                writeSshBytes(dos, keyTypeBytes)
                writeSshBytes(dos, pubBytes)
                writeSshBytes(dos, privCombined)
                writeSshBytes(dos, comment.toByteArray(Charsets.UTF_8))
                var pad = 1
                while (size() % blockSize != 0) {
                    dos.writeByte(pad and 0xFF)
                    pad++
                }
            }
        }.toByteArray()

        val kdfOptions: ByteArray
        val finalPrivateSection: ByteArray
        if (encrypted) {
            val salt = ByteArray(16).apply { random.nextBytes(this) }
            val rounds = 16
            kdfOptions = ByteArrayOutputStream().apply {
                DataOutputStream(this).use { dos ->
                    writeSshBytes(dos, salt)
                    dos.writeInt(rounds)
                }
            }.toByteArray()

            val bcrypt = JBCrypt()
            bcrypt.initWithOpenSSHv1KDFOptions(kdfOptions)
            val keyAndIv = bcrypt.getKey(passphrase.toByteArray(Charsets.UTF_8), 48)
            val aesKey = SecretKeySpec(keyAndIv.copyOfRange(0, 32), "AES")
            val ivSpec = IvParameterSpec(keyAndIv.copyOfRange(32, 48))
            val cipher = Cipher.getInstance("AES/CTR/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, ivSpec)
            finalPrivateSection = cipher.doFinal(rawPrivateSection)
        } else {
            kdfOptions = ByteArray(0)
            finalPrivateSection = rawPrivateSection
        }

        val container = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { dos ->
                dos.write("openssh-key-v1\u0000".toByteArray(Charsets.US_ASCII))
                writeSshBytes(dos, cipherName.toByteArray(Charsets.US_ASCII))
                writeSshBytes(dos, kdfName.toByteArray(Charsets.US_ASCII))
                writeSshBytes(dos, kdfOptions)
                dos.writeInt(1) // number of keys
                writeSshBytes(dos, pubBlob)
                writeSshBytes(dos, finalPrivateSection)
            }
        }.toByteArray()

        val base64Body = Base64.encodeToString(container, Base64.NO_WRAP)
            .chunked(70)
            .joinToString("\n")
        val pem = "-----BEGIN OPENSSH PRIVATE KEY-----\n$base64Body\n-----END OPENSSH PRIVATE KEY-----\n"
        val pubOpenSsh = "ssh-ed25519 ${Base64.encodeToString(pubBlob, Base64.NO_WRAP)} $comment"

        return GeneratedSshKey(
            algorithmLabel = "Ed25519",
            privateKeyPem = pem,
            publicKeyOpenSsh = pubOpenSsh,
            fingerprintSha256 = computeSha256Fingerprint(pubBlob)
        )
    }

    private fun writeSshBytes(dos: DataOutputStream, bytes: ByteArray) {
        dos.writeInt(bytes.size)
        dos.write(bytes)
    }

    /**
     * Parses OpenSSH, PEM (RSA/ECDSA/DSA), and PuTTY (.ppk v2/v3) private keys via mwiede/jsch.
     */
    fun inspectPrivateKey(
        privateKeyText: String,
        passphrase: String
    ): Result<GeneratedSshKey> = runCatching {
        SshSecurityInit.ensureInitialized()
        val trimmed = privateKeyText.trim()
        require(trimmed.isNotBlank()) { "Private key content is empty." }
        val jsch = JSch()
        val keyPair = KeyPair.load(jsch, trimmed.toByteArray(Charsets.UTF_8), null)
        try {
            if (keyPair.isEncrypted) {
                require(passphrase.isNotEmpty()) {
                    "This private key is encrypted. Enter its passphrase to import."
                }
                require(keyPair.decrypt(passphrase.toByteArray(Charsets.UTF_8))) {
                    "Incorrect passphrase for private key."
                }
            }
            val pubOut = ByteArrayOutputStream()
            keyPair.writePublicKey(pubOut, "imported@termiusx")
            val pubText = pubOut.toString(Charsets.UTF_8.name()).trim()
            val isPutty = trimmed.startsWith("PuTTY-User-Key-File", ignoreCase = true)
            val baseLabel = when (keyPair.keyType) {
                KeyPair.ED25519 -> "Ed25519"
                KeyPair.ECDSA -> "ECDSA"
                KeyPair.RSA -> "RSA"
                else -> "SSH Key"
            }
            val typeLabel = if (isPutty) "$baseLabel (PPK)" else baseLabel
            GeneratedSshKey(
                algorithmLabel = typeLabel,
                privateKeyPem = trimmed,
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
