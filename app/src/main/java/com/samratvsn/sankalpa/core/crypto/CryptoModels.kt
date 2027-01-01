package com.samratvsn.sankalpa.core.crypto

sealed interface CryptoResult<out T> {
    data class Success<T>(val value: T) : CryptoResult<T>
    data class Failure(val reason: CryptoFailure) : CryptoResult<Nothing>
}

enum class CryptoFailure {
    LOCKED,
    NOT_INITIALIZED,
    ALREADY_INITIALIZED,
    INVALID_PASSPHRASE,
    AUTH_FAILED,
    INVALID_INPUT,
    CRYPTO_ERROR,
    STORAGE_ERROR,
}

/** Sealed payload: [ciphertext] is AES-GCM ciphertext || 128-bit tag, [iv] is the 12-byte GCM nonce. */
data class EncryptedBlob(
    val version: Int,
    val iv: ByteArray,
    val ciphertext: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedBlob) return false
        return version == other.version &&
            iv.contentEquals(other.iv) &&
            ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + ciphertext.contentHashCode()
        return result
    }
}

/** Non-secret vault metadata persisted outside the vault DB (DataStore `vault_meta`). Never holds the key. */
data class VaultMeta(
    val salt: ByteArray,
    val iterations: Int,
    val kdfVersion: Int,
    val envelopeVersion: Int,
    val verifier: EncryptedBlob,
)

interface VaultMetaStore {
    suspend fun read(): VaultMeta?
    suspend fun write(meta: VaultMeta)
}
