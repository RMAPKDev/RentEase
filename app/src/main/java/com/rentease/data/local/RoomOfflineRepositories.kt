package com.rentease.data.local

import com.rentease.data.auth.AccountScope
import com.rentease.domain.model.Charge
import com.rentease.domain.model.Invoice
import com.rentease.domain.model.Lease
import com.rentease.domain.model.Payment
import com.rentease.domain.model.Proof
import com.rentease.domain.model.Property
import com.rentease.domain.model.RentalNotification
import com.rentease.domain.model.Report
import com.rentease.domain.model.SyncRecord
import com.rentease.domain.model.Tenant
import com.rentease.domain.repository.ChargeRepository
import com.rentease.domain.repository.InvoiceRepository
import com.rentease.domain.repository.LeaseRepository
import com.rentease.domain.repository.NotificationRepository
import com.rentease.domain.repository.OfflineRepository
import com.rentease.domain.repository.PaymentRepository
import com.rentease.domain.repository.ProofRepository
import com.rentease.domain.repository.PropertyRepository
import com.rentease.domain.repository.ReportRepository
import com.rentease.domain.repository.TenantRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encodeToJsonElement
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

private data class RecordSpec<T : SyncRecord>(
    val kind: String,
    val serializer: KSerializer<T>,
)

private class RoomOfflineRepository<T : SyncRecord>(
    private val cache: RecordCache,
    private val accountScope: AccountScope,
    private val json: Json,
    private val spec: RecordSpec<T>,
) : OfflineRepository<T> {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActive(): Flow<List<T>> =
        accountScope.accountUserId.flatMapLatest { accountUserId ->
            if (accountUserId == null) {
                flowOf(emptyList<T>())
            } else {
                cache.observeActive(spec.kind, accountUserId).map { entries ->
                    entries.map { json.decodeFromString(spec.serializer, it.payloadJson) }
                }
            }
        }

    override suspend fun find(id: String): T? {
        val accountUserId = accountScope.requireUserId()
        val record = cache.find(spec.kind, id, accountUserId) ?: return null
        if (record.deletedAt != null) return null
        return json.decodeFromString(spec.serializer, record.payloadJson)
    }

    override suspend fun save(record: T) {
        val accountUserId = accountScope.requireUserId()
        val previous = cache.find(spec.kind, record.id, accountUserId)
        val now = Instant.now().toString()
        val mutationId = UUID.randomUUID().toString()
        val payload = json.encodeToJsonElement(spec.serializer, record).jsonObject.toMutableMap()
        payload["updated_at"] = JsonPrimitive(now)
        payload["client_mutation_id"] = JsonPrimitive(mutationId)
        val encoded = JsonObject(payload).toString()
        cache.put(
            CachedRecordEntity(
                accountUserId = accountUserId,
                kind = spec.kind,
                id = record.id,
                ownerId = record.ownerId,
                payloadJson = encoded,
                updatedAt = now,
                serverUpdatedAt = previous?.serverUpdatedAt,
                deletedAt = record.deletedAt,
                syncState = PENDING,
                clientMutationId = mutationId,
            ),
        )
    }

    override suspend fun softDelete(id: String) {
        val accountUserId = accountScope.requireUserId()
        val previous = cache.find(spec.kind, id, accountUserId)
            ?: throw NoSuchElementException("Cannot delete missing ${spec.kind} record")
        val now = Instant.now().toString()
        val mutationId = UUID.randomUUID().toString()
        val payload = json.parseToJsonElement(previous.payloadJson).jsonObject.toMutableMap()
        payload["updated_at"] = JsonPrimitive(now)
        payload["deleted_at"] = JsonPrimitive(now)
        payload["client_mutation_id"] = JsonPrimitive(mutationId)
        cache.put(
            previous.copy(
                payloadJson = JsonObject(payload).toString(),
                updatedAt = now,
                deletedAt = now,
                syncState = PENDING,
                clientMutationId = mutationId,
            ),
        )
    }

    private companion object {
        const val PENDING = "PENDING"
    }
}

class RoomPropertyRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    PropertyRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("properties", Property.serializer()))

class RoomTenantRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    TenantRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("tenants", Tenant.serializer()))

class RoomLeaseRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    LeaseRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("leases", Lease.serializer()))

class RoomChargeRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    ChargeRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("charges", Charge.serializer()))

class RoomInvoiceRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    InvoiceRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("invoices", Invoice.serializer()))

class RoomPaymentRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    PaymentRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("payments", Payment.serializer()))

class RoomProofRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    ProofRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("proofs", Proof.serializer()))

class RoomReportRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    ReportRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("reports", Report.serializer()))

class RoomNotificationRepository(cache: RecordCache, accountScope: AccountScope, json: Json) :
    NotificationRepository by RoomOfflineRepository(cache, accountScope, json, RecordSpec("notifications", RentalNotification.serializer()))
