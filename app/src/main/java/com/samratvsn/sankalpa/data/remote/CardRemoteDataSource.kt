package com.samratvsn.sankalpa.data.remote

import javax.inject.Inject

/** Card-side remote contract. There is deliberately no vault counterpart (see ARCHITECTURE.md §5). */
interface CardRemoteDataSource {
    suspend fun pushCards(userId: String, cards: List<CardDto>)
    suspend fun pullCards(userId: String, sinceEpochMillis: Long): List<CardDto>
}

/**
 * Beta implementation: sync is disabled (BuildConfig.SYNC_ENABLED = false) and no network client ships yet.
 * A live Supabase/Postgrest implementation can replace this binding in RepositoryModule after approval.
 */
class DisabledCardRemoteDataSource @Inject constructor() : CardRemoteDataSource {
    override suspend fun pushCards(userId: String, cards: List<CardDto>) = Unit
    override suspend fun pullCards(userId: String, sinceEpochMillis: Long): List<CardDto> = emptyList()
}
