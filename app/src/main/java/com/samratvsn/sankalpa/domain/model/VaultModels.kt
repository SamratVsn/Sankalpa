package com.samratvsn.sankalpa.domain.model

/** Sealed (encrypted) vault item as stored; plaintext never exists at this layer. */
data class VaultItem(
    val id: String,
    val ciphertext: ByteArray,
    val iv: ByteArray,
    val version: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VaultItem) return false
        return id == other.id &&
            ciphertext.contentEquals(other.ciphertext) &&
            iv.contentEquals(other.iv) &&
            version == other.version &&
            createdAt == other.createdAt &&
            updatedAt == other.updatedAt &&
            isDeleted == other.isDeleted
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + ciphertext.contentHashCode()
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + version
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        result = 31 * result + isDeleted.hashCode()
        return result
    }
}

/** Decrypted vault item held only inside an unlocked vault session. Never imported by Card/Progress/share code. */
data class VaultPlainItem(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Long,
)
