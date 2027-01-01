package com.samratvsn.sankalpa.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.samratvsn.sankalpa.data.local.vault.VaultDao
import com.samratvsn.sankalpa.data.local.vault.VaultItemEntity

/**
 * Vault store: sankalpa_vault.db. Physically separate Room database and file.
 * Only vault_items lives here; excluded from backup and never touched by Card/sync/Progress code.
 */
@Database(entities = [VaultItemEntity::class], version = 1, exportSchema = true)
abstract class SankalpaVaultDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao

    companion object {
        const val NAME = "sankalpa_vault.db"
    }
}
