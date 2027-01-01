package com.samratvsn.sankalpa.core.crypto

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * PBKDF2WithHmacSHA256 -> AES-256-GCM vault cryptography.
 * Depends only on JCA + Kotlin + coroutines. No Room, no Android, no Compose.
 *
 * Key lifecycle: created/derived key lives in memory only; [lock] zeroes the key bytes and drops the reference.
 */
class VaultCryptoManager(
    private val metaStore: VaultMetaStore,
    private val ioDispatcher: CoroutineDispatcher,
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    private val stateLock = Any()

    @Volatile
    private var keyBytes: ByteArray? = null

    @Volatile
    private var activeEnvelopeVersion: Int = DEFAULT_ENVELOPE_VERSION

    fun isUnlocked(): Boolean = keyBytes != null

    suspend fun isInitialized(): Boolean = try {
        metaStore.read() != null
    } catch (e: Exception) {
        false
    }

    suspend fun create(passphrase: CharArray): CryptoResult<Unit> {
        if (passphrase.size < MIN_PASSPHRASE_LENGTH) {
            passphrase.fill('\u0000')
            return CryptoResult.Failure(CryptoFailure.INVALID_INPUT)
        }
        if (isUnlocked()) {
            passphrase.fill('\u0000')
            return CryptoResult.Failure(CryptoFailure.ALREADY_INITIALIZED)
        }
        if (metaStore.read() != null) {
            passphrase.fill('\u0000')
            return CryptoResult.Failure(CryptoFailure.ALREADY_INITIALIZED)
        }

        val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
        val candidate: ByteArray
        try {
            candidate = deriveKey(passphrase, salt, DEFAULT_ITERATIONS)
        } finally {
            passphrase.fill('\u0000')
        }

        return try {
            val verifier = encryptWithKey(
                key = candidate,
                plaintext = VERIFIER_PLAINTEXT.toByteArray(Charsets.UTF_8),
                aad = VERIFIER_AAD.toByteArray(Charsets.UTF_8),
                version = DEFAULT_ENVELOPE_VERSION,
            )
            val meta = VaultMeta(
                salt = salt,
                iterations = DEFAULT_ITERATIONS,
                kdfVersion = KDF_VERSION,
                envelopeVersion = DEFAULT_ENVELOPE_VERSION,
                verifier = verifier,
            )
            try {
                metaStore.write(meta)
            } catch (e: Exception) {
                candidate.fill(0)
                return CryptoResult.Failure(CryptoFailure.STORAGE_ERROR)
            }
            synchronized(stateLock) {
                keyBytes?.fill(0)
                keyBytes = candidate
                activeEnvelopeVersion = meta.envelopeVersion
            }
            CryptoResult.Success(Unit)
        } catch (e: GeneralSecurityException) {
            candidate.fill(0)
            CryptoResult.Failure(CryptoFailure.CRYPTO_ERROR)
        }
    }

    suspend fun unlock(passphrase: CharArray): CryptoResult<Unit> {
        val meta = try {
            metaStore.read()
        } catch (e: Exception) {
            passphrase.fill('\u0000')
            return CryptoResult.Failure(CryptoFailure.STORAGE_ERROR)
        }
        if (meta == null) {
            passphrase.fill('\u0000')
            return CryptoResult.Failure(CryptoFailure.NOT_INITIALIZED)
        }
        if (meta.iterations < MIN_ITERATIONS || meta.salt.isEmpty() || meta.envelopeVersion != DEFAULT_ENVELOPE_VERSION) {
            passphrase.fill('\u0000')
            return CryptoResult.Failure(CryptoFailure.INVALID_INPUT)
        }

        val candidate: ByteArray = try {
            deriveKey(passphrase, meta.salt, meta.iterations)
        } catch (e: GeneralSecurityException) {
            return CryptoResult.Failure(CryptoFailure.CRYPTO_ERROR)
        } finally {
            passphrase.fill('\u0000')
        }

        return try {
            val verifierPlain = decryptWithKey(
                key = candidate,
                blob = meta.verifier,
                aad = VERIFIER_AAD.toByteArray(Charsets.UTF_8),
            )
            val matches = verifierPlain.contentEquals(VERIFIER_PLAINTEXT.toByteArray(Charsets.UTF_8))
            verifierPlain.fill(0)
            if (!matches) {
                candidate.fill(0)
                CryptoResult.Failure(CryptoFailure.INVALID_PASSPHRASE)
            } else {
                synchronized(stateLock) {
                    keyBytes?.fill(0)
                    keyBytes = candidate
                    activeEnvelopeVersion = meta.envelopeVersion
                }
                CryptoResult.Success(Unit)
            }
        } catch (e: AEADBadTagException) {
            candidate.fill(0)
            CryptoResult.Failure(CryptoFailure.INVALID_PASSPHRASE)
        } catch (e: GeneralSecurityException) {
            candidate.fill(0)
            CryptoResult.Failure(CryptoFailure.CRYPTO_ERROR)
        }
    }

    fun encrypt(itemId: String, ownerId: String, plaintext: ByteArray): CryptoResult<EncryptedBlob> {
        if (itemId.isBlank() || ownerId.isBlank()) return CryptoResult.Failure(CryptoFailure.INVALID_INPUT)
        synchronized(stateLock) {
            val key = keyBytes ?: return CryptoResult.Failure(CryptoFailure.LOCKED)
            val version = activeEnvelopeVersion
            val aad = buildAad(version, itemId, ownerId)
            return try {
                CryptoResult.Success(
                    encryptWithKey(
                        key = key,
                        plaintext = plaintext,
                        aad = aad,
                        version = version,
                    ),
                )
            } catch (e: GeneralSecurityException) {
                CryptoResult.Failure(CryptoFailure.CRYPTO_ERROR)
            }
        }
    }

    fun decrypt(itemId: String, ownerId: String, blob: EncryptedBlob): CryptoResult<ByteArray> {
        if (itemId.isBlank() || ownerId.isBlank()) return CryptoResult.Failure(CryptoFailure.INVALID_INPUT)
        // Minimum ciphertext length is the 16-byte GCM tag alone (valid for empty plaintext).
        if (blob.iv.size != IV_BYTES || blob.ciphertext.size < TAG_BYTES || blob.version <= 0) {
            return CryptoResult.Failure(CryptoFailure.AUTH_FAILED)
        }
        synchronized(stateLock) {
            val key = keyBytes ?: return CryptoResult.Failure(CryptoFailure.LOCKED)
            val aad = buildAad(blob.version, itemId, ownerId)
            return try {
                CryptoResult.Success(decryptWithKey(key, blob, aad))
            } catch (e: AEADBadTagException) {
                CryptoResult.Failure(CryptoFailure.AUTH_FAILED)
            } catch (e: GeneralSecurityException) {
                CryptoResult.Failure(CryptoFailure.CRYPTO_ERROR)
            }
        }
    }

    /** Zeroes key material in place and drops the reference. Idempotent. */
    fun lock() {
        synchronized(stateLock) {
            keyBytes?.fill(0)
            keyBytes = null
        }
    }

    @Suppress("unused")
    internal fun keyBytesForTest(): ByteArray? = keyBytes

    private suspend fun deriveKey(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray =
        withContext(ioDispatcher) {
            val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BITS)
            try {
                val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
                val encoded = factory.generateSecret(spec).encoded
                try {
                    encoded.copyOf()
                } finally {
                    encoded.fill(0)
                }
            } finally {
                spec.clearPassword()
            }
        }

    private fun encryptWithKey(
        key: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray,
        version: Int,
    ): EncryptedBlob {
        val iv = ByteArray(IV_BYTES).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, KEY_ALGORITHM), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(version = version, iv = iv, ciphertext = ciphertext)
    }

    private fun decryptWithKey(key: ByteArray, blob: EncryptedBlob, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, KEY_ALGORITHM), GCMParameterSpec(TAG_BITS, blob.iv))
        cipher.updateAAD(aad)
        return cipher.doFinal(blob.ciphertext)
    }

    companion object {
        const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_ALGORITHM = "AES"
        const val KEY_BITS = 256
        const val MIN_ITERATIONS = 210_000
        const val DEFAULT_ITERATIONS = 210_000
        const val SALT_BYTES = 16
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val TAG_BYTES = TAG_BITS / 8
        const val KDF_VERSION = 1
        const val DEFAULT_ENVELOPE_VERSION = 1
        const val MIN_PASSPHRASE_LENGTH = 8
        const val LOCAL_OWNER_ID = "local"

        private const val AAD_DOMAIN = "sankalpa-vault"
        private const val VERIFIER_PLAINTEXT = "sankalpa-vault-verifier-v1"
        private const val VERIFIER_AAD = "sankalpa-vault-verifier"

        /**
         * aad = "sankalpa-vault" 0x00 version(Int, BE) 0x00 itemId(UTF-8) 0x00 ownerId(UTF-8)
         * Binds ciphertext to one row id, one owner and one envelope version.
         */
        fun buildAad(version: Int, itemId: String, ownerId: String): ByteArray {
            val out = ByteArrayOutputStream()
            DataOutputStream(out).use { data ->
                data.write(AAD_DOMAIN.toByteArray(Charsets.UTF_8))
                data.writeByte(0)
                data.writeInt(version)
                data.writeByte(0)
                data.write(itemId.toByteArray(Charsets.UTF_8))
                data.writeByte(0)
                data.write(ownerId.toByteArray(Charsets.UTF_8))
                data.flush()
            }
            return out.toByteArray()
        }
    }
}
