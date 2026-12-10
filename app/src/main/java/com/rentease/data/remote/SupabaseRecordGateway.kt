package com.rentease.data.remote

import com.rentease.data.local.CachedRecordEntity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

sealed interface RemoteWriteResult {
    data class Applied(val record: JsonObject) : RemoteWriteResult
    data class Conflict(val serverRecord: JsonObject) : RemoteWriteResult
}

interface SupabaseRecordGateway {
    suspend fun push(
        table: String,
        record: JsonObject,
        expectedServerUpdatedAt: String?,
    ): RemoteWriteResult

    suspend fun pullChanges(
        table: String,
        since: String?,
        offset: Int,
        limit: Int,
    ): JsonArray
}

internal fun JsonObject.toCachedRecord(kind: String, accountUserId: String): CachedRecordEntity {
    val idValue = get("id")?.toString()?.trim('"')
        ?: throw IllegalStateException("Supabase returned a record without an id")
    val ownerValue = get("owner_id")?.toString()?.trim('"')
        ?: throw IllegalStateException("Supabase returned a record without an owner")
    val updatedValue = get("updated_at")?.toString()?.trim('"')
        ?: throw IllegalStateException("Supabase returned a record without updated_at")
    val mutationValue = get("client_mutation_id")?.toString()?.trim('"')
        ?: throw IllegalStateException("Supabase returned a record without client_mutation_id")
    val deletedValue = get("deleted_at")?.takeUnless { it.toString() == "null" }?.toString()?.trim('"')
    return CachedRecordEntity(
        accountUserId = accountUserId,
        kind = kind,
        id = idValue,
        ownerId = ownerValue,
        payloadJson = toString(),
        updatedAt = updatedValue,
        serverUpdatedAt = updatedValue,
        deletedAt = deletedValue,
        syncState = "SYNCED",
        clientMutationId = mutationValue,
    )
}
