package com.samratvsn.sankalpa.data.local.vault

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeActiveItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    suspend fun getActiveItems(): List<VaultItemEntity>

    @Query("SELECT * FROM vault_items WHERE id = :id")
    suspend fun getById(id: String): VaultItemEntity?

    @Upsert
    suspend fun upsert(item: VaultItemEntity)

    @Query("UPDATE vault_items SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("DELETE FROM vault_items WHERE isDeleted = 1")
    suspend fun purgeDeleted()
}
