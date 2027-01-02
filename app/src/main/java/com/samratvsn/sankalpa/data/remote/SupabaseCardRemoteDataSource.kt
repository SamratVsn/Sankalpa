package com.samratvsn.sankalpa.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant
import javax.inject.Inject

/**
 * Live Card sync against Supabase PostgREST (`public.cards`).
 * The anon key + user JWT are attached by supabase-kt; RLS scopes every row to `auth.uid()`.
 * There is deliberately no vault counterpart.
 */
class SupabaseCardRemoteDataSource @Inject constructor(
    private val client: SupabaseClient,
) : CardRemoteDataSource {

    override suspend fun pushCards(userId: String, cards: List<CardDto>) {
        if (cards.isEmpty()) return
        // Upsert on primary key `id`; RLS WITH CHECK rejects any row whose user_id != auth.uid().
        client.postgrest.from(TABLE).upsert(cards)
    }

    override suspend fun pullCards(userId: String, sinceEpochMillis: Long): List<CardDto> {
        val sinceIso = Instant.ofEpochMilli(sinceEpochMillis.coerceAtLeast(0L)).toString()
        return client.postgrest.from(TABLE).select {
            filter {
                eq("user_id", userId)
                gt("updated_at", sinceIso)
            }
            order("updated_at", Order.ASCENDING)
        }.decodeList<CardDto>()
    }

    private companion object {
        const val TABLE = "cards"
    }
}
