package com.samratvsn.sankalpa.data.repository

import com.samratvsn.sankalpa.core.crypto.CryptoFailure
import com.samratvsn.sankalpa.core.crypto.CryptoResult
import com.samratvsn.sankalpa.core.crypto.EncryptedBlob
import com.samratvsn.sankalpa.core.crypto.VaultCryptoManager
import com.samratvsn.sankalpa.data.local.vault.VaultDao
import com.samratvsn.sankalpa.data.local.vault.VaultItemEntity
import com.samratvsn.sankalpa.domain.model.IdProvider
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.model.VaultPlainItem
import com.samratvsn.sankalpa.domain.repository.VaultRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class VaultPayload(
    val v: Int = 1,
    val title: String,
    val body: String,
)

/** Vault-only repository. Injected only into VaultViewModel / vault use cases. */
@Singleton
class DefaultVaultRepository @Inject constructor(
    private val vaultDao: VaultDao,
    private val cryptoManager: VaultCryptoManager,
    private val idProvider: IdProvider,
    private val timeProvider: TimeProvider,
) : VaultRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun isInitialized(): Boolean = cryptoManager.isInitialized()

    override suspend fun createVault(passphrase: CharArray): CryptoResult<Unit> =
        cryptoManager.create(passphrase)

    override suspend fun unlock(passphrase: CharArray): CryptoResult<Unit> =
        cryptoManager.unlock(passphrase)

    override fun isUnlocked(): Boolean = cryptoManager.isUnlocked()

    override suspend fun listItems(): CryptoResult<List<VaultPlainItem>> {
        if (!cryptoManager.isUnlocked()) return CryptoResult.Failure(CryptoFailure.LOCKED)
        val items = mutableListOf<VaultPlainItem>()
        for (entity in vaultDao.getActiveItems()) {
            val decrypted = cryptoManager.decrypt(
                itemId = entity.id,
                ownerId = VaultCryptoManager.LOCAL_OWNER_ID,
                blob = EncryptedBlob(entity.version, entity.iv, entity.ciphertext),
            )
            val plainBytes = when (decrypted) {
                is CryptoResult.Success -> decrypted.value
                is CryptoResult.Failure -> return decrypted
            }
            val payload = try {
                json.decodeFromString<VaultPayload>(plainBytes.toString(Charsets.UTF_8))
            } catch (e: Exception) {
                return CryptoResult.Failure(CryptoFailure.AUTH_FAILED)
            } finally {
                plainBytes.fill(0)
            }
            items += VaultPlainItem(
                id = entity.id,
                title = payload.title,
                body = payload.body,
                updatedAt = entity.updatedAt,
            )
        }
        return CryptoResult.Success(items)
    }

    override suspend fun addItem(title: String, body: String): CryptoResult<Unit> {
        if (!cryptoManager.isUnlocked()) return CryptoResult.Failure(CryptoFailure.LOCKED)
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) return CryptoResult.Failure(CryptoFailure.INVALID_INPUT)

        val id = idProvider.newId()
        val now = timeProvider.nowMillis()
        val plainBytes = json.encodeToString(VaultPayload(title = cleanTitle, body = cleanBody))
            .toByteArray(Charsets.UTF_8)
        val encrypted = try {
            cryptoManager.encrypt(id, VaultCryptoManager.LOCAL_OWNER_ID, plainBytes)
        } finally {
            plainBytes.fill(0)
        }
        return when (encrypted) {
            is CryptoResult.Failure -> encrypted
            is CryptoResult.Success -> {
                val blob = encrypted.value
                vaultDao.upsert(
                    VaultItemEntity(
                        id = id,
                        ciphertext = blob.ciphertext,
                        iv = blob.iv,
                        version = blob.version,
                        createdAt = now,
                        updatedAt = now,
                        isDeleted = false,
                    ),
                )
                CryptoResult.Success(Unit)
            }
        }
    }

    override suspend fun deleteItem(id: String): CryptoResult<Unit> {
        if (!cryptoManager.isUnlocked()) return CryptoResult.Failure(CryptoFailure.LOCKED)
        vaultDao.softDelete(id, timeProvider.nowMillis())
        vaultDao.purgeDeleted()
        return CryptoResult.Success(Unit)
    }

    override fun lock() = cryptoManager.lock()
}
