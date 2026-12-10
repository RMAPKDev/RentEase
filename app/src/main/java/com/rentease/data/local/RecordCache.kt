package com.rentease.data.local

import kotlinx.coroutines.flow.Flow

interface RecordCache {
    fun observeActive(kind: String, accountUserId: String): Flow<List<CachedRecordEntity>>
    suspend fun find(kind: String, id: String, accountUserId: String): CachedRecordEntity?
    suspend fun pending(kind: String, accountUserId: String): List<CachedRecordEntity>
    suspend fun put(record: CachedRecordEntity)
    suspend fun markSynced(record: CachedRecordEntity): Boolean
    suspend fun markSyncedIfMutationMatches(
        expected: CachedRecordEntity,
        serverRecord: CachedRecordEntity,
    ): Boolean
    suspend fun cursor(kind: String, accountUserId: String): String?
    suspend fun saveCursor(kind: String, accountUserId: String, updatedAt: String)
}

class RoomRecordCache(private val dao: CachedRecordDao) : RecordCache {
    override fun observeActive(kind: String, accountUserId: String) = dao.observeActive(kind, accountUserId)

    override suspend fun find(kind: String, id: String, accountUserId: String) = dao.find(kind, id, accountUserId)

    override suspend fun pending(kind: String, accountUserId: String) = dao.pending(kind, accountUserId)

    override suspend fun put(record: CachedRecordEntity) = dao.upsert(record)

    override suspend fun markSynced(record: CachedRecordEntity): Boolean =
        dao.markSynced(
            accountUserId = record.accountUserId,
            kind = record.kind,
            id = record.id,
            clientMutationId = record.clientMutationId,
            payloadJson = record.payloadJson,
            updatedAt = record.updatedAt,
            serverUpdatedAt = requireNotNull(record.serverUpdatedAt),
            deletedAt = record.deletedAt,
        ) == 1

    override suspend fun markSyncedIfMutationMatches(
        expected: CachedRecordEntity,
        serverRecord: CachedRecordEntity,
    ): Boolean = dao.replacePendingWithServer(
        accountUserId = expected.accountUserId,
        kind = expected.kind,
        id = expected.id,
        expectedMutationId = expected.clientMutationId,
        ownerId = serverRecord.ownerId,
        payloadJson = serverRecord.payloadJson,
        updatedAt = serverRecord.updatedAt,
        serverUpdatedAt = requireNotNull(serverRecord.serverUpdatedAt),
        deletedAt = serverRecord.deletedAt,
        serverMutationId = serverRecord.clientMutationId,
    ) == 1

    override suspend fun cursor(kind: String, accountUserId: String) =
        dao.cursor(kind, accountUserId)?.updatedAt

    override suspend fun saveCursor(kind: String, accountUserId: String, updatedAt: String) =
        dao.saveCursor(SyncCursorEntity(accountUserId, kind, updatedAt))
}
