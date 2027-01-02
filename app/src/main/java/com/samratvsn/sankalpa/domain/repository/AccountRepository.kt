package com.samratvsn.sankalpa.domain.repository

import com.samratvsn.sankalpa.domain.model.AccountSession
import com.samratvsn.sankalpa.domain.model.AuthOutcome
import kotlinx.coroutines.flow.Flow

/** Card-sync account only. Must never be injected into Vault code. */
interface AccountRepository {
    /** True when Supabase credentials are configured and sync is enabled for this build. */
    val isSyncAvailable: Boolean

    /** Emits the signed-in account, or null when signed out or when sync is unavailable. */
    val currentSession: Flow<AccountSession?>

    suspend fun signIn(email: String, password: String): AuthOutcome
    suspend fun signUp(email: String, password: String): AuthOutcome
    suspend fun signOut()
}
