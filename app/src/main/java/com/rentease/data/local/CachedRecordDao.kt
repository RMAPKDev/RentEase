package com.rentease.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedRecordDao {
    @Query(
        """
        SELECT * FROM cached_records
        WHERE account_user_id = :accountUserId AND kind = :kind AND deleted_at IS NULL
        ORDER BY updated_at DESC
        """,
    )
    fun observeActive(kind: String, accountUserId: String): Flow<List<CachedRecordEntity>>

    @Query("SELECT * FROM cached_records WHERE account_user_id = :accountUserId AND kind = :kind AND id = :id LIMIT 1")
    suspend fun find(kind: String, id: String, accountUserId: String): CachedRecordEntity?

    @Query(
        """
        SELECT * FROM cached_records
        WHERE account_user_id = :accountUserId AND sync_state = 'PENDING'
          AND (:kind IS NULL OR kind = :kind)
        ORDER BY updated_at ASC
        """,
    )
    suspend fun pending(kind: String?, accountUserId: String): List<CachedRecordEntity>

    @Upsert
    suspend fun upsert(record: CachedRecordEntity)

    @Upsert
    suspend fun upsertAll(records: List<CachedRecordEntity>)

    @Query(
        """
        UPDATE cached_records
        SET payload_json = :payloadJson,
            updated_at = :updatedAt,
            server_updated_at = :serverUpdatedAt,
            deleted_at = :deletedAt,
            sync_state = 'SYNCED',
            client_mutation_id = :clientMutationId
        WHERE account_user_id = :accountUserId AND kind = :kind AND id = :id
          AND client_mutation_id = :clientMutationId
        """,
    )
    suspend fun markSynced(
        accountUserId: String,
        kind: String,
        id: String,
        clientMutationId: String,
        payloadJson: String,
        updatedAt: String,
        serverUpdatedAt: String,
        deletedAt: String?,
    ): Int

    @Query(
        """
        UPDATE cached_records
        SET owner_id = :ownerId,
            payload_json = :payloadJson,
            updated_at = :updatedAt,
            server_updated_at = :serverUpdatedAt,
            deleted_at = :deletedAt,
            sync_state = 'SYNCED',
            client_mutation_id = :serverMutationId
        WHERE account_user_id = :accountUserId AND kind = :kind AND id = :id
          AND sync_state = 'PENDING'
          AND client_mutation_id = :expectedMutationId
        """,
    )
    suspend fun replacePendingWithServer(
        accountUserId: String,
        kind: String,
        id: String,
        expectedMutationId: String,
        ownerId: String,
        payloadJson: String,
        updatedAt: String,
        serverUpdatedAt: String,
        deletedAt: String?,
        serverMutationId: String,
    ): Int

    @Query("SELECT * FROM sync_cursors WHERE account_user_id = :accountUserId AND kind = :kind LIMIT 1")
    suspend fun cursor(kind: String, accountUserId: String): SyncCursorEntity?

    @Upsert
    suspend fun saveCursor(cursor: SyncCursorEntity)

}
