package com.samratvsn.sankalpa.domain.repository

import com.samratvsn.sankalpa.core.crypto.CryptoResult
import com.samratvsn.sankalpa.domain.model.VaultPlainItem

/**
 * The only domain interface allowed to reference core/crypto result types.
 * Must never be injected into Card, Progress, Share, classifier, or worker classes.
 */
interface VaultRepository {
    suspend fun isInitialized(): Boolean
    suspend fun createVault(passphrase: CharArray): CryptoResult<Unit>
    suspend fun unlock(passphrase: CharArray): CryptoResult<Unit>
    fun isUnlocked(): Boolean
    suspend fun listItems(): CryptoResult<List<VaultPlainItem>>
    suspend fun addItem(title: String, body: String): CryptoResult<Unit>
    suspend fun deleteItem(id: String): CryptoResult<Unit>
    fun lock()
}
