package com.samratvsn.sankalpa.core.di

import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.samratvsn.sankalpa.data.local.SankalpaDatabase
import com.samratvsn.sankalpa.data.local.SankalpaVaultDatabase
import com.samratvsn.sankalpa.data.local.card.CardDao
import com.samratvsn.sankalpa.data.local.vault.VaultDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSankalpaDatabase(@ApplicationContext context: Context): SankalpaDatabase =
        Room.databaseBuilder(context, SankalpaDatabase::class.java, SankalpaDatabase.NAME)
            .setDriver(BundledSQLiteDriver())
            .build()

    @Provides
    @Singleton
    fun provideSankalpaVaultDatabase(@ApplicationContext context: Context): SankalpaVaultDatabase =
        Room.databaseBuilder(context, SankalpaVaultDatabase::class.java, SankalpaVaultDatabase.NAME)
            .setDriver(BundledSQLiteDriver())
            .build()

    @Provides
    fun provideCardDao(database: SankalpaDatabase): CardDao = database.cardDao()

    @Provides
    fun provideVaultDao(database: SankalpaVaultDatabase): VaultDao = database.vaultDao()
}
