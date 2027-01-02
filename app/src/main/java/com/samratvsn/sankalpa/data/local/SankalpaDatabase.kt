package com.samratvsn.sankalpa.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.samratvsn.sankalpa.data.local.card.CardConverters
import com.samratvsn.sankalpa.data.local.card.CardDao
import com.samratvsn.sankalpa.data.local.card.CardEntity

/** Non-secret card store: sankalpa.db. Never opens vault_items or sankalpa_vault.db. */
@Database(
    entities = [CardEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(CardConverters::class)
abstract class SankalpaDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao

    companion object {
        const val NAME = "sankalpa.db"
    }
}
