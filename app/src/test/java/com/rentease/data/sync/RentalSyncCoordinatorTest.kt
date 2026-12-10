package com.rentease.data.sync

import com.rentease.data.local.CachedRecordEntity
import com.rentease.data.local.RecordCache
import com.rentease.data.remote.RemoteWriteResult
import com.rentease.data.remote.SupabaseRecordGateway
import com.rentease.data.auth.AccountScope
import java.time.Instant
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RentalSyncCoordinatorTest {
    @Test
    fun serverConflictReplacesPendingLocalValueAndEmitsMessage() = runTest {
        val local = CachedRecordEntity(
            accountUserId = "user-1",
            kind = "properties",
            id = "property-1",
            ownerId = "owner-1",
            payloadJson = """{"id":"property-1","owner_id":"owner-1","name":"Local edit"}""",
            updatedAt = "2026-12-10T00:00:02Z",
            serverUpdatedAt = "2026-12-10T00:00:00Z",
            deletedAt = null,
            syncState = "PENDING",
            clientMutationId = "local-mutation",
        )
        val serverRecord = Json.parseToJsonElement(
            """
            {
              "id":"property-1",
              "owner_id":"owner-1",
              "name":"Server value",
              "address":"Server address",
              "timezone":"Asia/Manila",
              "updated_at":"2026-12-10T00:00:01Z",
              "deleted_at":null,
              "client_mutation_id":"server-mutation"
            }
            """.trimIndent(),
        ).jsonObject
        val cache = FakeRecordCache(local)
        cache.put(
            local.copy(
                accountUserId = "user-2",
                id = "property-2",
                clientMutationId = "other-account-mutation",
            ),
        )
        val remote = ConflictGateway(serverRecord)
        val scope = AccountScope().apply { set("user-1") }
        val coordinator = RentalSyncCoordinator(cache, scope, remote, Json { ignoreUnknownKeys = true })
        val conflict = async(start = CoroutineStart.UNDISPATCHED) { coordinator.conflicts.first() }

        coordinator.synchronize("properties")

        assertEquals("The server had a newer version; the local edit was replaced.", conflict.await().message)
        val stored = cache.find("properties", "property-1", "user-1")
        assertEquals("SYNCED", stored?.syncState)
        assertEquals("server-mutation", stored?.clientMutationId)
        assertEquals("Server value", Json.parseToJsonElement(stored!!.payloadJson).jsonObject["name"]?.toString()?.trim('"'))
        assertNull(stored.deletedAt)
        assertEquals(1, remote.pushCount)
        assertEquals("PENDING", cache.find("properties", "property-2", "user-2")?.syncState)
    }

    private class ConflictGateway(
        private val serverRecord: JsonObject,
    ) : SupabaseRecordGateway {
        var pushCount = 0

        override suspend fun push(
            table: String,
            record: JsonObject,
            expectedServerUpdatedAt: String?,
        ): RemoteWriteResult {
            pushCount += 1
            return RemoteWriteResult.Conflict(serverRecord)
        }

        override suspend fun pullChanges(table: String, since: String?, offset: Int, limit: Int) =
            JsonArray(emptyList())
    }

    private class FakeRecordCache(initial: CachedRecordEntity) : RecordCache {
        override fun observeActive(kind: String, accountUserId: String): Flow<List<CachedRecordEntity>> =
            flowOf(records.values.filter {
                it.accountUserId == accountUserId && it.kind == kind && it.deletedAt == null
            })

        override suspend fun find(kind: String, id: String, accountUserId: String): CachedRecordEntity? =
            records[Triple(accountUserId, kind, id)]

        override suspend fun pending(kind: String, accountUserId: String): List<CachedRecordEntity> =
            records.values.filter {
                it.accountUserId == accountUserId && it.syncState == "PENDING" && it.kind == kind
            }

        override suspend fun put(record: CachedRecordEntity) {
            records[Triple(record.accountUserId, record.kind, record.id)] = record
        }

        override suspend fun markSynced(record: CachedRecordEntity): Boolean =
            markSyncedIfMutationMatches(record, record)

        override suspend fun markSyncedIfMutationMatches(
            expected: CachedRecordEntity,
            serverRecord: CachedRecordEntity,
        ): Boolean {
            val current = records[Triple(expected.accountUserId, expected.kind, expected.id)] ?: return false
            if (current.syncState != "PENDING" || current.clientMutationId != expected.clientMutationId) return false
            records[Triple(expected.accountUserId, expected.kind, expected.id)] = serverRecord.copy(
                serverUpdatedAt = serverRecord.updatedAt,
                syncState = "SYNCED",
            )
            return true
        }

        override suspend fun cursor(kind: String, accountUserId: String): String? = cursors[accountUserId to kind]

        override suspend fun saveCursor(kind: String, accountUserId: String, updatedAt: String) {
            cursors[accountUserId to kind] = Instant.parse(updatedAt).toString()
        }

        private val records = mutableMapOf(Triple(initial.accountUserId, initial.kind, initial.id) to initial)
        private val cursors = mutableMapOf<Pair<String, String>, String>()
    }
}
