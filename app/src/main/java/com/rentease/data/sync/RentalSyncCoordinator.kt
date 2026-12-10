package com.rentease.data.sync

import com.rentease.data.local.CachedRecordEntity
import com.rentease.data.local.RecordCache
import com.rentease.data.auth.AccountScope
import com.rentease.data.remote.RemoteWriteResult
import com.rentease.data.remote.SupabaseRecordGateway
import com.rentease.data.remote.toCachedRecord
import com.rentease.domain.sync.SyncConflictPolicy
import java.time.Instant
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

data class SyncConflict(
    val kind: String,
    val recordId: String,
    val message: String = "The server had a newer version; the local edit was replaced.",
)

class RentalSyncCoordinator(
    private val cache: RecordCache,
    private val accountScope: AccountScope,
    private val remote: SupabaseRecordGateway,
    private val json: Json,
    private val pageSize: Int = 500,
) {
    private val mutableConflicts = MutableSharedFlow<SyncConflict>(extraBufferCapacity = 32)
    val conflicts = mutableConflicts.asSharedFlow()

    init {
        require(pageSize in 1..1000) { "PostgREST page size must be between 1 and 1000" }
    }

    suspend fun synchronizeAll() {
        SYNC_TABLES.forEach { synchronize(it) }
    }

    suspend fun synchronize(kind: String) {
        require(kind in SYNC_TABLES) { "Unsupported sync table" }
        val accountUserId = accountScope.requireUserId()

        for (pending in cache.pending(kind, accountUserId)) {
            val payload = json.parseToJsonElement(pending.payloadJson).jsonObject
            when (val result = remote.push(kind, payload, pending.serverUpdatedAt)) {
                is RemoteWriteResult.Applied -> acknowledge(pending, result.record)
                is RemoteWriteResult.Conflict -> applyConflict(pending, result.serverRecord)
            }
        }

        var offset = 0
        var newestServerUpdate: Instant? = null
        val watermark = cache.cursor(kind, accountUserId)?.let { Instant.parse(it).minusSeconds(1).toString() }
        do {
            val page = remote.pullChanges(kind, watermark, offset, pageSize)
            for (record in page) {
                val remoteRecord = record.jsonObject.toCachedRecord(kind, accountUserId)
                val current = cache.find(kind, remoteRecord.id, accountUserId)
                if (current?.syncState == PENDING) {
                    if (current.clientMutationId == remoteRecord.clientMutationId) {
                        cache.markSynced(remoteRecord)
                    } else if (isServerNewer(current, remoteRecord)) {
                        if (cache.markSyncedIfMutationMatches(current, remoteRecord)) {
                            mutableConflicts.emit(SyncConflict(kind, remoteRecord.id))
                        }
                    }
                } else {
                    cache.put(remoteRecord)
                }
                val updatedAt = Instant.parse(remoteRecord.updatedAt)
                if (newestServerUpdate == null || updatedAt > newestServerUpdate) {
                    newestServerUpdate = updatedAt
                }
            }
            offset += page.size
        } while (page.size == pageSize)

        newestServerUpdate?.minusSeconds(1)?.let {
            cache.saveCursor(kind, accountUserId, it.toString())
        }
    }

    private suspend fun acknowledge(pending: CachedRecordEntity, record: kotlinx.serialization.json.JsonObject) {
        val serverRecord = record.toCachedRecord(pending.kind, pending.accountUserId)
        cache.markSyncedIfMutationMatches(pending, serverRecord)
    }

    private suspend fun applyConflict(
        pending: CachedRecordEntity,
        serverRecord: kotlinx.serialization.json.JsonObject,
    ) {
        val remoteRecord = serverRecord.toCachedRecord(pending.kind, pending.accountUserId)
        if (pending.clientMutationId == remoteRecord.clientMutationId) {
            cache.markSyncedIfMutationMatches(pending, remoteRecord)
            return
        }
        if (cache.markSyncedIfMutationMatches(pending, remoteRecord)) {
            mutableConflicts.emit(SyncConflict(pending.kind, pending.id))
        }
    }

    private fun isServerNewer(local: CachedRecordEntity, remote: CachedRecordEntity): Boolean {
        return SyncConflictPolicy.serverWins(local.serverUpdatedAt, remote.updatedAt)
    }

    private companion object {
        val SYNC_TABLES = listOf(
            "properties",
            "tenants",
            "leases",
            "charges",
            "invoices",
            "payments",
            "payment_allocations",
            "proofs",
            "reports",
            "notifications",
        )
        const val PENDING = "PENDING"
    }
}
