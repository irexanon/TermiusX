package com.termiusx.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object VaultCrypto {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "termivault_master_key_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX_V1 = "v1:"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12

    @Volatile
    private var testFallbackKey: SecretKey? = null

    private fun isUnitTestEnvironment(): Boolean {
        val fp = runCatching { Build.FINGERPRINT }.getOrNull().orEmpty()
        return fp.isEmpty() || fp.equals("robolectric", ignoreCase = true)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (t: Throwable) {
            if (isUnitTestEnvironment()) {
                testFallbackKey ?: synchronized(this) {
                    testFallbackKey ?: SecretKeySpec(ByteArray(32).also {
                        it[0] = 0x54; it[1] = 0x56
                    }, "AES").also { testFallbackKey = it }
                }
            } else {
                throw IllegalStateException("AndroidKeyStore master key unavailable", t)
            }
        }
    }

    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val key = getOrCreateMasterKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return PREFIX_V1 + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decrypt(payload: String): String {
        if (payload.isEmpty()) return ""
        if (!payload.startsWith(PREFIX_V1)) return payload
        return try {
            val combined = Base64.decode(payload.removePrefix(PREFIX_V1), Base64.NO_WRAP)
            if (combined.size <= GCM_IV_BYTES) return ""
            val iv = combined.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateMasterKey(),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    fun encryptWithPassphrase(plaintext: String, passphrase: String): String {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val random = SecureRandom()
        val salt = ByteArray(16).apply { random.nextBytes(this) }
        val iv = ByteArray(GCM_IV_BYTES).apply { random.nextBytes(this) }
        val key = derivePassphraseKey(passphrase, salt)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(salt.size + iv.size + ciphertext.size)
        System.arraycopy(salt, 0, packed, 0, salt.size)
        System.arraycopy(iv, 0, packed, salt.size, iv.size)
        System.arraycopy(ciphertext, 0, packed, salt.size + iv.size, ciphertext.size)
        return "TVAULT1:" + Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    fun decryptWithPassphrase(payload: String, passphrase: String): String {
        require(payload.startsWith("TVAULT1:")) { "Invalid vault backup format" }
        val packed = Base64.decode(payload.removePrefix("TVAULT1:"), Base64.NO_WRAP)
        require(packed.size > 16 + GCM_IV_BYTES) { "Corrupted backup payload" }
        val salt = packed.copyOfRange(0, 16)
        val iv = packed.copyOfRange(16, 16 + GCM_IV_BYTES)
        val ciphertext = packed.copyOfRange(16 + GCM_IV_BYTES, packed.size)
        val key = derivePassphraseKey(passphrase, salt)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    fun hashPin(pin: String): String {
        require(pin.length >= 4) { "PIN must be at least 4 digits" }
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val spec = PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)
        val hash = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || !storedHash.contains(':')) return false
        return runCatching {
            val parts = storedHash.split(':')
            if (parts.size != 2) return false
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expected = Base64.decode(parts[1], Base64.NO_WRAP)
            val spec = PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)
            val actual = try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    // --- Hardware-Backed AndroidKeyStore ECDSA-256 SSH Key Support ---

    data class HardwareKeyInfo(
        val alias: String,
        val publicKeyOpenSsh: String,
        val publicKeyBlob: ByteArray,
        val fingerprintSha256: String
    )

    fun generateHardwareEcdsaKey(alias: String, comment: String, requireBiometric: Boolean): HardwareKeyInfo {
        val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
        if (requireBiometric) {
            builder.setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    30,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setUserAuthenticationValidityDurationSeconds(30)
            }
        }
        kpg.initialize(builder.build())
        val kp = kpg.generateKeyPair()
        val ecPub = kp.public as ECPublicKey
        val blob = encodeEcdsaP256PublicKeyBlob(ecPub)
        val b64 = Base64.encodeToString(blob, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        val fp = "SHA256:" + Base64.encodeToString(digest, Base64.NO_WRAP or Base64.NO_PADDING)
        return HardwareKeyInfo(
            alias = alias,
            publicKeyOpenSsh = "ecdsa-sha2-nistp256 $b64 ${comment.ifBlank { "termiusx-hw@android" }}",
            publicKeyBlob = blob,
            fingerprintSha256 = fp
        )
    }

    fun getHardwareKeyPublicBlob(alias: String): ByteArray? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val pub = ks.getCertificate(alias)?.publicKey as? ECPublicKey ?: return null
        encodeEcdsaP256PublicKeyBlob(pub)
    }.getOrNull()

    fun signWithHardwareEcdsaKey(alias: String, data: ByteArray): ByteArray {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val priv = ks.getKey(alias, null) as? PrivateKey
            ?: error("Hardware key '$alias' not found in AndroidKeyStore")
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(priv)
        sig.update(data)
        val der = sig.sign()
        return derEcdsaToSshSignatureBlob(der)
    }

    fun deleteHardwareKey(alias: String) {
        if (alias.isBlank()) return
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
    }

    fun encodeEcdsaP256PublicKeyBlob(pub: ECPublicKey): ByteArray {
        val x = toFixedUnsignedBytes(pub.w.affineX, 32)
        val y = toFixedUnsignedBytes(pub.w.affineY, 32)
        val q = ByteArray(65)
        q[0] = 0x04 // Uncompressed point
        System.arraycopy(x, 0, q, 1, 32)
        System.arraycopy(y, 0, q, 33, 32)
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            writeSshBytes(dos, "ecdsa-sha2-nistp256".toByteArray(Charsets.US_ASCII))
            writeSshBytes(dos, "nistp256".toByteArray(Charsets.US_ASCII))
            writeSshBytes(dos, q)
        }
        return out.toByteArray()
    }

    fun derEcdsaToSshSignatureBlob(der: ByteArray): ByteArray {
        // Parse ASN.1 SEQUENCE { INTEGER r, INTEGER s }
        var idx = 0
        require(der.size >= 8 && der[idx++].toInt() == 0x30) { "Invalid DER ECDSA signature" }
        val seqLen = der[idx++].toInt() and 0xFF
        if (seqLen and 0x80 != 0) idx += (seqLen and 0x7F)
        require(der[idx++].toInt() == 0x02) { "Missing r INTEGER" }
        val rLen = der[idx++].toInt() and 0xFF
        val r = BigInteger(1, der.copyOfRange(idx, idx + rLen))
        idx += rLen
        require(der[idx++].toInt() == 0x02) { "Missing s INTEGER" }
        val sLen = der[idx++].toInt() and 0xFF
        val s = BigInteger(1, der.copyOfRange(idx, idx + sLen))

        val sigInner = ByteArrayOutputStream()
        DataOutputStream(sigInner).use { dos ->
            writeSshBytes(dos, r.toByteArray())
            writeSshBytes(dos, s.toByteArray())
        }
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { dos ->
            writeSshBytes(dos, "ecdsa-sha2-nistp256".toByteArray(Charsets.US_ASCII))
            writeSshBytes(dos, sigInner.toByteArray())
        }
        return out.toByteArray()
    }

    private fun toFixedUnsignedBytes(value: BigInteger, length: Int): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(length)
        val srcPos = if (raw.size > length) raw.size - length else 0
        val copyLen = minOf(raw.size, length)
        System.arraycopy(raw, srcPos, out, length - copyLen, copyLen)
        return out
    }

    private fun writeSshBytes(dos: DataOutputStream, bytes: ByteArray) {
        dos.writeInt(bytes.size)
        dos.write(bytes)
    }

    private fun derivePassphraseKey(passphrase: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 120_000, 256)
        val bytes = try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return SecretKeySpec(bytes, "AES")
    }
}
