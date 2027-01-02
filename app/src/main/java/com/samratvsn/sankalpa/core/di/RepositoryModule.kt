package com.samratvsn.sankalpa.core.di

import com.samratvsn.sankalpa.BuildConfig
import com.samratvsn.sankalpa.core.crypto.VaultCryptoManager
import com.samratvsn.sankalpa.core.crypto.VaultMetaStore
import com.samratvsn.sankalpa.data.local.vault.DataStoreVaultMetaStore
import com.samratvsn.sankalpa.data.remote.CardRemoteDataSource
import com.samratvsn.sankalpa.data.remote.DisabledCardRemoteDataSource
import com.samratvsn.sankalpa.data.remote.SupabaseCardRemoteDataSource
import com.samratvsn.sankalpa.data.repository.DefaultAccountRepository
import com.samratvsn.sankalpa.data.repository.DefaultCardRepository
import com.samratvsn.sankalpa.data.repository.DefaultVaultRepository
import com.samratvsn.sankalpa.domain.classifier.IntentionClassifier
import com.samratvsn.sankalpa.domain.classifier.RuleBasedIntentionClassifier
import com.samratvsn.sankalpa.domain.model.IdProvider
import com.samratvsn.sankalpa.domain.model.TimeProvider
import com.samratvsn.sankalpa.domain.repository.AccountRepository
import com.samratvsn.sankalpa.domain.repository.CardRepository
import com.samratvsn.sankalpa.domain.repository.VaultRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.UUID
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCardRepository(impl: DefaultCardRepository): CardRepository

    @Binds
    @Singleton
    abstract fun bindVaultRepository(impl: DefaultVaultRepository): VaultRepository

    @Binds
    @Singleton
    abstract fun bindVaultMetaStore(impl: DataStoreVaultMetaStore): VaultMetaStore

    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: DefaultAccountRepository): AccountRepository

    @Binds
    @Singleton
    abstract fun bindIntentionClassifier(impl: RuleBasedIntentionClassifier): IntentionClassifier

    companion object {
        /** Live PostgREST client only when the Supabase client exists; otherwise a no-op local-only source. */
        @Provides
        @Singleton
        fun provideCardRemoteDataSource(client: SupabaseClient?): CardRemoteDataSource =
            if (client != null) SupabaseCardRemoteDataSource(client) else DisabledCardRemoteDataSource()

        @Provides
        @Singleton
        fun provideVaultCryptoManager(
            metaStore: VaultMetaStore,
            @IoDispatcher dispatcher: CoroutineDispatcher,
        ): VaultCryptoManager = VaultCryptoManager(metaStore = metaStore, ioDispatcher = dispatcher)

        @Provides
        @Singleton
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

        @Provides
        @Singleton
        fun provideTimeProvider(): TimeProvider = TimeProvider { System.currentTimeMillis() }

        @Provides
        @Singleton
        fun provideIdProvider(): IdProvider = IdProvider { UUID.randomUUID().toString() }

        @Provides
        @Named("syncEnabled")
        fun provideSyncEnabled(): Boolean = BuildConfig.SYNC_ENABLED
    }
}
